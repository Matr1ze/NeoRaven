package xyz.daikirai.module.player;

import com.google.common.base.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBanner;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockMushroom;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;
import xyz.daikirai.util.TenacityRotationEngine;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Port of Tenacity's {@code dev.tenacity.module.impl.movement.Scaffold} into the Scaffold2 client
 * switch.
 *
 * <p>Ported behaviour: hotbar block selection with Tenacity's own block blacklist, ground/air tick
 * tracking, the same-Y level, the expanding face search up to six blocks away, Telly (auto jump,
 * rotate back on ground, air-tick placement gate, optional WatchDog rotation speeds) and Normal
 * placement (lowest reachable face, optional Snap hold, Edging SafeWalk), the Normal/WatchDog
 * rotation tickers, the 14-tick block ESP trail with fill/outline and synced colours, and slot /
 * sneak restore on disable.</p>
 *
 * <p>NeoRaven adaptations: PreUpdate maps to {@code onPreUpdate}; Tenacity's MoveInputEvent maps to
 * {@code onPostPlayerInput} (jump / sneak written to {@code movementInput}, sneak slow-down applied
 * when it is forced); rotations are served by {@link TenacityRotationEngine}; Tenacity's hooked
 * {@code objectMouseOver} and {@code rayTraceCustom} are reproduced with a ray trace from the
 * current smoothed rotation. Socket-level packet sending from {@code onPlayerRightClick} is the
 * upstream mechanism and is kept as is.</p>
 */
final class Scaffold2Tenacity {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final Random RANDOM = new Random();
    private static final int ESP_LIFE = 14;

    private static final List<Block> BLACKLISTED_BLOCKS = Arrays.asList(
            Blocks.air, Blocks.water, Blocks.lava, Blocks.enchanting_table, Blocks.glass_pane, Blocks.iron_bars,
            Blocks.snow_layer, Blocks.coal_ore, Blocks.diamond_ore, Blocks.emerald_ore, Blocks.chest,
            Blocks.trapped_chest, Blocks.torch, Blocks.anvil, Blocks.noteblock, Blocks.jukebox, Blocks.tnt,
            Blocks.gold_ore, Blocks.iron_ore, Blocks.lapis_ore, Blocks.stone_pressure_plate,
            Blocks.light_weighted_pressure_plate, Blocks.heavy_weighted_pressure_plate, Blocks.stone_button,
            Blocks.lever, Blocks.tallgrass, Blocks.tripwire, Blocks.tripwire_hook, Blocks.rail, Blocks.red_mushroom,
            Blocks.brown_mushroom, Blocks.vine, Blocks.double_plant, Blocks.ladder, Blocks.furnace, Blocks.lit_furnace,
            Blocks.sand, Blocks.cactus, Blocks.dispenser, Blocks.dropper, Blocks.crafting_table, Blocks.web,
            Blocks.pumpkin, Blocks.cobblestone_wall, Blocks.oak_fence, Blocks.unlit_redstone_torch,
            Blocks.redstone_torch, Blocks.flower_pot
    );

    private static final Set<Block> MENU_BLOCKS = new HashSet<Block>(Arrays.asList(
            Blocks.chest, Blocks.trapped_chest, Blocks.ender_chest, Blocks.furnace, Blocks.lit_furnace,
            Blocks.crafting_table, Blocks.enchanting_table, Blocks.beacon, Blocks.anvil, Blocks.hopper,
            Blocks.brewing_stand, Blocks.command_block
    ));

    private final Scaffold2Module host;
    private final List<Setting> settings = new ArrayList<Setting>();

