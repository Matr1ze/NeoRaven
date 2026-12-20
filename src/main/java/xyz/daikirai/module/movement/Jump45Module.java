package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Sounds;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;

public class Jump45Module extends Module {
   public static Jump45Module instance;
   public static ButtonSetting flying;
   public static ButtonSetting holdingBlocks;
   public static ButtonSetting holdingBow;
   public static ButtonSetting holdingThrowable;
   public static ButtonSetting holdingRod;
   public static ButtonSetting inLiquid;
   public static ButtonSetting targeting;
   public static boolean rotating;
   private static float offset;

   public Jump45Module(int key) {
      super("45 Jump", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      flying = (ButtonSetting)ModuleManager.setting(this, "Flying");
      holdingBlocks = (ButtonSetting)ModuleManager.setting(this, "Holding blocks");
      holdingBow = (ButtonSetting)ModuleManager.setting(this, "Holding bow");
      holdingThrowable = (ButtonSetting)ModuleManager.setting(this, "Holding throwable");
      holdingRod = (ButtonSetting)ModuleManager.setting(this, "Holding rod");
      inLiquid = (ButtonSetting)ModuleManager.setting(this, "In liquid");
      targeting = (ButtonSetting)ModuleManager.setting(this, "Targeting");
   }

   @Override
   public void onDisable() {
      rotating = false;
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      Minecraft mc = Minecraft.func_71410_x();
      if (shouldRotate()) {
         if (!rotating) {
            rotating = true;
            offset = 45.0F + Sounds.random(-0.3F, 0.3F);
         }

         return new float[]{mc.field_71439_g.field_70177_z + offset, mc.field_71439_g.field_70125_A};
      } else {
         rotating = false;
         return null;
      }
   }

   private static boolean shouldRotate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71439_g.field_70122_E || !mc.field_71439_g.func_70051_ag()) {
         return false;
      }

      if (!PacketUtils.noInteractionOrBreak()) {
         return false;
      }

      float strafe = 0.0F;
      if (mc.field_71474_y.field_74370_x.func_151470_d()) {
         strafe++;
      }

      if (mc.field_71474_y.field_74366_z.func_151470_d()) {
         strafe--;
      }

      if (strafe != 0.0F) {
         return false;
      }

      if (flying.enabled && mc.field_71439_g.field_71075_bZ.field_75100_b) {
         return false;
      }

      if (inLiquid.enabled && PlayerUtils.inLiquid()) {
         return false;
      }

      ItemStack stack = mc.field_71439_g.func_70694_bm();
      Item item = stack == null ? null : stack.func_77973_b();
      if (item != null) {
         if (holdingBlocks.enabled && ItemUtils.isScaffoldBlock(stack)) {
            return false;
         }

         if (holdingBow.enabled && item == Items.field_151031_f) {
            return false;
         }

         if (holdingThrowable.enabled && ItemUtils.isThrowable(stack)) {
            return false;
         }

         if (holdingRod.enabled && item == Items.field_151112_aM) {
            return false;
         }
      }

      return !targeting.enabled || !PlayerUtils.targetMatches(2);
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (rotating && e.buttonstate && (e.button == 0 || e.button == 1) && mc.field_71460_t != null) {
         float f = mc.field_71439_g.field_70759_as;
         mc.field_71439_g.field_70759_as = mc.field_71439_g.field_70177_z;
         mc.field_71460_t.func_78473_a(1.0F);
         if (mc.field_71476_x == null || mc.field_71476_x.field_72313_a == MovingObjectType.MISS) {
            mc.field_71439_g.field_70759_as = f;
         }
      }
   }
}
