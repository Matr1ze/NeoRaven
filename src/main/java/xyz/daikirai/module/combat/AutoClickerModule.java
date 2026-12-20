package xyz.daikirai.module.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.AutoBlockinModule;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;

public class AutoClickerModule extends Module {
   public static AutoClickerModule instance;
   public static SliderSetting minCps;
   public static SliderSetting maxCps;
   public static SliderSetting inventoryCps;
   public static SliderSetting blockHit;
   public static SliderSetting jitter;
   public static ButtonSetting leftClick;
   public static ButtonSetting clickOnDamage;
   public static ButtonSetting breakBlocks;
   public static ButtonSetting weaponOnly;
   public static ButtonSetting rightClick;
   public static ButtonSetting blocksOnly;
   private static long nextPress;
   private static long nextRelease;
   private static long phaseEnd;
   private static long extraEnd;
   private static boolean slowPhase;
   private static double slowFactor;
   private static double slowMin = 1.1;
   private static double slowMax = 1.25;
   private static int extraMin = 50;
   private static int extraMax = 90;
   private static int blockHitAcc = 100;
   private static boolean blockHitDown;
   private static boolean breaking;
   private static boolean paused;
   private static boolean inventoryClick;
   public static boolean firing;

   public AutoClickerModule(int key) {
      super("AutoClicker", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      minCps = (SliderSetting)ModuleManager.setting(this, "Min CPS");
      maxCps = (SliderSetting)ModuleManager.setting(this, "Max CPS");
      inventoryCps = (SliderSetting)ModuleManager.setting(this, "Inventory CPS");
      blockHit = (SliderSetting)ModuleManager.setting(this, "Block hit");
      jitter = (SliderSetting)ModuleManager.setting(this, "Jitter");
      leftClick = (ButtonSetting)ModuleManager.setting(this, "Left click");
      clickOnDamage = (ButtonSetting)ModuleManager.setting(this, "^ Click on damage");
      breakBlocks = (ButtonSetting)ModuleManager.setting(this, "^ Break blocks");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "^ Weapon only");
      rightClick = (ButtonSetting)ModuleManager.setting(this, "Right click");
      blocksOnly = (ButtonSetting)ModuleManager.setting(this, "^ Blocks only");
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   private static boolean on() {
      return instance != null && instance.isEnabled();
   }

   public static boolean clicking() {
      return nextPress > 0L;
   }

   public static boolean clickingLeft() {
      return clicking() && leftClick.enabled && Mouse.isButtonDown(0);
   }

   @Override
   public boolean isClickingForReach() {
      return clickingLeft();
   }

   private static int randomInt(int a, int b) {
      return a + (int)((b - a + 1) * Math.random());
   }

   @Override
   public void onPreUpdate() {
      if (inventoryClick) {
         inventoryClick = false;
         if (mc().field_71462_r != null) {
            clickScreen(mc().field_71462_r);
         }
      }
   }

   private static void schedule(boolean inventory) {
      double cps;
      if (!inventory) {
         cps = MathUtils.randomBetween(minCps, maxCps) + MathUtils.randomBetween(-0.3, 0.4);
      } else {
         cps = inventoryCps.getInput() + MathUtils.randomBetween(-0.6, 0.8);
      }

      long now = System.currentTimeMillis();
      long delay = (int)Math.round(1000.0 / cps);
      if (now > phaseEnd) {
         if (slowPhase) {
            slowPhase = false;
         } else if (MathUtils.RANDOM.nextInt(100) >= 80) {
            slowPhase = true;
            slowFactor = MathUtils.randomBetween(slowMin, slowMax);
         }

         phaseEnd = now + randomInt(700, 2200);
      }

      if (slowPhase) {
         delay = (long)(delay * slowFactor);
      }

      if (now > extraEnd) {
         if (MathUtils.RANDOM.nextInt(100) >= 75) {
            delay += randomInt(extraMin, extraMax);
         }

         extraEnd = now + randomInt(700, 2200);
      }

      nextPress = now + delay;
      nextRelease = now + delay / 2L - MathUtils.RANDOM.nextInt(10);
   }

   public static boolean fakeMouse(int button, boolean down) {
      boolean ok = true;

      try {
         MouseEvent e = new MouseEvent();
         Field fb = ReflectionHelper.findField(MouseEvent.class, new String[]{"button"});
         Field fs = ReflectionHelper.findField(MouseEvent.class, new String[]{"buttonstate"});
         fb.set(e, button);
         fs.set(e, down);
         firing = true;
         ok = !MinecraftForge.EVENT_BUS.post(e);
         firing = false;
         if (ok) {
            Field f = ReflectionHelper.findField(Mouse.class, new String[]{"buttons"});
            ByteBuffer buf = (ByteBuffer)f.get(null);
            if (button >= 0 && button < buf.limit()) {
               buf.put(button, (byte)(down ? 1 : 0));
            }
         }
      } catch (IllegalAccessException var8) {
      }

      return ok;
   }

   private static void click(int key, int button) {
      Minecraft mc = mc();
      BlockPos pos;
      if (breakBlocks.enabled && button == 0 && mc.field_71476_x != null && (pos = mc.field_71476_x.func_178782_a()) != null) {
         Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
         if (block != Blocks.field_150350_a && !(block instanceof BlockLiquid)) {
            breaking = true;
            KeyBinding.func_74510_a(key, true);
            return;
         }

         if (breaking) {
            breaking = false;
            KeyBinding.func_74510_a(key, false);
         }
      }

      if (jitter.isNotDefault()) {
         double d = jitter.getInput() * 0.45;
         mc.field_71439_g.field_70177_z = MathUtils.RANDOM.nextBoolean()
            ? (float)(mc.field_71439_g.field_70177_z + MathUtils.RANDOM.nextFloat() * d)
            : (float)(mc.field_71439_g.field_70177_z - MathUtils.RANDOM.nextFloat() * d);
         mc.field_71439_g.field_70125_A = MathUtils.RANDOM.nextBoolean()
            ? (float)(mc.field_71439_g.field_70125_A + MathUtils.RANDOM.nextFloat() * (d * 0.45))
            : (float)(mc.field_71439_g.field_70125_A - MathUtils.RANDOM.nextFloat() * (d * 0.45));
      }

      if (nextPress > 0L && nextRelease > 0L) {
         long now = System.currentTimeMillis();
         if (now > nextPress) {
            if (fakeMouse(button, true)) {
               KeyBinding.func_74510_a(key, true);
               KeyBinding.func_74507_a(key);
               double d = blockHit.getInput();
               if (button == 0 && d > 0.0 && Mouse.isButtonDown(1) && holdingSword()) {
                  blockHitAcc = (int)(blockHitAcc + d);
                  if (blockHitAcc >= 100) {
                     blockHitAcc -= 100;
                     blockHitDown = true;
                     if (fakeMouse(1, true)) {
                        int use = mc.field_71474_y.field_74313_G.func_151463_i();
                        KeyBinding.func_74510_a(use, true);
                        KeyBinding.func_74507_a(use);
                     }
                  }
               }
            }

            schedule(false);
         } else if (nextRelease != 1L && now > nextRelease) {
            fakeMouse(button, false);
            KeyBinding.func_74510_a(key, false);
            if (button == 0 && blockHitDown && holdingSword()) {
               fakeMouse(1, false);
               KeyBinding.func_74510_a(mc.field_71474_y.field_74313_G.func_151463_i(), false);
            }

            nextRelease = 1L;
         }
      } else {
         schedule(false);
      }
   }

   private static boolean holdingSword() {
      return mc().field_71439_g.func_70694_bm() != null && mc().field_71439_g.func_70694_bm().func_77973_b() instanceof ItemSword;
   }

   @Override
   public void onDisable() {
      reset();
      inventoryClick = false;
      breaking = false;
   }

   private static int mode() {
      if (KillAuraModule.target == null && !ScaffoldModule.active && !AutoBlockinModule.active) {
         if (AntiKnockbackModule.disableAttackWhileDelay.isToggled() && AntiKnockbackModule.delayUntil.get() != 0L) {
            return -1;
         } else {
            boolean weapon = PlayerUtils.holdingWeapon();
            if (!weapon && mc().field_71439_g.func_70113_ah()) {
               return -1;
            } else {
               return weapon ? 1 : 0;
            }
         }
      } else {
         return -1;
      }
   }

   public static void reset() {
      nextRelease = 0L;
      nextPress = 0L;
      paused = false;
      blockHitDown = false;
      blockHitAcc = 100;
   }

   @Override
   public void onKnockback(S12PacketEntityVelocity packet, long now) {
      Minecraft mc = mc();
      if (clickOnDamage.enabled
         && clickingLeft()
         && now - PacketUtils.lastVelocity > 250L
         && mc.field_71476_x != null
         && mc.field_71476_x.field_72313_a == MovingObjectType.ENTITY) {
         if (now < nextRelease) {
            nextRelease = 2L;
            nextPress = now + 20L;
         } else {
            nextPress = 2L;
         }
      }
   }

   @SubscribeEvent
   public void onRenderTick(RenderTickEvent e) {
      Minecraft mc = mc();
      if (e.phase == Phase.START && Chat.inWorld()) {
         if (mc.field_71462_r == null && mc.field_71415_G) {
            int n = mode();
            if (n == -1) {
               paused = true;
               return;
            }

            if (leftClick.enabled && Mouse.isButtonDown(0)) {
               if (n == 0) {
                  if (weaponOnly.enabled) {
                     paused = true;
                     return;
                  }
               } else if (!blockHit.isNotDefault() && PlayerUtils.isBlocking()) {
                  paused = true;
                  return;
               }

               if (paused) {
                  paused = false;
                  nextRelease = 2L;
                  nextPress = 2L;
               }

               click(mc.field_71474_y.field_74312_F.func_151463_i(), 0);
            } else if (rightClick.enabled && Mouse.isButtonDown(1)) {
               if (blocksOnly.enabled && (mc.field_71439_g.func_70694_bm() == null || !(mc.field_71439_g.func_70694_bm().func_77973_b() instanceof ItemBlock))) {
                  return;
               }

               click(mc.field_71474_y.field_74313_G.func_151463_i(), 1);
            } else {
               reset();
            }
         } else if (inventoryCps.isNotDefault() && (mc.field_71462_r instanceof GuiInventory || mc.field_71462_r instanceof GuiChest)) {
            if (Mouse.isButtonDown(0) && (Keyboard.isKeyDown(42) || Keyboard.isKeyDown(54))) {
               if (nextRelease == 0L || nextPress == 0L) {
                  schedule(true);
               } else if (System.currentTimeMillis() > nextPress) {
                  schedule(true);
                  inventoryClick = true;
               }
            } else {
               reset();
            }
         }
      }
   }

   @Override
   public void guiUpdate() {
      SliderSetting.order(minCps, maxCps);
   }

   private static void clickScreen(GuiScreen gui) {
      int x = Mouse.getX() * gui.field_146294_l / mc().field_71443_c;
      int y = gui.field_146295_m - Mouse.getY() * gui.field_146295_m / mc().field_71440_d - 1;

      try {
         Method m = ReflectionHelper.findMethod(
            GuiScreen.class, gui, new String[]{"mouseClicked", "func_73864_a"}, new Class[]{int.class, int.class, int.class}
         );
         m.invoke(gui, x, y, 0);
      } catch (Exception var4) {
      }
   }

   @Override
   public void onEnable() {
      slowMin = MathUtils.randomBetween(1.09, 1.12);
      slowMax = MathUtils.randomBetween(1.22, 1.25);
      extraMin = randomInt(40, 50);
      extraMax = randomInt(85, 95);
   }
}