    private final ButtonSetting telly = flag("Telly", false);
    private final ButtonSetting esp = flag("ESP", true);
    private final ButtonSetting espSync = flag("ESP Sync Color", false);
    private final ColorSetting espColor = color("ESP Color", 0xFF960000);
    private final SliderSetting indexMultiplier = slider("ESP Sync Color Index Multiplier", 2.0D, 0.0D, 5.0D, 0.01D, "");
    private final ButtonSetting espFill = flag("ESP Fill", true);
    private final ButtonSetting espOutline = flag("ESP Outline", true);
    private final SliderSetting espCount = slider("ESP Count", 5, 1, 10, 1, "");
    private final ButtonSetting snap = flag("Snap", false);
    private final SliderSetting snapDist = slider("Snap Dist", 0.1D, 0.0D, 1.0D, 0.01D, "");
    private final ButtonSetting swing = flag("Swing", true);
    private final SliderSetting rotMod = mode("RotationMode", "Noraml", "WatchDog");
    private final SliderSetting rayCast = mode("RayCast", "Normal", "Strict");
    private final SliderSetting rotateSpeed = slider("RotSpeed", 7, 1, 10, 1, "");
    private final SliderSetting rotateSpeed2 = slider("RotSpeed2", 2, 1, 10, 1, "");
    private final SliderSetting rotateBackSpeed = slider("BackSpeed", 10, 1, 10, 1, "");
    private final SliderSetting tellyTick = slider("TellyTicks", 1, 0, 6, 1, "");
    private final ButtonSetting safeWalk = flag("SafeWalk", false);
    private final SliderSetting edgeDist = slider("Edge Dist", 0.1D, 0.0D, 1.0D, 0.01D, "");

    private final TenacityRotationEngine engine = new TenacityRotationEngine();
    private final List<EspBox> espTrail = new ArrayList<EspBox>();

    private boolean armed;
    private boolean forcedSneak;
    private WorldClient world;
    private EntityPlayerSP owner;
    private int airTick;
    private int yLevel;
    private BlockPos blockPos;
    private EnumFacing enumFacing;
    private int oldSlot = -1;
    private float[] rotation;
    private int rotateCount;
    private float forwardInput;
    private float strafeInput;
    private float inputYaw;
    private float rawInputYaw;
    private double lengthSqr = 4.5D * 4.5D;

    Scaffold2Tenacity(Scaffold2Module host) {
        this.host = host;
    }

    List<Setting> settings() {
        return settings;
    }

    // ------------------------------------------------------------------ //
    // Lifecycle
    // ------------------------------------------------------------------ //

    void onEnable() {
        if (armed) {
            return;
        }
        armed = true;
        EntityPlayerSP player = mc.thePlayer;
        world = mc.theWorld;
        owner = player;
        if (player != null) {
            oldSlot = player.inventory.currentItem;
        }
        airTick = 0;
        blockPos = null;
        enumFacing = null;
        rotation = null;
        rotateCount = 0;
        forcedSneak = false;
        espTrail.clear();
        engine.reset();
        RotationManager.scaffold2NoMovementFix = false;
    }

    void onDisable() {
        if (!armed) {
            return;
        }
        armed = false;
        EntityPlayerSP player = mc.thePlayer;
        if (player != null) {
            if (forcedSneak) {
                player.movementInput.sneak = GameSettings.isKeyDown(mc.gameSettings.keyBindSneak);
            }
            if (oldSlot != -1) {
                player.inventory.currentItem = oldSlot;
            }
        }
        forcedSneak = false;
        world = null;
        owner = null;
        oldSlot = -1;
        yLevel = 0;
        blockPos = null;
        enumFacing = null;
        rotation = null;
        rotateCount = 0;
        espTrail.clear();
        engine.reset();
        RotationManager.scaffold2NoMovementFix = false;
    }

    boolean isActive() {
        return armed && mc.thePlayer != null && mc.theWorld != null;
    }

    String modeName() {
        return rotMod.options[(int) Math.round(rotMod.getInput())];
    }

    /** Silent rotations for this tick, including the converged packet that turns the engine inactive. */
    float[] serverRotation() {
        return armed ? engine.serverRotation() : null;
    }

    private String selectedRotationMode() {
        return rotMod.options[(int) Math.round(rotMod.getInput())];
    }

    private String selectedRayCast() {
        return rayCast.options[(int) Math.round(rayCast.getInput())];
    }

    private boolean strictRay() {
        return "Strict".equals(selectedRayCast());
    }

    // ------------------------------------------------------------------ //
    // Tick
    // ------------------------------------------------------------------ //

    void tick() {
        ageEspTrail();
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            engine.reset();
            return;
        }
        if (owner != player || world != mc.theWorld) {
            resetSession(player, owner == player);
            owner = player;
            world = mc.theWorld;
        }
        RotationManager.scaffold2NoMovementFix = false;

        int slotId = findBlockSlot();
        if (slotId != -1 && player.inventory.currentItem != slotId) {
            player.inventory.currentItem = slotId;
        }

        if (player.onGround) {
            airTick = 0;
            yLevel = MathHelper.floor_double(player.posY) - 1;
        } else {
            ++airTick;
        }

