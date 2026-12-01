import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

/** Executes the owned official game's stair rule; does not reimplement its topology. */
public final class ExportModernStairConnectionFixtures {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static BlockState AIR;
    private static final BlockPos ORIGIN = BlockPos.ZERO;
    private static final EnumMap<StairsShape,Integer> OUTCOMES = new EnumMap<>(StairsShape.class);
    private static Method oracle;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        AIR = Blocks.AIR.defaultBlockState();
        oracle = StairBlock.class.getDeclaredMethod("getStairsShape", BlockState.class, BlockGetter.class, BlockPos.class);
        oracle.setAccessible(true);
        List<BlockState> stairs = new ArrayList<>();
        Set<Block> families = new HashSet<>();
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            if (StairBlock.isStairs(state)) { stairs.add(state); families.add(state.getBlock()); }
        }
        if (stairs.isEmpty()) throw new AssertionError("No official stair states");
        Random random = new Random(2026112901L);
        JsonArray fixtures = new JsonArray();
        for (BlockState own : stairs) {
            Direction facing = own.getValue(StairBlock.FACING);
            Direction left = facing.getCounterClockWise();
            Direction right = facing.getClockWise();
            Half half = own.getValue(StairBlock.HALF);
            Half wrongHalf = half == Half.TOP ? Half.BOTTOM : Half.TOP;
            // Cross-material, opposite waterlogged and deliberately stale neighbour SHAPE.
            Block neighbourBlock = own.getBlock() == Blocks.OAK_STAIRS ? Blocks.NETHER_BRICK_STAIRS : Blocks.OAK_STAIRS;
            BlockState leftNeighbour = neighbourBlock.defaultBlockState()
                    .setValue(StairBlock.FACING, left).setValue(StairBlock.HALF, half)
                    .setValue(StairBlock.WATERLOGGED, !own.getValue(StairBlock.WATERLOGGED))
                    .setValue(StairBlock.SHAPE, StairsShape.INNER_RIGHT);
            BlockState rightNeighbour = leftNeighbour.setValue(StairBlock.FACING, right);
            BlockState sideBlocker = leftNeighbour.setValue(StairBlock.FACING, facing);
            BlockState[] neighbours = empty();
            add(fixtures, own, neighbours);
            neighbours[index(facing)] = leftNeighbour;
            add(fixtures, own, neighbours);
            neighbours[index(facing)] = rightNeighbour;
            add(fixtures, own, neighbours);
            neighbours = empty();
            neighbours[index(facing.getOpposite())] = leftNeighbour;
            add(fixtures, own, neighbours);
            neighbours[index(facing.getOpposite())] = rightNeighbour;
            add(fixtures, own, neighbours);
            neighbours = empty();
            neighbours[index(facing)] = leftNeighbour.setValue(StairBlock.HALF, wrongHalf);
            add(fixtures, own, neighbours);
            neighbours = empty();
            neighbours[index(facing)] = leftNeighbour;
            neighbours[index(left.getOpposite())] = sideBlocker;
            add(fixtures, own, neighbours);
            neighbours = empty();
            neighbours[index(facing.getOpposite())] = leftNeighbour;
            neighbours[index(left)] = sideBlocker;
            add(fixtures, own, neighbours);
            // Actual stone cannot take the place of a stair neighbour.
            neighbours = empty();
            neighbours[index(facing)] = Blocks.STONE.defaultBlockState();
            add(fixtures, own, neighbours);
            // Raw shape, facing, half, waterlogged, family and precedence all vary independently.
            for (int i = 0; i < 5; i++) {
                neighbours = empty();
                for (int side = 0; side < 4; side++) {
                    int choice = random.nextInt(10);
                    neighbours[side] = choice == 0 ? AIR : choice == 1 ? Blocks.STONE.defaultBlockState()
                            : stairs.get(random.nextInt(stairs.size()));
                }
                add(fixtures, own, neighbours);
            }
        }
        if (fixtures.size() < 10000 || OUTCOMES.size() != StairsShape.values().length)
            throw new AssertionError("Insufficient official stair coverage: " + fixtures.size() + "; " + OUTCOMES);
        Path target = Path.of(args[0]);
        Files.createDirectories(target.toAbsolutePath().getParent());
        Files.writeString(target, new Gson().toJson(fixtures));
        // Missing chunks have no official BlockState. Keep the port's conservative policy separate
        // from official oracle rows instead of pretending -1 is a real official registry state.
        JsonArray missing = new JsonArray();
        for (BlockState own : stairs) {
            int ownId = Block.getId(own);
            for (int side = 0; side < 4; side++) {
                JsonArray row = new JsonArray(); row.add(ownId);
                for (int i = 0; i < 4; i++) row.add(i == side ? -1 : Block.getId(AIR));
                row.add(ownId); missing.add(row);
            }
        }
        Path missingTarget = target.resolveSibling(target.getFileName().toString().replace(".json", "-missing.json"));
        Files.writeString(missingTarget, new Gson().toJson(missing));
        JsonObject summary = new JsonObject();
        summary.addProperty("version", SharedConstants.getCurrentVersion().name());
        summary.addProperty("oracle", "StairBlock.getStairsShape(BlockState,BlockGetter,BlockPos)");
        summary.addProperty("seed", 2026112901L);
        summary.addProperty("families", families.size());
        summary.addProperty("rawStates", stairs.size());
        summary.addProperty("fixtures", fixtures.size());
        summary.addProperty("missingNeighbourPolicyFixtures", missing.size());
        JsonObject outcomes = new JsonObject();
        for (var entry : OUTCOMES.entrySet()) outcomes.addProperty(entry.getKey().getSerializedName(), entry.getValue());
        summary.add("outcomes", outcomes);
        Files.writeString(target.resolveSibling("official-stair-connections-summary.json"), new Gson().toJson(summary));
        System.out.println(summary);
    }

    private static BlockState[] empty() {
        BlockState[] result = new BlockState[4]; Arrays.fill(result, AIR); return result;
    }

    private static int index(Direction facing) {
        for (int i = 0; i < SIDES.length; i++) if (SIDES[i] == facing) return i;
        throw new IllegalArgumentException("Not horizontal: " + facing);
    }

    private static void add(JsonArray target, BlockState own, BlockState[] neighbours) throws Exception {
        BlockState[] snapshot = neighbours.clone();
        BlockGetter world = (BlockGetter) Proxy.newProxyInstance(BlockGetter.class.getClassLoader(), new Class<?>[]{BlockGetter.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getBlockState")) {
                        BlockPos pos = (BlockPos) args[0];
                        if (pos.equals(ORIGIN)) return own;
                        for (int i = 0; i < SIDES.length; i++) if (pos.equals(ORIGIN.relative(SIDES[i]))) return snapshot[i];
                        throw new AssertionError("Official stair rule queried unexpected position " + pos);
                    }
                    if (method.getName().equals("toString")) return "OfficialStairFixtureWorld";
                    throw new AssertionError("Unexpected official stair world query " + method);
                });
        StairsShape shape = (StairsShape) oracle.invoke(null, own, world, ORIGIN);
        int expected = Block.getId(own.setValue(StairBlock.SHAPE, shape));
        if (expected < 0) throw new AssertionError("Official resolved state is not registered");
        JsonArray row = new JsonArray(); row.add(Block.getId(own));
        for (BlockState neighbour : snapshot) row.add(Block.getId(neighbour));
        row.add(expected); target.add(row);
        OUTCOMES.merge(shape, 1, Integer::sum);
    }
}
