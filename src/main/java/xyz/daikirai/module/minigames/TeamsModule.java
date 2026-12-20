package xyz.daikirai.module.minigames;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.util.IChatComponent;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.SliderSetting;

public class TeamsModule extends Module {
   public static final int MODE_NAME_COLOR = 0;
   public static final int MODE_ARMOR_COLOR = 1;
   public static final int MODE_PATTERN = 2;
   public static final int MODE_VANILLA = 3;
   public static final int MODE_NONE = 4;
   private static final Pattern DEFAULT_PATTERN = Pattern.compile("\\[[A-Z]\\]");
   public static TeamsModule instance;
   private static SliderSetting mode;

   public TeamsModule(int key) {
      super("Teams", Category.minigames, key);
      instance = this;
   }

   @Override
   public void link() {
      mode = (SliderSetting)ModuleManager.setting(this, "Mode");
   }

   public static int mode() {
      return mode == null ? 0 : (int)Math.round(mode.getInput());
   }

   public static boolean isTeammate(EntityLivingBase entity) {
      if (entity == null || mc.field_71439_g == null) {
         return false;
      }

      if (entity == mc.field_71439_g) {
         return true;
      }

      switch (mode()) {
         case 1:
            return armorColorMatches(entity);
         case 2:
            return patternMatches(entity);
         case 3:
            return entity.func_142014_c(mc.field_71439_g);
         case 4:
            return false;
         default:
            return Hypixel.hypixelTeam(entity) || nameColorMatches(entity);
      }
   }

   static boolean nameColorMatches(EntityLivingBase entity) {
      ScorePlayerTeam own = teamOf(mc.field_71439_g);
      if (own == null) {
         return false;
      }

      ScorePlayerTeam other = teamOf(entity);
      return other != null && own.func_96668_e().equals(other.func_96668_e());
   }

   static boolean armorColorMatches(EntityLivingBase entity) {
      ItemStack own = helmet(mc.field_71439_g);
      ItemStack other = helmet(entity);
      return isDyedLeatherHelmet(own) && isDyedLeatherHelmet(other)
         ? ((ItemArmor)own.func_77973_b()).func_82814_b(own) == ((ItemArmor)other.func_77973_b()).func_82814_b(other)
         : false;
   }

   static boolean patternMatches(EntityLivingBase entity) {
      IChatComponent other = entity.func_145748_c_();
      IChatComponent own = mc.field_71439_g.func_145748_c_();
      if (other != null && own != null) {
         Matcher theirs = DEFAULT_PATTERN.matcher(other.func_150254_d());
         if (!theirs.find()) {
            return false;
         }

         Matcher ours = DEFAULT_PATTERN.matcher(own.func_150254_d());
         return ours.find() && ours.group().equalsIgnoreCase(theirs.group());
      } else {
         return false;
      }
   }

   private static ScorePlayerTeam teamOf(EntityLivingBase entity) {
      if (entity == null) {
         return null;
      }

      try {
         ScorePlayerTeam team = (ScorePlayerTeam)entity.func_96124_cp();
         if (team != null) {
            return team;
         }
      } catch (RuntimeException var2) {
      }

      if (mc.func_147114_u() != null) {
         NetworkPlayerInfo info = mc.func_147114_u().func_175102_a(entity.func_110124_au());
         if (info != null) {
            return info.func_178850_i();
         }
      }

      return null;
   }

   private static ItemStack helmet(EntityLivingBase entity) {
      return entity == null ? null : entity.func_71124_b(4);
   }

   private static boolean isDyedLeatherHelmet(ItemStack stack) {
      return stack != null && stack.func_77973_b() == Items.field_151024_Q ? Items.field_151024_Q.func_82816_b_(stack) : false;
   }
}
