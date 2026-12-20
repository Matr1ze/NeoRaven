package xyz.daikirai.module.render;

import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.RainReflectionRenderer;
import xyz.daikirai.render.RainSurface;
import xyz.daikirai.render.furiah.render.OptiFineCompat;

public final class RainReflectionsModule extends VisualModule {
   public static final String NAME = "Rain Reflections";
   private final SliderSetting quality = this.mode("Reflection quality", 0, "Classic", "Cinematic SSR");
   private final RainReflectionRenderer renderer = new RainReflectionRenderer();
   private final RainSurface surface = new RainSurface();
   private static RainReflectionsModule instance;

   public RainReflectionsModule(int key) {
      super("Rain Reflections", key);
      instance = this;
   }

   public static void splash(World world, double x, double y, double z) {
      if (instance != null && instance.isEnabled() && instance.quality.getInput() == 1.0) {
         instance.surface.splash(world, x, y, z);
      }
   }

   public void resetProfileSettings() {
      this.quality.setValue(this.quality.defaultValue);
      this.surface.clear();
   }

   @Override
   public void onEnable() {
      this.renderer.reset();
   }

   @Override
   public void onDisable() {
      this.surface.clear();
      this.renderer.dispose();
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world.field_72995_K) {
         this.onDisable();
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if (this.quality.getInput() != 0.0 && mc.field_71441_e != null && !mc.field_71441_e.field_73011_w.func_177495_o() && !OptiFineCompat.shadersActive()) {
            if (!mc.func_147113_T()) {
               this.surface.tick(mc.field_71441_e);
            }
         } else {
            this.surface.clear();
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public void render(RenderWorldLastEvent event) {
      if (mc.field_71441_e != null && !mc.field_71441_e.field_73011_w.func_177495_o() && mc.func_175606_aa() != null) {
         float rain = mc.field_71441_e.func_72867_j(event.partialTicks);
         RainSurface film = this.quality.getInput() == 0.0 ? null : this.surface;
         if (!OptiFineCompat.shadersActive()) {
            if (!(rain <= 0.01F) || film != null && film.wet()) {
               if (!ActiveRenderInfo.func_180786_a(mc.field_71441_e, mc.func_175606_aa(), event.partialTicks).func_149688_o().func_76224_d()) {
                  this.renderer.render(event.partialTicks, rain, film);
               }
            }
         }
      }
   }
}
