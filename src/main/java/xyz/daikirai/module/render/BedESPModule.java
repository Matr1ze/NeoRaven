package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBed.EnumPartType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.minigames.BedWarsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Theme;
import xyz.daikirai.util.Zoom;

public class BedESPModule extends Module {
   private static ButtonSetting renderSelf;
   public static SliderSetting themeSetting;
   public static SliderSetting range;
   public static SliderSetting rate;
   public static SliderSetting coveringBlocks;
   public static ButtonSetting disableInLobby;
   public static ButtonSetting drawBeam;
   public static ButtonSetting onlyRenderFirstBed;
   public static ButtonSetting optimizeForBedWars;
   public static ButtonSetting renderFullBlock;
   public static ButtonSetting showToolsOnly;
   public static ButtonSetting showWhitelistedCovering;
   public static Theme theme = Theme.DEFAULT;
   public static boolean active;
   private static boolean inBedWars;
   private static long interval;
   private static double lastRate;
   private static double rangeSq;
   private static BlockPos[] first;
   private static final List<BlockPos[]> beds = Collections.synchronizedList(new ArrayList<>());
   private static final Map<BlockPos[], AxisAlignedBB> boxes = new ConcurrentHashMap<>();
   private static final Map<BlockPos[], List<ItemStack>> covering = new ConcurrentHashMap<>();
   private static final Set<BlockPos[]> exposed = ConcurrentHashMap.newKeySet();
   private static final Map<BlockPos[], Long> broken = new ConcurrentHashMap<>();
   private static final MutableBlockPos scanPos = new MutableBlockPos();
   private Timer timer;

   public BedESPModule(int key) {
      super("BedESP", Category.render, key);
   }

   @Override
   public void link() {
      renderSelf = (ButtonSetting)ModuleManager.setting(this, "Render self");
      themeSetting = (SliderSetting)ModuleManager.setting(this, "Theme");
      range = (SliderSetting)ModuleManager.setting(this, "Range");
      rate = (SliderSetting)ModuleManager.setting(this, "Rate");
      disableInLobby = (ButtonSetting)ModuleManager.setting(this, "Disable in lobby");
      drawBeam = (ButtonSetting)ModuleManager.setting(this, "Draw beam");
      onlyRenderFirstBed = (ButtonSetting)ModuleManager.setting(this, "Only render first bed");
      optimizeForBedWars = (ButtonSetting)ModuleManager.setting(this, "Optimize for Bed Wars");
      renderFullBlock = (ButtonSetting)ModuleManager.setting(this, "Render full block");
      coveringBlocks = (SliderSetting)ModuleManager.setting(this, "Covering blocks");
      showToolsOnly = (ButtonSetting)ModuleManager.setting(this, "Show tools only");
      showWhitelistedCovering = (ButtonSetting)ModuleManager.setting(this, "Show whitelisted covering");
   }

   private static void render(BlockPos[] bed, float fade, float pt) {
      AxisAlignedBB bb = boxes.get(bed);
      if (bb != null) {
         boolean own = BedWarsModule.isOwnBed(bed[0]);
         if (drawBeam.isToggled() && !own) {
            BlockPos a = bed[0];
            BlockPos b = bed[1];
            double x = (a.func_177958_n() + b.func_177958_n()) * 0.5;
            double z = (a.func_177952_p() + b.func_177952_p()) * 0.5;
            double y = a.func_177956_o();
            double h = 75.0;
            double w = 0.1;
            if (Render3D.isVisible(x + 0.5 - w, y, z + 0.5 - w, x + 0.5 + w, y + h, z + 0.5 + w)) {
               Render3D.beam(x, y, z, h, w, Theme.FROST.getRGB(0.0), (fade != -1.0F ? fade : 1.0F) * 0.3F);
            }
         }

         if (Render3D.isVisible(bb)) {
            RenderManager rm = mc.func_175598_ae();
            bb = bb.func_72317_d(-rm.field_78730_l, -rm.field_78731_m, -rm.field_78728_n);
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            GL11.glLineWidth(2.0F);
            GlStateManager.func_179090_x();
            GlStateManager.func_179097_i();
            GlStateManager.func_179132_a(false);
            int n = !own ? theme.getRGB(0.0) : Theme.VINE.getRGB(0.0);
            float alpha = fade != -1.0F ? fade : 0.42F;
            float r = (n >> 16 & 0xFF) / 255.0F;
            float g = (n >> 8 & 0xFF) / 255.0F;
            float bl = (n & 0xFF) / 255.0F;
            Render3D.filledBox(bb, r, g, bl, alpha);
            GlStateManager.func_179098_w();
            GlStateManager.func_179126_j();
            GlStateManager.func_179132_a(true);
            GlStateManager.func_179084_k();
            if (coveringBlocks.isNotDefault() && (!own || showWhitelistedCovering.isToggled())) {
               renderCovering(bed, fade, pt);
            }
         }
      }
   }

