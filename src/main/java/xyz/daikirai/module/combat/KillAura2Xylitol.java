package xyz.daikirai.module.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;

/**
 * Port of Xylitol's {@code KillAura} ({@code shop.xiaoda.module.modules.combat.KillAura}) into the
 * KillAura2 module's client switch.
 *
 * <p>Behaviour carried over from the upstream file: SINGLE/SWITCH/MULTIPLE target modes, five target
 * sorts (Angle/Health/HurtResistantTime/TotalArmor/TicksExisted), six rotation modes
 * (Simple/Normal/HvH/Rise/Hypixel/Smart), five attack timings (Pre/Post/All/Update/Tick), six
 * autoblock modes, eye-to-box range, block/wall reach, FOV, switch delay, CPS, keep sprint, ray cast,
 * legit (attack the cross-hair target), players/animals/mobs/invisible filters, the target list ESP
 * (Circle/Box/RedBox/Normal/Off) and the range circle with its accuracy setting.</p>
 *
 * <p>NeoRaven adaptations:</p>
 * <ul>
 *   <li>Swing/attack goes through {@link PlayerUtils#attack(Entity, boolean)}, and "Keep sprint"
 *       restores the motion/sprint the vanilla attack slowdown removes.</li>
 *   <li>"Movement Fix" maps to the client's global movement-fix switch (Silent = global fix on,
 *       None = the module rotates without remapping movement input).</li>
 *   <li>"Rotation Speed" is exposed so the silent step can be limited; 100% is a straight snap,
 *       which is what upstream's fixed {@code setRotations(..., 10, ...)} approximated.</li>
 *   <li>Shield_1_9 / Watchdog are 1.9+ block styles. On a native 1.8.9 server they fall back to the
 *       C08 / SendUseItem paths; with the built-in Via translator the same packet becomes a use-item
 *       packet for 1.9+ servers.</li>
 *   <li>Upstream's "disable while Blink is on" and the LAlt strict-rotation toggle were dropped:
 *       the first silently disables the aura, the second duplicates "Movement Fix".</li>
 * </ul>
 */
final class KillAura2Xylitol {
    /** Attack slots; the index matches the "Attacking Mode" option order. */
    static final int SLOT_PRE = 0;
    static final int SLOT_POST = 1;
    static final int SLOT_ALL = 2;
    static final int SLOT_UPDATE = 3;
    static final int SLOT_TICK = 4;

    private static final int BLOCK_RIGHT_CLICK = 0;
    private static final int BLOCK_C08 = 1;
    private static final int BLOCK_SEND_USE = 2;
    private static final int BLOCK_SHIELD_19 = 3;
    private static final int BLOCK_WATCHDOG = 4;
    private static final int BLOCK_FAKE = 5;

    private final Minecraft mc = Minecraft.getMinecraft();

    final List<Setting> settings = new ArrayList<Setting>();

    private final DescriptionSetting header = desc("Xylitol KillAura: mode, rotations, autoblock, target ESP.");
    private final SliderSetting mode = mode("Mode", "Single", "Switch", "Multiple");
    private final SliderSetting targetGet = mode("TargetGet", "Angle", "Health", "HurtResistantTime",
            "TotalArmor", "TicksExisted");
    private final SliderSetting rotationMode = mode("Rotation Mode", "Simple", "Normal", "HvH", "Rise",
            "Hypixel", "Smart");
    private final SliderSetting attackingMode = mode("Attacking Mode", "Pre", "Post", "All", "Update", "Tick");
    private final SliderSetting autoBlockMode = mode("Auto block Mode", "RightClick", "C08", "SendUseItem",
            "Shield_1_9", "Watchdog", "Fake");
    private final SliderSetting moveFix = mode("Movement Fix", "Silent", "None");
    private final SliderSetting rotationSpeed = slider("Rotation Speed", 100, 5, 100, 1, "%");
    private final SliderSetting range = slider("Range", 3.2, 1, 7, 0.01, " m");
    private final SliderSetting blockRange = slider("Block Range", 3.3, 1, 6, 0.01, " m");
    private final SliderSetting wallRange = slider("Wall Range", 4.5, 1, 7, 0.1, " m");
    private final SliderSetting fov = slider("Fov", 360, 0, 360, 1, "\u00b0");
    private final SliderSetting switchDelay = slider("SwitchDelay", 200, 1, 1000, 10, " ms");
    private final SliderSetting cps = slider("CPS", 10, 1, 20, 1, "");
    private final ButtonSetting autoBlock = flag("Auto block", true);
    private final ButtonSetting keepSprint = flag("Keep sprint", true);
    private final ButtonSetting rayCast = flag("Ray cast", true);
    private final ButtonSetting legit = flag("Legit", true);
    private final ButtonSetting players = flag("Players", true);
    private final ButtonSetting animals = flag("Animals", true);
    private final ButtonSetting mobs = flag("Mobs", false);
    private final ButtonSetting invisible = flag("Invisible", false);
    private final SliderSetting targetEsp = mode("Target ESP", "Circle", "Box", "RedBox", "Normal", "Off");
    private final ButtonSetting circle = flag("Circle", true);
    private final ColorSetting circleColor = color("CircleColor");
    private final SliderSetting circleAccuracy = slider("CircleAccuracy", 15, 0, 60, 1, "");

