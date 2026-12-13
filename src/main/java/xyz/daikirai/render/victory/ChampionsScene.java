package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import xyz.daikirai.render.WorldRenderState;

import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;
import static xyz.daikirai.render.WorldRenderState.color;
import static xyz.daikirai.render.victory.VictoryScene.smooth;

/** The stage clock continues while each entry or exit crossfades the score. */
public final class ChampionsScene {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final ResourceLocation BURST = new ResourceLocation("clickgui", "champions_burst");
    private static final ResourceLocation INTRO = new ResourceLocation("clickgui", "champions_intro");
    private static final ResourceLocation CENTER = new ResourceLocation("clickgui", "champions_center");
    private static final double INTRO_DURATION = 21;
    private static final double CENTER_DURATION = 14;
    private static final double IMPACT = 1.16;
    private static final double CUP_Y = 3.78;
    private static final double ENTRY_RADIUS = 1.45;
    private static final double EXIT_RADIUS = 2.45;
    private static final double EXTENDED_DURATION = 43;
    private final long start;
    private final Vec3 origin;
    private final Vec3 startingPosition;
    private final ChampionsSky sky = new ChampionsSky();
    private final ResourceLocation victimSkin;
    private final ResourceLocation winnerSkin;
    private final VictoryPlayer player;
    private final double heading;
    private ISound sound;
    private VictoryPlayback.Track music;
    private boolean inside;
    private long transitionStart;
    private double transitionFrom;
    private double duration = INTRO_DURATION;

    public ChampionsScene(Vec3 origin, ResourceLocation skin, boolean slim, long start) {
        this.start = start;
        startingPosition = MC.thePlayer.getPositionVector();
        // A mid-jump elimination should still place the disc on the block surface.
        MovingObjectPosition ground = MC.theWorld.rayTraceBlocks(origin.addVector(0, .15, 0),
                origin.addVector(0, -4, 0), false, true, false);
        this.origin = ground == null ? origin : ground.hitVec;
        victimSkin = skin;
        winnerSkin = MC.thePlayer.getLocationSkin();
        heading = toDegrees(atan2(MC.thePlayer.posX - origin.xCoord, MC.thePlayer.posZ - origin.zCoord));
        player = new VictoryPlayer(slim, heading + 28);
        playMusic(start);
    }

    private void playMusic(long now) {
        if (music != null) music.fadeOut(now);
        double remaining = duration - (now - start) * 1e-9;
        double length = min(remaining, inside ? CENTER_DURATION : INTRO_DURATION);
        music = new VictoryPlayback.Track(inside ? CENTER : INTRO, now, length);
        MC.getSoundHandler().playSound(music);
    }

    public boolean finished(long now) {
        return (now - start) * 1e-9 >= duration;
    }

    public void updateEntry(long now, Vec3 feet) {
        double time = (now - start) * 1e-9;
        if (time < IMPACT + .55 || time >= duration - .85) return;
        double distance = hypot(feet.xCoord - origin.xCoord, feet.zCoord - origin.zCoord);
        double height = abs(feet.yCoord - origin.yCoord);
        // Separate thresholds keep the transition stable when strafing along the edge.
        if (inside) {
            if (distance < EXIT_RADIUS && height < 2.8) return;
        } else if (distance > ENTRY_RADIUS || height > 1.9
                || (transitionStart == 0 && feet.squareDistanceTo(startingPosition) < .04)) {
            return;
        }
        transitionFrom = progress(now);
        transitionStart = now;
        inside = !inside;
        if (inside) duration = EXTENDED_DURATION;
        playMusic(now);
    }

    private double progress(long now) {
        if (transitionStart == 0) return 0;
        double elapsed = (now - transitionStart) * 1e-9;
        return inside ? min(1, transitionFrom + elapsed / .89) : max(0, transitionFrom - elapsed / .64);
    }

    public boolean replacesClouds(long now) {
        return progress(now) > .38 && (now - start) * 1e-9 < duration - .33;
    }

    public void dispose() {
        music.fadeOut(System.nanoTime());
        if (sound != null) MC.getSoundHandler().stopSound(sound);
    }

    private static int texture(ResourceLocation skin) {
        TextureManager manager = MC.getTextureManager();
        ITextureObject object = manager.getTexture(skin);
        if (object == null) {
            manager.bindTexture(skin);
            object = manager.getTexture(skin);
        }
        return object == null ? 0 : object.getGlTextureId();
    }

