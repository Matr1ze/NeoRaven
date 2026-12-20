package xyz.daikirai.module.render;

import java.awt.Color;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.util.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

public class ChestESPModule extends Module {
   private ButtonSetting renderSelf;
   public static SliderSetting red;
   public static SliderSetting green;
   public static SliderSetting blue;
   public static ButtonSetting rainbow;
   public static ButtonSetting outline;
   public static ButtonSetting shade;
   public static ButtonSetting disableIfOpened;

   public ChestESPModule(int key) {
      super("ChestESP", Category.render, key);
   }

   @Override
   public void link() {
      this.renderSelf = (ButtonSetting)ModuleManager.setting(this, "Render self");
      red = (SliderSetting)ModuleManager.setting(this, "Red");
      green = (SliderSetting)ModuleManager.setting(this, "Green");
      blue = (SliderSetting)ModuleManager.setting(this, "Blue");
      rainbow = (ButtonSetting)ModuleManager.setting(this, "Rainbow");
      outline = (ButtonSetting)ModuleManager.setting(this, "Outline");
      shade = (ButtonSetting)ModuleManager.setting(this, "Shade");
      disableIfOpened = (ButtonSetting)ModuleManager.setting(this, "Disable if opened");
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         int n = rainbow.isToggled() ? RenderUtils.rainbow(2L) : new Color((int)red.getInput(), (int)green.getInput(), (int)blue.getInput()).getRGB();
         if (Render3D.showSelf(this.renderSelf)) {
            if (shade.isToggled()) {
               Render3D.entityBox(mc.field_71439_g, 2, n, e.partialTicks);
            }

            if (outline.isToggled()) {
               Render3D.entityBox(mc.field_71439_g, 1, n, e.partialTicks);
            }
         }

         for (TileEntity te : mc.field_71441_e.field_147482_g) {
            if (te instanceof TileEntityChest) {
               if (!disableIfOpened.isToggled() || !(((TileEntityChest)te).field_145989_m > 0.0F)) {
                  this.box(te.func_174877_v(), n);
               }
            } else if (te instanceof TileEntityEnderChest && (!disableIfOpened.isToggled() || !(((TileEntityEnderChest)te).field_145972_a > 0.0F))) {
               this.box(te.func_174877_v(), n);
            }
         }
      }
   }

   private void box(BlockPos pos, int n) {
      Render3D.blockBox(
         pos.func_177958_n(),
         pos.func_177956_o(),
         pos.func_177952_p(),
         0.0625F,
         0.0F,
         0.0625F,
         0.9375F,
         0.875F,
         0.9375F,
         n,
         outline.isToggled(),
         shade.isToggled()
      );
   }
}