   private boolean isBed(BlockPos[] bed) {
      return mc.field_71441_e.func_180495_p(bed[0]).func_177230_c() == Blocks.field_150324_C;
   }

   @Override
   public void onEnable() {
      long period = (long)(rate.getMin() * 1000.0);
      this.timer = new Timer();
      this.timer.scheduleAtFixedRate(new BedESPModule.Scan(), 0L, period);
   }

   private static void renderCovering(BlockPos[] bed, float fade, float pt) {
      List<ItemStack> list = covering.get(bed);
      if (list != null && !list.isEmpty()) {
         double sc = coveringBlocks.getInput();
         if (mc.field_71462_r == null && Zoom.isZooming()) {
            sc *= 2.0;
         }

         if (fade != -1.0F) {
            double k = 1.3;
            double t = fade / 0.95;
            if (!(t > 0.55)) {
               sc = k * Math.exp(-5.0 * (1.0 - t));
            } else {
               sc *= k * (1.0 + 0.3 * Math.sin((t - 0.55) * Math.PI / 0.3));
            }
         }

         BlockPos a = bed[0];
         BlockPos b = bed[1];
         double x = (a.func_177958_n() + b.func_177958_n()) * 0.5 + 0.5;
         double y = a.func_177956_o() + 1;
         double z = (a.func_177952_p() + b.func_177952_p()) * 0.5 + 0.5;
         double dx = Render3D.cameraPos[0] - x;
         double dy = Render3D.cameraPos[1] - y;
         double dz = Render3D.cameraPos[2] - z;
         double d = dx * dx + dy * dy + dz * dz;
         if (d < 81.0) {
            sc = Math.max(sc * (9.0 / Math.sqrt(d)), sc);
         }

         Vec3 v = Render3D.project(x, y, z, RenderUtils.scaleFactor, -1.0F);
         if (v != null && v.field_72449_c < 1.0003684) {
            GlStateManager.func_179094_E();
            GlStateManager.func_179139_a(sc, sc, sc);
            float off = -8 * list.size();
            float ix = (float)(v.field_72450_a / sc + off);
            float iy = (float)((v.field_72448_b - 8.0) / sc);
            GL11.glDepthFunc(519);
            int border = exposed.contains(bed) && !broken.containsKey(bed) ? -8327298 : 1509949440;
            RenderUtils.roundedRectBorder(ix - 1.5F, iy - 1.5F, ix + 16 * list.size() + 1.5F, iy + 16.0F + 1.5F, 8.0F, 1509949440, border, border);

            for (ItemStack s : list) {
               RenderUtils.drawItem(s, ix, iy);
               ix += 16.0F;
            }

            GL11.glDepthFunc(515);
            GlStateManager.func_179121_F();
         }

         Render3D.setupCamera(pt);
      }
   }

   private static void clear() {
      first = null;
      beds.clear();
      boxes.clear();
      covering.clear();
      exposed.clear();
      broken.clear();
   }

