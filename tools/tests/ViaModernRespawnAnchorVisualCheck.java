package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Targeted regression for every 26.3 respawn-anchor charge model. */
public final class ViaModernRespawnAnchorVisualCheck {
    private static int assertions;
    public static void main(String[] args) throws Exception {
        Path resources = Paths.get(args[0], "src/main/resources");
        JsonArray states = read(resources, "assets/boop/via/blockstates-26.3.json").getAsJsonArray();
        JsonObject definitions = read(resources, "assets/boop/via/modern-block-visuals.json").getAsJsonObject();
        JsonObject variants = definitions.getAsJsonObject("blockstates")
                .getAsJsonObject("respawn_anchor").getAsJsonObject("variants");
        JsonArray textures = definitions.getAsJsonArray("textures");
        require(variants.entrySet().size() == 6, "Five explicit charges and one fallback model are registered");
        boolean sawFallback = false;
        for (int charges = 0; charges <= 4; charges++) {
            int stateId = -1;
            JsonObject properties = null;
            for (int id = 0; id < states.size(); id++) {
                JsonElement row = states.get(id);
                if (!row.isJsonNull() && row.getAsJsonArray().get(0).getAsString().equals("respawn_anchor")
                        && row.getAsJsonArray().get(1).getAsJsonObject().get("charges").getAsString().equals(String.valueOf(charges))) {
                    stateId = id;
                    properties = row.getAsJsonArray().get(1).getAsJsonObject();
                    break;
                }
            }
            require(stateId >= 0 && properties != null, "26.3 registry contains charges=" + charges);
            String selected = null;
            for (Map.Entry<String, JsonElement> variant : variants.entrySet()) {
                if (ViaModernBlockVisuals.matchesVariant(variant.getKey(), properties)) {
                    selected = variant.getValue().getAsJsonObject().get("model").getAsString();
                    sawFallback |= variant.getKey().equals("normal");
                    break;
                }
            }
            String expected = "boop:modern/respawn_anchor_" + charges;
            require(expected.equals(selected), "State " + stateId + " selects " + expected + " instead of " + selected);

            Path modelPath = resources.resolve("assets/boop/models/block/modern/respawn_anchor_" + charges + ".json");
            JsonObject model = read(modelPath).getAsJsonObject();
            JsonObject texturesByFace = model.getAsJsonObject("textures");
            String side = "boop:modern/blocks/respawn_anchor_side" + charges;
            String top = charges == 0 ? "boop:modern/blocks/respawn_anchor_top_off"
                    : "boop:modern/blocks/respawn_anchor_top";
            require(side.equals(texturesByFace.get("side").getAsString()), "Correct side texture for charge " + charges);
            require(top.equals(texturesByFace.get("top").getAsString()), "Correct top texture for charge " + charges);
            require(listed(textures, side) && listed(textures, top), "Atlas registers charge " + charges + " side and top textures");
            require(Files.isRegularFile(texturePath(resources, side)), "Side PNG exists for charge " + charges);
            require(Files.isRegularFile(texturePath(resources, top)), "Top PNG exists for charge " + charges);
            require(Files.isRegularFile(texturePath(resources, "boop:modern/blocks/respawn_anchor_bottom")),
                    "Bottom texture exists for charge " + charges);
        }
        require(!sawFallback, "Specific charge variants match before the generic normal fallback");
        System.out.println("PASS ViaModernRespawnAnchorVisualCheck (" + assertions
                + " assertions; all five 26.3 states select distinct charge textures; no OpenGL or network)");
    }

    private static JsonElement read(Path resources, String path) throws IOException {
        try (Reader reader = Files.newBufferedReader(resources.resolve(path), StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader);
        }
    }

    private static JsonElement read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader);
        }
    }

    private static Path texturePath(Path resources, String location) {
        String[] parts = location.split(":", 2);
        return resources.resolve("assets/" + parts[0] + "/textures/" + parts[1] + ".png");
    }

    private static boolean listed(JsonArray values, String expected) {
        for (JsonElement value : values) if (expected.equals(value.getAsString())) return true;
        return false;
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
