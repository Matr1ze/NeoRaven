package xyz.daikirai.via.modern;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

/** The representable 26.3 swimming/pose branches for the local native player only. */
public final class ViaModernSwimmingState {
    public static final int STANDING = 0, CROUCHING = 1, SWIMMING = 2, FALL_FLYING = 3;
    private ViaModernSwimmingState() { }

    private static ViaModernSwimmingAccess.State state(EntityPlayer player) {
        return player instanceof ViaModernSwimmingAccess ? ((ViaModernSwimmingAccess)player).boop$swimmingState() : null;
    }

    private static boolean enabled(EntityPlayer player) {
        return ViaHooks.nativeModernTerrainPhysics(player) && !player.isPlayerSleeping() && !player.isDead;
    }

    private static boolean prepare(EntityPlayer player, ViaModernSwimmingAccess.State state) {
        if (state == null) return false;
        if (!enabled(player)) { clear(player,state); return false; }
        if (state.world != player.worldObj) { clear(player,state); state.world=player.worldObj; }
        if (!state.managed) {
            state.nativeWidth=player.width; state.nativeHeight=player.height;
            state.managed=true; state.pose=STANDING;
        }
        return true;
    }

    private static void clear(EntityPlayer player, ViaModernSwimmingAccess.State state) {
        if (state.managed && player.height==height(state.pose) && player.width==.6F)
            resize(player,state.nativeWidth,state.nativeHeight);
        state.world=null; state.managed=false; state.swimming=false;
        state.eyeInWater=false; state.underwater=false; state.slowInput=false; state.pose=STANDING;
    }

    /** Player.tick updates wasUnderwater from the preceding fluid tracker before Entity.baseTick. */
    public static void beginTick(EntityPlayer player) {
        ViaModernSwimmingAccess.State state=state(player);
        if (prepare(player,state)) state.underwater=state.eyeInWater;
    }

    /** Entity.baseTick scans fluids, then updates swimming before the current movement input. */
    public static void afterWaterUpdate(EntityPlayer player) {
        ViaModernSwimmingAccess.State state=state(player);
        if (!prepare(player,state)) return;
        state.eyeInWater=ViaModernWaterState.eyeInWater(player);
        state.swimming=nextSwimming(state.swimming,player.isSprinting(),player.isInWater(),state.underwater,
                ViaModernWaterState.waterAt(player.worldObj,new BlockPos(player.posX,player.posY,player.posZ)));
    }

    public static boolean nextSwimming(boolean swimming,boolean sprinting,boolean water,boolean underwater,boolean waterAtFeet) {
        return sprinting && (swimming ? water : underwater && waterAtFeet);
    }

    /** LocalPlayer computes crouching before polling the next keyboard state. */
    public static void prepareInput(EntityPlayerSP player) {
        ViaModernSwimmingAccess.State state=state(player);
        if (!prepare(player,state)) return;
        boolean crouching=!state.swimming && !ViaElytraState.flying(player) && fits(player,CROUCHING)
                && (player.movementInput.sneak || !fits(player,STANDING));
        state.slowInput=crouching || state.pose==SWIMMING && !player.isInWater();
    }

    /** Null retains the existing native/version fallback in ViaHooks. */
    public static Boolean slowInput(EntityPlayer player) {
        ViaModernSwimmingAccess.State state=state(player);
        return state!=null && state.managed && enabled(player) ? state.slowInput : null;
    }

    public static boolean swimming(EntityPlayer player) {
        ViaModernSwimmingAccess.State state=state(player);
        return state!=null && state.managed && enabled(player) && state.swimming;
    }

    public static boolean allowSprintStart(EntityPlayerSP player) {
        ViaModernSwimmingAccess.State state=state(player);
        return state==null || !state.managed || !enabled(player) || !player.isInWater() || state.underwater;
    }

