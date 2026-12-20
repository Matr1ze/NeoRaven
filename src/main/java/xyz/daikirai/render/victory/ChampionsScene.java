package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.audio.ISound.AttenuationType;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

public final class ChampionsScene {
   private static final Minecraft MC = Minecraft.func_71410_x();
   private static final ResourceLocation BURST = new ResourceLocation("clickgui", "champions_burst");
   private static final ResourceLocation INTRO = new ResourceLocation("clickgui", "champions_intro");
   private static final ResourceLocation CENTER = new ResourceLocation("clickgui", "champions_center");
   private static final double INTRO_DURATION = 21.0;
   private static final double CENTER_DURATION = 14.0;
   private static final double IMPACT = 1.16;
   private static final double CUP_Y = 3.78;
   private static final double ENTRY_RADIUS = 1.45;
   private static final double EXIT_RADIUS = 2.45;
   private static final double EXTENDED_DURATION = 43.0;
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
   private double duration = 21.0;

   public ChampionsScene(Vec3 origin, ResourceLocation skin, boolean slim, long start) {
      this.start = start;
      this.startingPosition = MC.field_71439_g.func_174791_d();
      MovingObjectPosition ground = MC.field_71441_e
         .func_147447_a(origin.func_72441_c(0.0, 0.15, 0.0), origin.func_72441_c(0.0, -4.0, 0.0), false, true, false);
      this.origin = ground == null ? origin : ground.field_72307_f;
      this.victimSkin = skin;
      this.winnerSkin = MC.field_71439_g.func_110306_p();
      this.heading = Math.toDegrees(Math.atan2(MC.field_71439_g.field_70165_t - origin.field_72450_a, MC.field_71439_g.field_70161_v - origin.field_72449_c));
      this.player = new VictoryPlayer(slim, this.heading + 28.0);
      this.playMusic(start);
   }

   private void playMusic(long now) {
      if (this.music != null) {
         this.music.fadeOut(now);
      }

      double remaining = this.duration - (now - this.start) * 1.0E-9;
      double length = Math.min(remaining, this.inside ? 14.0 : 21.0);
      this.music = new VictoryPlayback.Track(this.inside ? CENTER : INTRO, now, length);
      MC.func_147118_V().func_147682_a(this.music);
   }

   public boolean finished(long now) {
      return (now - this.start) * 1.0E-9 >= this.duration;
   }

   public void updateEntry(long now, Vec3 feet) {
      double time = (now - this.start) * 1.0E-9;
      if (!(time < 1.71) && !(time >= this.duration - 0.85)) {
         double distance = Math.hypot(feet.field_72450_a - this.origin.field_72450_a, feet.field_72449_c - this.origin.field_72449_c);
         double height = Math.abs(feet.field_72448_b - this.origin.field_72448_b);
         if (this.inside) {
            if (distance < 2.45 && height < 2.8) {
               return;
            }
         } else if (distance > 1.45 || height > 1.9 || this.transitionStart == 0L && feet.func_72436_e(this.startingPosition) < 0.04) {
            return;
         }

         this.transitionFrom = this.progress(now);
         this.transitionStart = now;
         this.inside = !this.inside;
         if (this.inside) {
            this.duration = 43.0;
         }

         this.playMusic(now);
      }
   }

   private double progress(long now) {
      if (this.transitionStart == 0L) {
         return 0.0;
      }

      double elapsed = (now - this.transitionStart) * 1.0E-9;
      return this.inside ? Math.min(1.0, this.transitionFrom + elapsed / 0.89) : Math.max(0.0, this.transitionFrom - elapsed / 0.64);
   }

   public boolean replacesClouds(long now) {
      return this.progress(now) > 0.38 && (now - this.start) * 1.0E-9 < this.duration - 0.33;
   }

   public void dispose() {
      this.music.fadeOut(System.nanoTime());
      if (this.sound != null) {
         MC.func_147118_V().func_147683_b(this.sound);
      }
   }

   private static int texture(ResourceLocation skin) {
      TextureManager manager = MC.func_110434_K();
      ITextureObject object = manager.func_110581_b(skin);
      if (object == null) {
         manager.func_110577_a(skin);
         object = manager.func_110581_b(skin);
      }

      return object == null ? 0 : object.func_110552_b();
   }