    private final List<EntityLivingBase> targets = new ArrayList<EntityLivingBase>();
    private EntityLivingBase target;
    private WorldClient world;
    private EntityPlayerSP owner;

    private int index;
    private long lastAttack;
    private long lastSwitch;
    private float currentYaw;
    private float currentPitch;
    private float lastYaw;
    private float lastPitch;
    private float[] pending;
    private float randomYaw;
    private float randomPitch;
    private boolean blocking;
    private boolean fakeBlocking;

    // ------------------------------------------------------------------ //
    // Lifecycle
    // ------------------------------------------------------------------ //

    void reset() {
        stopBlock();
        clearTarget();
        resetRotation();
        index = 0;
        lastAttack = 0L;
        lastSwitch = 0L;
        randomYaw = 0.0f;
        randomPitch = 0.0f;
        world = null;
        owner = null;
    }

    /** Runs once per client tick before the movement packet is built. */
    EntityLivingBase tick() {
        pending = null;
        if (mc.thePlayer == null || mc.theWorld == null) {
            clearTarget();
            return null;
        }
        syncWorld();
        if (mc.currentScreen != null || !mc.thePlayer.isEntityAlive() || mc.thePlayer.isSpectator()
                || ScaffoldModule.active) {
            clearTarget();
            stopBlock();
            resetRotation();
            return null;
        }
        if (!shouldBlock()) {
            stopBlock();
        }
        collect();
        if (targets.isEmpty()) {
            clearTarget();
            resetRotation();
            return null;
        }
        targets.sort(comparator());
        updateSwitch();
        if (index < 0 || index >= targets.size()) {
            index = 0;
        }
        target = targets.get(index);
        if (distanceTo(target) <= range.getInput()) {
            rotate();
        }
        if (attackSlot() == SLOT_UPDATE) {
            attack();
        }
        return target;
    }

    /** "Pre" and "All" attack slots, called from the pre-motion hook. */
    void preMotion() {
        if (attackSlot() == SLOT_PRE || attackSlot() == SLOT_ALL) {
            attack();
        }
    }

    /** "Post" and "All" attack slots, called from the post-motion hook. */
    void postMotion() {
        if (attackSlot() == SLOT_POST || attackSlot() == SLOT_ALL) {
            attack();
        }
    }

    /** "Tick" attack slot, called once per tick after the input update. */
    void postPlayerInput() {
        if (attackSlot() == SLOT_TICK) {
            attack();
        }
    }

    // ------------------------------------------------------------------ //
    // Accessors used by the module
    // ------------------------------------------------------------------ //

    float[] pendingRotation() {
        return pending;
    }

    boolean fakeBlocking() {
        return fakeBlocking;
    }

    boolean movementFixNone() {
        return Math.round(moveFix.getInput()) == 1;
    }

    String modeName() {
        return mode.options[(int) Math.round(mode.getInput())];
    }

    // ------------------------------------------------------------------ //
    // Targeting
    // ------------------------------------------------------------------ //

    private void syncWorld() {
        if (owner != mc.thePlayer || world != mc.theWorld) {
            reset();
            owner = mc.thePlayer;
            world = mc.theWorld;
        }
    }

    private void clearTarget() {
        targets.clear();
        target = null;
        pending = null;
    }

