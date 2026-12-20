package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketUtils;

public class StasisModule extends Module {
   public static StasisModule instance;
   public static SliderSetting pulse;
   public static boolean frozen;
   private static double savedX;
   private static double savedY;
   private static double savedZ;
   private static int frozenAt;
   private static int delay;

   public StasisModule(int key) {
      super("Stasis", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      pulse = (SliderSetting)ModuleManager.setting(this, "Pulse");
   }

   @Override
   public void onPreUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (delay > 0 && --delay == 0) {
         freeze(true);
      }

      if (frozen) {
         mc.field_71439_g.field_70159_w = 0.0;
         mc.field_71439_g.field_70181_x = 0.0;
         mc.field_71439_g.field_70179_y = 0.0;
         if (!pulse.isAtMin() && mc.field_71439_g.field_70173_aa - frozenAt >= (int)pulse.getInput()) {
            freeze(false);
            delay = 1;
         }
      }
   }

   public static void freeze(boolean b) {
      Minecraft mc = Minecraft.func_71410_x();
      if (b) {
         savedX = mc.field_71439_g.field_70159_w;
         savedY = mc.field_71439_g.field_70181_x;
         savedZ = mc.field_71439_g.field_70179_y;
         frozenAt = mc.field_71439_g.field_70173_aa;
      } else {
         mc.field_71439_g.field_70159_w = savedX;
         mc.field_71439_g.field_70181_x = savedY;
         mc.field_71439_g.field_70179_y = savedZ;
      }

      frozen = b;
   }

   @Override
   public boolean onSendPacketAlways(Packet<?> packet) {
      Minecraft mc = Minecraft.func_71410_x();
      if (!frozen) {
         return true;
      } else {
         C03PacketPlayer p = (C03PacketPlayer)packet;
         if (Hypixel.onHypixel() && !(p instanceof C05PacketPlayerLook)) {
            PacketUtils.send(new C05PacketPlayerLook(mc.field_71439_g.field_70177_z, mc.field_71439_g.field_70125_A, mc.field_71439_g.field_70122_E));
            return false;
         } else {
            return true;
         }
      }
   }

   public static void onS08() {
      freeze(false);
      delay = 3;
   }

   @Override
   public void onVelocityAlways() {
      if (frozen) {
         freeze(false);
         delay = 4;
      }
   }

   @Override
   public void onDisable() {
      freeze(false);
      delay = 0;
   }

   @Override
   public void onPostPlayerInput() {
      Minecraft mc = Minecraft.func_71410_x();
      if (frozen || delay == 1) {
         mc.field_71439_g.field_71158_b.field_78900_b = 0.0F;
         mc.field_71439_g.field_71158_b.field_78902_a = 0.0F;
      }
   }

   @Override
   public void onEnable() {
      delay = 2;
   }
}
