package xyz.daikirai.module.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.event.HoverEvent;
import net.minecraft.event.HoverEvent.Action;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public class AntiBotModule extends Module {
   public static AntiBotModule instance;
   public static SliderSetting spawnDelay;
   public static SliderSetting respawnDelay;
   public static SliderSetting pitSpawn;
   public static ButtonSetting printWorldJoin;
   public static long respawnTime;

   public AntiBotModule(int key) {
      super("AntiBot", Category.world, key);
      instance = this;
   }

   @Override
   public void link() {
      spawnDelay = (SliderSetting)ModuleManager.setting(this, "Delay (spawn)");
      respawnDelay = (SliderSetting)ModuleManager.setting(this, "Delay (respawn)");
      pitSpawn = (SliderSetting)ModuleManager.setting(this, "Pit spawn");
      printWorldJoin = (ButtonSetting)ModuleManager.setting(this, "Print world join");
   }

   private static boolean enabled() {
      return instance != null && instance.isEnabled();
   }

   @Override
   public void onDisable() {
      BotCheck.recentlySpawned.clear();
      BotCheck.resetWatchdog();
      respawnTime = 0L;
   }

   @Override
   public void onChat(ClientChatReceivedEvent e, String s) {
      if (respawnDelay.isNotDefault() && s.equals("You have respawned!")) {
         respawnTime = System.currentTimeMillis();
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity != Minecraft.func_71410_x().field_71439_g && e.entity instanceof EntityPlayer) {
         EntityPlayer p = (EntityPlayer)e.entity;
         if (spawnDelay.isNotDefault()) {
            BotCheck.recentlySpawned.put(p, System.currentTimeMillis());
         }

         if (printWorldJoin.enabled) {
            printJoin(p, false);
         }
      }
   }

   @Override
   public void onUpdate() {
      if (!BotCheck.recentlySpawned.isEmpty() && Minecraft.func_71410_x().field_71439_g.field_70173_aa % 2 == 0) {
         long now = System.currentTimeMillis();
         BotCheck.recentlySpawned.values().removeIf(t -> t.longValue() < now - spawnDelay.getInput() * 1000.0);
      }
   }

   public static boolean ignored(Entity entity) {
      if (enabled()) {
         if (pitSpawn.isNotDefault() && entity.field_70163_u >= pitSpawn.getInput()) {
            return true;
         }

         double d;
         if (respawnTime != 0L && (d = respawnDelay.getInput() * 1000.0) > 0.0 && System.currentTimeMillis() - respawnTime < d) {
            return true;
         }
      }

      return false;
   }

   public static void printJoin(EntityPlayer p, boolean watchdog) {
      Minecraft mc = Minecraft.func_71410_x();
      String s = "&7Entity &b" + p.func_145782_y() + " &7joined: &r" + p.func_145748_c_().func_150260_c() + (watchdog ? " &7(&cwatchdog&7)" : "");

      try {
         ChatComponentText text = new ChatComponentText(Chat.color(Chat.prefix() + s));
         String hover = "&ename: &r"
            + p.func_70005_c_()
            + "\n&edisplay name: &r"
            + p.func_145748_c_().func_150260_c()
            + "\n&estripped: &r"
            + Chat.strip(p.func_145748_c_().func_150260_c())
            + "\n&euuid: &7"
            + p.func_110124_au()
            + "\n&ex: &7"
            + p.field_70165_t
            + "\n&ey: &7"
            + p.field_70163_u
            + "\n&ez: &7"
            + p.field_70161_v
            + "\n&eyaw: &7"
            + p.field_70177_z
            + "\n&epitch: &7"
            + p.field_70125_A
            + "\n&ehealth: &7"
            + p.func_110143_aJ()
            + "\n&ehurt time: &7"
            + p.field_70737_aN
            + "/"
            + p.field_70738_aO
            + "\n&einvisible: &7"
            + p.func_82150_aj()
            + "\n&eitem: &7"
            + (p.func_70694_bm() == null ? "null" : p.func_70694_bm().func_82833_r())
            + (watchdog ? "" : "\n&ebot: &7" + BotCheck.isBot(p, false));
         Team team = p.func_96124_cp();
         if (team != null) {
            hover = hover + "\n&eteam: &7" + team.func_96661_b();
         } else {
            hover = hover + "\n&eteam: &7null";
         }

         NetworkPlayerInfo info = Hypixel.info(p);
         if (info != null) {
            hover = hover + "\n&etablist: &7true";
            ScorePlayerTeam t = info.func_178850_i();
            hover = hover + "\n&enetwork team: &7" + (t == null ? "null" : t.func_96669_c()) + "\n&eping: &7" + info.func_178853_c();
         } else {
            hover = hover + "\ntablist: false";
         }

         ChatStyle style = new ChatStyle();
         style.func_150209_a(new HoverEvent(Action.SHOW_TEXT, new ChatComponentText(Chat.color(hover))));
         text.func_150255_a(style);
         mc.field_71439_g.func_145747_a(text);
      } catch (Exception ex) {
         Chat.moduleMessage(instance, s + " &7(&c" + ex.getClass().getSimpleName() + "&7)");
      }
   }
}
