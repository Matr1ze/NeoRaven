package xyz.daikirai.via.modern;

import com.google.common.collect.ImmutableList;
import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelRotation;
import net.minecraft.util.*;
import net.minecraftforge.client.model.ItemLayerModel;

/** Parse and really bake every complete native modern block-item JSON without a game or GL. */
public final class ViaModernBlockItemResourceCheck {
    private static int assertions;
    private static Path resources;
    private static final Map<String,TextureAtlasSprite> sprites = new HashMap<String,TextureAtlasSprite>();

    public static void main(String[] args) throws Exception {
        resources = Paths.get(args[0], "src/main/resources");
        JsonObject catalog = read(resources.resolve("assets/boop/via/modern-block-items.json")).getAsJsonObject();
        Map<String,JsonObject> locations = new LinkedHashMap<String,JsonObject>();
        for (JsonElement value : catalog.getAsJsonArray("items")) {
            JsonObject row = value.getAsJsonObject();
            locations.put(row.get("model").getAsString(), row);
            if (row.has("caseModels")) for (JsonElement variant : row.getAsJsonArray("caseModels")) {
                JsonObject choice = variant.getAsJsonObject();
                locations.put(choice.get("model").getAsString(), choice);
            }
        }
        int geometric = 0, generated = 0, special = 0, quads = 0;
        FaceBakery bakery = new FaceBakery();
        for (Map.Entry<String,JsonObject> location : locations.entrySet()) {
            ResourceLocation name = new ResourceLocation(location.getKey());
            Path file = resources.resolve("assets/" + name.getResourceDomain() + "/models/item/" + name.getResourcePath() + ".json");
            ModelBlock model;
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                model = ModelBlock.deserialize(reader);
            }
            require(model != null && model.getAllTransforms() != null, "Native parser and camera transforms " + name);
            JsonObject json = read(file).getAsJsonObject();
            if (location.getValue().has("specialState")) {
                require(json.get("parent").getAsString().equals("builtin/entity"), "Special model uses native marker " + name);
                special++;
                continue;
            }
            if (json.has("parent") && json.get("parent").getAsString().equals("builtin/generated")) {
                List<ResourceLocation> layers = new ArrayList<ResourceLocation>();
                for (int i = 0; json.getAsJsonObject("textures").has("layer" + i); i++)
                    layers.add(new ResourceLocation(json.getAsJsonObject("textures").get("layer" + i).getAsString()));
                require(!layers.isEmpty(), "Generated model has source layers " + name);
                ItemLayerModel raw = new ItemLayerModel(ImmutableList.copyOf(layers));
                IBakedModel result = raw.bake(raw.getDefaultState(), DefaultVertexFormats.ITEM, source -> sprite(source));
                require(result != null && !result.getGeneralQuads().isEmpty(), "Actual native generated-item geometry " + name);
                for (BakedQuad quad : result.getGeneralQuads()) { validate(quad, name); quads++; }
                generated++;
            } else {
                require(!model.getElements().isEmpty(), "Native geometric model has source elements " + name);
                for (BlockPart part : model.getElements()) for (Map.Entry<EnumFacing,BlockPartFace> face : part.mapFaces.entrySet()) {
                    ResourceLocation texture = new ResourceLocation(model.resolveTextureName(face.getValue().texture));
                    BakedQuad quad = bakery.makeBakedQuad(part.positionFrom, part.positionTo, face.getValue(), sprite(texture),
                            face.getKey(), ModelRotation.X0_Y0, part.partRotation, false, part.shade);
                    validate(quad, name);
                    quads++;
                }
                geometric++;
            }
        }
        require(locations.size() == catalog.getAsJsonObject("coverage").get("items").getAsInt()
                + catalog.getAsJsonObject("coverage").get("caseModels").getAsInt(), "Every catalog visual parsed and baked exactly once");
        System.out.println("PASS ViaModernBlockItemResourceCheck (" + assertions + " assertions; " + locations.size()
                + " native parsed models, " + geometric + " geometric, " + generated + " real item-layer bakes, "
                + special + " special mesh bindings, " + quads + " actual native quads; no GL or sockets)");
    }

    private static TextureAtlasSprite sprite(ResourceLocation source) {
        String name = source.toString();
        if (!sprites.containsKey(name)) try {
            Path file = resources.resolve("assets/" + source.getResourceDomain() + "/textures/" + source.getResourcePath() + ".png");
            BufferedImage image = ImageIO.read(file.toFile());
            require(image != null, "Real PNG dependency " + source);
            int width = image.getWidth(), height = image.getHeight();
            Path metadata = Paths.get(file.toString() + ".mcmeta");
            if (Files.isRegularFile(metadata) && read(metadata).getAsJsonObject().has("animation")) height = width;
            sprites.put(name, new Sprite(name, image, width, height));
        } catch (Exception failure) { throw new IllegalStateException("Native item texture " + source, failure); }
        return sprites.get(name);
    }

    private static final class Sprite extends TextureAtlasSprite {
        Sprite(String name, BufferedImage image, int width, int height) {
            super(name);
            setIconWidth(width); setIconHeight(height); initSprite(width, height, 0, 0, false);
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
            List<int[][]> frames = new ArrayList<int[][]>();
            frames.add(new int[][]{pixels}); setFramesTextureData(frames);
        }
    }

    private static void validate(BakedQuad quad, ResourceLocation name) {
        require(quad != null && quad.getVertexData().length >= 28 && quad.getVertexData().length % 4 == 0, "Native quad vertex format " + name);
        int[] data = quad.getVertexData(); int stride = data.length / 4;
        for (int vertex = 0; vertex < 4; vertex++) {
            for (int axis = 0; axis < 3; axis++) {
                float number = Float.intBitsToFloat(data[vertex * stride + axis]);
                require(Float.isFinite(number) && number >= -1.001F && number <= 2.001F, "Finite bounded native source vertex " + name);
            }
            for (int axis = 4; axis < 6; axis++) {
                float number = Float.intBitsToFloat(data[vertex * stride + axis]);
                require(Float.isFinite(number) && number >= -.001F && number <= 1.001F, "Native interpolated source UV " + name);
            }
        }
    }

    private static JsonElement read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) { return new JsonParser().parse(reader); }
    }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
