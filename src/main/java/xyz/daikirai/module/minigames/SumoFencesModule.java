package xyz.daikirai.module.minigames;

import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public class SumoFencesModule extends Module {
   public static SliderSetting fenceHeight;
   public static SliderSetting blockType;
   public static DescriptionSetting modeDesc;
   private final List<String> maps = Arrays.asList("Sumo", "Space Mine", "White Crystal");
   private static final String SUMO_MODE = "Mode: Sumo Duel";
   private static final List<BlockPos> FENCE = Arrays.asList(
      new BlockPos(9, 65, -2),
      new BlockPos(9, 65, -1),
      new BlockPos(9, 65, 0),
      new BlockPos(9, 65, 1),
      new BlockPos(9, 65, 2),
      new BlockPos(9, 65, 3),
      new BlockPos(8, 65, 3),
      new BlockPos(8, 65, 4),
      new BlockPos(8, 65, 5),
      new BlockPos(7, 65, 5),
      new BlockPos(7, 65, 6),
      new BlockPos(7, 65, 7),
      new BlockPos(6, 65, 7),
      new BlockPos(5, 65, 7),
      new BlockPos(5, 65, 8),
      new BlockPos(4, 65, 8),
      new BlockPos(3, 65, 8),
      new BlockPos(3, 65, 9),
      new BlockPos(2, 65, 9),
      new BlockPos(1, 65, 9),
      new BlockPos(0, 65, 9),
      new BlockPos(-1, 65, 9),
      new BlockPos(-2, 65, 9),
      new BlockPos(-3, 65, 9),
      new BlockPos(-3, 65, 8),
      new BlockPos(-4, 65, 8),
      new BlockPos(-5, 65, 8),
      new BlockPos(-5, 65, 7),
      new BlockPos(-6, 65, 7),
      new BlockPos(-7, 65, 7),
      new BlockPos(-7, 65, 6),
      new BlockPos(-7, 65, 5),
      new BlockPos(-8, 65, 5),
      new BlockPos(-8, 65, 4),
      new BlockPos(-8, 65, 3),
      new BlockPos(-9, 65, 3),
      new BlockPos(-9, 65, 2),
      new BlockPos(-9, 65, 1),
      new BlockPos(-9, 65, 0),
      new BlockPos(-9, 65, -1),
      new BlockPos(-9, 65, -2),
      new BlockPos(-9, 65, -3),
      new BlockPos(-8, 65, -3),
      new BlockPos(-8, 65, -4),
      new BlockPos(-8, 65, -5),
      new BlockPos(-7, 65, -5),
      new BlockPos(-7, 65, -6),
      new BlockPos(-7, 65, -7),
      new BlockPos(-6, 65, -7),
      new BlockPos(-5, 65, -7),
      new BlockPos(-5, 65, -8),
      new BlockPos(-4, 65, -8),
      new BlockPos(-3, 65, -8),
      new BlockPos(-3, 65, -9),
      new BlockPos(-2, 65, -9),
      new BlockPos(-1, 65, -9),
      new BlockPos(0, 65, -9),
      new BlockPos(1, 65, -9),
      new BlockPos(2, 65, -9),
      new BlockPos(3, 65, -9),
      new BlockPos(3, 65, -8),
      new BlockPos(4, 65, -8),
      new BlockPos(5, 65, -8),
      new BlockPos(5, 65, -7),
      new BlockPos(6, 65, -7),
      new BlockPos(7, 65, -7),
      new BlockPos(7, 65, -6),
      new BlockPos(7, 65, -5),
      new BlockPos(8, 65, -5),
      new BlockPos(8, 65, -4),
      new BlockPos(8, 65, -3),
      new BlockPos(9, 65, -3)
   );
   private IBlockState state = Blocks.field_180407_aO.func_176223_P();
   private Timer timer;

   public SumoFencesModule(int key) {
      super("Sumo Fences", Category.minigames, key);
   }

   @Override
   public void link() {
      fenceHeight = (SliderSetting)ModuleManager.setting(this, "Fence height");
      blockType = (SliderSetting)ModuleManager.setting(this, "Block type");
      modeDesc = (DescriptionSetting)ModuleManager.setting(this, "Mode: Oak fence");
   }

   public static List<String> scoreLines() {
      Minecraft mc = Minecraft.func_71410_x();
      ArrayList<String> out = new ArrayList<>();
      if (mc.field_71441_e == null) {
         return out;
      }

      Scoreboard sb = mc.field_71441_e.func_96441_U();
      if (sb == null) {
         return out;
      }

      ScoreObjective obj = sb.func_96539_a(1);
      if (obj == null) {
         return out;
      }

      Collection<Score> all = sb.func_96534_i(obj);
      ArrayList<Score> filtered = new ArrayList<>();

      for (Score s : all) {
         if (s != null && s.func_96653_e() != null && !s.func_96653_e().startsWith("#")) {
            filtered.add(s);
         }
      }

      for (Score s : filtered.size() > 15 ? Lists.newArrayList(Iterables.skip(filtered, all.size() - 15)) : filtered) {
         ScorePlayerTeam team = sb.func_96509_i(s.func_96653_e());
         out.add(ScorePlayerTeam.func_96667_a(team, s.func_96653_e()));
      }

      return out;
   }

   private boolean inSumo() {
      if (Hypixel.onHypixel()) {
         for (String line : scoreLines()) {
            String s = Chat.strip(line);
            if (s.startsWith("Map:")) {
               if (this.maps.contains(s.substring(5))) {
                  return true;
               }
            } else if (s.equals("Mode: Sumo Duel")) {
               return true;
            }
         }
      }

      return false;
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (e.buttonstate && (e.button == 0 || e.button == 1) && Chat.inWorld() && this.inSumo()) {
         MovingObjectPosition mop = mc.field_71476_x;
         if (mc.field_71476_x != null && mop.field_72313_a == MovingObjectType.BLOCK) {
            int x = mop.func_178782_a().func_177958_n();
            int z = mop.func_178782_a().func_177952_p();

            for (BlockPos p : FENCE) {
               if (p.func_177958_n() == x && p.func_177952_p() == z) {
                  e.setCanceled(true);
                  if (e.button == 0) {
                     PlayerUtils.restartSwing();
                  }

                  Mouse.poll();
                  break;
               }
            }
         }
      }
   }

   @Override
   public void onEnable() {
      this.timer = new Timer();
      this.timer.scheduleAtFixedRate(new TimerTask() {
         @Override
         public void run() {
            Minecraft mc = Minecraft.func_71410_x();
            if (SumoFencesModule.this.inSumo()) {
               for (BlockPos p : SumoFencesModule.FENCE) {
                  for (int n = 0; n < SumoFencesModule.fenceHeight.getInput(); n++) {
                     if (mc.field_71441_e == null) {
                        return;
                     }

                     BlockPos q = new BlockPos(p.func_177958_n(), p.func_177956_o() + n, p.func_177952_p());
                     if (mc.field_71441_e.func_180495_p(q).func_177230_c() == Blocks.field_150350_a) {
                        mc.field_71441_e.func_175656_a(q, SumoFencesModule.this.state);
                     }
                  }
               }
            }
         }
      }, 0L, 500L);
   }

   @Override
   public void guiUpdate() {
      switch ((int)blockType.getInput()) {
         case 1:
            this.state = Blocks.field_180407_aO.func_176223_P();
            modeDesc.setDesc("Mode: Oak fence");
            break;
         case 2:
            this.state = Blocks.field_150362_t.func_176223_P();
            modeDesc.setDesc("Mode: Leaves");
            break;
         case 3:
            this.state = Blocks.field_150359_w.func_176223_P();
            modeDesc.setDesc("Mode: Glass");
            break;
         case 4:
            this.state = Blocks.field_180401_cv.func_176223_P();
            modeDesc.setDesc("Mode: Barrier");
      }
   }

   @Override
   public void onDisable() {
      Minecraft mc = Minecraft.func_71410_x();
      if (this.timer != null) {
         this.timer.cancel();
         this.timer.purge();
         this.timer = null;
      }

      for (BlockPos p : FENCE) {
         for (int n = 0; n < fenceHeight.getInput(); n++) {
            BlockPos q = new BlockPos(p.func_177958_n(), p.func_177956_o() + n, p.func_177952_p());
            if (mc.field_71441_e.func_180495_p(q).func_177230_c() == this.state) {
               mc.field_71441_e.func_175656_a(q, Blocks.field_150350_a.func_176223_P());
            }
         }
      }
   }
}
