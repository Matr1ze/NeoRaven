package xyz.daikirai.module.minigames;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.PlayerUtils;

public class AutoWhoModule extends Module {
   public static AutoWhoModule instance;
   private static final Logger LOG = LogManager.getLogger();
   private static final String COMMAND = "/who";
   public static ButtonSetting artificial;
   public static ButtonSetting hideMessage;
   public static ButtonSetting runBedWarsInGame;
   private static boolean joined;
   private static boolean requested;
   public static long bedWarsAt;

   public AutoWhoModule(int key) {
      super("AutoWho", Category.minigames, key);
      instance = this;
   }

   @Override
   public void link() {
      artificial = (ButtonSetting)ModuleManager.setting(this, "Artificial");
      hideMessage = (ButtonSetting)ModuleManager.setting(this, "Hide message");
      runBedWarsInGame = (ButtonSetting)ModuleManager.setting(this, "Run BedWars in game");
   }

   public static void request() {
      requested = true;
   }

   @Override
   public void onPreUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (joined && System.currentTimeMillis() - Hypixel.joinedAt > 500L) {
         joined = false;
         if (runBedWarsInGame.enabled && Hypixel.state == Hypixel.State.BEDWARS_PREGAME) {
            return;
         }

         ItemStack s = mc.field_71439_g.field_71071_by.func_70301_a(8);
         if (s != null && s.func_77973_b() == Items.field_151104_aV) {
            run();
         }
      } else if (requested && System.currentTimeMillis() - bedWarsAt > 500L) {
         requested = false;
         run();
      }
   }

   @Override
   public void onDisable() {
      requested = false;
      joined = false;
   }

   @Override
   public void onChat(ClientChatReceivedEvent e, String s) {
      if (hideMessage.enabled && s.startsWith("ONLINE: ")) {
         e.setCanceled(true);
         LOG.info("[CHAT] " + s);
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == Minecraft.func_71410_x().field_71439_g) {
         joined = true;
      }
   }

   private static List<NetworkPlayerInfo> players() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.func_147114_u() == null) {
         return new ArrayList<>();
      }

      ArrayList<NetworkPlayerInfo> list = new ArrayList<>(mc.func_147114_u().func_175106_d());
      HashSet<NetworkPlayerInfo> set = new HashSet<>(list);
      list.clear();
      list.addAll(set);
      list.remove(mc.func_147114_u().func_175102_a(mc.field_71439_g.func_110124_au()));
      return list;
   }

   public static void run() {
      Minecraft mc = Minecraft.func_71410_x();
      if (!artificial.enabled) {
         PlayerUtils.sendChatMessage("/who");
      } else {
         StringBuilder sb = new StringBuilder(hideMessage.enabled ? "ONLINE: " : "&b&lONLINE: &r");

         for (NetworkPlayerInfo info : players()) {
            ScorePlayerTeam team = info.func_178850_i();
            if (team == null || !team.func_96669_c().isEmpty() || !team.func_96668_e().startsWith("§c")) {
               if (hideMessage.enabled) {
                  sb.append(info.func_178845_a().getName()).append(", ");
               } else {
                  sb.append(ScorePlayerTeam.func_96667_a(info.func_178850_i(), info.func_178845_a().getName())).append("§").append("7, ");
               }
            }
         }

         if (hideMessage.enabled) {
            sb.append(mc.field_71439_g.func_70005_c_());
            LOG.info("[CHAT] " + sb);
         } else {
            sb.append(mc.field_71439_g.func_145748_c_().func_150254_d());
            Chat.raw(sb.toString());
         }
      }
   }
}
