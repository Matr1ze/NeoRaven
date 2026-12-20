package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C00PacketKeepAlive;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.client.Chat;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.Theme;

public class FreecamModule extends Module {
   public static SliderSetting modeSetting;
   public static SliderSetting speed;
   public static ButtonSetting allowChatting;
   public static ButtonSetting allowDigging;
   public static ButtonSetting allowInteracting;
   public static ButtonSetting allowPlacing;
   public static ButtonSetting disableOnDamage;
   public static ButtonSetting showArm;
   public static FreecamModule.Mode mode = FreecamModule.Mode.Spoof;
   public static EntityOtherPlayerMP camera;
   public static EntityOtherPlayerMP body;
   private static final List<C00PacketKeepAlive> keepAlives = new ArrayList<>();
   private static final List<C0FPacketConfirmTransaction> transactions = new ArrayList<>();
   private boolean wasInvisible;
   private final double[] chunk = new double[2];

   public FreecamModule(int key) {
      super("Freecam", Category.player, key);
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      modeSetting = (SliderSetting)ModuleManager.setting(this, "Mode");
      speed = (SliderSetting)ModuleManager.setting(this, "Speed");
      allowChatting = (ButtonSetting)ModuleManager.setting(this, "Allow chatting");
      allowDigging = (ButtonSetting)ModuleManager.setting(this, "Allow digging");
      allowInteracting = (ButtonSetting)ModuleManager.setting(this, "Allow interacting");
      allowPlacing = (ButtonSetting)ModuleManager.setting(this, "Allow placing");
      disableOnDamage = (ButtonSetting)ModuleManager.setting(this, "Disable on damage");
      showArm = (ButtonSetting)ModuleManager.setting(this, "Show arm");
   }

   @Override
   public void onEnable() {
      Minecraft mc = mc();
      this.wasInvisible = mc.field_71439_g.func_82150_aj();
      mc.field_71439_g.func_82142_c(true);
      camera = new EntityOtherPlayerMP(mc.field_71441_e, mc.field_71439_g.func_146103_bH());
      camera.func_82149_j(mc.field_71439_g);
      camera.func_82142_c(true);
      body = new EntityOtherPlayerMP(mc.field_71441_e, mc.field_71439_g.func_146103_bH());
      body.func_82149_j(mc.field_71439_g);
      body.field_70759_as = mc.field_71439_g.field_70759_as;
      mc.field_71441_e.func_73027_a(camera.func_145782_y(), camera);
      mc.field_71441_e.func_73027_a(body.func_145782_y(), body);
      mc.func_175607_a(camera);
   }

   @Override
   public void onDisable() {
      Minecraft mc = mc();
      if (mc.field_71439_g != null) {
         mc.field_71439_g.func_82142_c(this.wasInvisible);
      }

      if (camera != null) {
         mc.func_175607_a(mc.field_71439_g);
         if (mc.field_71441_e != null) {
            mc.field_71441_e.func_72900_e(camera);

            for (int i = -1; i <= 1; i++) {
               for (int j = -1; j <= 1; j++) {
                  int x = mc.field_71439_g.field_70176_ah + i;
                  int z = mc.field_71439_g.field_70164_aj + j;
                  mc.field_71441_e.func_147458_c(x * 16, 0, z * 16, x * 16 + 15, 256, z * 16 + 15);
               }
            }
         }

         camera = null;
      }

      if (body != null) {
         if (mc.field_71439_g != null) {
            mc.field_71439_g.field_70177_z = body.field_70177_z;
            mc.field_71439_g.field_70125_A = body.field_70125_A;
         }

         if (mc.field_71441_e != null) {
            mc.field_71441_e.func_72900_e(body);
         }

         body = null;
      }

      if (Chat.inWorld() && mode == FreecamModule.Mode.Freeze) {
         for (C00PacketKeepAlive p : keepAlives) {
            PacketUtils.sendThroughLag(p);
         }

         for (C0FPacketConfirmTransaction p : transactions) {
            PacketUtils.sendThroughLag(p);
         }
      }

      keepAlives.clear();
      transactions.clear();
   }

   @Override
   public void guiUpdate() {
      mode = FreecamModule.Mode.values()[(int)modeSetting.getInput()];
   }

   @Override
   public boolean isFreecamActive() {
      return body != null && mode == FreecamModule.Mode.Spoof;
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return !this.isFreecamActive() ? null : new float[]{body.field_70177_z, body.field_70125_A};
   }