   private void scan() {
      try {
         int n2 = (int)range.getInput();
         int n3 = n2;
         int px = MathHelper.func_76128_c(mc.field_71439_g.field_70165_t);
         int pz = MathHelper.func_76128_c(mc.field_71439_g.field_70161_v);
         int py;
         if (optimizeForBedWars.isToggled() && inBedWars && BedWarsModule.ownBed != null) {
            py = BedWarsModule.ownBed.func_177956_o();
            n2 = (int)range.getMax();
            n3 = 4;
         } else {
            py = MathHelper.func_76128_c(mc.field_71439_g.field_70163_u);
         }

         rangeSq = n2 * n2 + 2;

         for (int i = n3; i >= -n3; i--) {
            for (int j = -n2; j <= n2; j++) {
               label90:
               for (int k = -n2; k <= n2; k++) {
                  if (!Chat.inWorld()) {
                     return;
                  }

                  scanPos.func_181079_c(px + j, py + i, pz + k);
                  IBlockState state = mc.field_71441_e.func_180495_p(scanPos);
                  if (state.func_177230_c() == Blocks.field_150324_C && state.func_177229_b(BlockBed.field_176472_a) == EnumPartType.FOOT) {
                     if (onlyRenderFirstBed.isToggled()) {
                        if (first != null && samePos(scanPos, first[0])) {
                           return;
                        }

                        BlockPos pos = new BlockPos(scanPos);
                        BlockPos[] bed = new BlockPos[]{pos, pos.func_177972_a((EnumFacing)state.func_177229_b(BlockBed.field_176387_N))};
                        if (this.inRange(bed)) {
                           first = bed;
                           this.box(bed);
                           return;
                        }
                     } else {
                        BlockPos pos = new BlockPos(scanPos);
                        BlockPos[] bed = new BlockPos[]{pos, pos.func_177972_a((EnumFacing)state.func_177229_b(BlockBed.field_176387_N))};
                        if (this.inRange(bed)) {
                           synchronized (beds) {
                              for (BlockPos[] other : beds) {
                                 if (samePos(scanPos, other[0])) {
                                    continue label90;
                                 }
                              }

                              beds.add(bed);
                           }

                           this.box(bed);
                        }
                     }
                  }
               }
            }
         }
      } catch (Exception var17) {
      }
   }

   private static boolean samePos(BlockPos a, BlockPos b) {
      return a == b || a.func_177958_n() == b.func_177958_n() && a.func_177956_o() == b.func_177956_o() && a.func_177952_p() == b.func_177952_p();
   }