    private void collect() {
        targets.clear();
        double max = PlayerUtils.holdingSword() ? getRange() : range.getInput();
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase)) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            if (living == mc.thePlayer) {
                continue;
            }
            if (shouldAdd(living, max)) {
                targets.add(living);
            }
        }
    }

    private boolean shouldAdd(EntityLivingBase entity, double maxRange) {
        if (distanceTo(entity) > maxRange) {
            return false;
        }
        if (entity.isInvisible() && !invisible.isToggled()) {
            return false;
        }
        if (!entity.isEntityAlive() || entity.deathTime != 0 || entity.isDead) {
            return false;
        }
        double fovValue = fov.getInput();
        if (fovValue < 360.0) {
            float[] wanted = RotationUtils.toEntityBox(entity);
            if (wanted == null) {
                return false;
            }
            double yaw = MathHelper.wrapAngleTo180_float(wanted[0] - mc.thePlayer.rotationYaw);
            double pitch = wanted[1] - mc.thePlayer.rotationPitch;
            if (Math.hypot(yaw, pitch) > fovValue) {
                return false;
            }
        }
        if (isHostile(entity)) {
            if (mobs.isToggled()) {
                return true;
            }
        } else if (entity instanceof EntitySquid || entity instanceof EntityBat || entity instanceof EntityVillager) {
            if (animals.isToggled()) {
                return true;
            }
        } else if (entity instanceof EntityAnimal) {
            if (animals.isToggled()) {
                return true;
            }
        }
        if (BotCheck.isBot(entity)) {
            return false;
        }
        if (Hypixel.sameTeam(entity)) {
            return false;
        }
        return entity instanceof EntityPlayer && players.isToggled();
    }

    private boolean isHostile(EntityLivingBase entity) {
        return entity instanceof EntityMob || entity instanceof EntityGhast || entity instanceof EntityGolem
                || entity instanceof EntityDragon || entity instanceof EntitySlime;
    }

    private Comparator<EntityLivingBase> comparator() {
        switch ((int) Math.round(targetGet.getInput())) {
            case 1:
                return Comparator.comparingDouble(EntityLivingBase::getHealth);
            case 2:
                return Comparator.<EntityLivingBase>comparingInt(e -> e.hurtResistantTime);
            case 3:
                return Comparator.comparingInt(EntityLivingBase::getTotalArmorValue);
            case 4:
                return Comparator.<EntityLivingBase>comparingInt(e -> e.ticksExisted);
            default:
                return Comparator.comparingDouble(this::distanceTo);
        }
    }

    private void updateSwitch() {
        long now = System.currentTimeMillis();
        int selected = (int) Math.round(mode.getInput());
        if (targets.size() > 1 && (selected == 1 || selected == 2)) {
            // Multiple re-targets every tick, Switch waits for the delay.
            if (selected == 2 || now - lastSwitch >= (long) switchDelay.getInput()) {
                ++index;
                lastSwitch = now;
            }
        } else if (targets.size() > 1 && selected == 0 && target != null) {
            if (target.isDead || distanceTo(target) > getRange()) {
                ++index;
            }
        }
    }

    /** Upstream range: eye distance to the closest point of the bounding box. */
    private double distanceTo(Entity entity) {
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double dx = eyes.xCoord - MathHelper.clamp_double(eyes.xCoord, box.minX, box.maxX);
        double dy = eyes.yCoord - MathHelper.clamp_double(eyes.yCoord, box.minY, box.maxY);
        double dz = eyes.zCoord - MathHelper.clamp_double(eyes.zCoord, box.minZ, box.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private double getRange() {
        return Math.max(range.getInput(), autoBlock.isToggled() ? blockRange.getInput() : range.getInput());
    }

    private EntityLivingBase mouseTarget() {
        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && hit.entityHit instanceof EntityLivingBase) {
            return (EntityLivingBase) hit.entityHit;
        }
        return null;
    }

    // ------------------------------------------------------------------ //
    // Rotation
    // ------------------------------------------------------------------ //

    private void rotate() {
        float[] wanted;
        switch ((int) Math.round(rotationMode.getInput())) {
            case 1:
                wanted = relativeRotation(target, 4.0f / 5.0f);
                break;
            case 2:
                wanted = hvhRotation();
                break;
            case 3:
                wanted = jitteredRotation(true);
                break;
            case 4:
                wanted = hypixelRotation();
                break;
            case 5:
                wanted = jitteredRotation(false);
                break;
            default:
                wanted = relativeRotation(target, 3.0f / 5.0f);
                break;
        }
        apply(wanted);
    }

    /** Upstream getRotationFloat: yaw/pitch relative to the last rotation and the player pitch. */
    private float[] relativeRotation(EntityLivingBase entity, float eyeFactor) {
        double xDiff = entity.posX - mc.thePlayer.posX;
        double yDiff = entity.posY + (double) (entity.getEyeHeight() * eyeFactor)
                - (mc.thePlayer.posY + (double) mc.thePlayer.getEyeHeight());
        double zDiff = entity.posZ - mc.thePlayer.posZ;
        double horizontal = MathHelper.sqrt_double(xDiff * xDiff + zDiff * zDiff);
        float yaw = (float) (Math.atan2(zDiff, xDiff) * 180.0 / Math.PI) - 90.0f;
        float pitch = (float) (-Math.atan2(yDiff, horizontal) * 180.0 / Math.PI);
        return new float[]{
                lastYaw + MathHelper.wrapAngleTo180_float(yaw - lastYaw),
                mc.thePlayer.rotationPitch + MathHelper.wrapAngleTo180_float(pitch - mc.thePlayer.rotationPitch)
        };
    }

    /** Head-height aim used by the HvH style. */
    private float[] hvhRotation() {
        return RotationUtils.toPosition(target.posX, target.posY + (double) target.getEyeHeight() * 0.9,
                target.posZ);
    }

    /** Upstream Hypixel style: rotation to the target with a small random offset. */
    private float[] hypixelRotation() {
        float[] base = RotationUtils.toEntityBox(target);
        if (base == null) {
            base = relativeRotation(target, 4.0f / 5.0f);
        }
        float yaw = base[0] + (float) (Math.random() * 6.0 - 3.0);
        float pitch = MathHelper.clamp_float(base[1] + (float) (Math.random() * 6.0 - 3.0), -90.0f, 90.0f);
        return new float[]{yaw, pitch};
    }

    /**
     * Rise (visible point + aim jitter, dropped when the ray no longer hits the target) and Smart
     * (closest visible point with the same jitter validation).
     */
    private float[] jitteredRotation(boolean lowPoint) {
        randomYaw += (float) (Math.random() - 0.5);
        randomPitch += (float) (Math.random() - 0.5) * 2.0f;
        float[] base = lowPoint ? relativeRotation(target, 3.0f / 5.0f) : smartRotation();
        float yaw = base[0] + randomYaw;
        float pitch = base[1] + randomPitch;
        if (!PlayerUtils.rayHits(target, yaw, pitch, range.getInput())) {
            randomYaw = 0.0f;
            randomPitch = 0.0f;
            yaw = base[0];
            pitch = base[1];
        }
        return new float[]{yaw, pitch};
    }

    private float[] smartRotation() {
        Vec3 point = RotationUtils.visiblePoint(target);
        if (point == null) {
            point = RotationUtils.fallbackPoint(target, mc.thePlayer.getPositionEyes(1.0f));
        }
        return point == null ? relativeRotation(target, 4.0f / 5.0f) : RotationUtils.toVec(point);
    }

    private void apply(float[] wanted) {
        if (wanted == null) {
            return;
        }
        float fraction = (float) (rotationSpeed.getInput() / 100.0);
        if (fraction >= 1.0f) {
            currentYaw = wanted[0];
            currentPitch = wanted[1];
        } else {
            currentYaw += MathHelper.wrapAngleTo180_float(wanted[0] - currentYaw) * fraction;
            currentPitch += (wanted[1] - currentPitch) * fraction;
        }
        float[] fixed = RotationUtils.fixSensitivity(currentYaw, currentPitch, RotationManager.lastYaw,
                RotationManager.lastPitch);
        currentYaw = fixed[0];
        currentPitch = fixed[1];
        lastYaw = currentYaw;
        lastPitch = currentPitch;
        pending = new float[]{currentYaw, currentPitch};
    }

    private void resetRotation() {
        if (mc.thePlayer == null) {
            return;
        }
        currentYaw = lastYaw = mc.thePlayer.rotationYaw;
        currentPitch = lastPitch = mc.thePlayer.rotationPitch;
    }

    // ------------------------------------------------------------------ //
    // Attack
    // ------------------------------------------------------------------ //

    private void attack() {
        if (!inGame() || target == null) {
            return;
        }
        if (shouldBlock()) {
            doBlock();
        }
        if (shouldAttack()) {
            EntityLivingBase hit = legit.isToggled() ? mouseTarget() : target;
            if (hit != null) {
                double motionX = mc.thePlayer.motionX;
                double motionZ = mc.thePlayer.motionZ;
                boolean sprinting = mc.thePlayer.isSprinting();
                PlayerUtils.attack(hit, false);
                if (keepSprint.isToggled()) {
                    // The vanilla attack cuts the motion and the sprint; upstream cancelled that too.
                    mc.thePlayer.motionX = motionX;
                    mc.thePlayer.motionZ = motionZ;
                    mc.thePlayer.setSprinting(sprinting);
                }
                lastAttack = System.currentTimeMillis();
            }
        }
        if (shouldBlock()) {
            doBlock();
        }
    }

    private boolean shouldAttack() {
        if (target == null) {
            return false;
        }
        long interval = (long) (1000.0 / Math.max(1.0, cps.getInput() * 1.5));
        if (System.currentTimeMillis() - lastAttack < interval) {
            return false;
        }
        boolean seen = mc.thePlayer.canEntityBeSeen(target);
        if (distanceTo(target) > (seen ? range.getInput() : wallRange.getInput())) {
            return false;
        }
        if (!isLookingAtEntity(lastYaw, lastPitch)) {
            return false;
        }
        if (!rayCast.isToggled()) {
            return true;
        }
        if (!seen) {
            return true;
        }
        return mc.objectMouseOver != null && mc.objectMouseOver.entityHit == target;
    }

    private boolean isLookingAtEntity(float yaw, float pitch) {
        if (target == null) {
            return false;
        }
        double reach = mc.thePlayer.canEntityBeSeen(target) ? range.getInput() : wallRange.getInput();
        Vec3 src = mc.thePlayer.getPositionEyes(1.0f);
        Vec3 look = RotationUtils.getVectorForRotation(yaw, pitch);
        Vec3 dest = src.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(src, dest, false, false, true);
        if (hit == null) {
            return false;
        }
        return target.getEntityBoundingBox().expand(0.1, 0.1, 0.1).calculateIntercept(src, dest) != null;
    }

    private int attackSlot() {
        return (int) Math.round(attackingMode.getInput());
    }

    // ------------------------------------------------------------------ //
    // Auto block
    // ------------------------------------------------------------------ //

    private boolean shouldBlock() {
        return autoBlock.isToggled() && PlayerUtils.holdingSword() && target != null;
    }

    private boolean inGame() {
        return mc.thePlayer != null && mc.theWorld != null && mc.playerController != null
                && mc.getNetHandler() != null;
    }

    private int blockMode() {
        return (int) Math.round(autoBlockMode.getInput());
    }

    private void doBlock() {
        if (!inGame() || !PlayerUtils.holdingSword()) {
            return;
        }
        switch (blockMode()) {
            case BLOCK_RIGHT_CLICK:
                // Re-send only when the block lapsed (an attack stops the client-side use), not
                // every tick: identical C08 packets each tick read as spam.
                if (blocking && mc.thePlayer.isUsingItem()) {
                    return;
                }
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), true);
                if (mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld,
                        mc.thePlayer.inventory.getCurrentItem())) {
                    mc.getItemRenderer().resetEquippedProgress();
                }
                break;
            case BLOCK_C08:
                if (mc.thePlayer.swingProgressInt != -1) {
                    return;
                }
                PacketUtils.send(new C08PacketPlayerBlockPlacement(mc.thePlayer.inventory.getCurrentItem()));
                break;
            case BLOCK_WATCHDOG:
                // 1.9+ style; the built-in Via translator turns this use packet into a 1.9 use item.
                if (mc.thePlayer.swingProgressInt != -1) {
                    return;
                }
                PacketUtils.send(new C08PacketPlayerBlockPlacement(mc.thePlayer.getHeldItem()));
                break;
            case BLOCK_SEND_USE:
            case BLOCK_SHIELD_19:
                if (blocking && mc.thePlayer.isUsingItem()) {
                    return;
                }
                mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, mc.thePlayer.getHeldItem());
                break;
            case BLOCK_FAKE:
                fakeBlocking = true;
                return;
            default:
                break;
        }
        blocking = true;
    }

    private void stopBlock() {
        if (!blocking && !fakeBlocking) {
            return;
        }
        if (inGame()) {
            switch (blockMode()) {
                case BLOCK_RIGHT_CLICK:
                    KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), false);
                    mc.playerController.onStoppedUsingItem(mc.thePlayer);
                    break;
                case BLOCK_C08:
                case BLOCK_WATCHDOG:
                case BLOCK_SEND_USE:
                case BLOCK_SHIELD_19:
                    if (mc.thePlayer.swingProgressInt == -1) {
                        PacketUtils.send(new C07PacketPlayerDigging(
                                C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
                    }
                    break;
                default:
                    break;
            }
        }
        blocking = false;
        fakeBlocking = false;
    }

    // ------------------------------------------------------------------ //
    // Render
    // ------------------------------------------------------------------ //

    void render(float partialTicks) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (circle.isToggled()) {
            double step = Math.max(1.0, 61.0 - circleAccuracy.getInput());
            int segments = Math.max(8, (int) (360.0 / step));
            Render3D.ring(mc.thePlayer.posX, mc.thePlayer.getEntityBoundingBox().minY + 0.01,
                    mc.thePlayer.posZ, range.getInput(), segments, 1.5, circleColor.color(), false);
        }
        int style = (int) Math.round(targetEsp.getInput());
        if (style == 4 || targets.isEmpty() || target == null) {
            return;
        }
        for (EntityLivingBase entity : targets) {
            drawTarget(entity, style, partialTicks);
        }
    }

    private void drawTarget(EntityLivingBase entity, int style, float partialTicks) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        if (style == 0) {
            int color = Theme.scheme().primary;
            double middle = (box.minY + box.maxY) * 0.5;
            Render3D.ring(entity.posX, middle, entity.posZ, 0.67, 45, 1.5, color, false);
            Render3D.ring(entity.posX, box.minY + 0.01, entity.posZ, 0.67, 45, 1.5, color, false);
            return;
        }
        if (style == 2) {
            Render3D.entityBox(entity, 1, 0xFFFF0000, partialTicks);
            return;
        }
        if (style == 3) {
            double head = box.minY + (double) entity.getEyeHeight() + 0.11;
            double bottom = box.maxY - 0.13;
            if (head >= bottom) {
                head = box.minY;
                bottom = box.maxY;
            }
            box = new AxisAlignedBB(box.minX, head, box.minZ, box.maxX, bottom, box.maxZ);
        } else {
            box = box.expand(0.1, 0.1, 0.1);
        }
        int color = entity.hurtTime > 3 ? 0x2DE92828 : 0x2D96FF28;
        box(box, color);
    }

    private void box(AxisAlignedBB worldBox, int color) {
        net.minecraft.client.renderer.entity.RenderManager rm = mc.getRenderManager();
        AxisAlignedBB local = new AxisAlignedBB(worldBox.minX - rm.viewerPosX, worldBox.minY - rm.viewerPosY,
                worldBox.minZ - rm.viewerPosZ, worldBox.maxX - rm.viewerPosX, worldBox.maxY - rm.viewerPosY,
                worldBox.maxZ - rm.viewerPosZ);
        float alpha = (float) ((color >> 24) & 255) / 255.0f;
        float red = (float) ((color >> 16) & 255) / 255.0f;
        float green = (float) ((color >> 8) & 255) / 255.0f;
        float blue = (float) (color & 255) / 255.0f;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        Render3D.filledBox(local, red, green, blue, alpha * 0.35f);
        GlStateManager.color(red, green, blue, alpha);
        GL11.glEnable(2848);
        GL11.glLineWidth(1.5f);
        RenderGlobal.drawSelectionBoundingBox(local);
        GL11.glDisable(2848);
        RenderUtils.resetColor();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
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

    private ColorSetting color(String name) {
        ColorSetting setting = new ColorSetting(name, 0xFFFFFFFF);
        settings.add(setting);
        return setting;
    }

    private DescriptionSetting desc(String name) {
        DescriptionSetting setting = new DescriptionSetting(name);
        settings.add(setting);
        return setting;
    }
}
