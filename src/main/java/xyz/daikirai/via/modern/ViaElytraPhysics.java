package xyz.daikirai.via.modern;

/** Vanilla fall-flying integration; modern branch verified against the bundled official 26.3 client. */
public final class ViaElytraPhysics {
    private static final float[] SIN = new float[65536];
    static { for (int i=0;i<SIN.length;i++) SIN[i]=(float)Math.sin((double)i/10430.378350470453D); }
    private ViaElytraPhysics() { }
    public static float sin(double value) { return SIN[(int)((long)(value*10430.378350470453D)&65535L)]; }
    public static float cos(double value) { return SIN[(int)((long)(value*10430.378350470453D+16384D)&65535L)]; }
    public static double square(double value) { return value*value; }
    public static Vector look(float pitch,float yaw) {
        float p=pitch*.017453292F, y=-yaw*.017453292F;
        float cy=cos((double)y), sy=sin((double)y), cp=cos((double)p), sp=sin((double)p);
        return new Vector((double)(sy*cp),(double)-sp,(double)(cy*cp));
    }
    public static Vector movement(Vector motion,Vector look,float pitch,double gravity) {
        float radians=pitch*.017453292F;
        double direction=Math.sqrt(look.x*look.x+look.z*look.z), speed=motion.horizontalDistance();
        double lift=square(Math.cos((double)radians));
        motion=motion.add(0D,gravity*(-1D+lift*.75D),0D);
        if (motion.y<0D && direction>0D) {
            double falling=motion.y*-.1D*lift;
            motion=motion.add(look.x*falling/direction,falling,look.z*falling/direction);
        }
        if (radians<0F && direction>0D) {
            double climb=speed*(double)-sin((double)radians)*.04D;
            motion=motion.add(-look.x*climb/direction,climb*3.2D,-look.z*climb/direction);
        }
        if (direction>0D) motion=motion.add((look.x/direction*speed-motion.x)*.1D,0D,(look.z/direction*speed-motion.z)*.1D);
        return motion.multiply((double).99F,(double).98F,(double).99F);
    }
    public static final class Vector {
        public final double x,y,z;
        public Vector(double x,double y,double z) { this.x=x;this.y=y;this.z=z; }
        public Vector add(double x,double y,double z) { return new Vector(this.x+x,this.y+y,this.z+z); }
        public Vector multiply(double x,double y,double z) { return new Vector(this.x*x,this.y*y,this.z*z); }
        public double horizontalDistance() { return Math.sqrt(x*x+z*z); }
    }
}
