package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import java.util.Random;

/** Source-state bubble effects lost when ViaBackwards replaces both column directions with water. */
public final class ViaModernBubbleColumns {
    private ViaModernBubbleColumns() { }

    private static final class Data {
        byte[] direction = new byte[0];
        boolean[] fluid = new boolean[0];
    }
    private static final class Holder { static final Data DATA = load(); }

    private static Data load() {
        try (InputStream in = ViaModernBubbleColumns.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
            if (in == null) throw new IOException("Missing modern source-state identities");
            JsonArray states = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonArray();
            Data data = new Data();
            data.direction = new byte[states.size()];
            data.fluid = new boolean[states.size()];
            for (int i = 0; i < states.size(); i++) {
                JsonElement element = states.get(i);
                if (element.isJsonNull()) continue;
                JsonArray row = element.getAsJsonArray();
                String name = row.get(0).getAsString();
                JsonObject properties = row.get(1).getAsJsonObject();
                if (name.equals("bubble_column")) data.direction[i] = (byte) (properties.get("drag").getAsBoolean() ? -1 : 1);
                data.fluid[i] = name.equals("water") || name.equals("lava") || name.equals("bubble_column")
                        || name.equals("kelp") || name.equals("kelp_plant") || name.equals("seagrass") || name.equals("tall_seagrass")
                        || properties.has("waterlogged") && properties.get("waterlogged").getAsBoolean();
            }
            return data;
        } catch (Exception failure) {
            ViaClient.LOGGER.error("Modern bubble-column metadata unavailable; retaining native water", failure);
            return new Data();
        }
    }

    static int direction(int source) {
        byte[] directions = Holder.DATA.direction;
        return source >= 0 && source < directions.length ? directions[source] : 0;
    }

    static boolean containsFluid(int source) {
        boolean[] fluids = Holder.DATA.fluid;
        return source >= 0 && source < fluids.length && fluids[source];
    }

    public static void afterTravel(EntityLivingBase entity) {
        if (ViaHooks.nativeBubbleColumnEffectsAfterTravel(entity)) apply(entity);
    }

    public static void afterMove(EntityLivingBase entity) {
        if (!ViaHooks.nativeBubbleColumnEffectsAfterTravel(entity)) apply(entity);
    }