   public void render(long now) {
      double time = (now - this.start) * 1.0E-9;
      if (!(time < 0.0) && !this.finished(now)) {
         double age = time - 1.16;
         if (this.sound == null && age >= -0.265 && age < 0.2) {
            this.sound = new PositionedSound(BURST) {
               {
                  this.field_147666_i = AttenuationType.NONE;
               }
            };
            MC.func_147118_V().func_147682_a(this.sound);
         }

         double fade = 1.0 - VictoryScene.smooth(this.duration - 0.85, this.duration, time);
         double entry = this.progress(now);
         double vanish = VictoryScene.smooth(0.0, 0.21, entry);
         double lights = VictoryScene.smooth(0.64, 1.0, entry);
         double lift = VictoryScene.smooth(0.02, 0.52, time);
         double flash = VictoryScene.smooth(-0.05, 0.03, age) * (1.0 - VictoryScene.smooth(0.07, 0.48, age));
         double gold = VictoryScene.smooth(-0.035, 0.07, age);
         double floatY = lift * (0.66 + 0.055 * Math.sin(2.6 * time));
         RenderManager camera = MC.func_175598_ae();
         double x = this.origin.field_72450_a - camera.field_78730_l;
         double y = this.origin.field_72448_b - camera.field_78731_m;
         double z = this.origin.field_72449_c - camera.field_78728_n;
         int victim = vanish < 1.0 ? texture(this.victimSkin) : 0;
         int winner = texture(this.winnerSkin);

         try (WorldRenderState ignored = new WorldRenderState(false)) {
            GL11.glDepthFunc(515);
            if (entry > 0.0) {
               this.sky.render(time, entry, fade);
            }

            vignette(time, gold, flash);
            GL11.glTranslated(x, y, z);
            if (entry < 1.0) {
               ChampionsStage.dome(time, gold, fade * (1.0 - entry));
            }

            if (age > 0.0) {
               ChampionsStage.floor(age, this.heading, fade);
            }

            GL11.glBlendFunc(770, 771);
            GL11.glPushMatrix();
            GL11.glTranslated(0.0, floatY, 0.0);
            double visibility = VictoryScene.smooth(0.43, 1.02, Math.hypot(x, z));
            if (victim != 0 && visibility > 0.0) {
               this.player.render(victim, lift, gold, fade * visibility * (1.0 - vanish), true);
            }

            GL11.glPopMatrix();
            double yaw = Math.toDegrees(Math.atan2(-x, -z));
            double pitch = Math.toDegrees(Math.atan2(y + 3.78 - MC.func_175606_aa().func_70047_e(), Math.hypot(x, z)));
            GL11.glTranslated(0.0, 3.78, 0.0);
            if (age > 0.0) {
               ChampionsStage.screens(age, this.heading, winner, fade, lights);
            }

            double reveal = VictoryScene.smooth(0.07, 0.35, time);
            double size = reveal * (0.69 + 0.31 * VictoryScene.smooth(-0.31, 0.0, age) + 0.28 * VictoryScene.smooth(0.09, 0.48, age));
            if (size > 0.0) {
               if (vanish < 1.0) {
                  beam(time, gold, fade * reveal * (1.0 - vanish));
               }

               if (age < 0.0 || age > 0.09) {
                  double rebuild = age < 0.0 ? 1.0 : VictoryScene.smooth(0.09, 0.39, age);
                  cup(time, age, size * rebuild, fade * reveal, vanish);
               }
            }

            if (age > 0.5) {
               double grow = VictoryScene.smooth(0.5, 0.89, age);
               GL11.glPushMatrix();
               GL11.glTranslated(0.0, 3.5 + 2.22 * grow + 0.07 * Math.sin(time * 2.0), 0.0);
               GL11.glRotated(this.heading + 36.0 * (age - 0.9), 0.0, 1.0, 0.0);
               GL11.glScaled(1.17 * grow, 1.17 * grow, 1.17 * grow);
               TrophyMark.draw(fade * grow * (0.39 + 0.61 * (1.0 - VictoryScene.smooth(0.9, 1.2, age))), 0.65, true);
               GL11.glPopMatrix();
            }

            GL11.glRotated(yaw, 0.0, 1.0, 0.0);
            GL11.glRotated(pitch, 1.0, 0.0, 0.0);
            GL11.glBlendFunc(770, 1);
            double bloom = fade * (1.0 - 0.77 * vanish);
            glow(1.56 * size, 16753169, (0.19 + 0.22 * gold + 0.26 * flash) * bloom);
            glow(0.55 * size, 16768102, (0.37 + 0.12 * Math.sin(time * 3.0)) * bloom);
            if (age >= 0.0 && age < 1.32) {
               burst(age, flash);
            }
         }
      }
   }