    public void render(long now) {
        double time = (now - start) * 1e-9;
        if (time < 0 || finished(now)) return;
        double age = time - IMPACT;
        // The transient follows 265 ms of rising air in the sample.
        if (sound == null && age >= -.265 && age < .2) {
            sound = new PositionedSound(BURST) {
                { attenuationType = AttenuationType.NONE; }
            };
            MC.getSoundHandler().playSound(sound);
        }
        double fade = 1 - smooth(duration - .85, duration, time);
        double entry = progress(now);
        double vanish = smooth(0, .21, entry);
        double lights = smooth(.64, 1, entry);
        double lift = smooth(.02, .52, time);
        double flash = smooth(-.05, .03, age) * (1 - smooth(.07, .48, age));
        double gold = smooth(-.035, .07, age);
        double floatY = lift * (.66 + .055 * sin(2.6 * time));
        RenderManager camera = MC.getRenderManager();
        double x = origin.xCoord - camera.viewerPosX;
        double y = origin.yCoord - camera.viewerPosY;
        double z = origin.zCoord - camera.viewerPosZ;
        int victim = vanish < 1 ? texture(victimSkin) : 0;
        int winner = texture(winnerSkin);
        try (WorldRenderState ignored = new WorldRenderState(false)) {
            glDepthFunc(GL_LEQUAL);
            if (entry > 0) sky.render(time, entry, fade);
            vignette(time, gold, flash);
            glTranslated(x, y, z);
            if (entry < 1) ChampionsStage.dome(time, gold, fade * (1 - entry));
            if (age > 0) ChampionsStage.floor(age, heading, fade);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glPushMatrix();
            glTranslated(0, floatY, 0);
            double visibility = smooth(.43, 1.02, hypot(x, z));
            if (victim != 0 && visibility > 0) {
                player.render(victim, lift, gold, fade * visibility * (1 - vanish), true);
            }
            glPopMatrix();

            double yaw = toDegrees(atan2(-x, -z));
            double pitch = toDegrees(atan2(y + CUP_Y - MC.getRenderViewEntity().getEyeHeight(), hypot(x, z)));
            glTranslated(0, CUP_Y, 0);
            if (age > 0) ChampionsStage.screens(age, heading, winner, fade, lights);
            double reveal = smooth(.07, .35, time);
            double size = reveal * (.69 + .31 * smooth(-.31, 0, age) + .28 * smooth(.09, .48, age));
            if (size > 0) {
                if (vanish < 1) beam(time, gold, fade * reveal * (1 - vanish));
                if (age < 0 || age > .09) {
                    double rebuild = age < 0 ? 1 : smooth(.09, .39, age);
                    cup(time, age, size * rebuild, fade * reveal, vanish);
                }
            }
            if (age > .5) {
                double grow = smooth(.5, .89, age);
                glPushMatrix();
                glTranslated(0, 3.5 + 2.22 * grow + .07 * sin(time * 2), 0);
                glRotated(heading + 36 * (age - .9), 0, 1, 0);
                glScaled(1.17 * grow, 1.17 * grow, 1.17 * grow);
                TrophyMark.draw(fade * grow * (.39 + .61 * (1 - smooth(.9, 1.2, age))), .65, true);
                glPopMatrix();
            }
            glRotated(yaw, 0, 1, 0);
            glRotated(pitch, 1, 0, 0);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE);
            double bloom = fade * (1 - .77 * vanish);
            glow(1.56 * size, 0xffa211, (.19 + .22 * gold + .26 * flash) * bloom);
            glow(.55 * size, 0xffdc66, (.37 + .12 * sin(time * 3)) * bloom);
            if (age >= 0 && age < 1.32) burst(age, flash);
        }
    }

    private static void vignette(double time, double gold, double flash) {
        if (gold == 1 && flash == 0) return;
        glMatrixMode(GL_PROJECTION);
        glPushMatrix();
        glLoadIdentity();
        glMatrixMode(GL_MODELVIEW);
        glPushMatrix();
        glLoadIdentity();
        glDisable(GL_DEPTH_TEST);
        double violet = (1 - gold) * (.38 + .55 * exp(-time * 5));
        glBegin(GL_TRIANGLE_FAN);
        color(0x320561, violet * .12);
        glVertex2d(0, 0);
        for (int i = 0; i <= 48; i++) {
            double angle = i * PI / 24;
            color(0x44036b, violet);
            glVertex2d(1.45 * cos(angle), 1.45 * sin(angle));
        }
        glEnd();
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        glow(1.85, 0xff6e12, flash * .2);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glEnable(GL_DEPTH_TEST);
        glPopMatrix();
        glMatrixMode(GL_PROJECTION);
        glPopMatrix();
        glMatrixMode(GL_MODELVIEW);
    }

    private static void glow(double radius, int rgb, double alpha) {
        glBegin(GL_TRIANGLE_FAN);
        color(rgb, alpha);
        glVertex2d(0, 0);
        color(rgb, 0);
        for (int i = 0; i <= 48; i++) glVertex2d(radius * cos(i * PI / 24), radius * sin(i * PI / 24));
        glEnd();
    }

    private static void beam(double time, double gold, double alpha) {
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        int tint = WorldRenderState.mix(0xb740ff, 0xffad36, gold);
        glBegin(GL_TRIANGLES);
        for (int i = 0; i < 36; i++) {
            double a = i * PI / 18 + .27 * time;
            double reach = 1.5 + .34 * sin(i * 41 + time);
            color(tint, alpha * (.17 + .09 * sin(17 * i + 3 * time)));
            glVertex3d(0, .12, 0);
            color(tint, 0);
            glVertex3d(reach * cos(a), -CUP_Y, reach * sin(a));
            glVertex3d(reach * cos(a + .29), -CUP_Y, reach * sin(a + .29));
        }
        glEnd();
    }

    // Two flared, twisted gold shells. The narrow ends meet at the spinning centre.
    private static void cup(double time, double age, double size, double alpha, double entry) {
        glPushMatrix();
        glScaled(size, size, size);
        glRotated(22 * sin(7 * time) * (1 - smooth(0, .43, age)) + 9, 0, 0, 1);
        glRotated(90 * time + 510 * smooth(-.72, .12, age), 0, 1, 0);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(true);
        for (int side = -1; side <= 1; side += 2) {
            glBegin(GL_QUAD_STRIP);
            for (int i = 0; i <= 20; i++) {
                double a = i * PI / 10;
                double light = pow(.5 + .5 * cos(4 * a + 5 * time), 3);
                color(WorldRenderState.mix(0x8c480c, 0xfffdb3, light), alpha);
                glVertex3d(.36 * cos(a), side * .49, .36 * sin(a));
                color(0xffd054, alpha);
                glVertex3d(.068 * cos(a + side), 0, .068 * sin(a + side));
            }
            glEnd();
        }
        if (entry > 0) {
            color(0x230b03, entry * alpha);
            glBegin(GL_TRIANGLE_FAN);
            glVertex3d(0, -.49, 0);
            for (int i = 0; i <= 20; i++) {
                glVertex3d(.36 * cos(i * PI / 10), -.49, .36 * sin(i * PI / 10));
            }
            glEnd();
        }
        glDepthMask(false);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        if (entry > 0) {
            glBegin(GL_QUAD_STRIP);
            for (int i = 0; i <= 40; i++) {
                double angle = i * PI / 20;
                color(0xff9709, 0);
                glVertex3d(.24 * cos(angle), -.491, .24 * sin(angle));
                color(0xffb523, alpha * entry * .76);
                glVertex3d(.36 * cos(angle), -.491, .36 * sin(angle));
            }
            glEnd();
        }
        glLineWidth((float) (2 + 2 * entry));
        color(0xffde61, alpha);
        glBegin(GL_LINES);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 20; i++) {
                double a = i * PI / 10;
                glVertex3d(.36 * cos(a), side * .49, .36 * sin(a));
                glVertex3d(.36 * cos(a + PI / 10), side * .49, .36 * sin(a + PI / 10));
                if (i % 5 == 0) {
                    glVertex3d(.36 * cos(a), side * .49, .36 * sin(a));
                    glVertex3d(.068 * cos(a + side), 0, .068 * sin(a + side));
                }
            }
        }
        glEnd();
        glPopMatrix();
    }

    private static void burst(double age, double flash) {
        glPushMatrix();
        glTranslated(0, 0, .84);
        double wave = 1 - exp(-9 * age);
        glBegin(GL_TRIANGLES);
        for (int i = 0; i < 128; i++) {
            double a = i * 2.39996;
            double dx = cos(a), dy = sin(a);
            double length = 3.45 + 1.95 * sin(41.73 * i);
            double distance = wave * length;
            boolean spark = i % 3 != 0;
            double width = spark ? .023 : .105;
            double tail = spark ? distance - .23 : .1;
            color(i % 7 == 0 ? 0xad48ff : 0xffba28, spark ? (1 - smooth(.14, 1.25, age)) : flash);
            glVertex2d(dx * tail - dy * width, dy * tail + dx * width);
            glVertex2d(dx * tail + dy * width, dy * tail - dx * width);
            color(0xffec93, spark ? 1 - smooth(.1, 1.04, age) : 0);
            glVertex2d(dx * distance, dy * distance);
        }
        glEnd();
        if (flash > 0) {
            glow(2.1, 0xff7805, .72 * flash);
            double scale = .32 + wave * .47;
            glScaled(scale, scale, scale);
            TrophyMark.flat(flash, true);
        }
        glPopMatrix();
    }
}