    /** The 1.8 water proxy has no bubble-column particle tick of its own. */
    public static void randomDisplay(World world, BlockPos pos, Random random) {
        if (world == null || !world.isRemote || pos == null || random == null || random.nextInt(4) != 0) return;
        ViaSession session = ViaClient.currentSession();
        if (session == null || !ViaBubbleColumnProtocol.active(session.user)) return;
        // Match the protocol observer: only 26.3 fills the exact source-state cache.
        // Earlier modern servers keep their column directions at the shared 1.13 boundary.
        boolean exact = ViaNativePlayerState.usesModernTerrainPhysics(session.user);
        int direction = columnDirection(pos, exact);
        if (direction == 0) return;
        double x = pos.getX() + 0.25D + random.nextDouble() * 0.5D;
        double y = pos.getY() + random.nextDouble();
        double z = pos.getZ() + 0.25D + random.nextDouble() * 0.5D;
        world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, x, y, z,
                (random.nextDouble() - 0.5D) * 0.02D, direction > 0 ? 0.06D : -0.06D,
                (random.nextDouble() - 0.5D) * 0.02D);
    }

    /** Called by exactly one version-selected phase: mid-travel through 1.21.1, after travel since 1.21.2. */
    public static void apply(EntityLivingBase entity) {
        if (!eligible(entity)) return;
        boolean exact = ViaHooks.nativeModernTerrainPhysics(entity);
        boolean post = ViaHooks.nativeBubbleColumnEffectsAfterTravel(entity);
        boolean openPredicate = ViaHooks.nativeBubbleColumnOpenSurface(entity);
        World world = entity.worldObj;
        double inset=ViaHooks.nativeBubbleColumnInset(entity);
        AxisAlignedBB box = entity.getEntityBoundingBox().contract(inset,inset,inset);
        int minX = MathHelper.floor_double(box.minX), maxX = MathHelper.floor_double(box.maxX);
        int minY = MathHelper.floor_double(box.minY), maxY = MathHelper.floor_double(box.maxY);
        int minZ = MathHelper.floor_double(box.minZ), maxZ = MathHelper.floor_double(box.maxZ);
        if (!world.isAreaLoaded(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY + 1, maxZ))) return;
        // A player can touch more than one column cell. Vanilla calls each intersected block once.
        for (int a = post?minZ:minX; a <= (post?maxZ:maxX); a++) for (int y = minY; y <= maxY; y++) for (int c = post?minX:minZ; c <= (post?maxX:maxZ); c++) {
            int x=post?c:a,z=post?a:c;
            BlockPos pos = new BlockPos(x, y, z);
            int direction = columnDirection(pos, exact);
            if (direction == 0) continue;
            boolean surface = openSurface(world, pos.up(), exact, openPredicate);
            entity.motionY = velocity(entity.motionY, direction < 0, surface);
            if (!surface) entity.fallDistance = 0.0F;
        }
    }

    static boolean openSurface(World world, BlockPos above) {
        return openSurface(world, above, true, true);
    }

    private static boolean openSurface(World world, BlockPos above, boolean exact, boolean openPredicate) {
        if (!exact) {
            int kind=ViaBubbleColumnProtocol.at(above);
            if (kind>=1 && kind<=3) return false;
            IBlockState state = world.getBlockState(above);
            if (!openPredicate) return kind==0 && state.getBlock()==Blocks.air;
            if (state.getBlock().getMaterial().isLiquid()) return false;
            List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>(1);
            AxisAlignedBB cell = new AxisAlignedBB(above.getX(),above.getY(),above.getZ(),above.getX()+1D,above.getY()+1D,above.getZ()+1D);
            state.getBlock().addCollisionBoxesToList(world,above,state,cell,boxes,null);
            return boxes.isEmpty();
        }
        int source = ViaModernWorldProtocol.state(above);
        if (containsFluid(source)) return false;
        IBlockState nativeState = world.getBlockState(above);
        if (source < 0 && nativeState.getBlock().getMaterial().isLiquid()) return false;
        AxisAlignedBB cell = new AxisAlignedBB(above.getX(), above.getY(), above.getZ(),
                above.getX() + 1.0D, above.getY() + 1.0D, above.getZ() + 1.0D);
        List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>(1);
        if (!ViaModernWorldCollision.append(source, above, cell, boxes, null))
            nativeState.getBlock().addCollisionBoxesToList(world, above, nativeState, cell, boxes, null);
        return boxes.isEmpty();
    }

    /** Older modern servers opt into corrected water travel only while actually touching a column. */
    public static boolean inColumn(EntityLivingBase entity) {
        if (!eligible(entity)) return false;
        boolean exact = ViaHooks.nativeModernTerrainPhysics(entity);
        double inset=ViaHooks.nativeBubbleColumnInset(entity);
        AxisAlignedBB box = entity.getEntityBoundingBox().contract(inset,inset,inset);
        int x1=MathHelper.floor_double(box.minX),x2=MathHelper.floor_double(box.maxX);
        int y1=MathHelper.floor_double(box.minY),y2=MathHelper.floor_double(box.maxY);
        int z1=MathHelper.floor_double(box.minZ),z2=MathHelper.floor_double(box.maxZ);
        if (!entity.worldObj.isAreaLoaded(new BlockPos(x1,y1,z1),new BlockPos(x2,y2,z2))) return false;
        for(int z=z1;z<=z2;z++)for(int y=y1;y<=y2;y++)for(int x=x1;x<=x2;x++)
            if(columnDirection(new BlockPos(x,y,z),exact)!=0)return true;
        return false;
    }

    private static boolean eligible(EntityLivingBase entity) {
        return entity != null && ViaHooks.nativeBubbleColumnPhysics(entity) && !entity.noClip && !entity.isDead && entity.worldObj != null;
    }

    private static int columnDirection(BlockPos pos,boolean exact) {
        if(exact) return direction(ViaModernWorldProtocol.state(pos));
        int kind=ViaBubbleColumnProtocol.at(pos);
        return kind==2?1:kind==3?-1:0;
    }

    /** Exact Entity.handleOnInsideBubbleColumn / handleOnAboveBubbleColumn double arithmetic. */
    public static double velocity(double y, boolean dragDown, boolean surface) {
        return dragDown ? Math.max(surface ? -0.9D : -0.3D, y - 0.03D)
                : Math.min(surface ? 1.8D : 0.7D, y + (surface ? 0.1D : 0.06D));
    }
}
