package xyz.daikirai.module.combat;

import com.google.common.base.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C00PacketKeepAlive;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.Friends;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.mixin.IMinecraft;
import xyz.daikirai.module.player.Scaffold2Module;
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
import xyz.daikirai.util.TenacityRotationEngine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Port of Tenacity's {@code dev.tenacity.module.impl.combat.KillAura} into the KillAura2 client
 * switch.
 *
 * <p>Ported behaviour: Players/Animals/Mobs/Invisibles filters with visibility and Through Walls,
 * Single/Multi target modes, Range/Hurt Time/Health/Armor sorting, Min/Max CPS, Hit Select with the
 * server-ping hurt-time window, Aim Range and Reach, Keep Sprint, Ray Cast, the Legit/Normal, NCP
 * and Snap rotation modes with Off/Normal/Traditional/Backwards Sprint movement correction plus the
 * NeoRaven extension Strict (the client's own MoveFix), the Watchdog and Fake autoblock modes with
 * packet holding, S03 position-look lag recovery, and the
 * Target ESP (Circle, Tracer, Box, theme or custom colour, 300 ms decelerate fade).</p>
 *
 * <p>NeoRaven adaptations: attacks go through {@link PlayerUtils#attack(Entity, boolean)}; rotation
 * requests are served by {@link TenacityRotationEngine} through the module's {@code getRotations};
 * packet holding is driven from {@code Hooks.onSend}; Friends is the client's friend list; the
 * theme colour comes from {@link Theme#scheme()}; the tracer uses {@link Render3D#tracer}.</p>
 */
final class KillAura2Tenacity {
    private static final Minecraft mc = Minecraft.getMinecraft();

    private final KillAura2Module host;
    final List<Setting> settings = new ArrayList<Setting>();

    private final DescriptionSetting targetsHeader = desc("Targets");
    private final ButtonSetting playersTarget = flag("Players", true);
    private final ButtonSetting animalsTarget = flag("Animals", false);
    private final ButtonSetting mobsTarget = flag("Mobs", false);
    private final ButtonSetting invisiblesTarget = flag("Invisibles", false);

    private final SliderSetting mode = mode("Mode", "Single", "Multi");
    private final SliderSetting switchDelay = slider("Switch Delay", 50, 1, 500, 1, " ms");
    private final SliderSetting maxTargetAmount = slider("Max Target Amount", 3, 2, 50, 1, "");

    private final ButtonSetting hitSel = flag("Hit Select", true);
    private final SliderSetting minCps = slider("Min CPS", 10, 1, 20, 1, "");
    private final SliderSetting maxCps = slider("Max CPS", 10, 1, 20, 1, "");
    private final SliderSetting aimRange = slider("Aim Range", 4, 3, 6, 0.1, " m");
    private final SliderSetting reach = slider("Reach", 3, 3, 6, 0.1, " m");

    private final ButtonSetting autoBlock = flag("Autoblock", false);
    private final SliderSetting autoBlockMode = modeAt("Autoblock Mode", 1, "Fake", "Watchdog");
    private final SliderSetting watchdogAbTicks = slider("WatchDog AB Ticks", 3, 2, 10, 1, " t");

    private final ButtonSetting rotations = flag("Rotations", true);
    private final SliderSetting rotationMode = mode("Rotation Mode", "Legit/Normal", "NCP", "Snap");
    private final SliderSetting rotationSpeed = slider("Rotation Speed", 8, 0, 10, 1, "");
    private final SliderSetting movementCorrection = mode("Movement Fix", "Off", "Normal", "Traditional", "Backwards Sprint", "Strict");

    private final SliderSetting sortMode = mode("Sort Mode", "Range", "Hurt Time", "Health", "Armor");

    private final DescriptionSetting addonsHeader = desc("Addons");
    private final ButtonSetting keepSprint = flag("Keep Sprint", true);
    private final ButtonSetting throughWalls = flag("Through Walls", true);
    private final ButtonSetting allowScaffold = flag("Allow Scaffold", false);
    private final ButtonSetting rayCast = flag("Ray Cast", false);

    private final DescriptionSetting espHeader = desc("Target ESP");
    private final ButtonSetting espCircle = flag("Circle", true);
    private final ButtonSetting espTracer = flag("Tracer", false);
    private final ButtonSetting espBox = flag("Box", false);
    private final ButtonSetting espCustomColor = flag("ESP Custom Color", false);
    private final ColorSetting customColor = color("Custom Color", 0xFFFFFFFF);

    private final TenacityRotationEngine engine = new TenacityRotationEngine();
    private final List<EntityLivingBase> targets = new ArrayList<EntityLivingBase>();
    private final ConcurrentLinkedQueue<Packet<?>> packets = new ConcurrentLinkedQueue<Packet<?>>();

    private EntityLivingBase target;
    private int cps;
    private long attackTimer = System.currentTimeMillis();
    private long switchTimer = System.currentTimeMillis();
    private long lag;
    private boolean attacking;
    private boolean blocking;
    private boolean wasBlocking;
    /** Legal reach for this tick: the smaller of Tenacity's Reach setting and the client's attack reach. */
    private double tickAttackReach = 3.0D;

    private EntityLivingBase espTarget;
    private final FadeAnimation espAnim = new FadeAnimation(300, 1.0D);
    private double circleTicks;
    private long circleLastFrame;

    KillAura2Tenacity(KillAura2Module host) {
        this.host = host;
    }

    // ------------------------------------------------------------------ //
    // Lifecycle
    // ------------------------------------------------------------------ //

    void onEnable() {
        clearTransient();
    }

    /** Sends held packets back and releases a pending Watchdog block, exactly like upstream onDisable. */
    void reset() {
        target = null;
        targets.clear();
        blocking = false;
        attacking = false;
        if (wasBlocking && mc.thePlayer != null) {
            PacketUtils.sendNoEvent(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
        }
        wasBlocking = false;
        flushPackets();
        engine.reset();
        if (RotationManager.tenacityMovementYaw != null) {
            RotationManager.tenacityMovementYaw = null;
        }
        RotationManager.tenacityKillAuraRotation = false;
        RotationManager.tenacityKillAuraStrictFix = false;
        RotationManager.killAura2NoMovementFix = false;
    }

    private void clearTransient() {
        target = null;
        targets.clear();
        blocking = false;
        attacking = false;
        wasBlocking = false;
        packets.clear();
        engine.reset();
    }

    boolean isBlocking() {
        return blocking;
    }

    String modeName() {
        return autoBlockMode.options[(int) Math.round(autoBlockMode.getInput())];
    }

    float[] serverRotation() {
        return engine.serverRotation();
    }

    // ------------------------------------------------------------------ //
    // Packets
    // ------------------------------------------------------------------ //

    void onReceivePacket(Packet<?> packet) {
        if (packet instanceof S08PacketPlayerPosLook) {
            lag = System.currentTimeMillis();
        }
    }

    /**
     * @return true when the packet may leave; false when Tenacity's Watchdog autoblock holds it.
     */
    boolean onSendPacket(Packet<?> packet) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || player.isDead || mc.isSingleplayer() || player.ticksExisted < 50) {
            packets.clear();
            return true;
        }
        if (blocking && isWatchdog() && player.getHeldItem() != null && player.getHeldItem().getItem() instanceof ItemSword) {
            if (!(packet instanceof C00PacketKeepAlive) && isPacketValid(packet)) {
                packets.add(packet);
                return false;
            }
        } else {
            flushPackets();
        }
        return true;
    }

    private static boolean isPacketValid(Packet<?> packet) {
        return !(packet instanceof net.minecraft.network.handshake.client.C00Handshake)
                && !(packet instanceof net.minecraft.network.login.client.C00PacketLoginStart)
                && !(packet instanceof net.minecraft.network.status.client.C00PacketServerQuery)
                && !(packet instanceof net.minecraft.network.status.client.C01PacketPing);
    }

    private void flushPackets() {
        Packet<?> packet;
        while ((packet = packets.poll()) != null) {
            PacketUtils.sendNoEvent(packet);
        }
    }

    private boolean isWatchdog() {
        return "Watchdog".equals(modeName());
    }

    // ------------------------------------------------------------------ //
    // Tick
    // ------------------------------------------------------------------ //

    EntityLivingBase tick() {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            clearTransient();
            return null;
        }

        if (System.currentTimeMillis() - lag <= 200L) {
            PacketUtils.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
            player.stopUsingItem();
            wasBlocking = false;
            flushPackets();
            // The module skips its tick, but RotationManager keeps running and still publishes.
            engine.advance();
            engine.finishTick();
            linkMovementState();
            return target;
        }

        if (minCps.getInput() > maxCps.getInput()) {
            minCps.setValue(minCps.getInput() - 1.0D);
        }

        tickAttackReach = Math.max(0.0D, Math.min(reach.getInput(), PlayerUtils.attackReach()));
        sortTargets();

        attacking = !targets.isEmpty() && (allowScaffold.isToggled() || !tenacityScaffoldEnabled());
        blocking = autoBlock.isToggled() && attacking && player.getHeldItem() != null && player.getHeldItem().getItem() instanceof ItemSword;
        if (attacking) {
            target = targets.get(0);
            if (rotations.isToggled()) {
                rotate(player);
            } else {
                engine.stop();
            }
            if (target != null) {
                if (!hitSel.isToggled() || !(target instanceof EntityPlayer)
                        || target.hurtTime <= (3 + serverPing() / 50.0D) || player.hurtTime >= 8) {
                    if (!rayCast.isToggled() || (isMouseOverTarget() && !wasBlocking)) {
                        if ("Multi".equals(selectedMode())) {
                            List<EntityLivingBase> legal = new ArrayList<EntityLivingBase>();
                            for (EntityLivingBase living : new ArrayList<EntityLivingBase>(targets)) {
                                if (living != null && living.isEntityAlive() && isWithinLegalReach(living)) {
                                    legal.add(living);
                                }
                            }
                            if (!legal.isEmpty() && attackTimerReady()) {
                                cps = nextCps();
                                for (EntityLivingBase living : legal) {
                                    attackOne(living);
                                }
                            }
                        } else if (isWithinLegalReach(target) && attackTimerReady()) {
                            cps = nextCps();
                            attackOne(target);
                        }
                    }
                }
            }
        } else {
            target = null;
            switchTimer = System.currentTimeMillis();
            engine.reset();
        }

        if (blocking && isWatchdog() && player.getHeldItem() != null && player.getHeldItem().getItem() instanceof ItemSword) {
            int tick = Math.max(1, (int) watchdogAbTicks.getInput());
            int phase = player.ticksExisted % tick;
            if (phase == 0) {
                PacketUtils.send(new C08PacketPlayerBlockPlacement(player.inventory.getCurrentItem()));
                player.getHeldItem().useItemRightClick(mc.theWorld, player);
                flushPackets();
            } else if (phase == 1) {
                PacketUtils.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
                player.stopUsingItem();
                wasBlocking = false;
            }
            if (phase == tick - 1) {
                wasBlocking = true;
            }
        } else if (wasBlocking) {
            PacketUtils.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
            player.stopUsingItem();
            wasBlocking = false;
        }

        // RotationManager.onPreUpdate (lower priority than modules) and the MotionEvent reset.
        engine.advance();
        engine.finishTick();
        linkMovementState();
        return target;
    }

    private void linkMovementState() {
        boolean publishing = engine.publishing();
        int fix = engine.movementFix();
        // Never use the client-wide no-fix switch here: it would also disable other rotation providers.
        RotationManager.killAura2NoMovementFix = false;
        RotationManager.tenacityKillAuraRotation = publishing;
        RotationManager.tenacityKillAuraStrictFix = publishing && fix == TenacityRotationEngine.STRICT;
        if (publishing && (fix == TenacityRotationEngine.NORMAL || fix == TenacityRotationEngine.TRADITIONAL)
                && engine.rotations != null) {
            RotationManager.tenacityMovementYaw = Float.valueOf(engine.rotations[0]);
        } else {
            RotationManager.tenacityMovementYaw = null;
        }
    }

    /**
     * Tenacity "Normal" movement correction: MoveUtil.fixMovement's input-basis remap, kept separate
     * from NeoRaven's MoveFix so "Strict" can opt into the client-wide Hooks.postPlayerInput path.
     */
    void postInput() {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || !engine.publishing() || engine.movementFix() != TenacityRotationEngine.NORMAL
                || engine.rotations == null) {
            return;
        }
        float forward = player.movementInput.moveForward;
        float strafe = player.movementInput.moveStrafe;
        if (forward == 0.0F && strafe == 0.0F) {
            return;
        }
        double cameraAngle = MathHelper.wrapAngleTo180_double(movementDirectionDegrees(player.rotationYaw, forward, strafe));
        float closestForward = 0.0F;
        float closestStrafe = 0.0F;
        double closestDifference = Double.MAX_VALUE;
        for (float predictedForward = -1.0F; predictedForward <= 1.0F; predictedForward += 1.0F) {
            for (float predictedStrafe = -1.0F; predictedStrafe <= 1.0F; predictedStrafe += 1.0F) {
                if (predictedForward == 0.0F && predictedStrafe == 0.0F) {
                    continue;
                }
                double facing = MathHelper.wrapAngleTo180_double(movementDirectionDegrees(engine.rotations[0], predictedForward, predictedStrafe));
                double difference = Math.abs(MathHelper.wrapAngleTo180_double(cameraAngle - facing));
                if (difference < closestDifference) {
                    closestDifference = difference;
                    closestForward = predictedForward;
                    closestStrafe = predictedStrafe;
                }
            }
        }
        float speed = Math.max(Math.abs(forward), Math.abs(strafe));
        player.movementInput.moveForward = closestForward * speed;
        player.movementInput.moveStrafe = closestStrafe * speed;
    }

    /** Tenacity MoveUtil.direction's yaw arithmetic, returning degrees without the radian round-trip. */
    private static double movementDirectionDegrees(float rotationYaw, double moveForward, double moveStrafe) {
        float yaw = rotationYaw;
        if (moveForward < 0.0D) {
            yaw += 180.0F;
        }
        float forward = 1.0F;
        if (moveForward < 0.0D) {
            forward = -0.5F;
        } else if (moveForward > 0.0D) {
            forward = 0.5F;
        }
        if (moveStrafe > 0.0D) {
            yaw -= 90.0F * forward;
        } else if (moveStrafe < 0.0D) {
            yaw += 90.0F * forward;
        }
        return yaw;
    }

    private boolean tenacityScaffoldEnabled() {
        Scaffold2Module scaffold = Scaffold2Module.instance;
        return scaffold != null && scaffold.isEnabled() && scaffold.tenacitySelected();
    }

    private String selectedMode() {
        return mode.options[(int) Math.round(mode.getInput())];
    }

    private boolean attackTimerReady() {
        long now = System.currentTimeMillis();
        if (now - attackTimer > cps) {
            attackTimer = now;
            return true;
        }
        return false;
    }

    private int nextCps() {
        int maxValue = (int) ((20.0D - maxCps.getInput()) * 20.0D);
        int minValue = (int) ((20.0D - minCps.getInput()) * 20.0D);
        return randomInRange(minValue, maxValue);
    }

    private static int randomInRange(int min, int max) {
        return (int) ((Math.random() * (max - min)) + min);
    }

    private void attackOne(EntityLivingBase living) {
        EntityPlayerSP player = mc.thePlayer;
        double motionX = player.motionX;
        double motionZ = player.motionZ;
        boolean sprinting = player.isSprinting();
        PlayerUtils.attack(living, false);
        if (keepSprint.isToggled()) {
            // Upstream cancels KeepSprintEvent: the vanilla attack slowdown never sticks.
            player.motionX = motionX;
            player.motionZ = motionZ;
            player.setSprinting(sprinting);
        }
    }

    private double serverPing() {
        double ping = 0.0D;
        EntityPlayerSP player = mc.thePlayer;
        if (!mc.isSingleplayer() && player != null && mc.getNetHandler() != null) {
            NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(player.getUniqueID());
            if (info != null) {
                ping = info.getResponseTime();
            }
        }
        if (ping <= 0.0D && mc.getCurrentServerData() != null) {
            long measured = mc.getCurrentServerData().pingToServer;
            if (measured > 0L) {
                ping = measured;
            }
        }
        return ping;
    }

    // ------------------------------------------------------------------ //
    // Targeting
    // ------------------------------------------------------------------ //

    private void sortTargets() {
        targets.clear();
        EntityPlayerSP player = mc.thePlayer;
        double aim = aimRange.getInput();
        for (Object object : mc.theWorld.loadedEntityList) {
            if (!(object instanceof EntityLivingBase)) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) object;
            // Acquisition never reaches past what this tick is legally allowed to attack.
            if (player.getDistanceToEntity(living) <= aim && attackDistanceTo(living) <= tickAttackReach
                    && isValid(living) && player != living && !Friends.isFriend(living.getName())) {
                targets.add(living);
            }
        }
        String sort = sortMode.options[(int) Math.round(sortMode.getInput())];
        if ("Hurt Time".equals(sort)) {
            targets.sort(Comparator.comparingInt(e -> e.hurtTime));
        } else if ("Health".equals(sort)) {
            targets.sort(Comparator.comparingDouble(EntityLivingBase::getHealth));
        } else if ("Armor".equals(sort)) {
            targets.sort(Comparator.comparingInt(EntityLivingBase::getTotalArmorValue));
        } else {
            targets.sort(Comparator.comparingDouble(player::getDistanceToEntity));
        }
    }

    private boolean isValid(EntityLivingBase entity) {
        EntityPlayerSP player = mc.thePlayer;
        if (!invisiblesTarget.isToggled() && entity.isInvisible()) {
            return false;
        }
        if (entity instanceof EntityPlayer && playersTarget.isToggled() && !entity.isInvisible() && player.canEntityBeSeen(entity)) {
            return true;
        }
        if (entity instanceof EntityPlayer && throughWalls.isToggled() && !player.canEntityBeSeen(entity)) {
            return true;
        }
        if (entity instanceof EntityAnimal && animalsTarget.isToggled()) {
            return true;
        }
        return entity instanceof EntityMob && mobsTarget.isToggled();
    }

    // ------------------------------------------------------------------ //
    // Rotation
    // ------------------------------------------------------------------ //

    private int fixMode() {
        return (int) Math.round(movementCorrection.getInput());
    }

    private void rotate(EntityPlayerSP player) {
        float speed = (float) rotationSpeed.getInput();
        int fix = fixMode();
        String rotationName = rotationMode.options[(int) Math.round(rotationMode.getInput())];
        double reachValue = reach.getInput();

        if ("NCP".equals(rotationName)) {
            ncpRotation(player, speed, fix, reachValue);
        } else if ("Snap".equals(rotationName)) {
            engine.markUnsmoothed();
            if (speed != 0.0F) {
                float[] wanted = calculateAdaptive(target, true, reachValue);
                engine.setRotations(wanted[0], wanted[1], speed, fix, null);
            } else {
                engine.setRotations(player.rotationYaw, player.rotationPitch, 0.0D, fix, null);
            }
        } else if (speed != 0.0F) {
            float[] wanted = calculateAdaptive(target, true, reachValue);
            TenacityRotationEngine.RayPredicate predicate = null;
            if (rayCast.isToggled()) {
                final double rayRange = aimRange.getInput();
                predicate = new TenacityRotationEngine.RayPredicate() {
                    @Override
                    public boolean test(float yaw, float pitch) {
                        MovingObjectPosition hit = rayCast(new float[]{yaw, pitch}, rayRange, 0.0F, mc.thePlayer);
                        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY;
                    }
                };
            }
            engine.setRotations(wanted[0], wanted[1], speed, fix, predicate);
        } else {
            engine.stop();
        }
    }

    private void ncpRotation(EntityPlayerSP player, float speed, int fix, double reachValue) {
        int predict = (int) (Math.random() * 1.0D);
        EntityLivingBase aimed = target;
        Vec3 originalTarget = new Vec3(aimed.posX, aimed.posY, aimed.posZ);
        Vec3 originalPlayer = new Vec3(player.posX, player.posY, player.posZ);
        try {
            Vec3 predicted = predictMovement(aimed, 0.0F, 1.0F, predict, player.isSprinting());
            aimed.setPosition(predicted.xCoord, predicted.yCoord, predicted.zCoord);
            player.setPosition(player.posX + player.motionX * predict, player.posY + (player.motionY + 0.17D) * predict,
                    player.posZ + player.motionZ * predict);
            float[] wanted = calculateAdaptive(aimed, true, reachValue);
            float[] axis = engine.sensitivityPatch(wanted[0], wanted[1]);
            if (speed != 0.0F) {
                float[] previousTarget = engine.targetRotation();
                if (Math.random() > 0.1D || previousTarget == null) {
                    engine.setRotations(axis[0], axis[1], speed, fix, null);
                } else {
                    engine.setRotations(previousTarget[0] + (float) ((Math.random() - 0.5D) * 10.0D),
                            previousTarget[1] + (float) ((Math.random() - 0.5D) * 3.0D), speed, fix, null);
                }
            }
        } finally {
            aimed.setPosition(originalTarget.xCoord, originalTarget.yCoord, originalTarget.zCoord);
            player.setPosition(originalPlayer.xCoord, originalPlayer.yCoord, originalPlayer.zCoord);
        }
    }

    /** MoveUtil.predictMovement for Tenacity's NCP rotation. */
    private Vec3 predictMovement(Entity entity, float strafe, float forward, int amount, boolean sprinting) {
        double deltaX = entity.posX - entity.lastTickPosX;
        double deltaZ = entity.posZ - entity.lastTickPosZ;
        double posX = entity.posX;
        double posY = entity.posY;
        double posZ = entity.posZ;
        double motionX = deltaX;
        double motionY = 0.0D;
        double motionZ = deltaZ;
        for (int i = 0; i <= amount; ++i) {
            motionX *= 0.6F * 0.91F;
            motionZ *= 0.6F * 0.91F;
            motionY *= 0.6F * 0.91F;
            double[] flying = moveFlying(strafe, forward, true, entity.rotationYaw, sprinting);
            if (flying == null) {
                return new Vec3(posX, posY, posZ);
            }
            motionX += flying[0];
            motionY = 0.0D;
            motionZ += flying[1];
            posX += motionX;
            posY += motionY;
            posZ += motionZ;
        }
        return new Vec3(posX, posY, posZ);
    }

    private static double[] moveFlying(float strafe, float forward, boolean onGround, float yaw, boolean sprinting) {
        float friction = 0.02F;
        float playerWalkSpeed = mc.thePlayer.getAIMoveSpeed();
        if (onGround) {
            float f4 = 0.6F * 0.91F;
            float f = 0.16277136F / (f4 * f4 * f4);
            friction = playerWalkSpeed / 2.0F * f;
        }
        if (sprinting) {
            friction = (float) ((double) friction + (onGround ? playerWalkSpeed / 2.0F : 0.02F) * 0.3D);
        }
        float f = strafe * strafe + forward * forward;
        if (f >= 1.0E-4F) {
            f = MathHelper.sqrt_float(f);
            if (f < 1.0F) {
                f = 1.0F;
            }
            f = friction / f;
            strafe *= f;
            forward *= f;
            float sin = MathHelper.sin(yaw * (float) Math.PI / 180.0F);
            float cos = MathHelper.cos(yaw * (float) Math.PI / 180.0F);
            return new double[]{strafe * cos - forward * sin, forward * cos + strafe * sin};
        }
        return null;
    }

    private boolean isMouseOverTarget() {
        float[] current = engine.rotations;
        if (current == null) {
            return true;
        }
        MovingObjectPosition hit = rayCast(current, reach.getInput(), 0.0F, mc.thePlayer);
        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && hit.entityHit == target;
    }

    /** Legal-reach gate only; aim/attack packet timing is intentionally left on the original in-tick path. */
    private boolean isWithinLegalReach(EntityLivingBase living) {
        return living != null && living.isEntityAlive() && attackDistanceTo(living) <= tickAttackReach + 1.0E-6D;
    }

    /** Eye-to-hitbox distance, without collision-border padding, used for the conservative legal-reach gate. */
    private double attackDistanceTo(Entity entity) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || entity == null) {
            return Double.MAX_VALUE;
        }
        Vec3 eyes = player.getPositionEyes(1.0F);
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double dx = eyes.xCoord - MathHelper.clamp_double(eyes.xCoord, box.minX, box.maxX);
        double dy = eyes.yCoord - MathHelper.clamp_double(eyes.yCoord, box.minY, box.maxY);
        double dz = eyes.zCoord - MathHelper.clamp_double(eyes.zCoord, box.minZ, box.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // ------------------------------------------------------------------ //
    // RotationUtil / RayCastUtil ports
    // ------------------------------------------------------------------ //

    private static float[] calculateFromEye(Vec3 to) {
        EntityPlayerSP player = mc.thePlayer;
        return calculate(new Vec3(player.posX, player.posY + player.getEyeHeight(), player.posZ), to);
    }

    private static float[] calculate(Vec3 from, Vec3 to) {
        double diffX = to.xCoord - from.xCoord;
        double diffY = to.yCoord - from.yCoord;
        double diffZ = to.zCoord - from.zCoord;
        double distance = Math.hypot(diffX, diffZ);
        float yaw = (float) (Math.atan2(diffZ, diffX) * 180.0D / Math.PI) - 90.0F;
        float pitch = (float) (-(Math.atan2(diffY, distance) * 180.0D / Math.PI));
        return new float[]{yaw, pitch};
    }

    /** RotationUtil.calculate(Entity). */
    private static float[] calculateEntity(Entity entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        EntityPlayerSP player = mc.thePlayer;
        double y = entity.posY + Math.max(0.0D, Math.min(player.posY - entity.posY + player.getEyeHeight(), (box.maxY - box.minY) * 0.9D));
        return calculateFromEye(new Vec3(entity.posX, y, entity.posZ));
    }

    /** RotationUtil.calculate(Entity, adaptive, range). */
    private float[] calculateAdaptive(Entity entity, boolean adaptive, double range) {
        float[] normal = calculateEntity(entity);
        MovingObjectPosition normalResult = rayCast(normal, range, 0.0F, mc.thePlayer);
        if (!adaptive || (normalResult != null && normalResult.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY)) {
            return normal;
        }
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double width = box.maxX - box.minX;
        double height = box.maxY - box.minY;
        double depth = box.maxZ - box.minZ;
        for (double yPercent = 1.0D; yPercent >= 0.0D; yPercent -= 0.25D + Math.random() * 0.1D) {
            for (double xPercent = 1.0D; xPercent >= -0.5D; xPercent -= 0.5D) {
                for (double zPercent = 1.0D; zPercent >= -0.5D; zPercent -= 0.5D) {
                    float[] probe = calculateFromEye(new Vec3(entity.posX + width * xPercent, entity.posY + height * yPercent,
                            entity.posZ + depth * zPercent));
                    MovingObjectPosition result = rayCast(probe, range, 0.0F, mc.thePlayer);
                    if (result != null && result.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
                        return probe;
                    }
                }
            }
        }
        return normal;
    }

    /** RayCastUtil.rayCast(rotation, range, expand, mc.thePlayer). */
    private static MovingObjectPosition rayCast(float[] rotation, double range, float expand, Entity entity) {
        float partialTicks = ((IMinecraft) mc).getTimer().renderPartialTicks;
        if (entity == null || mc.theWorld == null) {
            return null;
        }
        Vec3 eyes = entity.getPositionEyes(partialTicks);
        Vec3 look = RotationUtils.getVectorForRotation(rotation[0], rotation[1]);
        Vec3 end = eyes.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);
        MovingObjectPosition objectMouseOver = mc.theWorld.rayTraceBlocks(eyes, end, false, false, true);
        double d1 = range;
        if (objectMouseOver != null) {
            d1 = objectMouseOver.hitVec.distanceTo(eyes);
        }
        Entity pointedEntity = null;
        Vec3 hitVec = null;
        float f = 1.0F;
        List<Entity> list = mc.theWorld.getEntitiesInAABBexcluding(entity,
                entity.getEntityBoundingBox().addCoord(look.xCoord * range, look.yCoord * range, look.zCoord * range).expand(f, f, f),
                new Predicate<Entity>() {
                    @Override
                    public boolean apply(Entity candidate) {
                        return candidate != null && EntitySelectors.NOT_SPECTATING.apply(candidate) && candidate.canBeCollidedWith();
                    }
                });
        double d2 = d1;
        for (Entity candidate : list) {
            float f1 = candidate.getCollisionBorderSize() + expand;
            AxisAlignedBB box = candidate.getEntityBoundingBox().expand(f1, f1, f1);
            MovingObjectPosition intercept = box.calculateIntercept(eyes, end);
            if (box.isVecInside(eyes)) {
                if (d2 >= 0.0D) {
                    pointedEntity = candidate;
                    hitVec = intercept == null ? eyes : intercept.hitVec;
                    d2 = 0.0D;
                }
            } else if (intercept != null) {
                double d3 = eyes.distanceTo(intercept.hitVec);
                if (d3 < d2 || d2 == 0.0D) {
                    pointedEntity = candidate;
                    hitVec = intercept.hitVec;
                    d2 = d3;
                }
            }
        }
        if (pointedEntity != null && (d2 < d1 || objectMouseOver == null)) {
            objectMouseOver = new MovingObjectPosition(pointedEntity, hitVec);
        }
        return objectMouseOver;
    }

    // ------------------------------------------------------------------ //
    // Target ESP
    // ------------------------------------------------------------------ //

    void render(float partialTicks) {
        espAnim.setDirection(target != null);
        if (target != null) {
            espTarget = target;
        }
        if (espAnim.finishedBackwards()) {
            espTarget = null;
        }
        float flow = (float) espAnim.output();
        int rgb = espCustomColor.isToggled() ? (customColor.customColor() & 0xFFFFFF) : (Theme.scheme().primary & 0xFFFFFF);
        if (espTarget == null || mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (espBox.isToggled()) {
            drawBoundingBox(espTarget, rgb, flow);
        }
        if (espCircle.isToggled()) {
            drawCircle(espTarget, partialTicks, 0.75D, 0xFF000000 | rgb, flow);
        }
        if (espTracer.isToggled()) {
            float alpha = clamp01(flow);
            Render3D.tracer(espTarget, 4.0F, Math.round(alpha * 255.0F) << 24, partialTicks);
            Render3D.tracer(espTarget, 2.5F, (Math.round(alpha * 255.0F) << 24) | rgb, partialTicks);
        }
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    /** RenderUtil.renderBoundingBox + ESPUtil.getInterpolatedBoundingBox. */
    private void drawBoundingBox(EntityLivingBase entity, int rgb, float flow) {
        float partialTicks = ((IMinecraft) mc).getTimer().renderPartialTicks;
        net.minecraft.client.renderer.entity.RenderManager rm = mc.getRenderManager();
        double x = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks - rm.viewerPosX;
        double y = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks - rm.viewerPosY;
        double z = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks - rm.viewerPosZ;
        double halfWidth = entity.width / 1.5D;
        double top = entity.height + (entity.isSneaking() ? -0.3D : 0.18D);
        AxisAlignedBB box = new AxisAlignedBB(x - halfWidth, y, z - halfWidth, x + halfWidth, y + top, z + halfWidth).expand(0.15D, 0.15D, 0.15D);
        float red = ((rgb >> 16) & 0xFF) / 255.0F;
        float green = ((rgb >> 8) & 0xFF) / 255.0F;
        float blue = (rgb & 0xFF) / 255.0F;
        float alpha = clamp01(0.3F * flow);
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glEnable(GL11.GL_POLYGON_SMOOTH);
        GL11.glEnable(GL11.GL_POINT_SMOOTH);
        GL11.glLineWidth(3.0F);
        GL11.glColor4f(red, green, blue, alpha);
        drawCustomBoundingBox(box);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glLineWidth(1.0F);
        GL11.glDisable(GL11.GL_POINT_SMOOTH);
        GL11.glDisable(GL11.GL_POLYGON_SMOOTH);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    /** Tenacity's RenderGlobal.renderCustomBoundingBox(bb, true, true). */
    private static void drawCustomBoundingBox(AxisAlignedBB bb) {
        GL11.glBegin(GL11.GL_LINE_STRIP);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        GL11.glEnd();
        GL11.glBegin(GL11.GL_LINE_STRIP);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glEnd();
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glEnd();
        drawQuads(bb, false);
        drawQuads(bb, true);
    }

    private static void drawQuads(AxisAlignedBB bb, boolean reverse) {
        if (!reverse) {
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
            GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
            GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
            GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
            GL11.glEnd();
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
            GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
            GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
            GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
            GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
            GL11.glEnd();
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
            GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
            GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
            GL11.glEnd();
        }
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glEnd();
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        GL11.glEnd();
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glEnd();
    }

    /** RenderUtil.drawCircle: the animated two-strip ring under the target. */
    private void drawCircle(Entity entity, float partialTicks, double radius, int rgb, float flow) {
        long now = System.currentTimeMillis();
        circleTicks += 0.004D * (now - circleLastFrame);
        circleLastFrame = now;
        float red = ((rgb >> 16) & 0xFF) / 255.0F;
        float green = ((rgb >> 8) & 0xFF) / 255.0F;
        float blue = (rgb & 0xFF) / 255.0F;

        GL11.glPushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GlStateManager.disableCull();

        float partial = ((IMinecraft) mc).getTimer().renderPartialTicks;
        net.minecraft.client.renderer.entity.RenderManager rm = mc.getRenderManager();
        double x = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partial - rm.viewerPosX;
        double y = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partial - rm.viewerPosY + Math.sin(circleTicks) + 1.0D;
        double z = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partial - rm.viewerPosZ;

        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        for (float i = 0.0F; i < (Math.PI * 2); i += (Math.PI * 2) / 64.0F) {
            double vecX = x + radius * Math.cos(i);
            double vecZ = z + radius * Math.sin(i);
            GL11.glColor4f(red, green, blue, 0.0F);
            GL11.glVertex3d(vecX, y - Math.sin(circleTicks + 1.0D) / 2.7F, vecZ);
            GL11.glColor4f(red, green, blue, 0.52F * flow);
            GL11.glVertex3d(vecX, y, vecZ);
        }
        GL11.glEnd();

        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
        GL11.glLineWidth(1.5F);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glColor4f(red, green, blue, 0.5F * flow);
        for (int i = 0; i <= 180; ++i) {
            GL11.glVertex3d(x - Math.sin(i * (Math.PI * 2.0D) / 90.0D) * radius, y,
                    z + Math.cos(i * (Math.PI * 2.0D) / 90.0D) * radius);
        }
        GL11.glEnd();

        GL11.glShadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GL11.glPopMatrix();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Tenacity's DecelerateAnimation: reversible quadratic ease over a fixed duration. */
    private static final class FadeAnimation {
        private final long duration;
        private final double endPoint;
        private boolean forwards = true;
        private long timer = System.currentTimeMillis();

        FadeAnimation(long duration, double endPoint) {
            this.duration = duration;
            this.endPoint = endPoint;
        }

        private long elapsed() {
            return System.currentTimeMillis() - timer;
        }

        private boolean done() {
            return elapsed() > duration;
        }

        void setDirection(boolean forward) {
            if (this.forwards != forward) {
                this.forwards = forward;
                this.timer = System.currentTimeMillis() - (duration - Math.min(duration, elapsed()));
            }
        }

        boolean finishedBackwards() {
            return !forwards && done();
        }

        double output() {
            if (forwards) {
                return done() ? endPoint : equation(elapsed() / (double) duration) * endPoint;
            }
            return done() ? 0.0D : (1.0D - equation(elapsed() / (double) duration)) * endPoint;
        }

        private static double equation(double x) {
            return 1.0D - ((x - 1.0D) * (x - 1.0D));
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

    private SliderSetting modeAt(String name, int defaultIndex, String... options) {
        SliderSetting setting = new SliderSetting(name, "", "", defaultIndex, 0, options.length - 1, 1, options, null);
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

    private DescriptionSetting desc(String name) {
        DescriptionSetting setting = new DescriptionSetting(name);
        settings.add(setting);
        return setting;
    }
}
