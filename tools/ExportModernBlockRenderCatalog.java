import java.nio.file.*;
import com.google.gson.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;

/** Run against the exact owned official game jar; does not open a window or connect. */
public final class ExportModernBlockRenderCatalog {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonObject result = new JsonObject();
        result.addProperty("version", SharedConstants.getCurrentVersion().name());
        JsonArray columns = new JsonArray();
        for (String column : new String[]{"renderShape", "solidRender", "canOcclude", "lightDampening", "lightEmission", "air", "propagatesSkylightDown", "occlusionShape", "faceFullMask", "faceEmptyMask"}) columns.add(column);
        result.add("columns", columns);
        JsonArray states = new JsonArray();
        JsonArray shapes = new JsonArray();
        Map<String, Integer> shapeIds = new LinkedHashMap<>();
        int count = 0;
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            int id = Block.getId(state);
            while (states.size() <= id) states.add(JsonNull.INSTANCE);
            JsonArray row = new JsonArray();
            row.add(state.getRenderShape().name());
            row.add(state.isSolidRender());
            row.add(state.canOcclude());
            row.add(state.getLightDampening());
            row.add(state.getLightEmission());
            row.add(state.isAir());
            row.add(state.propagatesSkylightDown());
            JsonArray boxes = new JsonArray();
            for (var box : state.getOcclusionShape().toAabbs()) {
                JsonArray coords = new JsonArray();
                for (double value : new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ}) coords.add(value);
                boxes.add(coords);
            }
            String shapeKey = boxes.toString();
            Integer shapeId = shapeIds.get(shapeKey);
            if (shapeId == null) {
                shapeId = shapes.size();
                shapeIds.put(shapeKey, shapeId);
                shapes.add(boxes);
            }
            row.add(shapeId);
            int fullMask = 0, emptyMask = 0;
            for (Direction direction : Direction.values()) {
                var face = state.getFaceOcclusionShape(direction);
                if (face == Shapes.block()) fullMask |= 1 << direction.ordinal();
                if (face == Shapes.empty()) emptyMask |= 1 << direction.ordinal();
            }
            row.add(fullMask);
            row.add(emptyMask);
            states.set(id, row);
            count++;
        }
        result.add("states", states);
        result.add("occlusionShapes", shapes);
        Path target = Path.of(args[0]);
        Files.createDirectories(target.toAbsolutePath().getParent());
        Files.writeString(target, new Gson().toJson(result));
        System.out.println("Exported official render metadata for " + count + " block states.");
    }
}
