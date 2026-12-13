package xyz.daikirai.via.modern;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/** Main-thread visual state only: never changes the player's movement, size, or camera position. */
public final class ViaSwimmingVisuals {
    private static final Map<Integer, Boolean> FLAGS = new HashMap<Integer, Boolean>();
    private static final Map<Integer, ViaSwimmingAnimation> ANIMATIONS = new HashMap<Integer, ViaSwimmingAnimation>();
    private static Object world, session;
    private ViaSwimmingVisuals() { }

    private static boolean prepare() {
        Minecraft minecraft = Minecraft.getMinecraft();
        Object connection = ViaOffhandBridge.sessionIdentity();
        if (world != minecraft.theWorld || session != connection) {
            clear(); world = minecraft.theWorld; session = connection;
        }
        return connection != null && world != null && ViaClient.usesModernTerrainPhysics();
    }
    public static void clear() { FLAGS.clear(); ANIMATIONS.clear(); world = null; session = null; }
    public static void remove(int entity) { FLAGS.remove(entity); ANIMATIONS.remove(entity); }
    public static void flags(int entity, int flags) {
        if (prepare()) FLAGS.put(entity, (flags & 16) != 0);
    }
    public static boolean swimmingPose(EntityPlayer player) {
        if (player == null || !prepare() || player.worldObj != world
                || player.isDead || player.isPlayerSleeping() || ViaElytraState.flying(player)) return false;
        if (player == Minecraft.getMinecraft().thePlayer) {
            if (!(player instanceof ViaModernSwimmingAccess)) return false;
            ViaModernSwimmingAccess.State state = ((ViaModernSwimmingAccess)player).boop$swimmingState();
            return state.managed && (state.pose == ViaModernSwimmingState.SWIMMING
                    || state.pose == ViaModernSwimmingState.FALL_FLYING);
        }
        return Boolean.TRUE.equals(FLAGS.get(player.getEntityId()));
    }
    public static void tick(EntityLivingBase entity) {
        if (!(entity instanceof EntityPlayer) || !prepare() || entity.worldObj != world) return;
        EntityPlayer player = (EntityPlayer)entity;
        ViaSwimmingAnimation animation = ANIMATIONS.get(player.getEntityId());
        if (animation == null) { animation = new ViaSwimmingAnimation(); ANIMATIONS.put(player.getEntityId(), animation); }
        animation.tick(swimmingPose(player));
    }
    public static float amount(EntityPlayer player, float partial) {
        if (player == null || !prepare() || player.worldObj != world) return 0F;
        ViaSwimmingAnimation animation = ANIMATIONS.get(player.getEntityId());
        return animation == null ? 0F : animation.amount(partial);
    }
    public static void pose(ModelBiped model, EntityPlayer player, float walk, float age) {
        float partial = Math.max(0F, Math.min(1F, age - (float)player.ticksExisted));
        float amount = amount(player, partial);
        if (amount <= 0F) return;
        ViaSwimmingAnimation.Pose pose = new ViaSwimmingAnimation.Pose();
        read(pose.head, model.bipedHead); read(pose.rightArm, model.bipedRightArm);
        read(pose.leftArm, model.bipedLeftArm); read(pose.rightLeg, model.bipedRightLeg);
        read(pose.leftLeg, model.bipedLeftLeg);
        boolean rightBusy = player.getSwingProgress(partial) > 0F
                || ViaModernItemUsePhysics.isSpear(player.getHeldItem());
        boolean leftBusy = ViaOffhandState.swingProgress(player, partial) > 0F
                || ViaModernItemUsePhysics.isSpear(ViaOffhandState.get(player));
        ViaSwimmingAnimation.pose(pose, walk, amount, ViaElytraState.flying(player),
                player.isUsingItem() || ViaOffhandState.using(player), rightBusy, leftBusy);
        write(model.bipedHead, pose.head); write(model.bipedHeadwear, pose.head);
        write(model.bipedRightArm, pose.rightArm); write(model.bipedLeftArm, pose.leftArm);
        write(model.bipedRightLeg, pose.rightLeg); write(model.bipedLeftLeg, pose.leftLeg);
    }
    private static void read(ViaSwimmingAnimation.Part destination, ModelRenderer source) {
        destination.xRot = source.rotateAngleX; destination.yRot = source.rotateAngleY; destination.zRot = source.rotateAngleZ;
    }
    private static void write(ModelRenderer destination, ViaSwimmingAnimation.Part source) {
        destination.rotateAngleX = source.xRot; destination.rotateAngleY = source.yRot; destination.rotateAngleZ = source.zRot;
    }
}
