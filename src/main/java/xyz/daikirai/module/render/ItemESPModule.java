package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map.Entry;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

public class ItemESPModule extends Module {
   private ButtonSetting renderSelf;
   public static ButtonSetting disableDiamond;
   public static ButtonSetting disableEmerald;
   public static ButtonSetting disableGold;
   public static ButtonSetting disableIron;

   public ItemESPModule(int key) {
      super("ItemESP", Category.render, key);
   }

   @Override
   public void link() {
      this.renderSelf = (ButtonSetting)ModuleManager.setting(this, "Render self");
      disableDiamond = (ButtonSetting)ModuleManager.setting(this, "Disable diamond");
      disableEmerald = (ButtonSetting)ModuleManager.setting(this, "Disable emerald");
      disableGold = (ButtonSetting)ModuleManager.setting(this, "Disable gold");
      disableIron = (ButtonSetting)ModuleManager.setting(this, "Disable iron");
   }

   public static boolean shouldRender(Item item) {
      return !disableIron.isToggled() && item == Items.field_151042_j
         || !disableGold.isToggled() && item == Items.field_151043_k
         || !disableDiamond.isToggled() && item == Items.field_151045_i
         || !disableEmerald.isToggled() && item == Items.field_151166_bC;
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         if (Render3D.showSelf(this.renderSelf)) {
            Render3D.entityBox(mc.field_71439_g, 2, -1, e.partialTicks);
         }

         HashMap<Item, ArrayList<EntityItem>> byItem = new HashMap<>();
         HashMap<Double, Integer> counts = new HashMap<>();

         for (Entity entity : mc.field_71441_e.field_72996_f) {
            if (entity instanceof EntityItem && entity.field_70173_aa >= 3) {
               EntityItem ei = (EntityItem)entity;
               if (ei.func_92059_d().field_77994_a != 0) {
                  Item item = ei.func_92059_d().func_77973_b();
                  if (shouldRender(item)) {
                     int size = ei.func_92059_d().field_77994_a;
                     double key = hash(item, entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
                     Integer count = counts.get(key);
                     if (count == null) {
                        count = size;
                        ArrayList<EntityItem> list = byItem.get(item);
                        if (list == null) {
                           list = new ArrayList<>();
                        }

                        list.add(ei);
                        byItem.put(item, list);
                     } else {
                        count = count + size;
                     }

                     counts.put(key, count);
                  }
               }
            }
         }

         if (!byItem.isEmpty()) {
            Iterator var28 = byItem.entrySet().iterator();

            while (true) {
               Entry<Item, ArrayList<EntityItem>> entry;
               int text;
               int box;
               Item item;
               while (true) {
                  if (!var28.hasNext()) {
                     return;
                  }

                  entry = (Entry<Item, ArrayList<EntityItem>>)var28.next();
                  item = entry.getKey();
                  if (item == Items.field_151042_j) {
                     text = -1;
                     box = -1;
                     break;
                  }

                  if (item == Items.field_151043_k) {
                     box = -331703;
                     text = -152;
                     break;
                  }

                  if (item == Items.field_151045_i) {
                     box = -10362113;
                     text = -7667713;
                     break;
                  }

                  if (item == Items.field_151166_bC) {
                     box = -15216030;
                     text = -14614644;
                     break;
                  }
               }

               for (EntityItem ei : entry.getValue()) {
                  float pt = e.partialTicks;
                  double key = hash(item, ei.field_70165_t, ei.field_70163_u, ei.field_70161_v);
                  double x = ei.field_70142_S + (ei.field_70165_t - ei.field_70142_S) * pt;
                  double y = ei.field_70137_T + (ei.field_70163_u - ei.field_70137_T) * pt;
                  double z = ei.field_70136_U + (ei.field_70161_v - ei.field_70136_U) * pt;
                  double dx = mc.field_71439_g.field_70142_S + (mc.field_71439_g.field_70165_t - mc.field_71439_g.field_70142_S) * pt - x;
                  double dy = mc.field_71439_g.field_70137_T + (mc.field_71439_g.field_70163_u - mc.field_71439_g.field_70137_T) * pt - y;
                  double dz = mc.field_71439_g.field_70136_U + (mc.field_71439_g.field_70161_v - mc.field_71439_g.field_70136_U) * pt - z;
                  double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                  render(box, text, counts.get(key), x, y, z, dist);
               }
            }
         }
      }
   }

   public static void render(int n, int n2, int count, double d, double d2, double d3, double dist) {
      RenderManager rm = mc.func_175598_ae();
      d -= rm.field_78730_l;
      d2 -= rm.field_78731_m;
      d3 -= rm.field_78728_n;
      GL11.glPushMatrix();
      GL11.glBlendFunc(770, 771);
      GL11.glEnable(3042);
      GL11.glLineWidth(2.0F);
      GL11.glDisable(3553);
      GL11.glDisable(2929);
      GL11.glDepthMask(false);
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      float f4 = Math.min(Math.max(0.2F, (float)(0.01F * dist)), 0.4F);
      AxisAlignedBB bb = new AxisAlignedBB(d - f4, d2, d3 - f4, d + f4, d2 + f4 * 2.0F, d3 + f4);
      Render3D.filledBox(bb, r, g, b, 0.56F);
      GL11.glEnable(3553);
      GL11.glEnable(2929);
      GL11.glDepthMask(true);
      GL11.glDisable(3042);
      GL11.glPopMatrix();
      GlStateManager.func_179094_E();
      GlStateManager.func_179137_b((float)d, (float)d2 + 0.3, (float)d3);
      GlStateManager.func_179114_b(-rm.field_78735_i, 0.0F, 1.0F, 0.0F);
      GlStateManager.func_179114_b(rm.field_78732_j, 1.0F, 0.0F, 0.0F);
      float scale = Math.min(Math.max(0.02266667F, (float)(0.0015F * dist)), 0.07F);
      GlStateManager.func_179152_a(-scale, -scale, -scale);
      GlStateManager.func_179132_a(false);
      GlStateManager.func_179097_i();
      String s = String.valueOf(count);
      int half = mc.field_71466_p.func_78256_a(s) / 2;
      float tx = -half + scale * 3.5F;
      float ty = -(123.805F * scale - 2.47494F);
      mc.field_71466_p.func_175065_a(s, tx, ty, n2, true);
      GlStateManager.func_179126_j();
      GlStateManager.func_179132_a(true);
      RenderUtils.resetColor();
      GlStateManager.func_179121_F();
   }

   public static double hash(Item item, double d, double d2, double d3) {
      double h = Hypixel.positionHash(d, d2, d3);
      if (item == Items.field_151042_j) {
         h += 0.155;
      } else if (item == Items.field_151043_k) {
         h += 0.255;
      } else if (item == Items.field_151045_i) {
         h += 0.355;
      } else if (item == Items.field_151166_bC) {
         h += 0.455;
      }

      return h;
   }
}