   @Override
   public void onPostPlayerInput() {
      if (mode == FreecamModule.Mode.Freeze) {
         mc().field_71439_g.field_71158_b.field_78899_d = false;
      }
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      if (mode == FreecamModule.Mode.Spoof) {
         e.sprinting = false;
         e.sneaking = false;
      }
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent e) {
      Minecraft mc = mc();
      if (e.phase == Phase.END && camera != null) {
         if (mc.field_71441_e == null || mc.field_71462_r instanceof GuiGameOver) {
            this.disable();
         } else if (disableOnDamage.isToggled() && mc.field_71439_g.field_70737_aN > 0) {
            this.disable();
         } else {
            mc.field_71439_g.func_82142_c(true);
            mc.field_71439_g.field_70702_br = 0.0F;
            mc.field_71439_g.field_70701_bs = 0.0F;
            double d = 0.215 * speed.getInput();
            if (!(mc.field_71462_r instanceof GuiChat)) {
               if (GameSettings.func_100015_a(mc.field_71474_y.field_74351_w)) {
                  double a = camera.field_70177_z * (float) (Math.PI / 180.0);
                  camera.field_70165_t = camera.field_70165_t + -1.0 * Math.sin(a) * d;
                  camera.field_70161_v = camera.field_70161_v + Math.cos(a) * d;
               }

               if (GameSettings.func_100015_a(mc.field_71474_y.field_74368_y)) {
                  double a = camera.field_70177_z * (float) (Math.PI / 180.0);
                  camera.field_70165_t = camera.field_70165_t - -1.0 * Math.sin(a) * d;
                  camera.field_70161_v = camera.field_70161_v - Math.cos(a) * d;
               }

               if (GameSettings.func_100015_a(mc.field_71474_y.field_74370_x)) {
                  double a = (camera.field_70177_z - 90.0F) * (float) (Math.PI / 180.0);
                  camera.field_70165_t = camera.field_70165_t + -1.0 * Math.sin(a) * d;
                  camera.field_70161_v = camera.field_70161_v + Math.cos(a) * d;
               }

               if (GameSettings.func_100015_a(mc.field_71474_y.field_74366_z)) {
                  double a = (camera.field_70177_z + 90.0F) * (float) (Math.PI / 180.0);
                  camera.field_70165_t = camera.field_70165_t + -1.0 * Math.sin(a) * d;
                  camera.field_70161_v = camera.field_70161_v + Math.cos(a) * d;
               }

               if (PlayerUtils.jumpKeyDown()) {
                  camera.field_70163_u += 0.8 * d;
               }

               if (GameSettings.func_100015_a(mc.field_71474_y.field_74311_E)) {
                  camera.field_70163_u -= 0.8 * d;
               }
            }

            int x = camera.field_70176_ah;
            int z = camera.field_70164_aj;
            if (this.chunk[0] != x || this.chunk[1] != z) {
               mc.field_71441_e.func_147458_c(x * 16, 0, z * 16, x * 16 + 15, 256, z * 16 + 15);
            }

            this.chunk[0] = x;
            this.chunk[1] = z;
         }
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (mode == FreecamModule.Mode.Freeze) {
         if (packet instanceof C0BPacketEntityAction
            || packet instanceof C09PacketHeldItemChange
            || packet instanceof C16PacketClientStatus
            || packet instanceof C0EPacketClickWindow
            || packet instanceof C0DPacketCloseWindow) {
            return false;
         }

         if (packet instanceof C00PacketKeepAlive) {
            keepAlives.add((C00PacketKeepAlive)packet);
            return false;
         }

         if (packet instanceof C0FPacketConfirmTransaction) {
            transactions.add((C0FPacketConfirmTransaction)packet);
            return false;
         }
      }

      if (packet instanceof C01PacketChatMessage && !allowChatting.isToggled()) {
         Chat.print("&cCannot send messages while using freecam!");
         return false;
      } else if (packet instanceof C07PacketPlayerDigging && !allowDigging.isToggled()) {
         return false;
      } else if (packet instanceof C02PacketUseEntity && !allowInteracting.isToggled()) {
         return false;
      } else {
         return packet instanceof C08PacketPlayerBlockPlacement && !allowPlacing.isToggled()
            ? false
            : !(packet instanceof C0APacketAnimation) || allowDigging.isToggled() || allowInteracting.isToggled();
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      Minecraft mc = mc();
      if (Chat.inWorld()) {
         if (camera != null) {
            camera.field_70177_z = mc.field_71439_g.field_70177_z;
            camera.field_70126_B = mc.field_71439_g.field_70126_B;
            camera.field_70127_C = mc.field_71439_g.field_70127_C;
            camera.field_70125_A = mc.field_71439_g.field_70125_A;
            if (showArm.isToggled()) {
               mc.field_71439_g.field_71163_h = camera.field_70177_z;
               mc.field_71439_g.field_71154_f = mc.field_71439_g.field_71163_h;
            } else {
               mc.field_71439_g.field_71164_i = 700.0F;
               mc.field_71439_g.field_71155_g = 700.0F;
            }
         }

         if (body != null) {
            Render3D.entityBox(body, 2, Theme.defaultTheme.getRGB(0.0), e.partialTicks);
         }
      }
   }

   public enum Mode {
      Spoof,
      Freeze;
   }
}
