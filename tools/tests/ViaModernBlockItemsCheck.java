package xyz.daikirai.via.modern;

import com.google.gson.*;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.protocol.*;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

/** Full installed Via/native-wire replay for every shipped modern block item, without a game. */
public final class ViaModernBlockItemsCheck {
    private static int assertions, models, cases, faces, special;
    private static final FaceBakery BAKERY = new FaceBakery();
    private static final Sprite SPRITE = new Sprite();
    private static final Set<String> MODELS = new HashSet<String>();
    private static final Set<String> TEXTURES = new HashSet<String>();

    public static void main(String[] args) {
        int code = 0;
        try { run(); } catch (Throwable failure) { failure.printStackTrace(); code = 1; }
        System.exit(code);
    }

    private static void run() throws Exception {
        System.setSecurityManager(new SecurityManager() {
            public void checkPermission(Permission permission) { }
            public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            public void checkListen(int port) { throw new SecurityException("No sockets"); }
        });
        Field boot = Bootstrap.class.getDeclaredField("alreadyRegistered"); boot.setAccessible(true); boot.setBoolean(null, true);
        net.minecraft.block.Block.registerBlocks(); net.minecraft.item.Item.registerItems();
        JsonObject catalog;
        try (Reader reader = new InputStreamReader(ViaModernBlockItemsCheck.class.getResourceAsStream(
                "/assets/boop/via/modern-block-items.json"), StandardCharsets.UTF_8)) {
            catalog = new JsonParser().parse(reader).getAsJsonObject();
        }
        JsonArray entries = catalog.getAsJsonArray("items");
        Map<String,JsonObject> originalItems = new HashMap<String,JsonObject>();
        try (Reader reader = new InputStreamReader(ViaModernBlockItemsCheck.class.getResourceAsStream(
                "/assets/boop/via/modern-items.json"), StandardCharsets.UTF_8)) {
            for (JsonElement value : new JsonParser().parse(reader).getAsJsonObject().getAsJsonArray("items")) {
                JsonObject item = value.getAsJsonObject(); originalItems.put(item.get("name").getAsString(), item);
            }
        }
        require(ViaModernItemModels.blockCatalogSize() == entries.size(), "Every catalog entry loads, including duplicate ids with distinct backup data");
        ViaClient.load(Paths.get("work/modern-complete/block-item-replay-config").toFile(), "block-item-replay");
        require(ViaClient.ready(), "Actual Via initializes offline");
        List<ProtocolPathEntry> path = Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, ProtocolVersion.v26_3);
        List<Protocol> protocols = new ArrayList<Protocol>();
        for (ProtocolPathEntry protocol : path) {
            Via.getManager().getProtocolManager().completeMappingDataLoading(protocol.protocol().getClass()); protocols.add(protocol.protocol());
        }
        Method down = ViaModernItemCatalogProtocolCheck.class.getDeclaredMethod("down", Item.class, List.class, int.class, UserConnection.class);
        Method up = ViaModernItemCatalogProtocolCheck.class.getDeclaredMethod("up", ItemStack.class, List.class, int.class, UserConnection.class);
        down.setAccessible(true); up.setAccessible(true);
        EmbeddedChannel channel = new EmbeddedChannel(new io.netty.channel.ChannelDuplexHandler());
        try {
            UserConnectionImpl user = new UserConnectionImpl(channel, true);
            ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8); user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
            user.getProtocolInfo().setClientState(State.PLAY); user.getProtocolInfo().setServerState(State.PLAY); pipeline.add(protocols);
            for (EntityTracker tracker : user.getEntityTrackers()) tracker.setInstaBuild(true);
            Set<String> beds = new HashSet<String>();
            for (JsonElement value : entries) {
                JsonObject entry = value.getAsJsonObject();
                String name = entry.get("name").getAsString(), expected = entry.get("model").getAsString() + "#inventory";
                JsonObject prior = originalItems.get(name);
                if (prior != null && prior.get("sourceKey").equals(entry.get("sourceKey"))
                        && prior.get("sourceId").equals(entry.get("sourceId"))) expected = prior.get("model").getAsString() + "#inventory";
                int id = entry.get("fullChain26_3Id").getAsInt();
                ItemStack stack = (ItemStack)down.invoke(null, new StructuredItem(id, 1), path, path.size() - 1, user);
                NBTTagCompound before = (NBTTagCompound)stack.getTagCompound().copy();
                ModelResourceLocation location = ViaModernItemModels.modelLocation(stack);
                require(location != null && expected.equals(location.toString()), "Complete actual wire identity selects " + name + ", got " + location);
                require(before.equals(stack.getTagCompound()), "Selection never modifies protocol backup NBT: " + name);
                stack.getTagCompound().getCompoundTag("display").setString("Name", "User renamed item");
                require(location.equals(ViaModernItemModels.modelLocation(stack)), "Renaming does not change source identity: " + name);
                stack.setTagCompound(before);
                Item round = (Item)up.invoke(null, stack.copy(), path, path.size() - 1, user);
                require(round.identifier() == id, "Native wire roundtrip restores exact 26.3 id: " + name);
                ItemStack nativeStack = stack.copy(); nativeStack.setTagCompound(null);
                require(ViaModernItemModels.modelLocation(nativeStack) == null, "Unmarked native stack keeps native model: " + name);
                if (entry.has("sourceDataKey")) {
                    ItemStack incomplete = stack.copy();
                    incomplete.getTagCompound().removeTag(entry.get("sourceDataKey").getAsString());
                    require(ViaModernItemModels.modelLocation(incomplete) == null,
                            "An ambiguous bed id without its real numeric colour backup keeps native appearance: " + name);
                }
                validate(entry);
                if (name.endsWith("_bed")) beds.add(location.toString());
                if (entry.has("caseModels")) for (JsonElement selected : entry.getAsJsonArray("caseModels")) {
                    JsonObject variant = selected.getAsJsonObject();
                    NBTTagCompound state = new NBTTagCompound();
                    state.setString(variant.get("property").getAsString(), variant.getAsJsonArray("values").get(0).getAsString());
                    stack.getTagCompound().setTag("BlockStateTag", state);
                    NBTTagCompound caseBefore = (NBTTagCompound)stack.getTagCompound().copy();
                    require((variant.get("model").getAsString() + "#inventory").equals(ViaModernItemModels.modelLocation(stack).toString()),
                            "Real BlockStateTag selects source case: " + name + " " + state);
                    require(caseBefore.equals(stack.getTagCompound()), "State-model selection preserves complete protocol NBT: " + name);
                    validate(variant); cases++;
                }
            }
            require(beds.size() == 17, "All 17 bed materials have distinct wire-selected visuals");
            require(cases == catalog.getAsJsonObject("coverage").get("caseModels").getAsInt(), "Every source state case is exercised");
            for (JsonElement value : entries) {
                JsonObject entry = value.getAsJsonObject();
                require(ViaModernItemModels.modernLocations().contains(new ModelResourceLocation(entry.get("model").getAsString(), "inventory")), "Root item model preloads");
                if (entry.has("caseModels")) for (JsonElement variant : entry.getAsJsonArray("caseModels"))
                    require(ViaModernItemModels.modernLocations().contains(new ModelResourceLocation(variant.getAsJsonObject().get("model").getAsString(), "inventory")), "State model preloads before atlas bake");
            }
            specialReplay();
            System.out.println("PASS ViaModernBlockItemsCheck (" + assertions + " assertions; " + entries.size()
                    + " real full-chain native-wire roundtrips; " + models + " native models, " + cases + " state cases, " + faces
                    + " baked faces, " + special + " special bindings; no OpenGL or sockets)");
        } finally { channel.finish(); }
    }

    private static void validate(JsonObject entry) throws Exception {
        String model = entry.get("model").getAsString();
        if (!MODELS.add(model)) return;
        models++;
        String file = "/assets/boop/models/item/" + model.substring(5) + ".json";
        ModelBlock parsed;
        try (Reader reader = new InputStreamReader(ViaModernBlockItemsCheck.class.getResourceAsStream(file), StandardCharsets.UTF_8)) {
            parsed = ModelBlock.deserialize(reader);
        }
        for (BlockPart part : parsed.getElements()) for (Map.Entry<EnumFacing,BlockPartFace> face : part.mapFaces.entrySet()) {
            String texture = parsed.resolveTextureName(face.getValue().texture);
            require(!"missingno".equals(texture), "Native parser resolves complete face texture: " + model);
            if (TEXTURES.add(texture)) {
                ResourceLocation resource = new ResourceLocation(texture);
                try (InputStream stream = ViaModernBlockItemsCheck.class.getResourceAsStream("/assets/" + resource.getResourceDomain() + "/textures/" + resource.getResourcePath() + ".png")) {
                    require(stream != null, "Native texture exists: " + texture);
                    require(javax.imageio.ImageIO.read(stream) != null, "Native texture decodes: " + texture);
                }
            }
            BakedQuad quad = BAKERY.makeBakedQuad(part.positionFrom, part.positionTo, face.getValue(), SPRITE,
                    face.getKey(), ModelRotation.X0_Y0, part.partRotation, false, part.shade);
            require(quad != null && quad.getVertexData().length >= 28, "Actual native face bakery accepts source block item: " + model); faces++;
        }
        if (entry.has("specialState")) special++;
    }

    private static void specialReplay() {
        int[] vertices = new int[28];
        for (int vertex = 0; vertex < 4; vertex++) {
            vertices[vertex * 7] = Float.floatToRawIntBits(.25F);
            vertices[vertex * 7 + 1] = Float.floatToRawIntBits(.5F);
            vertices[vertex * 7 + 2] = Float.floatToRawIntBits(.75F);
            vertices[vertex * 7 + 3] = -1;
        }
        final BakedQuad original = new BakedQuad(vertices, 0, EnumFacing.NORTH);
        IBakedModel source = (IBakedModel)Proxy.newProxyInstance(ViaModernBlockItemsCheck.class.getClassLoader(), new Class<?>[]{IBakedModel.class}, (p,m,a) -> {
            if (m.getName().equals("getGeneralQuads")) return Collections.singletonList(original);
            if (m.getName().equals("getFaceQuads")) return Collections.emptyList();
            if (m.getName().equals("getItemCameraTransforms")) return ItemCameraTransforms.DEFAULT;
            if (m.getReturnType() == boolean.class) return false;
            return null;
        });
        float[] matrix = {1,0,0,0,0,-1,0,1.5F,0,0,-1,1,0,0,0,1};
        IBakedModel corrected = ViaModernBlockItemModel.special(source, ItemCameraTransforms.DEFAULT, new int[]{0x804020}, matrix);
        BakedQuad result = corrected.getGeneralQuads().get(0); int[] actual = result.getVertexData();
        require(Float.intBitsToFloat(actual[0]) == .25F && Float.intBitsToFloat(actual[1]) == 1F && Float.intBitsToFloat(actual[2]) == .25F,
                "Official copper statue item correction transforms coordinates exactly");
        require(result.getFace() == EnumFacing.SOUTH && result.getTintIndex() == -1, "Item correction transforms face normal and bakes tint");
        require(actual[3] == 0xFF204080, "Source RGB tint is baked in native ABGR vertex format");
        require(Arrays.equals(vertices, original.getVertexData()), "Item correction preserves shared world mesh");
    }

    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
    private static final class Sprite extends TextureAtlasSprite {
        Sprite() { super("boop:test"); setIconWidth(16); setIconHeight(16); initSprite(16,16,0,0,false); }
    }
}
