package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Permission;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.ISmartItemModel;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import net.minecraftforge.client.model.TRSRTransformation;
import org.apache.commons.lang3.tuple.Pair;
import sun.misc.Unsafe;

/** Exercises every shipped catalog entry against actual native stacks and Forge variant lists. */
public final class ViaModernItemCatalogCheck {
    private static final String CATALOG = "assets/boop/via/modern-items.json";
    private static int assertions;
    private static final Set<String> CHECKED_MODELS = new HashSet<String>();
    private static final Set<String> CHECKED_TEXTURES = new HashSet<String>();
    private static Path repository;

    private ViaModernItemCatalogCheck() { }

    public static void main(String[] args) throws Exception {
        int exit = 0;
        try { run(args); } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void run(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected Boop repository root");
        repository = Paths.get(args[0]);
        System.setSecurityManager(new SecurityManager() {
            public void checkPermission(Permission permission) { }
            public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            public void checkListen(int port) { throw new SecurityException("No listeners"); }
            public void checkAccept(String host, int port) { throw new SecurityException("No accept"); }
        });
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true);
        registered.setBoolean(null, true);
        net.minecraft.block.Block.registerBlocks();
        Item.registerItems();

        byte[] catalogBytes = resource(CATALOG);
        require(Arrays.equals(catalogBytes, Files.readAllBytes(repository.resolve("src/main/resources").resolve(CATALOG))),
                "Executed catalog is byte-identical to the production source resource");
        JsonObject root = parse(catalogBytes);
        require(root.get("schema").getAsInt() == 1, "Known catalog schema");
        JsonArray entries = root.getAsJsonArray("items");
        require(entries.size() > 1, "Catalog extends the original single sword");
        Method size = ViaModernItemModels.class.getDeclaredMethod("catalogSize");
        size.setAccessible(true);
        require(((Integer) size.invoke(null)).intValue() == entries.size(), "All catalog rows were loaded");

        IBakedModel ordinary = fakeModel(), modern = fakeModel(), missing = fakeModel();
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        FakeManager manager = (FakeManager) ((Unsafe) unsafeField.get(null)).allocateInstance(FakeManager.class);
        manager.model = modern;
        manager.missing = missing;
        Set<String> identities = new HashSet<String>();
        Set<String> names = new HashSet<String>();
        for (JsonElement value : entries) {
            JsonObject entry = value.getAsJsonObject();
            String name = entry.get("name").getAsString();
            String key = entry.get("sourceKey").getAsString();
            int sourceId = entry.get("sourceId").getAsInt();
            int proxyId = entry.get("proxyId").getAsInt();
            int data = entry.get("proxyData").getAsInt();
            boolean matchData = entry.has("matchData") && entry.get("matchData").getAsBoolean();
            String model = entry.get("model").getAsString();
            require(name.matches("[a-z0-9_]+"), "Safe canonical item name: " + name);
            require(names.add(name), "Unique item name: " + name);
            require(identities.add(key + ":" + sourceId), "Unique protocol source identity: " + name);
            require((key.startsWith("VB|") || key.startsWith("VR|")) && key.endsWith("|id"),
                    "Identity uses reversible Via source marker: " + name);
            Item proxy = Item.getItemById(proxyId);
            require(proxy != null, "Actual registered native proxy: " + name);
            ItemStack stack = marked(proxy, data, key, sourceId);
            ModelResourceLocation location = ViaModernItemModels.modelLocation(stack);
            require(location != null && location.toString().equals(model + "#inventory"),
                    "Exact identity selects the intended model: " + name);
            if (entry.has("markers")) {
                ItemStack complete = marked(proxy, data, key, sourceId);
                for (Map.Entry<String, JsonElement> marker : entry.getAsJsonObject("markers").entrySet()) {
                    complete.getTagCompound().setInteger(marker.getKey(), marker.getValue().getAsInt());
                }
                require(location.equals(ViaModernItemModels.modelLocation(complete)),
                        "Full Via marker chain selects the newest source visual: " + name);
            }
            NBTTagCompound before = (NBTTagCompound) stack.getTagCompound().copy();
            manager.model = modern;
            require(ViaModernItemModels.selectModel(stack, manager, ordinary) == modern,
                    "Loaded model is used: " + name);
            require(before.equals(stack.getTagCompound()), "Selection preserves all source NBT: " + name);
            require(ViaModernItemModels.modelLocation(new ItemStack(proxy, 1, data)) == null,
                    "Unmarked native proxy remains native: " + name);

            ItemStack wrong = marked(proxy, data, key, sourceId);
            wrong.getTagCompound().setInteger(key, Integer.MAX_VALUE);
            require(ViaModernItemModels.modelLocation(wrong) == null, "Unknown source ID remains native: " + name);
            wrong = marked(proxy, data, key + "invalid", sourceId);
            require(ViaModernItemModels.modelLocation(wrong) == null, "Wrong source key remains native: " + name);
            wrong = marked(proxy, data, key, sourceId);
            wrong.getTagCompound().setString(key, Integer.toString(sourceId));
            require(ViaModernItemModels.modelLocation(wrong) == null, "String marker is not integer identity: " + name);
            wrong = marked(proxy, data, key, sourceId);
            wrong.getTagCompound().setShort(key, (short) sourceId);
            require(ViaModernItemModels.modelLocation(wrong) == null, "Short marker is not integer identity: " + name);
            Item other = proxy == Items.stick ? Items.apple : Items.stick;
            require(ViaModernItemModels.modelLocation(marked(other, data, key, sourceId)) == null,
                    "Marker on the wrong native item is rejected: " + name);
            wrong = marked(proxy, data, key, sourceId);
            wrong.stackSize = 0;
            require(ViaModernItemModels.modelLocation(wrong) == null, "Empty stack remains native: " + name);
            if (!matchData) {
                ItemStack worn = marked(proxy, data + 7, key, sourceId);
                require(location.equals(ViaModernItemModels.modelLocation(worn)),
                        "Durability and non-subtype data do not change item identity: " + name);
            } else {
                require(ViaModernItemModels.modelLocation(marked(proxy, data + 1, key, sourceId)) == null,
                        "Non-durability metadata must match: " + name);
            }
            manager.model = missing;
            require(ViaModernItemModels.selectModel(stack, manager, ordinary) == ordinary,
                    "Missing catalog model safely falls back: " + name);
            manager.model = null;
            require(ViaModernItemModels.selectModel(stack, manager, ordinary) == ordinary,
                    "Null catalog model safely falls back: " + name);
            final boolean[] handled = {false};
            manager.model = (IBakedModel) Proxy.newProxyInstance(ViaModernItemCatalogCheck.class.getClassLoader(),
                    new Class<?>[]{ISmartItemModel.class}, (p, m, a) -> {
                        if (m.getName().equals("handleItemState")) { handled[0] = a[0] == stack; return modern; }
                        return null;
                    });
            require(ViaModernItemModels.selectModel(stack, manager, ordinary) == modern && handled[0],
                    "Forge smart item receives the exact source stack: " + name);
            require(before.equals(stack.getTagCompound()), "Fallbacks and smart dispatch preserve source NBT: " + name);
            String modelPath = modelResource(model, true);
            require(Arrays.equals(resource(modelPath), Files.readAllBytes(repository.resolve("src/main/resources").resolve(modelPath))),
                    "Executed model matches source: " + name);
            validateModel(modelPath, new HashSet<String>());
        }
        require(ViaModernItemModels.modelLocation(null) == null, "Null stack remains native");
        for (JsonElement value : entries) {
            JsonObject entry = value.getAsJsonObject();
            if (!entry.get("name").getAsString().equals("netherite_sword")) {
                tintReplay(entry, manager, ordinary);
                perspectiveReplay(entry, manager, ordinary);
                break;
            }
        }
        variantReplay(entries);
        System.out.println("Catalog rows=" + entries.size() + ", model dependencies=" + CHECKED_MODELS.size()
                + ", texture dependencies=" + CHECKED_TEXTURES.size());
        System.out.println("PASS ViaModernItemCatalogCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static ItemStack marked(Item item, int data, String key, int id) {
        ItemStack stack = new ItemStack(item, 1, data);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(key, id);
        NBTTagCompound display = new NBTTagCompound();
        display.setString("Name", "Kept custom display name");
        tag.setTag("display", display);
        stack.setTagCompound(tag);
        return stack;
    }

    private static void tintReplay(JsonObject entry, FakeManager manager, IBakedModel ordinary) {
        Item proxy = Item.getItemById(entry.get("proxyId").getAsInt());
        ItemStack stack = marked(proxy, entry.get("proxyData").getAsInt(),
                entry.get("sourceKey").getAsString(), entry.get("sourceId").getAsInt());
        int[] vertices = new int[28];
        vertices[0] = 12345;
        BakedQuad original = new BakedQuad(vertices, 0, EnumFacing.NORTH);
        manager.model = tintedModel(original);
        IBakedModel selected = ViaModernItemModels.selectModel(stack, manager, ordinary);
        require(selected != manager.model, "Catalog generated geometry receives its own proxy-neutral tint view");
        List<BakedQuad> quads = selected.getGeneralQuads();
        require(quads.size() == 1 && quads.get(0).getTintIndex() == -1,
                "Catalog geometry cannot inherit potion, egg or leather proxy colors");
        require(Arrays.equals(vertices, quads.get(0).getVertexData()), "Tint removal preserves original geometry");
        require(quads.get(0).getFace() == original.getFace(), "Tint removal preserves the face normal");
        require(original.getTintIndex() == 0, "Tint removal does not mutate the shared original quad");
        require(selected.getItemCameraTransforms() == ItemCameraTransforms.DEFAULT,
                "Tint view preserves native hand transforms");
        require(ViaModernItemModels.selectModel(stack, manager, ordinary) == selected,
                "Repeated selection reuses the same immutable tint view");
        ItemStack unmarked = new ItemStack(proxy, 1, entry.get("proxyData").getAsInt());
        require(ViaModernItemModels.selectModel(unmarked, manager, manager.model) == manager.model,
                "Unmarked native items retain their original tint behavior");
        vertices = new int[28];
        vertices[0] = 54321;
        manager.model = tintedModel(new BakedQuad(vertices, 1, EnumFacing.SOUTH));
        IBakedModel reloaded = ViaModernItemModels.selectModel(stack, manager, ordinary);
        require(reloaded != selected && reloaded.getGeneralQuads().get(0).getVertexData()[0] == 54321,
                "A new baked model after reload replaces the cached tint view");
    }

    private static IBakedModel tintedModel(final BakedQuad quad) {
        return (IBakedModel) Proxy.newProxyInstance(ViaModernItemCatalogCheck.class.getClassLoader(),
                new Class<?>[]{IBakedModel.class}, (p, m, a) -> {
                    if (m.getName().equals("getGeneralQuads")) return java.util.Collections.singletonList(quad);
                    if (m.getName().equals("getFaceQuads")) return java.util.Collections.emptyList();
                    if (m.getName().equals("getItemCameraTransforms")) return ItemCameraTransforms.DEFAULT;
                    if (m.getReturnType() == boolean.class) return false;
                    return null;
                });
    }

    private static void perspectiveReplay(JsonObject entry, FakeManager manager, IBakedModel ordinary) throws Exception {
        Item proxy = Item.getItemById(entry.get("proxyId").getAsInt());
        ItemStack stack = marked(proxy, entry.get("proxyData").getAsInt(),
                entry.get("sourceKey").getAsString(), entry.get("sourceId").getAsInt());
        BakedQuad quad = new BakedQuad(new int[28], 0, EnumFacing.NORTH);
        Matrix4f matrix = new Matrix4f();
        matrix.setIdentity();
        matrix.m03 = .25F;
        matrix.m13 = .5F;
        ImmutableMap.Builder<ItemCameraTransforms.TransformType, TRSRTransformation> transformBuilder = ImmutableMap.builder();
        for (ItemCameraTransforms.TransformType type : ItemCameraTransforms.TransformType.values()) {
            Matrix4f value = new Matrix4f(matrix);
            value.m03 += type.ordinal() * .01F;
            transformBuilder.put(type, new TRSRTransformation(value));
        }
        ImmutableMap<ItemCameraTransforms.TransformType, TRSRTransformation> transforms = transformBuilder.build();
        Class<?> actualClass = Class.forName("net.minecraftforge.client.model.ItemLayerModel$BakedItemModel");
        java.lang.reflect.Constructor<?> constructor = actualClass.getDeclaredConstructor(ImmutableList.class,
                TextureAtlasSprite.class, VertexFormat.class, ImmutableMap.class, IFlexibleBakedModel.class);
        constructor.setAccessible(true);
        IPerspectiveAwareModel actual = (IPerspectiveAwareModel) constructor.newInstance(
                ImmutableList.of(quad), null, DefaultVertexFormats.ITEM, transforms, null);
        require(actual.getItemCameraTransforms() == ItemCameraTransforms.DEFAULT,
                "Actual Forge generated model stores camera transforms outside legacy transform accessor");
        manager.model = actual;
        IBakedModel selected = ViaModernItemModels.selectModel(stack, manager, ordinary);
        require(selected instanceof IPerspectiveAwareModel, "Tint view preserves the actual Forge perspective interface");
        IPerspectiveAwareModel aware = (IPerspectiveAwareModel) selected;
        require(aware.getFormat() == actual.getFormat(), "Tint view retains the native Forge vertex format");
        for (ItemCameraTransforms.TransformType type : ItemCameraTransforms.TransformType.values()) {
            Pair<? extends IFlexibleBakedModel, Matrix4f> expected = actual.handlePerspective(type);
            require(expected.getRight() != null, "Actual Forge generated model supplies custom matrix: " + type);
            Pair<? extends IFlexibleBakedModel, Matrix4f> result = aware.handlePerspective(type);
            require(expected.getRight().equals(result.getRight()), "Tint view preserves actual Forge camera matrix: " + type);
            require(result.getLeft() == selected, "Actual Forge self-perspective reuses the untinted view: " + type);
            require(result.getLeft().getGeneralQuads().get(0).getTintIndex() == -1,
                    "Model returned by actual Forge perspective dispatch also remains untinted: " + type);
        }
        require(quad.getTintIndex() == 0, "Perspective dispatch does not mutate actual Forge source geometry");
    }

    private static void variantReplay(JsonArray entries) throws Exception {
        ModelBakery bakery = new ModelBakery(null, null, null);
        Method register = ModelBakery.class.getDeclaredMethod("registerVariantNames");
        Method variants = ModelBakery.class.getDeclaredMethod("getVariantNames", Item.class);
        register.setAccessible(true);
        variants.setAccessible(true);
        register.invoke(bakery);
        Map<Item, Set<String>> original = new LinkedHashMap<Item, Set<String>>();
        for (Item item : Item.itemRegistry) original.put(item, variantSet(variants.invoke(bakery, item)));
        ModelBakery.addVariantName(Items.diamond_sword, "diamond_sword", "boop:catalog_fixture_existing");
        ViaModernItemModels.registerModelVariants();
        ViaModernItemModels.registerModelVariants();
        register.invoke(bakery);
        for (Map.Entry<Item, Set<String>> entry : original.entrySet()) {
            Set<String> after = variantSet(variants.invoke(bakery, entry.getKey()));
            require(after.containsAll(entry.getValue()), "All native variants retained for " + Item.itemRegistry.getNameForObject(entry.getKey()));
            if (entry.getKey() != Items.diamond_sword) {
                require(after.equals(entry.getValue()), "No unrelated native variant list changed for " + Item.itemRegistry.getNameForObject(entry.getKey()));
            }
        }
        Set<String> carrier = variantSet(variants.invoke(bakery, Items.diamond_sword));
        require(carrier.contains("minecraft:diamond_sword") && carrier.contains("minecraft:netherite_sword"), "Original native and modern sword variants remain baked");
        require(carrier.contains("boop:catalog_fixture_existing"), "Existing third-party carrier variants remain baked");
        for (JsonElement value : entries) {
            String model = value.getAsJsonObject().get("model").getAsString();
            require(carrier.contains(model), "Catalog variant is included for pre-baking: " + model);
        }
        for (Item item : new Item[]{Items.fish, Items.cooked_fish, Items.dye, Items.potionitem, Items.skull, Items.bow}) {
            require(variantSet(variants.invoke(bakery, item)).equals(original.get(item)),
                    "Sensitive metadata variants remain unchanged: " + Item.itemRegistry.getNameForObject(item));
        }
    }

    private static Set<String> variantSet(Object list) {
        Set<String> result = new HashSet<String>();
        for (Object value : (List<?>) list) {
            String name = (String) value;
            result.add(name.indexOf(':') < 0 ? "minecraft:" + name : name);
        }
        return result;
    }

    private static void validateModel(String path, Set<String> ancestors) throws Exception {
        if (CHECKED_MODELS.contains(path)) return;
        require(ancestors.add(path), "Model parent chain has no cycle: " + path);
        byte[] bytes = resource(path);
        String json = new String(bytes, StandardCharsets.UTF_8);
        require(ModelBlock.deserialize(new StringReader(json)) != null, "Actual 1.8 model deserializer accepts " + path);
        JsonObject model = parse(bytes);
        if (model.has("parent")) {
            String parent = model.get("parent").getAsString();
            require(!parent.equals("builtin/entity") || path.endsWith("modern/shield.json"),
                    "Only the supported Unfair shield uses its native model renderer: " + path);
            if (!parent.equals("builtin/generated") && !parent.equals("builtin/entity")) validateModel(modelResource(parent, false), ancestors);
        }
        if (model.has("display")) {
            for (Map.Entry<String, JsonElement> display : model.getAsJsonObject("display").entrySet()) {
                require(!display.getKey().contains("_righthand") && !display.getKey().contains("_lefthand"),
                        "Modern hand keys are converted to actual 1.8 transform keys: " + path);
            }
        }
        if (model.has("textures")) {
            for (Map.Entry<String, JsonElement> texture : model.getAsJsonObject("textures").entrySet()) {
                String value = texture.getValue().getAsString();
                if (value.startsWith("#")) continue;
                String texturePath = resourceLocation(value, "textures/", ".png");
                if (CHECKED_TEXTURES.add(texturePath)) {
                    byte[] textureBytes = resource(texturePath);
                    require(ImageIO.read(new java.io.ByteArrayInputStream(textureBytes)) != null,
                            "Texture is a valid readable PNG: " + texturePath);
                    Path source = repository.resolve("src/main/resources").resolve(texturePath);
                    if (Files.exists(source)) require(Arrays.equals(textureBytes, Files.readAllBytes(source)),
                            "Executed texture matches the production source: " + texturePath);
                }
            }
        }
        ancestors.remove(path);
        CHECKED_MODELS.add(path);
    }

    private static String modelResource(String model, boolean inventory) {
        return resourceLocation(model, inventory ? "models/item/" : "models/", ".json");
    }

    private static String resourceLocation(String value, String prefix, String suffix) {
        String[] parts = value.split(":", 2);
        String domain = parts.length == 2 ? parts[0] : "minecraft";
        String name = parts.length == 2 ? parts[1] : parts[0];
        if (!domain.matches("[a-z0-9_.-]+") || !name.matches("[a-z0-9_./-]+") || name.contains(".."))
            throw new AssertionError("Unsafe resource location " + value);
        return "assets/" + domain + "/" + prefix + name + suffix;
    }

    private static byte[] resource(String path) throws Exception {
        try (InputStream input = ViaModernItemCatalogCheck.class.getClassLoader().getResourceAsStream(path)) {
            require(input != null, "Shipped resource exists: " + path);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int size; (size = input.read(buffer)) != -1;) bytes.write(buffer, 0, size);
            return bytes.toByteArray();
        }
    }

    private static JsonObject parse(byte[] bytes) {
        return new JsonParser().parse(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static IBakedModel fakeModel() {
        return (IBakedModel) Proxy.newProxyInstance(ViaModernItemCatalogCheck.class.getClassLoader(),
                new Class<?>[]{IBakedModel.class}, (p, m, a) -> {
                    if (m.getName().equals("getFaceQuads") || m.getName().equals("getGeneralQuads"))
                        return java.util.Collections.emptyList();
                    if (m.getName().equals("getItemCameraTransforms")) return ItemCameraTransforms.DEFAULT;
                    if (m.getReturnType() == boolean.class) return false;
                    return null;
                });
    }

    public static class FakeManager extends ModelManager {
        IBakedModel model, missing;
        public FakeManager() { super(null); }
        @Override public IBakedModel getModel(ModelResourceLocation key) { return model; }
        @Override public IBakedModel getMissingModel() { return missing; }
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
