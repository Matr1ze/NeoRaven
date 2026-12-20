package xyz.daikirai.module.render;

import java.util.Random;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WorldRenderState;

public final class MeteorsModule extends Module {
   private static final int MAX_COUNT = 48;
   private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
   private static final int SIDES = 16;
   private static final double[] COS = new double[17];
   private static final double[] SIN = new double[17];
   private final Random random = new Random();
   private final MeteorsModule.Meteor[] meteors = new MeteorsModule.Meteor[48];
   private SliderSetting count;
   private SliderSetting size;
   private SliderSetting distance;
   private ColorSetting color;
   private WorldClient world;
   private Vec3 previousCamera;
   private double previousDistance;
   private int activeCount;

   public MeteorsModule(int key) {
      super("Meteors", Category.render, key);
   }

   @Override
   public void link() {
      this.count = (SliderSetting)ModuleManager.setting(this, "Meteor count");
      this.size = (SliderSetting)ModuleManager.setting(this, "Size");
      this.distance = (SliderSetting)ModuleManager.setting(this, "Distance");
      this.color = (ColorSetting)ModuleManager.setting(this, "Color");
   }

   @Override
   public void onDisable() {
      this.activeCount = 0;
      this.world = null;
      this.previousCamera = null;
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world == this.world) {
         this.onDisable();
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      Entity viewer = mc.func_175606_aa();
      if (viewer != null && mc.field_71441_e != null) {
         Vec3 camera = WorldRenderState.camera(event.partialTicks);
         double range = this.distance.getInput();
         if (this.world != mc.field_71441_e
            || range != this.previousDistance
            || this.previousCamera == null
            || this.previousCamera.func_72436_e(camera) > range * range) {
            this.activeCount = 0;
         }

         this.world = mc.field_71441_e;
         this.previousCamera = camera;
         this.previousDistance = range;
         double now = (double)this.world.func_82737_E() + event.partialTicks;
         int wanted = Math.max(1, Math.min(48, (int)this.count.getInput()));
         double radius = this.size.getInput();
         int rgb = this.color.color();
         int core = WorldRenderState.mix(rgb, -1, 0.7);

         try (WorldRenderState state = new WorldRenderState(false)) {
            GL11.glBegin(4);

            try {
               for (int i = 0; i < wanted; i++) {
                  MeteorsModule.Meteor m = this.meteors[i];
                  boolean initial = i >= this.activeCount;
                  if (initial || now < m.born || now >= m.born + m.life) {
                     double angle = initial
                        ? Math.toRadians(viewer.field_70177_z) + i * GOLDEN_ANGLE + (this.random.nextDouble() - 0.5) * 0.4
                        : this.random.nextDouble() * Math.PI * 2.0;
                     m = this.meteors[i] = this.spawn(camera, viewer.func_70047_e(), angle, range, now, initial);
                  }

                  m.draw(camera, viewer.func_70047_e(), now, radius, rgb, core);
               }
            } finally {
               GL11.glEnd();
            }
         }

         this.activeCount = wanted;
      }
   }

   private MeteorsModule.Meteor spawn(Vec3 camera, float eyeHeight, double angle, double range, double now, boolean initial) {
      double depth = range * (0.85 + 0.3 * this.random.nextDouble());
      double altitude = depth * (0.45 + 0.58 * this.random.nextDouble());
      double travel = depth * (0.52 + 0.46 * this.random.nextDouble());
      if (this.random.nextBoolean()) {
         travel = -travel;
      }

      double life = 24.0 + this.random.nextDouble() * 24.0;
      Vec3 displacement = new Vec3(Math.cos(angle) * travel, -altitude * 0.45, Math.sin(angle) * travel);
      Vec3 start = camera.func_72441_c(
         -Math.sin(angle) * depth - displacement.field_72450_a * 0.5, eyeHeight + altitude, Math.cos(angle) * depth - displacement.field_72449_c * 0.5
      );
      double age = initial ? life * (0.12 + this.random.nextDouble() * 0.7) : 0.0;
      return new MeteorsModule.Meteor(start, displacement, now - age, life);
   }

   static {
      for (int i = 0; i <= 16; i++) {
         double angle = (Math.PI * 2) * i / 16.0;
         COS[i] = Math.cos(angle);
         SIN[i] = Math.sin(angle);
      }
   }

   private static final class Meteor {
      final Vec3 start;
      final Vec3 path;
      final double born;
      final double life;

      Meteor(Vec3 start, Vec3 path, double born, double life) {
         this.start = start;
         this.path = path;
         this.born = born;
         this.life = life;
      }

      void draw(Vec3 camera, float eyeHeight, double now, double radius, int rgb, int core) {
         double t = (now - this.born) / this.life;
         double fade = Math.min(1.0, Math.min(t * 9.0, (1.0 - t) * 6.0));
         Vec3 head = this.start.func_178788_d(camera).func_72441_c(this.path.field_72450_a * t, this.path.field_72448_b * t, this.path.field_72449_c * t);
         Vec3 view = head.func_72441_c(0.0, -eyeHeight, 0.0).func_72432_b();
         Vec3 side = view.func_72431_c(this.path).func_72432_b();
         Vec3 up = view.func_72431_c(side).func_72432_b();
         double trail = Math.min(t, 0.25 * Math.sqrt(radius / 0.24));
         Vec3 tail = head.func_72441_c(-this.path.field_72450_a * trail, -this.path.field_72448_b * trail, -this.path.field_72449_c * trail);

         for (int sign = -1; sign <= 1; sign += 2) {
            double width = radius * 1.5 * sign;
            WorldRenderState.color(rgb, 0.0);
            GL11.glVertex3d(tail.field_72450_a, tail.field_72448_b, tail.field_72449_c);
            GL11.glVertex3d(
               head.field_72450_a + side.field_72450_a * width,
               head.field_72448_b + side.field_72448_b * width,
               head.field_72449_c + side.field_72449_c * width
            );
            WorldRenderState.color(rgb, fade);
            GL11.glVertex3d(head.field_72450_a, head.field_72448_b, head.field_72449_c);
         }

         glow(head, side, up, radius * 2.8, rgb, fade * 0.6);
         glow(head, side, up, radius, core, fade);
      }

      private static void glow(Vec3 head, Vec3 side, Vec3 up, double radius, int rgb, double alpha) {
         for (int i = 0; i < 16; i++) {
            WorldRenderState.color(rgb, alpha);
            GL11.glVertex3d(head.field_72450_a, head.field_72448_b, head.field_72449_c);
            WorldRenderState.color(rgb, 0.0);

            for (int j = i; j <= i + 1; j++) {
               double x = radius * MeteorsModule.COS[j];
               double y = radius * MeteorsModule.SIN[j];
               GL11.glVertex3d(
                  head.field_72450_a + side.field_72450_a * x + up.field_72450_a * y,
                  head.field_72448_b + side.field_72448_b * x + up.field_72448_b * y,
                  head.field_72449_c + side.field_72449_c * x + up.field_72449_c * y
               );
            }
         }
      }
   }
}
