package xyz.daikirai.via.modern;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Registers the exact modern particle frames in the legacy particle atlas. */
public final class ViaModernParticleTextures {
    private static final String CATALOG = "/assets/boop/via/modern-particle-catalog.json";
    private static final Map<String, List<String>> FRAMES = loadFrames();
    private static volatile TextureMap atlas;

    private static Map<String, List<String>> loadFrames() {
        try (InputStream stream = ViaModernParticleTextures.class.getResourceAsStream(CATALOG)) {
            if (stream == null) throw new IllegalStateException("Missing modern particle texture catalog");
            JsonObject root = new JsonParser().parse(new InputStreamReader(stream, "UTF-8")).getAsJsonObject();
            JsonObject particles = root.getAsJsonObject("particles");
            Map<String, List<String>> result = new HashMap<String, List<String>>();
            for (Map.Entry<String, com.google.gson.JsonElement> entry : particles.entrySet()) {
                List<String> frames = new ArrayList<String>();
                for (com.google.gson.JsonElement frame : entry.getValue().getAsJsonArray()) frames.add(frame.getAsString());
                result.put(entry.getKey(), Collections.unmodifiableList(frames));
            }
            return Collections.unmodifiableMap(result);
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot load modern particle texture catalog", failure);
        }
    }

    @SubscribeEvent
    public void stitch(TextureStitchEvent.Pre event) {
        atlas = event.map;
        JsonObject root;
        try (InputStream stream = ViaModernParticleTextures.class.getResourceAsStream(CATALOG)) {
            root = new JsonParser().parse(new InputStreamReader(stream, "UTF-8")).getAsJsonObject();
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot read modern particle texture catalog", failure);
        }
        JsonObject textures = root.getAsJsonObject("textures");
        for (Map.Entry<String, com.google.gson.JsonElement> entry : textures.entrySet()) {
            event.map.registerSprite(location(entry.getKey()));
        }
    }

    static int frameCount(String source) {
        List<String> frames = FRAMES.get(normalize(source));
        return frames == null ? 0 : frames.size();
    }

    static TextureAtlasSprite sprite(String source, int frame) {
        TextureMap current = atlas;
        List<String> frames = FRAMES.get(normalize(source));
        if (current == null || frames == null || frames.isEmpty()) return null;
        String texture = frames.get(Math.max(0, Math.min(frame, frames.size() - 1)));
        return current.getAtlasSprite(location(texture).toString());
    }

    static boolean hasFrames(String source) { return FRAMES.containsKey(normalize(source)); }

    private static ResourceLocation location(String texture) {
        return new ResourceLocation("boop", "modern/particle/" + texture);
    }

    private static String normalize(String source) {
        if (source == null) return "";
        return source.startsWith("minecraft:") ? source.substring(10) : source;
    }
}
