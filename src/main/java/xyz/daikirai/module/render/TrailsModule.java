package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WorldRenderState;
import xyz.daikirai.render.furiah.module.trails.FuriahTrails;
import xyz.daikirai.render.furiah.module.trails.TrailStyle;

public final class TrailsModule extends VisualModule {
   private static final TrailStyle[] FURIAH_STYLES = TrailStyle.values();
   private final SliderSetting mode = this.mode("Mode", 0, modeNames());
   private final ColorSetting color = this.color("Color", -10178561);
   private final SliderSetting length = this.slider("Length", 1.0, 0.25, 5.0, 0.05, " s");
   private final SliderSetting opacity = this.slider("Opacity", 60.0, 5.0, 100.0, 5.0, "%");
   private final SliderSetting lineWidth = this.slider("Line width", 1.5, 0.5, 5.0, 0.5, " px");
   private final SliderSetting pointSize = this.slider("Point size", 4.0, 1.0, 12.0, 0.5, " px");
   private final ButtonSetting firstPerson = this.toggle("First person", false);
   private final ButtonSetting throughWalls = this.toggle("Through walls", false);
   private final List<TrailsModule.Sample> samples = new ArrayList<>();
   private WorldClient world;
   private FuriahTrails furiah;

   public TrailsModule(int key) {
      super("Trails", key);
   }

   private static String[] modeNames() {
      String[] names = new String[2 + FURIAH_STYLES.length];
      names[0] = "Wall";
      names[1] = "Points";

      for (int i = 0; i < FURIAH_STYLES.length; i++) {
         names[2 + i] = FURIAH_STYLES[i].displayName();
      }

      return names;
   }

   private void clear() {
      this.samples.clear();
      this.world = mc.field_71441_e;
      if (this.furiah != null) {
         this.furiah.clear();
      }
   }

   @Override
   public void onEnable() {
      this.clear();
   }

   @Override
   public void onDisable() {
      this.clear();
   }

   private void prune(long now) {
      this.samples.removeIf(sample -> now - sample.time >= this.length.getInput() * 1000.0);
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if (this.world != mc.field_71441_e || mc.field_71439_g == null) {
            this.clear();
         }

         if (this.world != null && mc.field_71439_g != null) {
            long now = System.currentTimeMillis();
            this.prune(now);
            Vec3 p = new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v);
            if (this.samples.isEmpty() || this.samples.get(this.samples.size() - 1).position.func_72436_e(p) > 1.0E-8) {
               this.samples.add(new TrailsModule.Sample(p, now));
            }
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.world != mc.field_71441_e) {
         this.clear();
      }

      if (mc.field_71439_g != null && this.world != null && mc.func_175606_aa() != null) {
         int selected = (int)this.mode.getInput();
         if (selected >= 2) {
            if (this.furiah == null) {
               this.furiah = new FuriahTrails();
            }

            this.furiah
               .render(
                  FURIAH_STYLES[selected - 2],
                  event.partialTicks,
                  this.length.getInput(),
                  this.opacity.getInput(),
                  this.color.color(),
                  this.throughWalls.isToggled(),
                  mc.field_71474_y.field_74320_O != 0 || this.firstPerson.isToggled()
               );
         } else {
            if (this.furiah != null) {
               this.furiah.clear();
            }

            long now = System.currentTimeMillis();
            this.prune(now);
            if (!this.samples.isEmpty() && (mc.field_71474_y.field_74320_O != 0 || this.firstPerson.isToggled())) {
               List<TrailsModule.Sample> path = new ArrayList<>(this.samples);
               path.add(new TrailsModule.Sample(WorldRenderState.position(mc.field_71439_g, event.partialTicks), now));
               Vec3 origin = WorldRenderState.camera(event.partialTicks);
               double h = mc.field_71439_g.field_70131_O * (mc.field_71439_g.func_70093_af() ? 0.8 : 1.0);
               this.draw(path, origin, h, now);
            }
         }
      }
   }

   public void previewLegacy(DoubleFunction<Vec3> path, double seconds) {
      long now = Math.round(seconds * 1000.0);
      List<TrailsModule.Sample> demo = new ArrayList<>();
      double age = Math.min(seconds, this.length.getInput());

      for (int i = 0; i <= 48; i++) {
         double at = seconds - age * (48 - i) / 48.0;
         demo.add(new TrailsModule.Sample(path.apply(at), Math.round(at * 1000.0)));
      }

      this.draw(demo, new Vec3(0.0, 0.0, 0.0), 1.8, now);
   }

   private void draw(List<TrailsModule.Sample> path, Vec3 origin, double h, long now) {
      try (WorldRenderState state = new WorldRenderState(this.throughWalls.isToggled())) {
         GL11.glTranslated(-origin.field_72450_a, -origin.field_72448_b, -origin.field_72449_c);
         if (this.mode.getInput() == 1.0) {
            GL11.glEnable(2832);
            GL11.glPointSize((float)this.pointSize.getInput());
            GL11.glBegin(0);

            for (TrailsModule.Sample sample : path) {
               this.vertex(sample, 0.8, now, true);
            }

            GL11.glEnd();
         } else {
            GL11.glBegin(7);

            for (int i = 1; i < path.size(); i++) {
               TrailsModule.Sample a = path.get(i - 1);
               TrailsModule.Sample b = path.get(i);
               this.vertex(a, 0.0, now, false);
               this.vertex(a, h, now, false);
               this.vertex(b, h, now, false);
               this.vertex(b, 0.0, now, false);
            }

            GL11.glEnd();
            GL11.glLineWidth((float)this.lineWidth.getInput());

            for (double y : new double[]{0.004, h - 0.004}) {
               GL11.glBegin(3);

               for (TrailsModule.Sample sample : path) {
                  this.vertex(sample, y, now, true);
               }

               GL11.glEnd();
            }
         }
      }
   }

   private void vertex(TrailsModule.Sample s, double y, long now, boolean edge) {
      double remaining = Math.max(0.0, 1.0 - (now - s.time) / (this.length.getInput() * 1000.0));
      WorldRenderState.color(this.color.color(), Math.min(1.0, this.opacity.getInput() / 100.0 * (edge ? 2.5 : 1.0)) * remaining);
      GL11.glVertex3d(s.position.field_72450_a, s.position.field_72448_b + y, s.position.field_72449_c);
   }

   private static final class Sample {
      final Vec3 position;
      final long time;

      Sample(Vec3 position, long time) {
         this.position = position;
         this.time = time;
      }
   }
}
