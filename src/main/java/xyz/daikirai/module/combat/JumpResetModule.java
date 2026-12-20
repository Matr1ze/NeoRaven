package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationManager;

public class JumpResetModule extends Module {
   public static JumpResetModule instance;
   public static SliderSetting chance;
   public static ButtonSetting minimizeVertical;
   public static ButtonSetting onlyWhileTargeting;
   public static boolean pending;
   private static boolean explosion;
   private static double kbX;
   private static double kbZ;
   private static int kbY;

   public JumpResetModule(int key) {
      super("Jump Reset", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      chance = (SliderSetting)ModuleManager.setting(this, "Chance");
      minimizeVertical = (ButtonSetting)ModuleManager.setting(this, "Minimize vertical");
      onlyWhileTargeting = (ButtonSetting)ModuleManager.setting(this, "Only while targeting");
   }

   public static boolean on() {
      return instance != null && instance.isEnabled();
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (!(packet instanceof S27PacketExplosion)) {
         return true;
      }

      S27PacketExplosion p = (S27PacketExplosion)packet;
      if (Minecraft.func_71410_x().field_71439_g.func_70092_e(p.func_149148_f(), p.func_149143_g(), p.func_149145_h()) > 36.0) {
         return true;
      }

      explosion = true;
      return true;
   }

   @Override
   public void onDisable() {
      explosion = false;
      pending = false;
   }

   @Override
   public void onKnockback(S12PacketEntityVelocity p, long now) {
      if (!explosion) {
         if (!minimizeVertical.enabled || p.func_149410_e() >= 3000L) {
            kbX = p.func_149411_d() / 8000.0;
            kbY = p.func_149410_e();
            kbZ = p.func_149409_f() / 8000.0;
            pending = true;
         }
      }
   }

   @Override
   public void onUpdateEntityActionState() {
      Minecraft mc = Minecraft.func_71410_x();
      if (pending) {
         pending = false;
         if (!mc.field_71439_g.field_70122_E || !mc.field_71439_g.func_70051_ag()) {
            return;
         }

         if (PlayerUtils.inLiquid() || mc.field_71439_g.func_70115_ae() || mc.field_71439_g.func_70644_a(Potion.field_76430_j)) {
            return;
         }

         if (onlyWhileTargeting.enabled && !PlayerUtils.targetMatches(1)) {
            return;
         }

         if (chance.getInput() != 100.0 && !(Math.random() < chance.getInput() / 100.0)) {
            return;
         }

         if (!helps()) {
            return;
         }

         mc.field_71439_g.func_70637_d(true);
      }
   }

   private static boolean helps() {
      if (kbX == 0.0 && kbZ == 0.0) {
         return false;
      }

      double kb = Math.sqrt(kbX * kbX + kbZ * kbZ);
      float yaw = MathHelper.func_76142_g(RotationManager.movementYaw());
      double after = withJump(kbX, kbZ, yaw);
      double less = (kb - after) / kb;
      return less >= 0.03;
   }

   @Override
   public void onUpdate() {
      explosion = false;
   }

   private static double withJump(double x, double z, float yaw) {
      double r = Math.toRadians(yaw);
      double nx = x + -Math.sin(r) * 0.2;
      double nz = z + Math.cos(r) * 0.2;
      return Math.sqrt(nx * nx + nz * nz);
   }
}
