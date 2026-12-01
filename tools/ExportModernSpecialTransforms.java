import java.nio.file.*;
import java.lang.reflect.*;
import com.google.gson.*;
import com.mojang.math.Transformation;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.Direction;

/** Calls the source game's actual renderer transform factories, without GPU initialization. */
public final class ExportModernSpecialTransforms {
    static JsonArray matrix(Transformation transformation) {
        float[] values = new float[16];
        transformation.getMatrix().get(values);
        JsonArray row = new JsonArray();
        for (float value : values) row.add(value);
        return row;
    }
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        JsonObject result = new JsonObject();
        String[][] factories = {
            {"chest", "ChestRenderer", "modelTransformation"},
            {"shulker", "ShulkerBoxRenderer", "modelTransform"},
            {"pot", "DecoratedPotRenderer", "modelTransformation"},
            {"statue", "CopperGolemStatueBlockRenderer", "modelTransformation"},
            {"skull_wall", "SkullBlockRenderer", "createWallTransformation"}
        };
        for (String[] factory : factories) {
            Class<?> type = Class.forName("net.minecraft.client.renderer.blockentity." + factory[1]);
            Method method = type.getDeclaredMethod(factory[2], Direction.class);
            method.setAccessible(true);
            JsonObject directions = new JsonObject();
            for (Direction direction : Direction.values()) {
                if (factory[0].equals("shulker") || direction.getAxis().isHorizontal())
                    directions.add(direction.getSerializedName(), matrix((Transformation) method.invoke(null, direction)));
            }
            result.add(factory[0], directions);
        }
        Class<?> skull = Class.forName("net.minecraft.client.renderer.blockentity.SkullBlockRenderer");
        Method ground = skull.getDeclaredMethod("createGroundTransformation", int.class); ground.setAccessible(true);
        JsonObject rotations = new JsonObject();
        for (int rotation = 0; rotation < 16; rotation++) rotations.add(Integer.toString(rotation), matrix((Transformation) ground.invoke(null, rotation)));
        result.add("skull_ground", rotations);
        Files.writeString(Path.of(args[0]), new Gson().toJson(result));
        System.out.println("Exported exact renderer transformation matrices.");
    }
}
