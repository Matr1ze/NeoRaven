package xyz.daikirai.module.world;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;

public class RainModule extends Module {
   public static RainModule instance;
   private World trackedWorld;
   private float savedStrength;
   private boolean savedRaining;
   private boolean captured;

   public RainModule(int key) {
      super("Rain", Category.world, key);
      instance = this;
   }

   public static boolean isForcingRain() {
      return instance != null && instance.isEnabled();
   }

   @Override
   public void onEnable() {
      this.trackedWorld = null;
      this.captured = false;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         Minecraft mc = Minecraft.func_71410_x();
         if (mc.field_71441_e == null) {
            this.trackedWorld = null;
            this.captured = false;
         } else {
            if (mc.field_71441_e != this.trackedWorld) {
               this.trackedWorld = mc.field_71441_e;
               this.savedStrength = mc.field_71441_e.field_73004_o;
               this.savedRaining = mc.field_71441_e.func_72912_H().func_76059_o();
               this.captured = true;
            }

            mc.field_71441_e.func_72912_H().func_76084_b(true);
            mc.field_71441_e.func_72894_k(1.0F);
         }
      }
   }

   @Override
   public void onDisable() {
      Minecraft mc = Minecraft.func_71410_x();
      if (this.captured && mc.field_71441_e != null && mc.field_71441_e == this.trackedWorld) {
         mc.field_71441_e.func_72894_k(this.savedStrength);
         mc.field_71441_e.func_72912_H().func_76084_b(this.savedRaining);
      }

      this.trackedWorld = null;
      this.captured = false;
   }
}
