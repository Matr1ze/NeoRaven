package xyz.daikirai.via.modern;

/** Tick-based wing and body pose from the official 26.3 client; rendering never changes motion. */
public final class ViaElytraAnimation {
    private float x, y, z, oldX, oldY, oldZ;
    private double motionX, motionZ, oldMotionX, oldMotionZ;
    private int flyingTicks;

    public void tick(boolean flying, boolean crouching, double vx, double vy, double vz) {
        oldX=x; oldY=y; oldZ=z;
        oldMotionX=motionX; oldMotionZ=motionZ;
        motionX=vx; motionZ=vz;
        flyingTicks=flying ? flyingTicks+1 : 0;
        float targetX=.2617994F, targetZ=-.2617994F, targetY=0F;
        if (flying) {
            float factor=1F;
            if (vy<0D) {
                double length=Math.sqrt(vx*vx+vy*vy+vz*vz);
                double normalizedY=length<1.0E-5D ? 0D : vy/length;
                factor=1F-(float)Math.pow(-normalizedY,1.5D);
            }
            targetX=lerp(factor,.2617994F,.34906584F);
            targetZ=lerp(factor,-.2617994F,-1.5707964F);
        } else if (crouching) {
            targetX=.6981317F; targetZ=-.7853982F; targetY=.08726646F;
        }
        x+=(targetX-x)*.3F;
        y+=(targetY-y)*.3F;
        z+=(targetZ-z)*.3F;
    }

    public float wingX(float partial) { return lerp(partial,oldX,x); }
    public float wingY(float partial) { return lerp(partial,oldY,y); }
    public float wingZ(float partial) { return lerp(partial,oldZ,z); }

    public float bodyPitch(float pitch,float partial) {
        float time=(float)flyingTicks+partial;
        return Math.min(1F,time*time/100F)*(-90F-pitch);
    }

    /** AvatarRenderer aligns the body with interpolated velocity when turning during a glide. */
    public float bodyYaw(ViaElytraPhysics.Vector look,float partial) {
        double vx=oldMotionX+(motionX-oldMotionX)*(double)partial;
        double vz=oldMotionZ+(motionZ-oldMotionZ)*(double)partial;
        double movement=vx*vx+vz*vz, direction=look.x*look.x+look.z*look.z;
        if (movement<=(double)1.0E-5F || direction<=(double)1.0E-5F) return 0F;
        double movementLength=Math.sqrt(movement), directionLength=Math.sqrt(direction);
        double dot=(vx/movementLength)*(look.x/directionLength)+(vz/movementLength)*(look.z/directionLength);
        return (float)(Math.signum(vx*look.z-vz*look.x)*Math.acos(Math.min(1D,Math.abs(dot))));
    }

    public static float lerp(float fraction,float start,float end) { return start+fraction*(end-start); }
}
