package xyz.daikirai.module.movement;

import java.awt.Color;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.TeleportPath;

public class TeleportModule extends Module {
   public static ButtonSetting rightClickTeleport;
   public static ButtonSetting highlightTarget;
   public static ButtonSetting highlightPath;
   private ArrayList<TeleportPath.Point> path = new ArrayList<>();
   private BlockPos target;

   public TeleportModule(int key) {
      super("Teleport", Category.movement, key);
   }

   @Override
   public void link() {
      rightClickTeleport = (ButtonSetting)ModuleManager.setting(this, "Right click teleport");
      highlightTarget = (ButtonSetting)ModuleManager.setting(this, "Highlight target");
      highlightPath = (ButtonSetting)ModuleManager.setting(this, "Highlight path");
   }

   private static MovingObjectPosition lookBlock() {
      MovingObjectPosition m = BotCheck.rayTraceBlocks(150.0);
      return m != null && m.field_72313_a == MovingObjectType.BLOCK ? m : null;
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (rightClickTeleport.enabled && highlightTarget.enabled && this.target != null && Chat.inWorld()) {
         Render3D.block(this.target, Color.orange.getRGB(), true, true);
         if (highlightPath.enabled) {
            int n = 0;

            for (TeleportPath.Point p : this.path) {
               if (n >= 175) {
                  break;
               }

               Render3D.block(new BlockPos(p.x, p.y, p.z), Color.yellow.getRGB(), false, true);
               n++;
            }
         }
      }
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (rightClickTeleport.enabled && highlightTarget.enabled) {
         MovingObjectPosition m = lookBlock();
         if (m != null) {
            this.target = m.func_178782_a();
            if (highlightPath.enabled) {
               this.path = TeleportPath.path(
                  new TeleportPath.Point(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v),
                  new TeleportPath.Point(this.target.func_177958_n(), this.target.func_177956_o() + 2, this.target.func_177952_p())
               );
            }
         }
      }
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.button == 1 && e.buttonstate && rightClickTeleport.enabled && Chat.inWorld()) {
         MovingObjectPosition m = lookBlock();
         if (m != null) {
            this.target = m.func_178782_a();
            TeleportPath.teleport(this.target, true);
         }
      }
   }

   @Override
   public void onEnable() {
      this.target = null;
      this.path.clear();
      if (!rightClickTeleport.enabled) {
         MovingObjectPosition m = lookBlock();
         if (m == null) {
            this.disable();
         } else {
            TeleportPath.teleport(m.func_178782_a(), true);
            this.disable();
         }
      }
   }
}