   private static void vignette(double time, double gold, double flash) {
      if (gold != 1.0 || flash != 0.0) {
         GL11.glMatrixMode(5889);
         GL11.glPushMatrix();
         GL11.glLoadIdentity();
         GL11.glMatrixMode(5888);
         GL11.glPushMatrix();
         GL11.glLoadIdentity();
         GL11.glDisable(2929);
         double violet = (1.0 - gold) * (0.38 + 0.55 * Math.exp(-time * 5.0));
         GL11.glBegin(6);
         WorldRenderState.color(3278177, violet * 0.12);
         GL11.glVertex2d(0.0, 0.0);

         for (int i = 0; i <= 48; i++) {
            double angle = i * Math.PI / 24.0;
            WorldRenderState.color(4457323, violet);
            GL11.glVertex2d(1.45 * Math.cos(angle), 1.45 * Math.sin(angle));
         }

         GL11.glEnd();
         GL11.glBlendFunc(770, 1);
         glow(1.85, 16739858, flash * 0.2);
         GL11.glBlendFunc(770, 771);
         GL11.glEnable(2929);
         GL11.glPopMatrix();
         GL11.glMatrixMode(5889);
         GL11.glPopMatrix();
         GL11.glMatrixMode(5888);
      }
   }

   private static void glow(double radius, int rgb, double alpha) {
      GL11.glBegin(6);
      WorldRenderState.color(rgb, alpha);
      GL11.glVertex2d(0.0, 0.0);
      WorldRenderState.color(rgb, 0.0);

      for (int i = 0; i <= 48; i++) {
         GL11.glVertex2d(radius * Math.cos(i * Math.PI / 24.0), radius * Math.sin(i * Math.PI / 24.0));
      }

      GL11.glEnd();
   }

   private static void beam(double time, double gold, double alpha) {
      GL11.glBlendFunc(770, 1);
      int tint = WorldRenderState.mix(12009727, 16756022, gold);
      GL11.glBegin(4);

      for (int i = 0; i < 36; i++) {
         double a = i * Math.PI / 18.0 + 0.27 * time;
         double reach = 1.5 + 0.34 * Math.sin(i * 41 + time);
         WorldRenderState.color(tint, alpha * (0.17 + 0.09 * Math.sin(17 * i + 3.0 * time)));
         GL11.glVertex3d(0.0, 0.12, 0.0);
         WorldRenderState.color(tint, 0.0);
         GL11.glVertex3d(reach * Math.cos(a), -3.78, reach * Math.sin(a));
         GL11.glVertex3d(reach * Math.cos(a + 0.29), -3.78, reach * Math.sin(a + 0.29));
      }

      GL11.glEnd();
   }

