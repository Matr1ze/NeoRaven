package xyz.daikirai.module.player;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import xyz.daikirai.client.Chat;
import xyz.daikirai.gui.onyx.hud.NotificationLevel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.NotificationsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public class FlagDetectorModule extends Module {
   public static FlagDetectorModule instance;
   public static ButtonSetting chat;
   public static ButtonSetting notifications;
   public static ButtonSetting sound;
   public static ButtonSetting velocityResets;
   public static SliderSetting minDistance;
   public static SliderSetting details;
   private static final AtomicInteger FLAGS = new AtomicInteger();
   private static long lastFlagAt;
   private static String lastReason = "";

   public FlagDetectorModule(int key) {
      super("Flag Detector", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      chat = (ButtonSetting)ModuleManager.setting(this, "Chat");
      notifications = (ButtonSetting)ModuleManager.setting(this, "Notifications");
      sound = (ButtonSetting)ModuleManager.setting(this, "Sound");
      velocityResets = (ButtonSetting)ModuleManager.setting(this, "Velocity resets");
      minDistance = (SliderSetting)ModuleManager.setting(this, "Min distance");
      details = (SliderSetting)ModuleManager.setting(this, "Details");
   }

   @Override
   public void onEnable() {
      FLAGS.set(0);
      lastFlagAt = 0L;
   }

   @Override
   public void onDisable() {
      lastFlagAt = 0L;
      lastReason = "";
   }

   public static int flags() {
      return FLAGS.get();
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (this.isEnabled() && mc.field_71439_g != null && mc.field_71441_e != null) {
         if (packet instanceof S08PacketPlayerPosLook) {
            this.onPosLook((S08PacketPlayerPosLook)packet);
         } else if (packet instanceof S12PacketEntityVelocity) {
            this.onVelocity((S12PacketEntityVelocity)packet);
         }

         return true;
      } else {
         return true;
      }
   }

   private void onPosLook(S08PacketPlayerPosLook packet) {
      if (mc.field_71439_g.field_70173_aa >= 40) {
         double dx = packet.func_148932_c() - mc.field_71439_g.field_70165_t;
         double dy = packet.func_148928_d() - mc.field_71439_g.field_70163_u;
         double dz = packet.func_148933_e() - mc.field_71439_g.field_70161_v;
         double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
         double minimum = minDistance == null ? 0.15 : minDistance.getInput();
         if (!(distance < minimum)) {
            String where = String.format(Locale.ROOT, "x%.2f y%.2f z%.2f", dx, dy, dz);
            this.report("setback", distance, where, packet.func_148931_f(), packet.func_148930_g());
         }
      }
   }

   private void onVelocity(S12PacketEntityVelocity packet) {
      if (velocityResets != null && velocityResets.isToggled()) {
         if (packet.func_149412_c() == mc.field_71439_g.func_145782_y()) {
            if (packet.func_149411_d() == 0 && packet.func_149410_e() == 0 && packet.func_149409_f() == 0) {
               if (mc.field_71439_g.field_70173_aa >= 40) {
                  this.report("velocity cancelled", 0.0, "0 0 0", 0.0F, 0.0F);
               }
            }
         }
      }
   }

   private void report(String reason, double distance, String where, float yaw, float pitch) {
      long now = System.currentTimeMillis();
      if (now - lastFlagAt >= 120L || !reason.equals(lastReason)) {
         lastFlagAt = now;
         lastReason = reason;
         int count = FLAGS.incrementAndGet();
         boolean full = details == null || Math.round(details.getInput()) == 0L;
         String line;
         if (reason.startsWith("velocity")) {
            line = String.format(Locale.ROOT, "&cFlag Received&7 · &fvelocity cancelled &7(knockback zeroed) &7ping&f%dms &8#%d", ping(), count);
         } else if (full) {
            line = String.format(
               Locale.ROOT,
               "&cFlag Received&7 » &f%s &7Δ&f%.2fm&7 (&f%s&7) &7yaw&f%.1f &7pitch&f%.1f &7ping&f%dms &8#%d",
               reason,
               distance,
               where,
               yaw,
               pitch,
               ping(),
               count
            );
         } else {
            line = String.format(Locale.ROOT, "&cFlag Received&7 » &f%s &7Δ&f%.2fm &8#%d", reason, distance, count);
         }

         System.out.println("[flag] " + Chat.strip(Chat.color(line)));
         EntityPlayerSP player = mc.field_71439_g;
         mc.func_152344_a(() -> {
            if (this.isEnabled() && player != null && player == mc.field_71439_g && mc.field_71441_e != null) {
               if (chat == null || chat.isToggled()) {
                  Chat.print(line);
               }

               if (notifications != null && notifications.isToggled()) {
                  NotificationsModule.post("Flag Received", Chat.strip(Chat.color(line)), NotificationLevel.WARNING);
               }

               if (sound != null && sound.isToggled()) {
                  player.func_85030_a("random.orb", 0.5F, 1.6F);
               }
            }
         });
      }
   }

   private static int ping() {
      NetHandlerPlayClient handler = mc.func_147114_u();
      if (handler != null && mc.field_71439_g != null) {
         NetworkPlayerInfo info = handler.func_175102_a(mc.field_71439_g.func_110124_au());
         return info == null ? -1 : info.func_178853_c();
      } else {
         return -1;
      }
   }
}