    /** Only the legacy double-tap branch's ground prerequisite changes in submerged modern water. */
    public static boolean doubleTapGround(EntityPlayerSP player) {
        ViaModernSwimmingAccess.State state=state(player);
        return player.onGround || state!=null && state.managed && enabled(player) && player.isInWater() && state.underwater;
    }

    public static boolean shouldStopSwimSprinting(EntityPlayerSP player) {
        return player.isPotionActive(Potion.blindness)
                || !(player.getFoodStats().getFoodLevel()>6 || player.capabilities.allowFlying)
                || !player.isInWater()
                || !(player.movementInput.moveForward>1.0E-5F || player.onGround || player.movementInput.sneak);
    }

    /** Player.travel's complete swimming steering condition, before LivingEntity.travel. */
    public static void beforeTravel(EntityPlayer player,boolean jumping) {
        if (!swimming(player)) return;
        double lookY=lookY(player.rotationPitch);
        boolean fluidAbove=ViaModernWaterState.fluidAt(player.worldObj,new BlockPos(player.posX,player.posY+1D-.1D,player.posZ));
        player.motionY=steerY(player.motionY,lookY,jumping,fluidAbove);
    }

    public static double steerY(double y,double lookY,boolean jumping,boolean fluidAbove) {
        if (lookY>0D && !jumping && !fluidAbove) return y;
        return y+(lookY-y)*(lookY<-.2D ? .085D : .06D);
    }

    /** 26.3 Mth.sin takes double input and truncates through long, unlike native float MathHelper. */
    public static double lookY(float pitch) {
        float radians=pitch*.017453292F;
        int index=(int)((long)((double)radians*10430.378350470453D)&65535L);
        return (double)-(float)Math.sin((double)index/10430.378350470453D);
    }

    /** Player.tick finishes with pose fitting; keep crawling when a shore roof blocks standing. */
    public static void endTick(EntityPlayer player) {
        ViaModernSwimmingAccess.State state=state(player);
        if (!prepare(player,state) || !fits(player,SWIMMING)) return;
        boolean elytra=ViaElytraState.flying(player);
        int desired=elytra ? FALL_FLYING : state.swimming ? SWIMMING : player.isSneaking() ? CROUCHING : STANDING;
        state.pose=elytra || fits(player,desired) ? desired : fits(player,CROUCHING) ? CROUCHING : SWIMMING;
        resize(player,.6F,height(state.pose));
    }

    public static int choosePose(int desired,boolean desiredFits,boolean crouchingFits) {
        return desiredFits ? desired : crouchingFits ? CROUCHING : SWIMMING;
    }

    public static float height(int pose) { return pose==SWIMMING || pose==FALL_FLYING ? .6F : pose==CROUCHING ? 1.5F : 1.8F; }
    public static float poseEyeHeight(int pose) { return pose==SWIMMING || pose==FALL_FLYING ? .4F : pose==CROUCHING ? 1.27F : 1.62F; }

    public static float eyeHeight(EntityPlayer player) {
        ViaModernSwimmingAccess.State state=state(player);
        return state!=null && state.managed && enabled(player) ? poseEyeHeight(state.pose) : Float.NaN;
    }

    public static boolean fits(EntityPlayer player,int pose) {
        double half=(double).6F/2D;
        AxisAlignedBB box=new AxisAlignedBB(player.posX-half,player.posY,player.posZ-half,
                player.posX+half,player.posY+(double)height(pose),player.posZ+half).contract(1.0E-7D,1.0E-7D,1.0E-7D);
        return player.worldObj.getCollidingBoundingBoxes(player,box).isEmpty();
    }

    private static void resize(EntityPlayer player,float width,float height) {
        if (player.width==width && player.height==height) return;
        player.width=width; player.height=height;
        double half=(double)width/2D;
        player.setEntityBoundingBox(new AxisAlignedBB(player.posX-half,player.posY,player.posZ-half,
                player.posX+half,player.posY+(double)height,player.posZ+half));
    }
}
