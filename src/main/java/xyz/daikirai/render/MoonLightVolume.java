package xyz.daikirai.render;

import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;

/** A small local flood fill around one source. Never writes to the world's light arrays. */
final class MoonLightVolume {
    static final int SIDE = 20, SLICE = SIDE * SIDE, SIZE = SLICE * SIDE;
    private static final int MID = SIDE / 2, CENTER = MID * (SLICE + SIDE + 1);
    private static final int[] STEPS = {-1, 1, -SIDE, SIDE, -SLICE, SLICE};
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final byte[] distance = new byte[SIZE];
    private final int[] queue = new int[SIZE];
    final ByteBuffer pixels = BufferUtils.createByteBuffer(SIZE);
    private int x, y, z, range, sky;
    private long tick;
    boolean dirty, lit;

    void update(World world, double px, double py, double pz, float radius, int skyDarkening) {
        int bx = MathHelper.floor_double(px), by = MathHelper.floor_double(py), bz = MathHelper.floor_double(pz);
        int reach = (int) Math.ceil(radius);
        long now = world.getTotalWorldTime();
        // Refresh stationary volumes too, so placing a wall or a torch changes the light.
        if (bx == x && by == y && bz == z && reach == range && sky == skyDarkening
                && now >= tick && now - tick < 5) return;
        x = bx;
        y = by;
        z = bz;
        range = reach;
        sky = skyDarkening;
        tick = now;
        dirty = true;
        lit = false;
        Arrays.fill(distance, (byte) -1);
        pixels.clear();
        for (int i = 0; i < SIZE; i += 8) pixels.putLong(0L);
        pixels.flip();
        queue[0] = CENTER;
        distance[CENTER] = 0;
        int end = 1;
        for (int i = 0; i < end; ++i) {
            int n = queue[i];
            int dx = n % SIDE - MID, dy = n / SLICE - MID, dz = n / SIDE % SIDE - MID;
            if (Math.abs(dx) > range || Math.abs(dy) > range || Math.abs(dz) > range) continue;
            pos.set(x + dx, y + dy, z + dz);
            if (!world.isBlockLoaded(pos) || world.getBlockState(pos).getBlock().isOpaqueCube()) continue;
            int ambient = Math.max(world.getLightFor(EnumSkyBlock.BLOCK, pos),
                    world.getLightFor(EnumSkyBlock.SKY, pos) - sky);
            float darkness = MathHelper.clamp_float((14 - ambient) * .1F, 0F, 1F);
            // Direct paths get smooth radial falloff in the shader. Penalize detours around walls.
            int extra = distance[n] - Math.abs(dx) - Math.abs(dy) - Math.abs(dz);
            int value = Math.round(255F * darkness * darkness / (1F + extra * extra));
            pixels.put(n, (byte) value);
            lit |= value > 0;
            if (distance[n] >= range * 2) continue;
            // One cell of padding on every side, including at the maximum radius of eight.
            for (int step : STEPS) {
                int neighbor = n + step;
                if (distance[neighbor] != -1) continue;
                distance[neighbor] = (byte) (distance[n] + 1);
                queue[end++] = neighbor;
            }
        }
    }
}
