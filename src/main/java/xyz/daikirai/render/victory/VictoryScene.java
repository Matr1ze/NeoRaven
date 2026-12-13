package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

import static java.lang.Math.*;
import static xyz.daikirai.render.WorldRenderState.color;

public final class VictoryScene {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final double BEAT = 60.0 / 95;
    static final double DURATION = 19;
    private static final double RADIUS = 5.2;
    private static final double BOTTOM = 1.82;
    private static final double ENTRY_RADIUS = 1.35;
    private static final long ENTRY_DELAY = 850_000_000L;
    private static final int SECTORS = 128;
    private static final double[] COS = new double[SECTORS + 1];
    private static final double[] SIN = new double[SECTORS + 1];
    static {
        for (int i = 0; i <= SECTORS; i++) {
            COS[i] = cos(2 * PI * i / SECTORS);
            SIN[i] = sin(2 * PI * i / SECTORS);
        }
    }

    private Vec3 origin;
    private final ResourceLocation skin;
    private final KneelingPlayer player;
    private final long start;
    private Vec3 startingPosition;
    private Vec3 entry;
    private long enteredAt;
    private Vec3 departure;
    private float departureYaw;
    private EclipseSky eclipse;

    public VictoryScene(Vec3 origin, ResourceLocation skin, boolean slim, long start) {
        this.origin = origin;
        this.skin = skin;
        this.start = start;
        startingPosition = MC.thePlayer.getPositionVector();
        player = new KneelingPlayer(slim, toDegrees(atan2(MC.thePlayer.posX - origin.xCoord,
                MC.thePlayer.posZ - origin.zCoord)) - 130);
    }

    public void dispose() {
        if (eclipse != null) eclipse.dispose();
    }

    void prepareTransfer() {
        if (departure != null || MC.thePlayer == null) return;
        departure = MC.thePlayer.getPositionVector();
        departureYaw = MC.thePlayer.rotationYaw;
    }

    // Join, respawn and position correction may all arrive in one tick. Keep one camera
    // transform for the whole change, so teleporting alone cannot walk through the orb.
    public void resumeAfterTransfer() {
        if (departure == null) return;
        float turn = MC.thePlayer.rotationYaw - departureYaw;
        origin = moveAnchor(origin, turn);
        startingPosition = moveAnchor(startingPosition, turn);
        if (entry != null) entry = moveAnchor(entry, turn);
        if (eclipse != null) eclipse.move(entry, turn);
        departure = null;
    }

    private Vec3 moveAnchor(Vec3 point, float turn) {
        Vec3 offset = point.subtract(departure).rotateYaw((float) -toRadians(turn));
        return MC.thePlayer.getPositionVector().add(offset);
    }

    public boolean finished(long now) {
        if (eclipse != null) return eclipse.finished(now);
        return entry == null && (now - start) * 1e-9 >= DURATION;
    }

    public boolean checkEntry(long now) {
        if (eclipse != null || now - start < 1_650_000_000L || finished(now)) return false;
        // Commit on crossing the core. A sprint through it should work without standing still.
        if (entry != null) {
            if (now - enteredAt < ENTRY_DELAY) return false;
            eclipse = new EclipseSky(now, MC.thePlayer.rotationYaw, entry);
            return true;
        }
        Vec3 feet = MC.thePlayer.getPositionVector();
        if (feet.squareDistanceTo(startingPosition) < .09) return false;
        // The sphere hangs just above a standing player's eyes. Allow walking under its lower cap.
        double dx = feet.xCoord - origin.xCoord, dz = feet.zCoord - origin.zCoord;
        double dy = feet.yCoord + MC.thePlayer.getEyeHeight() - origin.yCoord - BOTTOM - RADIUS;
        double entryRadius = RADIUS + .5;
        double horizontal = dx * dx + dz * dz;
        if (horizontal > ENTRY_RADIUS * ENTRY_RADIUS || horizontal + dy * dy > entryRadius * entryRadius) return false;
        enteredAt = now;
        entry = feet;
        return false;
    }

