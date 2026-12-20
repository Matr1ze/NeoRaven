package xyz.daikirai.client;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Render3D;

public final class BotCheck {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final Random RANDOM = new Random();
   public static HashMap<EntityPlayer, Long> recentlySpawned = new HashMap<>();
   private static long lastWatchdogMessage;
   private static int watchdogId;
   private static final String[] WATCHDOG = new String[]{
      "&cWatchdog just arrived. Staff is watching you RIGHT NOW!",
      "&cYo, Watchdog bot just rolled up. You're totally screwed, bro.",
      "&cWatchdog boutta spin da block on you. It's wraps fam.",
      "&cOh no, Watchdog just showed up. Time to say goodbye :/",
      "&cWatchdog's here and it's not looking good. RIP :(",
      "&cOh snap, Watchdog's here. Looks like the ban screen's coming up >_<",
      "&cYikes, Watchdog spotted you. You're in big trouble now!",
      "&cWatchdog's watching you closely. Better start praying!",
      "&cOh boy, Watchdog just entered the lobby. Things ain't looking good.",
      "&cWatchdog just said 'nice hacks' in chat. Pack it up, chief.",
      "&cBro, Watchdog just pulled up with receipts. It's GG for you."
   };

   private BotCheck() {
   }

   public static boolean aboveSpawn(Entity entity) {
      Module antiBot = ModuleManager.get("AntiBot");
      if (antiBot != null && antiBot.isEnabled()) {
         SliderSetting pitSpawn = (SliderSetting)ModuleManager.setting(antiBot, "Pit spawn");
         return pitSpawn.getInput() != pitSpawn.defaultValue && entity.field_70163_u >= pitSpawn.getInput();
      } else {
         return false;
      }
   }

   public static boolean isBot(Entity entity) {
      return isBot(entity, true);
   }