        getBlockInfo();
        recordEspTrail();

        if (telly.isToggled()) {
            handleTelly();
        } else {
            handleNormal();
        }

        engine.advance();
        engine.finishTick();
    }

    /** A world or player swap drops every per-session Tenacity field; only the same player keeps the saved slot. */
    private void resetSession(EntityPlayerSP player, boolean samePlayer) {
        if (player != null) {
            if (samePlayer) {
                if (forcedSneak) {
                    player.movementInput.sneak = GameSettings.isKeyDown(mc.gameSettings.keyBindSneak);
                }
                if (oldSlot != -1) {
                    player.inventory.currentItem = oldSlot;
                }
            }
            oldSlot = player.inventory.currentItem;
        } else {
            oldSlot = -1;
        }
        forcedSneak = false;
        airTick = 0;
        yLevel = 0;
        rotation = null;
        rotateCount = 0;
        blockPos = null;
        enumFacing = null;
        espTrail.clear();
        engine.reset();
        RotationManager.scaffold2NoMovementFix = false;
    }

    private void handleTelly() {
        EntityPlayerSP player = mc.thePlayer;
        if (player.onGround) {
            float pitch = rotation == null ? player.rotationPitch : rotation[1];
            engine.setRotations(player.rotationYaw, pitch, rotateBackSpeed.getInput(), TenacityRotationEngine.NORMAL, null);
            return;
        }
        rotation = getRotation();
        double speed = rotateSpeed.getInput();
        if ("WatchDog".equals(selectedRotationMode())) {
            speed = airTick == 1 ? rotateSpeed.getInput() : rotateSpeed2.getInput();
        }
        engine.setRotations(rotation[0], rotation[1], speed, TenacityRotationEngine.NORMAL, null);
        if (airTick > (int) tellyTick.getInput()) {
            place();
        }
    }

    private void handleNormal() {
        if (isOnBlockEdge((float) snapDist.getInput()) || !snap.isToggled() || !mc.thePlayer.onGround) {
            rotation = getRotation();
            engine.setRotations(rotation[0], rotation[1], rotateSpeed.getInput(), TenacityRotationEngine.NORMAL, null);
        }
        place();
    }

    private int findBlockSlot() {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return -1;
        }
        for (int i = 0; i < 9; ++i) {
            if (isValidStack(player.inventory.getStackInSlot(i))) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ //
    // Block search
    // ------------------------------------------------------------------ //

    private void getBlockInfo() {
        lengthSqr = 4.5D * 4.5D;
        blockPos = null;
        enumFacing = null;

        Vec3 baseVec = mc.thePlayer.getPositionEyes(1.0F);
        BlockPos base = new BlockPos(baseVec.xCoord, getYLevel(), baseVec.zCoord);
        int baseX = base.getX();
        int baseZ = base.getZ();

        if (!onAir()) {
            return;
        }
        if (checkBlock(baseVec, base)) {
            return;
        }
        for (int d = 1; d <= 6; ++d) {
            if (checkBlock(baseVec, new BlockPos(baseX, getYLevel() - d, baseZ))) {
                return;
            }
            for (int x = 0; x <= d; ++x) {
                for (int z = 0; z <= d - x; ++z) {
                    int y = d - x - z;
                    for (int rev1 = 0; rev1 <= 1; ++rev1) {
                        for (int rev2 = 0; rev2 <= 1; ++rev2) {
                            BlockPos pos = new BlockPos(baseX + (rev1 == 0 ? x : -x), getYLevel() - y,
                                    baseZ + (rev2 == 0 ? z : -z));
                            checkBlock(baseVec, pos);
                        }
                    }
                }
            }
        }
    }

    private boolean checkBlock(Vec3 baseVec, BlockPos pos) {
        if (!onAir()) {
            return false;
        }
        if (pos.getY() > getYLevel() || !isReplaceable(pos)) {
            return false;
        }
        EntityPlayerSP player = mc.thePlayer;
        Vec3 center = new Vec3(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        for (EnumFacing direction : EnumFacing.values()) {
            Vec3 normal = new Vec3(direction.getDirectionVec());
            Vec3 hit = center.addVector(normal.xCoord * 0.5D, normal.yCoord * 0.5D, normal.zCoord * 0.5D);
            BlockPos baseBlockPos = pos.offset(direction);
            IBlockState state = mc.theWorld.getBlockState(baseBlockPos);
            Block block = state.getBlock();
            if (block.isReplaceable(mc.theWorld, baseBlockPos) || block.getCollisionBoundingBox(mc.theWorld, baseBlockPos, state) == null
                    || MENU_BLOCKS.contains(block)) {
                continue;
            }
            Vec3 relevant = hit.subtract(baseVec);
            double distanceSqr = relevant.xCoord * relevant.xCoord + relevant.yCoord * relevant.yCoord + relevant.zCoord * relevant.zCoord;
            if (distanceSqr <= lengthSqr && relevant.dotProduct(normal) >= 0.0D) {
                if (direction.getOpposite() == EnumFacing.UP && PlayerUtils.isMoving() && !PlayerUtils.jumpKeyDown()) {
                    continue;
                }
                lengthSqr = distanceSqr;
                blockPos = baseBlockPos;
                enumFacing = direction.getOpposite();
                return true;
            }
        }
        return false;
    }

    private boolean onAir() {
        Vec3 baseVec = mc.thePlayer.getPositionEyes(1.0F);
        return isReplaceable(new BlockPos(baseVec.xCoord, getYLevel(), baseVec.zCoord));
    }

    private boolean isReplaceable(BlockPos pos) {
        return mc.theWorld.getBlockState(pos).getBlock().isReplaceable(mc.theWorld, pos);
    }

    private int getYLevel() {
        EntityPlayerSP player = mc.thePlayer;
        if (!PlayerUtils.jumpKeyDown() && PlayerUtils.isMoving() && telly.isToggled()
                && Math.abs(yLevel - (MathHelper.floor_double(player.posY) - 1)) <= 1.25D) {
            return yLevel;
        }
        return MathHelper.floor_double(player.posY) - 1;
    }

    // ------------------------------------------------------------------ //
    // Rotation
    // ------------------------------------------------------------------ //

    private float[] getRotation() {
        EntityPlayerSP player = mc.thePlayer;
        if (rotation == null || !onAir() || blockPos == null || enumFacing == null) {
            return new float[]{MathHelper.wrapAngleTo180_float(player.rotationYaw - 180.0F), 82.0F};
        }
        if (!"None".equals(selectedRayCast())) {
            float[] current = engine.currentRotation();
            if (overBlock(current, enumFacing, blockPos, strictRay())) {
                return current;
            }
        }
        return calculateFromEye(getVec3(blockPos, enumFacing));
    }

    private static float[] calculateFromEye(Vec3 to) {
        EntityPlayerSP player = mc.thePlayer;
        double diffX = to.xCoord - player.posX;
        double diffY = to.yCoord - (player.posY + player.getEyeHeight());
        double diffZ = to.zCoord - player.posZ;
        double distance = Math.hypot(diffX, diffZ);
        float yaw = (float) (Math.atan2(diffZ, diffX) * 180.0D / Math.PI) - 90.0F;
        float pitch = (float) (-(Math.atan2(diffY, distance) * 180.0D / Math.PI));
        return new float[]{yaw, pitch};
    }

    private static float random(float min, float max) {
        return min >= max ? min : RANDOM.nextFloat() * (max - min) + min;
    }

    /** Tenacity Scaffold.getVec3: a random point on the clicked face. */
    private static Vec3 getVec3(BlockPos pos, EnumFacing face) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        switch (face) {
            case UP:
                y += 0.5D;
                x += random(-0.3F, 0.3F);
                z += random(-0.3F, 0.3F);
                break;
            case DOWN:
                y -= 0.5D;
                x += random(-0.3F, 0.3F);
                z += random(-0.3F, 0.3F);
                break;
            case NORTH:
                z -= 0.5D;
                x += random(-0.3F, 0.3F);
                y += random(-0.3F, 0.3F);
                break;
            case SOUTH:
                z += 0.5D;
                x += random(-0.3F, 0.3F);
                y += random(-0.3F, 0.3F);
                break;
            case WEST:
                x -= 0.5D;
                y += random(-0.3F, 0.3F);
                z += random(-0.3F, 0.3F);
                break;
            case EAST:
                x += 0.5D;
                y += random(-0.3F, 0.3F);
                z += random(-0.3F, 0.3F);
                break;
            default:
                break;
        }
        return new Vec3(x, y, z);
    }

    private boolean isOnBlockEdge(float sensitivity) {
        EntityPlayerSP player = mc.thePlayer;
        if (!player.onGround) {
            return false;
        }
        double posX = player.posX;
        double posZ = player.posZ;
        double relX = posX - Math.floor(posX);
        double relZ = posZ - Math.floor(posZ);
        double closestX = Math.min(relX, 1.0D - relX);
        double closestZ = Math.min(relZ, 1.0D - relZ);
        return Math.min(closestX, closestZ) <= sensitivity;
    }

    /** Tenacity's Entity.rayTraceCustom(blockReachDistance, yaw, pitch), always from the eyes at partial 1. */
    private static MovingObjectPosition rayTraceCustom(double range, float yaw, float pitch) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            return null;
        }
        Vec3 eyes = player.getPositionEyes(1.0F);
        Vec3 look = RotationUtils.getVectorForRotation(yaw, pitch);
        Vec3 end = eyes.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);
        return mc.theWorld.rayTraceBlocks(eyes, end, false, false, true);
    }

    /** RayCastUtil.overBlock(rotation, facing, pos, strict). */
    private static boolean overBlock(float[] rotation, EnumFacing facing, BlockPos pos, boolean strict) {
        MovingObjectPosition hit = rayTraceCustom(4.5D, rotation[0], rotation[1]);
        if (hit == null || hit.hitVec == null) {
            return false;
        }
        return pos.equals(hit.getBlockPos()) && (!strict || hit.sideHit == facing);
    }

    /** RayCastUtil.overBlock(facing, pos, strict) against the current smoothed rotation. */
    private boolean overBlockCurrent(EnumFacing facing, BlockPos pos, boolean strict) {
        MovingObjectPosition hit = mouseOverForRotation(engine.currentRotation());
        if (hit == null || hit.hitVec == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }
        return pos.equals(hit.getBlockPos()) && (!strict || hit.sideHit == facing);
    }

    /**
     * Tenacity hooks {@code EntityRenderer.getMouseOver} so {@code mc.objectMouseOver} follows the
     * silent rotation and can still be taken over by an entity closer than the aimed block. NeoRaven's
     * mouse-over stays on the camera, so the same entity-aware trace is computed here.
     */
    private static MovingObjectPosition mouseOverForRotation(float[] rotation) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            return null;
        }
        double range = 4.5D;
        // Upstream computes mouse-over at the placement instant with EntityRenderer.getMouseOver(1.0F).
        Vec3 eyes = player.getPositionEyes(1.0F);
        Vec3 look = RotationUtils.getVectorForRotation(rotation[0], rotation[1]);
        Vec3 end = eyes.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);
        MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(eyes, end, false, false, true);
        double blockDistance = range;
        if (hit != null) {
            blockDistance = hit.hitVec.distanceTo(eyes);
        }
        Entity pointedEntity = null;
        Vec3 pointedVec = null;
        for (Entity candidate : mc.theWorld.getEntitiesInAABBexcluding(player,
                player.getEntityBoundingBox().addCoord(look.xCoord * range, look.yCoord * range, look.zCoord * range).expand(1.0D, 1.0D, 1.0D),
                new Predicate<Entity>() {
                    @Override
                    public boolean apply(Entity entity) {
                        return entity != null && EntitySelectors.NOT_SPECTATING.apply(entity) && entity.canBeCollidedWith();
                    }
                })) {
            float border = candidate.getCollisionBorderSize();
            AxisAlignedBB box = candidate.getEntityBoundingBox().expand(border, border, border);
            MovingObjectPosition intercept = box.calculateIntercept(eyes, end);
            if (box.isVecInside(eyes)) {
                if (blockDistance >= 0.0D) {
                    pointedEntity = candidate;
                    pointedVec = intercept == null ? eyes : intercept.hitVec;
                    blockDistance = 0.0D;
                }
            } else if (intercept != null) {
                double distance = eyes.distanceTo(intercept.hitVec);
                if (distance < blockDistance || blockDistance == 0.0D) {
                    pointedEntity = candidate;
                    pointedVec = intercept.hitVec;
                    blockDistance = distance;
                }
            }
        }
        if (pointedEntity != null && (blockDistance < range || hit == null)) {
            return new MovingObjectPosition(pointedEntity, pointedVec);
        }
        return hit;
    }

    // ------------------------------------------------------------------ //
    // Placement
    // ------------------------------------------------------------------ //

    private void place() {
        EntityPlayerSP player = mc.thePlayer;
        if (!onAir() || blockPos == null || enumFacing == null || !isValidStack(player.inventory.getCurrentItem())) {
            return;
        }
        if ("None".equals(selectedRayCast()) || overBlockCurrent(enumFacing, blockPos, strictRay())) {
            boolean result = mc.playerController.onPlayerRightClick(player, mc.theWorld, player.inventory.getCurrentItem(),
                    blockPos, enumFacing, getVec3(blockPos, enumFacing));
            if (swing.isToggled() && result) {
                mc.getNetHandler().addToSendQueue(new C0APacketAnimation());
            }
        }
    }

    // ------------------------------------------------------------------ //
    // MoveInputEvent -> onPostPlayerInput
    // ------------------------------------------------------------------ //

    void postInput() {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return;
        }
        forwardInput = player.movementInput.moveForward;
        strafeInput = player.movementInput.moveStrafe;
        inputYaw = MathHelper.wrapAngleTo180_float(Math.round((player.rotationYaw + (float) Math.toDegrees(Math.atan2(-strafeInput, forwardInput))) / 45.0F) * 45.0F);
        rawInputYaw = MathHelper.wrapAngleTo180_float(Math.round(player.rotationYaw + (float) Math.toDegrees(Math.atan2(-strafeInput, forwardInput))));

        if (player.onGround && !PlayerUtils.jumpKeyDown() && (forwardInput != 0.0F || strafeInput != 0.0F) && telly.isToggled()) {
            PlayerUtils.setJump(true);
        }
        if (player.onGround && isOnBlockEdge((float) edgeDist.getInput()) && safeWalk.isToggled() && !telly.isToggled()) {
            if (!player.movementInput.sneak) {
                // Tenacity applies the 0.3 sneak multiplier to the event's forward/strafe after the hook.
                player.movementInput.moveForward *= 0.3F;
                player.movementInput.moveStrafe *= 0.3F;
            }
            player.movementInput.sneak = true;
            forcedSneak = true;
        }
    }

    // ------------------------------------------------------------------ //
    // Block validity (Tenacity's own rules, independent of ItemUtils)
    // ------------------------------------------------------------------ //

    private static boolean isValidStack(ItemStack stack) {
        if (stack == null || stack.stackSize <= 1 || !(stack.getItem() instanceof ItemBlock)) {
            return false;
        }
        String name = stack.getDisplayName();
        if (name != null && (name.contains("Click") || name.contains("点击"))) {
            return false;
        }
        Block block = ((ItemBlock) stack.getItem()).getBlock();
        if (block instanceof BlockSign || block instanceof BlockBanner) {
            return false;
        }
        if (block instanceof BlockFlower || block instanceof BlockBush || block instanceof BlockMushroom || block instanceof BlockCrops) {
            return false;
        }
        return !(block instanceof BlockSlab) && !BLACKLISTED_BLOCKS.contains(block);
    }

    // ------------------------------------------------------------------ //
    // ESP trail
    // ------------------------------------------------------------------ //

    private void ageEspTrail() {
        Iterator<EspBox> iterator = espTrail.iterator();
        while (iterator.hasNext()) {
            EspBox box = iterator.next();
            if (--box.life <= 0) {
                iterator.remove();
            }
        }
    }

    private void recordEspTrail() {
        if (blockPos == null || enumFacing == null) {
            return;
        }
        BlockPos placed = blockPos.offset(enumFacing);
        int index = -1;
        for (int i = 0; i < espTrail.size(); ++i) {
            if (espTrail.get(i).pos.equals(placed)) {
                index = i;
                break;
            }
        }
        EspBox box = index >= 0 ? espTrail.remove(index) : new EspBox(placed, ESP_LIFE);
        box.life = ESP_LIFE;
        espTrail.add(0, box);
        int max = Math.max(1, (int) espCount.getInput());
        while (espTrail.size() > max) {
            espTrail.remove(espTrail.size() - 1);
        }
    }

    // ------------------------------------------------------------------ //
    // Render3DEvent -> RenderWorldLastEvent
    // ------------------------------------------------------------------ //

    void render3d(float eventTicks) {
        EntityPlayerSP player = mc.thePlayer;
        if (!esp.isToggled() || player == null || mc.theWorld == null) {
            return;
        }
        if (!espFill.isToggled() && !espOutline.isToggled()) {
            return;
        }
        List<EspBox> blocks = new ArrayList<EspBox>(espTrail);
        int max = Math.max(1, (int) espCount.getInput());
        if (blocks.size() > max) {
            blocks = blocks.subList(0, max);
        }
        if (blocks.isEmpty()) {
            if (blockPos == null || enumFacing == null) {
                return;
            }
            blocks.add(new EspBox(blockPos.offset(enumFacing), ESP_LIFE));
        }

        int base = espColor.customColor() & 0xFFFFFF;
        double camX = mc.getRenderManager().viewerPosX;
        double camY = mc.getRenderManager().viewerPosY;
        double camZ = mc.getRenderManager().viewerPosZ;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        GL11.glLineWidth(1.5F);

        for (int i = 0; i < blocks.size(); ++i) {
            EspBox box = blocks.get(i);
            float lifeFrac = Math.max(0.0F, Math.min(1.0F, box.life / (float) ESP_LIFE));
            int rgb = espSync.isToggled() ? syncColor(-i * indexMultiplier.getInput()) : base;
            float red = ((rgb >> 16) & 0xFF) / 255.0F;
            float green = ((rgb >> 8) & 0xFF) / 255.0F;
            float blue = (rgb & 0xFF) / 255.0F;
            float baseAlpha = espSync.isToggled() ? 0.7F : 180.0F / 255.0F;
            float alpha = baseAlpha * lifeFrac;
            if (espFill.isToggled()) {
                GlStateManager.color(red, green, blue, alpha);
                drawSolidBox(box.pos, camX, camY, camZ);
            }
            if (espOutline.isToggled()) {
                GlStateManager.color(red, green, blue, Math.min(1.0F, alpha * 1.6F));
                drawOutlinedBox(box.pos, camX, camY, camZ);
            }
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.enableCull();
        GL11.glLineWidth(1.0F);
        GlStateManager.popMatrix();
    }

    /** Tenacity's ColorUtil.themeColor(index) mapped onto NeoRaven's primary/secondary scheme colours. */
    private static int syncColor(double index) {
        int primary = Theme.scheme().primary;
        int secondary = Theme.scheme().secondary;
        float t = (float) (0.5D + 0.5D * Math.sin(index * 0.55D));
        int red = (int) (((primary >> 16) & 0xFF) * (1.0F - t) + ((secondary >> 16) & 0xFF) * t);
        int green = (int) (((primary >> 8) & 0xFF) * (1.0F - t) + ((secondary >> 8) & 0xFF) * t);
        int blue = (int) ((primary & 0xFF) * (1.0F - t) + (secondary & 0xFF) * t);
        return (red << 16) | (green << 8) | blue;
    }

    private static void drawSolidBox(BlockPos pos, double camX, double camY, double camZ) {
        double minX = pos.getX() - camX;
        double minY = pos.getY() - camY;
        double minZ = pos.getZ() - camZ;
        double maxX = minX + 1.0D;
        double maxY = minY + 1.0D;
        double maxZ = minZ + 1.0D;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glEnd();
    }

    private static void drawOutlinedBox(BlockPos pos, double camX, double camY, double camZ) {
        double minX = pos.getX() - camX;
        double minY = pos.getY() - camY;
        double minZ = pos.getZ() - camZ;
        double maxX = minX + 1.0D;
        double maxY = minY + 1.0D;
        double maxZ = minZ + 1.0D;
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glEnd();
    }

    private static final class EspBox {
        private final BlockPos pos;
        private int life;

        private EspBox(BlockPos pos, int life) {
            this.pos = pos;
            this.life = life;
        }
    }

    // ------------------------------------------------------------------ //
    // Settings helpers
    // ------------------------------------------------------------------ //

    private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
        SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
        settings.add(setting);
        return setting;
    }

    private SliderSetting mode(String name, String... options) {
        SliderSetting setting = new SliderSetting(name, "", "", 0, 0, options.length - 1, 1, options, null);
        settings.add(setting);
        return setting;
    }

    private ButtonSetting flag(String name, boolean value) {
        ButtonSetting setting = new ButtonSetting(name, value);
        settings.add(setting);
        return setting;
    }

    private ColorSetting color(String name, int value) {
        ColorSetting setting = new ColorSetting(name, value);
        settings.add(setting);
        return setting;
    }
}