    public void render(long now, boolean showGiant) {
        if (eclipse != null) {
            eclipse.render(now, showGiant);
            return;
        }
        double time = (now - start) * 1e-9;
        if (time < 0 || time >= DURATION) return;
        double fade = 1 - smooth(18.70, DURATION, time);
        double strike = smooth(.91, 1.01, time) * (1 - smooth(1.07, 1.39, time));
        double lift = smooth(.82, 1.52, time);
        double radius = RADIUS * (.72 + .28 * smooth(0, .35, time));
        double height = radius + BOTTOM + .9 * (1 - smooth(0, .32, time));
        RenderManager camera = MC.getRenderManager();
        double x = origin.xCoord - camera.viewerPosX;
        double y = origin.yCoord - camera.viewerPosY;
        double z = origin.zCoord - camera.viewerPosZ;
        double vertical = y + height - MC.getRenderViewEntity().getEyeHeight();
        double distance = sqrt(x * x + z * z + vertical * vertical);
        TextureManager textures = MC.getTextureManager();
        ITextureObject texture = textures.getTexture(skin);
        if (texture == null) {
            textures.bindTexture(skin);
            texture = textures.getTexture(skin);
        }
        try (WorldRenderState ignored = new WorldRenderState(false)) {
            GL11.glTranslated(x, y, z);
            if (texture != null) player.render(texture.getGlTextureId(), lift, strike, fade);
            GL11.glTranslated(0, height, 0);
            GL11.glRotated(toDegrees(atan2(-x, -z)), 0, 1, 0);
            GL11.glPushMatrix();
            GL11.glRotated(toDegrees(atan2(vertical, hypot(x, z))), 1, 0, 0);
            GL11.glScaled(radius, radius, radius);
            double visibility = smooth(.95, 1.12, distance / radius) * smooth(0, .13, time) * fade;
            if (visibility > 0) orb(time, radius / distance, visibility, strike);
            GL11.glPopMatrix();
            if (strike > 0) Lightning.strike(time, height, strike);
        }
    }

    private static void orb(double time, double tangent, double alpha, double strike) {
        // Place the lattice on a plane through the core, scaled to the sphere's apparent radius.
        double projected = 1 / sqrt(max(.16, 1 - tangent * tangent));
        double beats = (time - 1.645) / BEAT;
        double phase = beats - floor(beats);
        double crescendo = smooth(3.8, 6.25, time);
        double pulse = beats < 0 ? 0 : exp(-phase * 5);
        double power = .12 * strike + .18 * pulse + crescendo * (.18 + .09 * cos(phase * 4 * PI));
        sphere(tangent, alpha, power);
        GL11.glScaled(projected, projected, projected);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        if (time > 1.24) {
            double reveal = smooth(1.24, 1.76, time);
            lattice(time, alpha * reveal);
            if (beats >= 0) Lightning.burst(beats, crescendo, alpha);
            double scale = (.201 + .047 * pulse + .046 * crescendo) * reveal;
            GL11.glScaled(scale, scale, scale);
            GL11.glRotated(-10 + 6 * sin(time * 1.2), 0, 0, 1);
            GL11.glRotated((time - 1.78) * 57, 0, 1, 0);
            TrophyMark.draw(alpha * reveal, pulse);
        }
    }

    // Rings from the visible pole to the tangent circle give the limb a soft falloff even up close.
    private static void sphere(double tangent, double alpha, double power) {
        double limit = acos(min(1, tangent));
        for (int ring = 0; ring < 24; ring++) {
            double a = limit * ring / 24, b = limit * (ring + 1) / 24;
            double ra = sin(a), rb = sin(b), za = cos(a), zb = cos(b);
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= SECTORS; i++) {
                shade(ring, alpha, power);
                GL11.glVertex3d(ra * COS[i], ra * SIN[i], za);
                shade(ring + 1, alpha, power);
                GL11.glVertex3d(rb * COS[i], rb * SIN[i], zb);
            }
            GL11.glEnd();
        }
    }

    private static void shade(int ring, double alpha, double power) {
        double rim = smooth(18, 24, ring);
        int base = WorldRenderState.mix(0x040307, 0x18141d, smooth(7, 22, ring));
        color(WorldRenderState.mix(base, 0xb88e32, power * (.86 - .50 * rim)),
                alpha * (.92 - .13 * rim - .79 * smooth(20, 24, ring)));
    }

    private static void lattice(double time, double alpha) {
        GL11.glPushMatrix();
        GL11.glRotated(time * 2.5, 0, 0, 1);
        GL11.glLineWidth(1);
        GL11.glBegin(GL11.GL_LINES);
        for (int i = 0; i < 16; i++) {
            double a = i * PI / 8, b = a + PI / 8;
            double r = .73 + .045 * sin(5 * a + time * .7);
            double next = .73 + .045 * sin(5 * b + time * .7);
            double tip = a + .14 + .05 * cos(3 * a);
            color(0xc4463c, alpha * (.28 + .12 * cos(3 * a + time)));
            point(a, r);
            point(b, next);
            point(a, r);
            point(tip, .94);
            point(tip, .94);
            point(b, next);
            point(a, r);
            color(0x923030, alpha * .05);
            point(a + .21, .55);
        }
        GL11.glEnd();
        GL11.glPopMatrix();
    }

    private static void point(double angle, double radius) {
        GL11.glVertex2d(cos(angle) * radius, sin(angle) * radius);
    }

    static double smooth(double from, double to, double time) {
        double t = max(0, min(1, (time - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }
}
