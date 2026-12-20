package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Render3D;

public class XrayModule extends Module {
   public static SliderSetting range;
   public static SliderSetting rate;
   private double lastRate;
   private double lastRange;
   private long interval;
   private double rangeSq;
   private Timer timer;
   private final List<BlockPos> found = Collections.synchronizedList(new ArrayList<>());

   public XrayModule(int key) {
      super("Xray", Category.render, key);
   }

   @Override
   public void link() {
      range = (SliderSetting)ModuleManager.setting(this, "Range");
      rate = (SliderSetting)ModuleManager.setting(this, "Rate");

      for (XrayModule.Ore o : XrayModule.Ore.values()) {
         o.setting = (ButtonSetting)ModuleManager.setting(this, o.label);
      }
   }

   private boolean stale(BlockPos pos) {
      if (!this.inRange(pos)) {
         return true;
      }

      Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
      return block == null || !this.wanted(block);
   }

   @Override
   public void onEnable() {
      long period = (long)(rate.getMin() * 1000.0);
      this.timer = new Timer();
      this.timer.scheduleAtFixedRate(new XrayModule.Scan(), 0L, period);
   }

   @Override
   public void onUpdate() {
      if (!this.found.isEmpty()) {
         synchronized (this.found) {
            this.found.removeIf(this::stale);
         }
      }
   }

   @Override
   public void guiUpdate() {
      if (this.lastRange != range.getInput()) {
         this.lastRange = range.getInput();
         this.rangeSq = this.lastRange * this.lastRange + 2.0;
      }

      if (this.lastRate != rate.getInput()) {
         this.lastRate = rate.getInput();
         this.interval = (long)(this.lastRate * 1000.0 - 10.0);
      }
   }

   private int color(Block block) {
      for (XrayModule.Ore o : XrayModule.Ore.values()) {
         if (o.isBlock(block)) {
            return o.color;
         }
      }

      return -1;
   }

   private boolean inRange(BlockPos pos) {
      return mc.field_71439_g.func_174818_b(pos) <= this.rangeSq;
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (!this.found.isEmpty() && Chat.inWorld()) {
         synchronized (this.found) {
            for (BlockPos pos : this.found) {
               Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
               Render3D.block(pos, this.color(block), false, true);
            }
         }
      }
   }

   @Override
   public void onDisable() {
      if (this.timer != null) {
         this.timer.cancel();
         this.timer.purge();
         this.timer = null;
      }

      this.found.clear();
   }

   private void scan() {
      int n = (int)range.getInput();

      for (int i = n; i >= -n; i--) {
         for (int j = -n; j <= n; j++) {
            label71:
            for (int k = -n; k <= n; k++) {
               if (!Chat.inWorld()) {
                  return;
               }

               BlockPos pos = new BlockPos(mc.field_71439_g.field_70165_t + j, mc.field_71439_g.field_70163_u + i, mc.field_71439_g.field_70161_v + k);
               if (this.inRange(pos)) {
                  Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
                  if (block != null && this.wanted(block)) {
                     synchronized (this.found) {
                        for (BlockPos p : this.found) {
                           if (pos == p
                              || pos.func_177958_n() == p.func_177958_n()
                                 && pos.func_177956_o() == p.func_177956_o()
                                 && pos.func_177952_p() == p.func_177952_p()) {
                              continue label71;
                           }
                        }

                        this.found.add(pos);
                     }
                  }
               }
            }
         }
      }
   }

   private boolean wanted(Block block) {
      for (XrayModule.Ore o : XrayModule.Ore.values()) {
         if (o.isBlock(block)) {
            return o.setting.isToggled();
         }
      }

      return false;
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc.field_71439_g) {
         this.found.clear();
      }
   }

   public enum Ore {
      COAL("Coal", -16777216, Blocks.field_150365_q, Blocks.field_150402_ci),
      DIAMOND("Diamond", -16711681, Blocks.field_150482_ag, Blocks.field_150484_ah),
      EMERALD("Emerald", -16711936, Blocks.field_150412_bA, Blocks.field_150475_bE),
      GOLD("Gold", -256, Blocks.field_150352_o, Blocks.field_150340_R),
      IRON("Iron", -1, Blocks.field_150366_p, Blocks.field_150339_S),
      LAPIS("Lapis", -16776961, Blocks.field_150369_x, Blocks.field_150368_y),
      OBSIDIAN("Obsidian", -7273744, Blocks.field_150343_Z, null),
      REDSTONE("Redstone", -65536, Blocks.field_150450_ax, Blocks.field_150451_bX),
      SPAWNER("Spawner", -43213, Blocks.field_150474_ac, null);

      public final String label;
      public final int color;
      private final Block a;
      private final Block b;
      public ButtonSetting setting;

      Ore(String label, int color, Block a, Block b) {
         this.label = label;
         this.color = color;
         this.a = a;
         this.b = b;
      }

      public boolean isBlock(Block block) {
         return block == this.a || this.b != null && block == this.b;
      }
   }

   private final class Scan extends TimerTask {
      private long last;

      private Scan() {
      }

      @Override
      public void run() {
         if (Chat.inWorld()) {
            long now = System.currentTimeMillis();
            if (Math.abs(now - this.last) >= XrayModule.this.interval) {
               XrayModule.this.scan();
               this.last = now;
            }
         }
      }
   }
}