   @Override
   public void onDisable() {
      active = false;
      if (this.timer != null) {
         this.timer.cancel();
         this.timer.purge();
         this.timer = null;
      }

      clear();
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc.field_71439_g) {
         clear();
      }
   }

   public static void render(float pt) {
      if (Render3D.showSelf(renderSelf)) {
         Render3D.entityBox(mc.field_71439_g, 2, theme.getRGB(0.0), pt);
      }

      if (!onlyRenderFirstBed.isToggled()) {
         if (!beds.isEmpty()) {
            synchronized (beds) {
               for (BlockPos[] bed : beds) {
                  render(bed, -1.0F, pt);
               }
            }
         }
      } else if (first != null) {
         render(first, -1.0F, pt);
      }

      if (!broken.isEmpty()) {
         long now = System.currentTimeMillis();
         Iterator<Entry<BlockPos[], Long>> it = broken.entrySet().iterator();

         while (it.hasNext()) {
            Entry<BlockPos[], Long> e = it.next();
            long age = now - Math.abs(e.getValue());
            float t = (float)age / 250.0F;
            if (!(t >= 1.0F)) {
               float fade = (float)(0.95 - Math.min(t * 0.95, 0.95));
               render(e.getKey(), fade, pt);
            } else {
               it.remove();
               boxes.remove(e.getKey());
               covering.remove(e.getKey());
               exposed.remove(e.getKey());
            }
         }
      }
   }

   private void box(BlockPos[] bed) {
      double x = bed[0].func_177958_n();
      double y = bed[0].func_177956_o();
      double z = bed[0].func_177952_p();
      double h = renderFullBlock.isToggled() ? 1.0 : 0.5625;
      AxisAlignedBB bb;
      if (bed[0].func_177958_n() != bed[1].func_177958_n()) {
         bb = bed[0].func_177958_n() > bed[1].func_177958_n()
            ? new AxisAlignedBB(x - 1.0, y, z, x + 1.0, y + h, z + 1.0)
            : new AxisAlignedBB(x, y, z, x + 2.0, y + h, z + 1.0);
      } else if (bed[0].func_177952_p() > bed[1].func_177952_p()) {
         bb = new AxisAlignedBB(x, y, z - 1.0, x + 1.0, y + h, z + 1.0);
      } else {
         bb = new AxisAlignedBB(x, y, z, x + 1.0, y + h, z + 2.0);
      }

      boxes.put(bed, bb);
   }

   private void updateCovering(BlockPos[] bed) {
      BlockPos pos = bed[0].func_177984_a();
      IBlockState state = mc.field_71441_e.func_180495_p(pos);
      boolean open;
      if (state.func_177230_c() != Blocks.field_150350_a) {
         open = BlockUtils.exposed(bed[0]) || BlockUtils.exposed(bed[1]);
      } else {
         pos = bed[1].func_177984_a();
         state = mc.field_71441_e.func_180495_p(pos);
         open = true;
      }

      if (!open) {
         exposed.remove(bed);
      } else {
         exposed.add(bed);
      }

      if (state.func_177230_c() == Blocks.field_150350_a) {
         covering.remove(bed);
      } else {
         HashSet<Block> seen = new HashSet<>();
         ArrayList<ItemStack> items = new ArrayList<>();

         for (int i = 0; i < 4; i++) {
            Block block;
            if (i != 0) {
               pos = pos.func_177984_a();
               state = mc.field_71441_e.func_180495_p(pos);
               block = state.func_177230_c();
               if (block == Blocks.field_150350_a) {
                  break;
               }

               if (seen.contains(block)) {
                  continue;
               }
            } else {
               block = state.func_177230_c();
            }

            ItemStack stack = null;
            if (!showToolsOnly.isToggled()) {
               stack = BlockUtils.itemOf(state);
            } else {
               Item tool = null;
               if (block == Blocks.field_150325_L) {
                  tool = Items.field_151097_aZ;
               } else if (block == Blocks.field_150344_f || block == Blocks.field_150364_r || block == Blocks.field_150363_s) {
                  tool = Items.field_151036_c;
               } else if (block == Blocks.field_150377_bs || block == Blocks.field_150405_ch || block == Blocks.field_150406_ce) {
                  tool = Items.field_151035_b;
               } else if (block == Blocks.field_150343_Z) {
                  tool = Items.field_151046_w;
               }

               if (tool != null) {
                  stack = new ItemStack(tool);
               }
            }

            if (stack != null) {
               seen.add(block);
               items.add(0, stack);
            }
         }

         covering.put(bed, items);
      }
   }

   @Override
   public void onUpdate() {
      inBedWars = Hypixel.state == Hypixel.State.BEDWARS_GAME_BED || Hypixel.state == Hypixel.State.BEDWARS_GAME_NO_BED;
      active = inBedWars
         || !Hypixel.onHypixel()
         || !disableInLobby.isToggled()
         || Hypixel.state != Hypixel.State.LOBBY && Hypixel.state != Hypixel.State.BRIDGE_PRACTICE;
      if (first != null) {
         if (this.isBed(first)) {
            if (this.inRange(first)) {
               if (coveringBlocks.isNotDefault()) {
                  this.updateCovering(first);
               }
            } else {
               boxes.remove(first);
               covering.remove(first);
               exposed.remove(first);
               first = null;
            }
         } else {
            broken.put(first, System.currentTimeMillis());
            first = null;
         }
      }

      if (!beds.isEmpty()) {
         for (int i = 0; i < beds.size(); i++) {
            BlockPos[] bed = beds.get(i);
            if (this.isBed(bed)) {
               if (this.inRange(bed)) {
                  if (coveringBlocks.isNotDefault()) {
                     this.updateCovering(beds.get(i));
                  }
               } else {
                  boxes.remove(bed);
                  covering.remove(bed);
                  exposed.remove(bed);
                  beds.remove(i--);
               }
            } else {
               broken.put(bed, System.currentTimeMillis());
               beds.remove(i--);
            }
         }
      }
   }

   private boolean inRange(BlockPos[] bed) {
      double x = mc.field_71439_g.field_70165_t - 0.5;
      double y = mc.field_71439_g.field_70163_u - 0.5;
      double z = mc.field_71439_g.field_70161_v - 0.5;
      double dx = x - bed[0].func_177958_n();
      double dy = y - bed[0].func_177956_o();
      double dz = z - bed[0].func_177952_p();
      double d = dx * dx + dy * dy + dz * dz;
      if (d <= rangeSq) {
         return true;
      }

      if (d > rangeSq + 25.0) {
         return false;
      }

      dx = x - bed[1].func_177958_n();
      dy = y - bed[1].func_177956_o();
      dz = z - bed[1].func_177952_p();
      return dx * dx + dy * dy + dz * dz <= rangeSq;
   }

   @Override
   public void guiUpdate() {
      if (lastRate != rate.getInput()) {
         lastRate = rate.getInput();
         interval = (long)(lastRate * 1000.0 - 10.0);
      }

      theme = Theme.values()[(int)themeSetting.getInput()];
   }

   private final class Scan extends TimerTask {
      private long last;

      private Scan() {
      }

      @Override
      public void run() {
         if (Chat.inWorld()) {
            long now = System.currentTimeMillis();
            if (Math.abs(now - this.last) >= BedESPModule.interval) {
               BedESPModule.this.scan();
               this.last = now;
            }
         }
      }
   }
}
