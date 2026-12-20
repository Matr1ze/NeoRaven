package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S08PacketPlayerPosLook.EnumFlags;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.minigames.SkyWarsModule;
import xyz.daikirai.module.movement.StasisModule;
import xyz.daikirai.module.movement.TimerModule;
import xyz.daikirai.util.PacketUtils;

public class NoRotateModule extends Module {
   public static NoRotateModule instance;
   public static long lastS08;
   public static long lastSetback;

   public NoRotateModule(int key) {
      super("NoRotate", Category.player, key);
      instance = this;
   }

   public static boolean sinceS08(long ms) {
      return System.currentTimeMillis() - lastS08 < ms;
   }

   public static boolean sinceSetback(long ms) {
      return System.currentTimeMillis() - lastSetback < ms;
   }

   private static void onS08(S08PacketPlayerPosLook p) {
      lastS08 = System.currentTimeMillis();
      if (StasisModule.frozen) {
         StasisModule.onS08();
      }

      if (TimerModule.instance != null) {
         TimerModule.onS08();
      }

      if (SkyWarsModule.pearlAt > 0L) {
         SkyWarsModule.onSetback();
      }
   }

   private static void onSetback(S08PacketPlayerPosLook p) {
      lastSetback = lastS08;
      Module longJump = ModuleManager.enabled("Long Jump");
      if (longJump != null) {
         Chat.moduleMessage(longJump, "&cReceived setback, disabling.");
         longJump.disable();
      }
   }

   @Override
   public boolean onReceivePacketAlways(Packet packet, INetHandler handler) {
      Minecraft mc = Minecraft.func_71410_x();
      S08PacketPlayerPosLook p = (S08PacketPlayerPosLook)packet;
      if (mc.field_71439_g == null) {
         return true;
      }

      onS08(p);
      if (p.func_148930_g() == 0.0F) {
         return true;
      }

      onSetback(p);
      if (instance != null && instance.isEnabled()) {
         double x = p.func_148932_c();
         double y = p.func_148928_d();
         double z = p.func_148933_e();
         float yaw = p.func_148931_f();
         float pitch = p.func_148930_g();
         if (p.func_179834_f().contains(EnumFlags.X)) {
            x += mc.field_71439_g.field_70165_t;
         } else {
            mc.field_71439_g.field_70159_w = 0.0;
         }

         if (p.func_179834_f().contains(EnumFlags.Y)) {
            y += mc.field_71439_g.field_70163_u;
         } else {
            mc.field_71439_g.field_70181_x = 0.0;
         }

         if (p.func_179834_f().contains(EnumFlags.Z)) {
            z += mc.field_71439_g.field_70161_v;
         } else {
            mc.field_71439_g.field_70179_y = 0.0;
         }

         if (p.func_179834_f().contains(EnumFlags.X_ROT)) {
            pitch += mc.field_71439_g.field_70125_A;
         }

         if (p.func_179834_f().contains(EnumFlags.Y_ROT)) {
            yaw += mc.field_71439_g.field_70177_z;
         }

         mc.field_71439_g.field_70169_q = x;
         mc.field_71439_g.field_70167_r = y;
         mc.field_71439_g.field_70166_s = z;
         mc.field_71439_g.func_70107_b(x, y, z);
         PacketUtils.send(
            new C06PacketPlayerPosLook(
               mc.field_71439_g.field_70165_t,
               mc.field_71439_g.func_174813_aQ().field_72338_b,
               mc.field_71439_g.field_70161_v,
               yaw % 360.0F,
               pitch % 360.0F,
               false
            )
         );

         try {
            boolean done = (Boolean)ReflectionHelper.getPrivateValue(
               NetHandlerPlayClient.class, mc.func_147114_u(), new String[]{"doneLoadingTerrain", "field_147309_h"}
            );
            if (!done) {
               mc.field_71439_g.field_70169_q = mc.field_71439_g.field_70165_t;
               mc.field_71439_g.field_70167_r = mc.field_71439_g.field_70163_u;
               mc.field_71439_g.field_70166_s = mc.field_71439_g.field_70161_v;
               ReflectionHelper.setPrivateValue(NetHandlerPlayClient.class, mc.func_147114_u(), true, new String[]{"doneLoadingTerrain", "field_147309_h"});
               mc.func_152344_a(() -> mc.func_147108_a(null));
            }
         } catch (Exception var14) {
         }

         return false;
      } else {
         return true;
      }
   }
}
