package xyz.daikirai.module.world;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public class WeatherModule extends Module {
   public static WeatherModule instance;
   public static SliderSetting time;
   public static SliderSetting lightning;
   public static ButtonSetting rain;
   public static WeatherModule.Lightning mode = WeatherModule.Lightning.Disabled;
   public static long savedTime = -9L;
   public static long savedRain = -1L;
   public static long lastThunder;
   private static final Random RANDOM = new Random();
   private static Field activeChunkSet;
   private static Field updateLCG;

   public WeatherModule(int key) {
      super("Weather", Category.world, key);
      instance = this;
      this.queueAfterDisable = true;
   }

   @Override
   public void link() {
      time = (SliderSetting)ModuleManager.setting(this, "Time");
      lightning = (SliderSetting)ModuleManager.setting(this, "Lightning");
      rain = (ButtonSetting)ModuleManager.setting(this, "Rain");
   }

   @Override
   public void guiUpdate() {
      mode = WeatherModule.Lightning.values()[(int)lightning.getInput()];
   }

   @Override
   public void onUpdate() {
      this.updateTime();
      this.updateRain();
      this.strike();
   }

   @Override
   public void afterDisable() {
      if (!this.isEnabled()) {
         this.updateTime();
         this.updateRain();
      }
   }

   private void updateTime() {
      Minecraft mc = Minecraft.func_71410_x();
      if (this.isEnabled() && time.isNotDefault()) {
         if (savedTime == -9L) {
            savedTime = mc.field_71441_e.func_72820_D();
         }

         mc.field_71441_e.func_72877_b((long)(-1000.0 * (16.0 + time.getInput())));
      } else if (savedTime != -9L) {
         mc.field_71441_e.func_72877_b(savedTime);
         savedTime = -9L;
      }
   }

   private void updateRain() {
      Minecraft mc = Minecraft.func_71410_x();
      if (this.isEnabled() && rain.isToggled()) {
         if (savedRain == -1L) {
            savedRain = mc.field_71441_e.func_72896_J() ? 1L : 0L;
         }

         this.worldInfo().func_76084_b(true);
      } else if (savedRain != -1L) {
         this.worldInfo().func_76084_b(savedRain == 1L);
         savedRain = -1L;
      }
   }

   private WorldInfo worldInfo() {
      MinecraftServer server = MinecraftServer.func_71276_C();
      return server.field_71305_c.length > 0 ? server.field_71305_c[0].func_72912_H() : Minecraft.func_71410_x().field_71441_e.func_72912_H();
   }

   private void strike() {
      Minecraft mc = Minecraft.func_71410_x();
      if (lightning.isNotDefault() && !mc.func_147113_T()) {
         try {
            if (activeChunkSet == null) {
               activeChunkSet = ReflectionHelper.findField(World.class, new String[]{"activeChunkSet", "field_72993_I"});
               updateLCG = ReflectionHelper.findField(World.class, new String[]{"updateLCG", "field_73005_l"});
            }

            long l = System.currentTimeMillis();

            for (ChunkCoordIntPair c : (Set<ChunkCoordIntPair>)activeChunkSet.get(mc.field_71441_e)) {
               if (mode.shouldStrike()) {
                  int x = c.field_77276_a * 16;
                  int z = c.field_77275_b * 16;
                  int n3 = (Integer)updateLCG.get(mc.field_71441_e);
                  n3 = n3 * 3 + 1013904223;
                  updateLCG.set(mc.field_71441_e, n3);
                  int n4 = n3 >> 2;
                  BlockPos pos = this.target(new BlockPos(x + (n4 & 15), 0, z + (n4 >> 8 & 15)));
                  if (mc.field_71441_e.func_175678_i(pos)) {
                     mc.field_71441_e.func_72942_c(new EntityLightningBolt(mc.field_71441_e, pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p()));
                     if (Math.abs(l - lastThunder) > 250L) {
                        mc.field_71441_e
                           .func_72980_b(
                              pos.func_177958_n(),
                              pos.func_177956_o(),
                              pos.func_177952_p(),
                              "ambient.weather.thunder",
                              10.0F,
                              0.8F + RANDOM.nextFloat() * 0.2F,
                              false
                           );
                        lastThunder = l;
                     }
                  }
               }
            }
         } catch (Exception var12) {
         }
      }
   }

   private BlockPos target(BlockPos blockPos) {
      Minecraft mc = Minecraft.func_71410_x();
      BlockPos top = mc.field_71441_e.func_175725_q(blockPos);
      BlockPos sky = new BlockPos(top.func_177958_n(), mc.field_71441_e.func_72800_K(), top.func_177952_p());
      AxisAlignedBB box = new AxisAlignedBB(top, sky).func_72314_b(3.0, 3.0, 3.0);
      List<EntityLivingBase> list = mc.field_71441_e.func_175647_a(EntityLivingBase.class, box, WeatherModule::canStrike);
      return !list.isEmpty() ? list.get(RANDOM.nextInt(list.size())).func_180425_c() : top;
   }

   private static boolean canStrike(EntityLivingBase e) {
      return e != null && e.func_70089_S() && Minecraft.func_71410_x().field_71441_e.func_175678_i(e.func_180425_c());
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (time.isNotDefault()) {
         savedTime = ((S03PacketTimeUpdate)packet).func_149365_d();
         return false;
      } else {
         return true;
      }
   }

   public enum Lightning {
      Disabled,
      Vanilla,
      Uncommon,
      Common,
      Frequent,
      Intense,
      Chaotic;

      public boolean shouldStrike() {
         if (this == Vanilla) {
            return WeatherModule.RANDOM.nextInt(100000) == 0;
         }

         double d = Math.random();
         switch (this) {
            case Uncommon:
               return d > 0.9999;
            case Common:
               return d > 0.999;
            case Frequent:
               return d > 0.99;
            case Intense:
               return d > 0.9;
            case Chaotic:
               return d > 0.3;
            default:
               return false;
         }
      }
   }
}