   public static boolean isBot(Entity entity, boolean useSpawnDelay) {
      if (!(entity instanceof EntityPlayer) || entity.field_70128_L) {
         return true;
      }

      if (Hypixel.isFakeEntity(entity)) {
         return true;
      }

      Module antiBot = ModuleManager.get("AntiBot");
      if (antiBot != null && antiBot.isEnabled()) {
         SliderSetting spawnDelay = (SliderSetting)ModuleManager.setting(antiBot, "Delay (spawn)");
         ButtonSetting disableInDuels = (ButtonSetting)ModuleManager.setting(antiBot, "^ Disable in duels");
         ButtonSetting tabList = (ButtonSetting)ModuleManager.setting(antiBot, "Tab list");
         ButtonSetting filterWatchdog = (ButtonSetting)ModuleManager.setting(antiBot, "Filter watchdog");
         EntityPlayer p = (EntityPlayer)entity;
         if (!useSpawnDelay
            || spawnDelay.getInput() == spawnDelay.defaultValue
            || recentlySpawned.isEmpty()
            || !recentlySpawned.containsKey(p)
            || disableInDuels.isToggled() && Hypixel.duels(2)) {
            if (tabList.isToggled() && Hypixel.info(p) == null) {
               return true;
            }

            if (!Hypixel.onHypixel()) {
               return false;
            }

            String name = p.func_70005_c_();
            if (name.isEmpty()) {
               return true;
            }

            if (p.func_110143_aJ() != 20.0F && name.length() >= 3 && name.charAt(0) == 167 && name.charAt(1) == 'c') {
               return true;
            }

            String display = p.func_145748_c_().func_150260_c();
            if (p.field_70738_aO == 0) {
               int n = display.length();
               if (p.func_110143_aJ() == 20.0F) {
                  if (display.charAt(0) != 167) {
                     if (n == 10) {
                        return true;
                     }

                     if (n >= 4 && display.charAt(0) == 'c' && display.charAt(1) == 'p' && display.charAt(2) == '_') {
                        return true;
                     }

                     if (display.equals("Opalsmith")) {
                        return true;
                     }
                  }

                  if (n == 12 && p.func_70608_bn() && display.charAt(0) == 167) {
                     return true;
                  }

                  if (n >= 7 && display.charAt(2) == '[' && display.charAt(3) == 'N' && display.charAt(6) == ']') {
                     return true;
                  }
               } else if (n >= 3) {
                  if (display.charAt(0) != 167) {
                     return true;
                  }

                  if (p.func_82150_aj() && display.charAt(1) == 'c') {
                     return true;
                  }
               }
            }

            ScorePlayerTeam team;
            NetworkPlayerInfo info;
            if (filterWatchdog.isToggled()
               && display.length() >= 3
               && display.charAt(0) == 167
               && display.charAt(1) == 'c'
               && (info = Hypixel.info(p)) != null
               && (team = info.func_178850_i()) != null
               && team.func_96669_c().isEmpty()) {
               long now = System.currentTimeMillis();
               if (p.func_70694_bm() != null && Math.abs(now - lastWatchdogMessage) >= 1000L) {
                  lastWatchdogMessage = now;
                  if (watchdogId == 0) {
                     Sounds.queue("note.pling", 1.0F, 1.0F);
                     Chat.print(WATCHDOG[RANDOM.nextInt(WATCHDOG.length)]);
                  }

                  watchdogId = p.func_145782_y();
               }

               return true;
            } else {
               return false;
            }
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   public static EntityLivingBase lookingAt(double range) {
      MovingObjectPosition mop = rayTrace(
         null,
         range,
         mc.field_71439_g.field_70165_t,
         mc.field_71439_g.field_70163_u,
         mc.field_71439_g.field_70161_v,
         mc.field_71439_g.field_70177_z,
         mc.field_71439_g.field_70125_A
      );
      return mop != null && mop.field_72313_a == MovingObjectType.ENTITY && mop.field_72308_g instanceof EntityLivingBase
         ? (EntityLivingBase)mop.field_72308_g
         : null;
   }

   public static void resetWatchdog() {
      watchdogId = 0;
   }

   public static void renderWatchdog(float pt) {
      if (watchdogId != 0) {
         Entity e = mc.field_71441_e.func_73045_a(watchdogId);
         if (e == null) {
            watchdogId = 0;
         } else {
            Render3D.entityBox(e, 2, Color.red.getRGB(), pt);
         }
      }
   }

   public static MovingObjectPosition rayTraceBlocks(double d) {
      Vec3 eyes = new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e(), mc.field_71439_g.field_70161_v);
      Vec3 dir = look(mc.field_71439_g.field_70177_z, mc.field_71439_g.field_70125_A);
      Vec3 end = eyes.func_72441_c(dir.field_72450_a * d, dir.field_72448_b * d, dir.field_72449_c * d);
      return mc.field_71441_e.func_147447_a(eyes, end, false, false, false);
   }

   public static Vec3 look(float yaw, float pitch) {
      float var6;
      float f3 = MathHelper.func_76134_b((var6 = yaw * (float) (-Math.PI / 180.0)) - (float) Math.PI);
      float f4 = MathHelper.func_76126_a(var6 - (float) Math.PI);
      float var7;
      float f5 = -MathHelper.func_76134_b(var7 = pitch * (float) (-Math.PI / 180.0));
      float f6 = MathHelper.func_76126_a(var7);
      return new Vec3(f4 * f5, f6, f3 * f5);
   }

   public static MovingObjectPosition rayTrace(Entity only, double d, double x, double y, double z, float yaw, float pitch) {
      Entity hit = null;
      Vec3 eyes = new Vec3(x, y + mc.field_71439_g.func_70047_e(), z);
      Vec3 dir = look(yaw, pitch);
      Vec3 end = eyes.func_72441_c(dir.field_72450_a * d, dir.field_72448_b * d, dir.field_72449_c * d);
      Vec3 hitVec = null;
      Entity view = mc.func_175606_aa();
      List<Entity> list = mc.field_71441_e
         .func_72839_b(
            view, view.func_174813_aQ().func_72321_a(dir.field_72450_a * d, dir.field_72448_b * d, dir.field_72449_c * d).func_72314_b(1.0, 1.0, 1.0)
         );
      double best = d;

      for (Entity e : list) {
         if (e.func_70067_L() && (only == null || e == only)) {
            float border = e.func_70111_Y();
            AxisAlignedBB bb = e.func_174813_aQ().func_72314_b(border, border, border);
            MovingObjectPosition mop = bb.func_72327_a(eyes, end);
            if (bb.func_72318_a(eyes)) {
               if (best >= 0.0) {
                  hit = e;
                  hitVec = mop == null ? eyes : mop.field_72307_f;
                  best = 0.0;
               }
            } else {
               double dist;
               if (mop != null && ((dist = eyes.func_72438_d(mop.field_72307_f)) < best || best == 0.0)) {
                  if (e != view.field_70154_o || e.canRiderInteract()) {
                     hit = e;
                     hitVec = mop.field_72307_f;
                     best = dist;
                  } else if (best == 0.0) {
                     hit = e;
                     hitVec = mop.field_72307_f;
                  }
               }
            }
         }
      }

      return hit == null ? null : new MovingObjectPosition(hit, hitVec);
   }
}