   private static void cup(double time, double age, double size, double alpha, double entry) {
      GL11.glPushMatrix();
      GL11.glScaled(size, size, size);
      GL11.glRotated(22.0 * Math.sin(7.0 * time) * (1.0 - VictoryScene.smooth(0.0, 0.43, age)) + 9.0, 0.0, 0.0, 1.0);
      GL11.glRotated(90.0 * time + 510.0 * VictoryScene.smooth(-0.72, 0.12, age), 0.0, 1.0, 0.0);
      GL11.glBlendFunc(770, 771);
      GL11.glDepthMask(true);

      for (int side = -1; side <= 1; side += 2) {
         GL11.glBegin(8);

         for (int i = 0; i <= 20; i++) {
            double a = i * Math.PI / 10.0;
            double light = Math.pow(0.5 + 0.5 * Math.cos(4.0 * a + 5.0 * time), 3.0);
            WorldRenderState.color(WorldRenderState.mix(9193484, 16776627, light), alpha);
            GL11.glVertex3d(0.36 * Math.cos(a), side * 0.49, 0.36 * Math.sin(a));
            WorldRenderState.color(16765012, alpha);
            GL11.glVertex3d(0.068 * Math.cos(a + side), 0.0, 0.068 * Math.sin(a + side));
         }

         GL11.glEnd();
      }

      if (entry > 0.0) {
         WorldRenderState.color(2296579, entry * alpha);
         GL11.glBegin(6);
         GL11.glVertex3d(0.0, -0.49, 0.0);

         for (int i = 0; i <= 20; i++) {
            GL11.glVertex3d(0.36 * Math.cos(i * Math.PI / 10.0), -0.49, 0.36 * Math.sin(i * Math.PI / 10.0));
         }

         GL11.glEnd();
      }

      GL11.glDepthMask(false);
      GL11.glBlendFunc(770, 1);
      if (entry > 0.0) {
         GL11.glBegin(8);

         for (int i = 0; i <= 40; i++) {
            double angle = i * Math.PI / 20.0;
            WorldRenderState.color(16750345, 0.0);
            GL11.glVertex3d(0.24 * Math.cos(angle), -0.491, 0.24 * Math.sin(angle));
            WorldRenderState.color(16758051, alpha * entry * 0.76);
            GL11.glVertex3d(0.36 * Math.cos(angle), -0.491, 0.36 * Math.sin(angle));
         }

         GL11.glEnd();
      }

      GL11.glLineWidth((float)(2.0 + 2.0 * entry));
      WorldRenderState.color(16768609, alpha);
      GL11.glBegin(1);

      for (int side = -1; side <= 1; side += 2) {
         for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10.0;
            GL11.glVertex3d(0.36 * Math.cos(a), side * 0.49, 0.36 * Math.sin(a));
            GL11.glVertex3d(0.36 * Math.cos(a + (Math.PI / 10)), side * 0.49, 0.36 * Math.sin(a + (Math.PI / 10)));
            if (i % 5 == 0) {
               GL11.glVertex3d(0.36 * Math.cos(a), side * 0.49, 0.36 * Math.sin(a));
               GL11.glVertex3d(0.068 * Math.cos(a + side), 0.0, 0.068 * Math.sin(a + side));
            }
         }
      }

      GL11.glEnd();
      GL11.glPopMatrix();
   }

   private static void burst(double age, double flash) {
      GL11.glPushMatrix();
      GL11.glTranslated(0.0, 0.0, 0.84);
      double wave = 1.0 - Math.exp(-9.0 * age);
      GL11.glBegin(4);

      for (int i = 0; i < 128; i++) {
         double a = i * 2.39996;
         double dx = Math.cos(a);
         double dy = Math.sin(a);
         double length = 3.45 + 1.95 * Math.sin(41.73 * i);
         double distance = wave * length;
         boolean spark = i % 3 != 0;
         double width = spark ? 0.023 : 0.105;
         double tail = spark ? distance - 0.23 : 0.1;
         WorldRenderState.color(i % 7 == 0 ? 11356415 : 16759336, spark ? 1.0 - VictoryScene.smooth(0.14, 1.25, age) : flash);
         GL11.glVertex2d(dx * tail - dy * width, dy * tail + dx * width);
         GL11.glVertex2d(dx * tail + dy * width, dy * tail - dx * width);
         WorldRenderState.color(16772243, spark ? 1.0 - VictoryScene.smooth(0.1, 1.04, age) : 0.0);
         GL11.glVertex2d(dx * distance, dy * distance);
      }

      GL11.glEnd();
      if (flash > 0.0) {
         glow(2.1, 16742405, 0.72 * flash);
         double scale = 0.32 + wave * 0.47;
         GL11.glScaled(scale, scale, scale);
         TrophyMark.flat(flash, true);
      }

      GL11.glPopMatrix();
   }
}
