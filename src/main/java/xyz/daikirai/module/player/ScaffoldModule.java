package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Irc;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.onyx.hud.ScaffoldBlockHud;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.movement.LongJumpModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.FakeRotation;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;
import xyz.daikirai.util.SwapSlot;
import xyz.daikirai.util.Theme;
import xyz.daikirai.util.WorldUtils;

public class ScaffoldModule extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static ScaffoldModule instance;
   public static SliderSetting motion;
   public static SliderSetting rotationSetting;
   public static SliderSetting fakeRotationSetting;
   public static SliderSetting fastScaffoldSetting;
   public static SliderSetting fastScaffoldRmbSetting;
   public static SliderSetting fastScaffoldMotion;
   public static SliderSetting multiPlaceSetting;
   public static SliderSetting precisionSetting;
   public static SliderSetting sneakEvery;
   public static SliderSetting speedBoost;
   public static SliderSetting highlightTheme;
   public static ButtonSetting autoSwap;
   public static ButtonSetting cancelKnockback;
   public static ButtonSetting highlightBlocks;
   public static ButtonSetting jumpFacingForward;
   public static ButtonSetting legitMotion;
   public static ButtonSetting safeWalk;
   public static ButtonSetting showBlockCount;
   public static ButtonSetting silentSwing;
   public static ButtonSetting slowOnEnable;
   public static ButtonSetting slowSpeedPotion;
   public static ButtonSetting tower;
   public static ScaffoldModule.Rotation rotation = ScaffoldModule.Rotation.Strict;
   public static FakeRotation fakeRotation = FakeRotation.None;
   public static ScaffoldModule.FastScaffold fastScaffold = ScaffoldModule.FastScaffold.Disabled;
   private static ScaffoldModule.FastScaffold lastFastScaffold = ScaffoldModule.FastScaffold.Disabled;
   public static ScaffoldModule.MultiPlace multiPlace = ScaffoldModule.MultiPlace.Disabled;
   public static RotationUtils.Precision precision = RotationUtils.Precision.High;
   public static Theme theme = Theme.DEFAULT;
   public static boolean active;
   public static boolean disablingModule;
   private static boolean fastEnabled;
   private static boolean rightHeld;
   public static int keptY = -1;
   private static int searchMode;
   public static int legitTicks;
   public static int delay;
   public static int enableTick;
   public static int jumpState;
   public static int startTick;
   private static int jumpTick;
   private static int airBelowTicks;
   private static int placedCount;
   public static int pausedTicks;
   private static boolean sneakQueued;
   private static boolean smoothSnap;
   private static BlockPos lastPlaced;
   private static float aimYaw;
   private static float aimPitch = 100.0F;
   private static float smoothLimit;
   private static float legitYaw;
   private static float restPitch;
   private static double yawOffset;
   private static long placedAt;
   public static long startedAt;
   public static float startPitch;
   private static long stoppedAt;
   private static long smoothAt;
   private static final HashMap<BlockPos, Long> placed = new HashMap<>();
   public static String countText;
   private static SliderSetting blockCountStyle;
   private static SliderSetting blockHudScale;
   private static SliderSetting blockHudX;
   private static SliderSetting blockHudY;
   private static ColorSetting blockHudColor;
   private static final ScaffoldBlockHud BLOCK_HUD = new ScaffoldBlockHud();
   private static final HudTransition COUNT_TRANSITION = new HudTransition();
   private static final EnumFacing[] SIDES = new EnumFacing[]{EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.NORTH, EnumFacing.WEST};
   private static final MutableBlockPos SCRATCH = new MutableBlockPos();

   public ScaffoldModule(int key) {
      super("Scaffold", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      motion = (SliderSetting)ModuleManager.setting(this, "Motion");
      rotationSetting = (SliderSetting)ModuleManager.setting(this, "Rotation");
      fakeRotationSetting = (SliderSetting)ModuleManager.setting(this, "Rotation (fake)");
      fastScaffoldSetting = (SliderSetting)ModuleManager.setting(this, "Fast scaffold");
      fastScaffoldRmbSetting = (SliderSetting)ModuleManager.setting(this, "Fast scaffold RMB");
      fastScaffoldMotion = (SliderSetting)ModuleManager.setting(this, "Fast scaffold motion");
      multiPlaceSetting = (SliderSetting)ModuleManager.setting(this, "Multi-place");
      precisionSetting = (SliderSetting)ModuleManager.setting(this, "Precision");
      sneakEvery = (SliderSetting)ModuleManager.setting(this, "Sneak every");
      speedBoost = (SliderSetting)ModuleManager.setting(this, "Speed boost");
      highlightTheme = (SliderSetting)ModuleManager.setting(this, "Highlight theme");
      autoSwap = (ButtonSetting)ModuleManager.setting(this, "Auto swap");
      cancelKnockback = (ButtonSetting)ModuleManager.setting(this, "Cancel knockback");
      highlightBlocks = (ButtonSetting)ModuleManager.setting(this, "Highlight blocks");
      jumpFacingForward = (ButtonSetting)ModuleManager.setting(this, "Jump facing forward");
      legitMotion = (ButtonSetting)ModuleManager.setting(this, "Legit motion");
      safeWalk = (ButtonSetting)ModuleManager.setting(this, "SafeWalk");
      showBlockCount = (ButtonSetting)ModuleManager.setting(this, "Show block count");
      blockCountStyle = (SliderSetting)ModuleManager.setting(this, "Block count style");
      blockCountStyle.nestInOnyx(showBlockCount, "Style");
      blockHudScale = (SliderSetting)ModuleManager.setting(this, "Block HUD scale");
      blockHudScale.nestInOnyx(showBlockCount, "HUD scale");
      blockHudColor = (ColorSetting)ModuleManager.setting(this, "Block HUD color");
      blockHudColor.nestInOnyx(showBlockCount, "Color");
      blockHudX = (SliderSetting)ModuleManager.setting(this, "Position X");
      blockHudX.nestInOnyx(showBlockCount, "Position X");
      blockHudY = (SliderSetting)ModuleManager.setting(this, "Position Y");
      blockHudY.nestInOnyx(showBlockCount, "Position Y");
      silentSwing = (ButtonSetting)ModuleManager.setting(this, "Silent swing");
      slowOnEnable = (ButtonSetting)ModuleManager.setting(this, "Slow on enable");
      slowSpeedPotion = (ButtonSetting)ModuleManager.setting(this, "Slow speed potion");
      tower = (ButtonSetting)ModuleManager.setting(this, "Tower");
   }

   @Override
   public boolean isScaffolding() {
      return active;
   }

   @Override
   public FakeRotation fakeRotation() {
      return fakeRotation;
   }

   @Override
   public long fakeRotationStart() {
      return startedAt;
   }

   @Override
   public float fakeRotationStartPitch() {
      return startPitch;
   }

   @Override
   public void onPreUpdate() {
      update();
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      preMotion(e);
   }

   @Override
   public void onPostPlayerInputAlways() {
      postPlayerInput();
   }

   @Override
   public boolean stopsOnEdge() {
      return stopOnEdge();
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return rotations(yaw, pitch);
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.buttonstate && active) {
         e.setCanceled(true);
      }
   }

   @Override
   public void onEnable() {
      BLOCK_HUD.start(mc.field_71439_g, mc.field_71439_g == null ? 0 : AutoSwapModule.countBlocks());
      if (autoSwap.isToggled()) {
         AutoSwapModule.remember(SwapSlot.Scaffold);
      }

      restPitch = randomFloat(84.5F, 87.5F);
      yawOffset = RotationUtils.randomOffset();
      if (!SafeWalkModule.scaffoldActive) {
         if (!mc.field_71439_g.field_70122_E) {
            delay = 3;
         } else if (PlayerUtils.potionLevel(Potion.field_76430_j) <= 3 && PlayerUtils.nearEdge(0.2) && AutoSwapModule.countBlocks() > 0) {
            jumpState = 2;
            jumpTick = mc.field_71439_g.field_70173_aa;
            delay = 4;
         }
      } else {
         delay = 1;
      }
   }

   @Override
   public void onDisable() {
      disablingModule = true;
      stop();
      legitTicks = 0;
      delay = 0;
      airBelowTicks = 0;
      pausedTicks = 0;
      placedCount = 0;
      placedAt = 0L;
      double d = MoveUtils.speed();
      if (d > 0.34) {
         multiplyMotion((0.29 + 0.02 * Math.random()) / d, false);
      }

      disablingModule = false;
   }

   @Override
   public void guiUpdate() {
      rotation = ScaffoldModule.Rotation.values()[(int)rotationSetting.getInput()];
      fakeRotation = FakeRotation.values()[(int)fakeRotationSetting.getInput()];
      fastScaffold = ScaffoldModule.FastScaffold.values()[(int)(rightHeld ? fastScaffoldRmbSetting.getInput() : fastScaffoldSetting.getInput())];
      multiPlace = ScaffoldModule.MultiPlace.values()[(int)multiPlaceSetting.getInput()];
      precision = RotationUtils.Precision.values()[(int)precisionSetting.getInput()];
      theme = Theme.values()[(int)highlightTheme.getInput()];
      TowerModule.setFromScaffold(tower);
   }

   @Override
   public String getInfo() {
      if (fastScaffold == ScaffoldModule.FastScaffold.Disabled) {
         return rotationSetting.getDisplay(false);
      } else if (fastScaffold.jump) {
         return "Jump";
      } else if (fastScaffold.keepY) {
         return "Keep-Y";
      } else if (fastScaffold == ScaffoldModule.FastScaffold.Constant_A || fastScaffold == ScaffoldModule.FastScaffold.Constant_B) {
         return "Constant";
      } else {
         return fastScaffold != ScaffoldModule.FastScaffold.Float_A && fastScaffold != ScaffoldModule.FastScaffold.Float_B
            ? fastScaffold.name().replace("pa1", "(").replace("pa2", ")").replace("___", "-").replace("__", ".").replace("_", " ").trim()
            : "Float";
      }
   }

   private static void updateCount() {
      countText = ScaffoldBlockHud.classicLabel(AutoSwapModule.countBlocks());
   }

   public static void renderPlaced() {
      if (!placed.isEmpty()) {
         long l = System.currentTimeMillis();
         Iterator<Entry<BlockPos, Long>> iterator = placed.entrySet().iterator();

         while (iterator.hasNext()) {
            Entry<BlockPos, Long> entry = iterator.next();
            long l2 = l - Math.abs(entry.getValue());
            float f = (float)l2 / 500.0F;
            if (f >= 1.0F) {
               iterator.remove();
            } else if (highlightBlocks.isToggled()) {
               float f2 = 255.0F - Math.min(f * 255.0F, 255.0F);
               Render3D.block(entry.getKey(), RenderUtils.withAlpha(theme.getRGB(0.0), (int)f2), true, false);
            }
         }
      }
   }

   private static BlockPos place(BlockPos last, ItemStack itemStack) {
      BlockPos target = search(last);
      if (target == null) {
         return null;
      }

      EnumFacing facing = faceFor(target, null);
      if (facing == null) {
         return null;
      }

      BlockPos against = target.func_177972_a(facing.func_176734_d());
      if (airBelowTicks > 0) {
         float yaw = aimYaw;
         float pitch = aimPitch;
         MovingObjectPosition hit = aim(against, facing, -170.0F, RotationManager.lastYaw);
         if (hit == null) {
            return last == null ? null : place(null, itemStack);
         }

         switch (rotation) {
            case Simple:
               float f3 = PlayerUtils.movementAngle();
               if (Math.abs(f3 - aimYaw) < 100.0F) {
                  float f4 = aimYaw - f3;
                  f4 = (f4 + 540.0F) % 360.0F - 180.0F;
                  float f6 = 0.0F;
                  if (Math.abs(f4) >= 10.0F) {
                     f6 = Math.max(-10.0F, Math.min(f4, 10.0F));
                  }

                  aimYaw = f3 + f6;
                  if (mc.field_71439_g.field_70122_E) {
                     aimPitch = 82.5F;
                  }
               }
               break;
            case Lazy:
               if (pitch != 100.0F && PlayerUtils.rayTraceBlock(against, null, mc.field_71442_b.func_78757_d(), yaw, pitch) != null) {
                  aimYaw = yaw;
                  aimPitch = pitch;
               }
         }

         Vec3 vec3 = hit.field_72307_f;
         if (mc.field_71442_b.func_178890_a(mc.field_71439_g, mc.field_71441_e, itemStack, against, facing, vec3)) {
            PlayerUtils.swing(silentSwing.isToggled(), true);
            if (searchMode == 1 || searchMode == 2 && fastScaffold.keepY) {
               fastScaffold.ticks = mc.field_71439_g.field_70173_aa;
            }

            lastPlaced = target;
            placedAt = System.currentTimeMillis();
            placed.put(target, placedAt);
            airBelowTicks = 0;
            return target;
         }
      } else if (PlayerUtils.isMoving() && Math.random() > 0.8) {
         PlayerUtils.syncCurrentPlayItem();
         PacketUtils.send(new C08PacketPlayerBlockPlacement(itemStack));
      }

      return null;
   }

   private static BlockPos search(BlockPos last) {
      ArrayList<Vec3> list = new ArrayList<>();
      searchMode = 0;
      if (keptY != -1 && fastScaffold.canFastScaffold()) {
         int decimals = PlayerUtils.posYDecimals();
         if (fastScaffold == ScaffoldModule.FastScaffold.Jump_A) {
            if (decimals != 1661 && (decimals != 2492 || !(mc.field_71439_g.field_70181_x > 0.0))) {
               searchMode = 2;
            } else {
               searchMode = 1;
            }
         } else if (fastScaffold == ScaffoldModule.FastScaffold.Jump_B
            || fastScaffold == ScaffoldModule.FastScaffold.Jump_C
            || fastScaffold == ScaffoldModule.FastScaffold.Jump_D) {
            if (mc.field_71439_g.field_70173_aa - fastScaffold.ticks > 4
               && mc.field_71439_g.field_70163_u - keptY < fastScaffold.height
               && mc.field_71439_g.field_70181_x < -0.1) {
               searchMode = 1;
               if (fastScaffold.ticks == 0) {
                  multiplyMotion(0.4, false);
               }
            } else {
               searchMode = 2;
            }
         } else if (fastScaffold.keepY) {
            searchMode = 2;
         } else if (fastScaffold == ScaffoldModule.FastScaffold.Float_A) {
            if (mc.field_71439_g.field_70122_E && mc.field_71439_g.field_70173_aa - enableTick > 0) {
               keptY = -1;
            } else {
               searchMode = 2;
            }
         }
      }

      return candidates(list, searchMode, keptY) ? firstPlaceable(list, last) : null;
   }

   private static boolean candidates(List<Vec3> list, int mode, int y) {
      for (int i = -5; i <= 5; i++) {
         for (int j = -5; j <= 5; j++) {
            for (int k = -3; k <= -1; k++) {
               int n4 = MathHelper.func_76128_c(mc.field_71439_g.field_70163_u) + k;
               if (mode <= 0 || n4 == y) {
                  double d2 = mc.field_71439_g.field_70165_t + i;
                  double d = mc.field_71439_g.field_70161_v + j;
                  SCRATCH.func_181079_c(MathHelper.func_76128_c(d2), n4, MathHelper.func_76128_c(d));
                  if (!BlockUtils.isReplaceable(SCRATCH)) {
                     for (int n3 = -1; n3 <= 1; n3 += 2) {
                        switch (mode) {
                           case 0:
                              list.add(new Vec3(d2 + n3, n4, d));
                              list.add(new Vec3(d2, n4, d + n3));
                           case 1:
                              list.add(new Vec3(d2, n4 + n3, d));
                              break;
                           case 2:
                              list.add(new Vec3(d2 + n3, n4, d));
                              list.add(new Vec3(d2, n4, d + n3));
                        }
                     }
                  }
               }
            }
         }
      }

      if (list.isEmpty()) {
         return false;
      }

      HashSet<Long> seen = new HashSet<>(list.size() * 2);
      ArrayList<Vec3> unique = new ArrayList<>(list.size());

      for (Vec3 vec3 : list) {
         long l = Double.doubleToLongBits(vec3.field_72450_a)
            ^ Double.doubleToLongBits(vec3.field_72448_b) * 31L
            ^ Double.doubleToLongBits(vec3.field_72449_c) * 31L * 31L;
         if (seen.add(l)) {
            unique.add(vec3);
         }
      }

      list.clear();
      list.addAll(unique);
      double x = mc.field_71439_g.field_70165_t;
      double y2 = mc.field_71439_g.field_70163_u - 1.0;
      double z = mc.field_71439_g.field_70161_v;
      if (!mc.field_71439_g.field_70122_E && !PlayerUtils.jumpKeyDown() && !fastScaffold.canFastScaffold()) {
         y2--;
      }

      double fy = y2;
      Comparator<Vec3> comparator = Comparator.comparingDouble(p -> WorldUtils.distanceSq(x, fy, z, p));
      if (mc.field_71439_g.field_70173_aa - startTick <= 3) {
         double yaw = mc.field_71439_g.field_70177_z * (float) (Math.PI / 180.0);
         double dirX = -Math.sin(yaw);
         double dirZ = Math.cos(yaw);
         comparator = comparator.thenComparingDouble(p -> WorldUtils.behind(x, z, dirX, dirZ, p));
      }

      list.sort(comparator);
      return true;
   }

   private static BlockPos firstPlaceable(List<Vec3> list, BlockPos last) {
      for (Vec3 vec3 : list) {
         SCRATCH.func_181079_c(
            MathHelper.func_76128_c(vec3.field_72450_a), MathHelper.func_76128_c(vec3.field_72448_b), MathHelper.func_76128_c(vec3.field_72449_c)
         );
         if (BlockUtils.isReplaceable(SCRATCH) && faceFor(SCRATCH, last) != null) {
            return new BlockPos(SCRATCH);
         }
      }

      return null;
   }

   private static float[] rotations(float f, float f2) {
      if (active && rotation != ScaffoldModule.Rotation.None) {
         long l = sincePlace();
         if (rotation == ScaffoldModule.Rotation.Offset) {
            float f6 = (float)RotationUtils.inputAngleSigned();
            float f7 = mc.field_71439_g.field_70177_z + f6;
            float f8 = (f7 % 360.0F + 360.0F) % 360.0F;
            float f9 = f8 % 90.0F;
            float f10;
            if (!(f9 >= 80.0F) && !(f9 < 10.0F)) {
               f10 = f9 >= 10.0F && f9 < 45.0F ? 45.0F : -45.0F;
            } else {
               f10 = -45.0F;
            }

            if (!mc.field_71439_g.field_70122_E && rotation.groundSide != 0.0F) {
               f10 = rotation.groundSide;
            } else {
               rotation.groundSide = f10;
            }

            if (f10 != rotation.side) {
               rotation.side = f10;
               rotation.sideJitter = (float)(Math.signum(f10) * MathUtils.randomBetween(0.02, 0.08));
            }

            aimYaw = PlayerUtils.movementAngle() + (f10 + rotation.sideJitter);
         }

         boolean jumpRotation = false;
         if (legitTicks <= 0) {
            if (fastScaffold == ScaffoldModule.FastScaffold.Float_A && fastScaffold.ticks == 1 && mc.field_71439_g.field_70173_aa == enableTick) {
               jumpRotation = true;
            }
         } else {
            legitTicks--;
            jumpRotation = true;
         }

         if (jumpRotation) {
            float f7 = -180.0F;
            float f8 = aimPitch == 100.0F ? mc.field_71439_g.field_70125_A : aimPitch;
            if (legitMotion.isToggled()) {
               if (legitTicks == 4) {
                  if (mc.field_71439_g.field_70177_z - RotationManager.playerYawAtSend < -0.7) {
                     f7 = -f7;
                  }

                  legitYaw = f7;
                  delay--;
                  jumpRotation = false;
               } else if (legitTicks == 3) {
                  if (legitYaw > 0.0F) {
                     f7 = -f7;
                  }

                  if (rotation == ScaffoldModule.Rotation.Smooth) {
                     legitTicks = Math.min(legitTicks, 1);
                     if (delay > legitTicks) {
                        delay = legitTicks;
                     }

                     smoothSnap = true;
                  }

                  f8 = randomFloat(20.0F, 25.0F);
               } else if (legitTicks == 2) {
                  legitYaw = legitYaw + randomFloat(105.0F, 120.0F) * -Math.signum(legitYaw);
                  f7 = legitYaw;
                  f8 = randomFloat(40.0F, 45.0F);
               } else if (legitTicks == 1) {
                  legitYaw = legitYaw + randomFloat(33.0F, 35.0F) * -Math.signum(legitYaw);
                  f7 = legitYaw;
                  if (aimPitch == 100.0F || rotation == ScaffoldModule.Rotation.Simple) {
                     f8 = randomFloat(50.0F, 55.0F);
                  }
               } else if (legitTicks == 0) {
                  legitYaw = legitYaw + randomFloat(29.0F, 33.0F) * -Math.signum(legitYaw);
                  f7 = legitYaw;
                  if (aimPitch == 100.0F || rotation == ScaffoldModule.Rotation.Simple) {
                     f8 = randomFloat(65.0F, 70.0F);
                  }
               }
            }

            if (rotation == ScaffoldModule.Rotation.Offset && rotation.side > 0.0F) {
               f7 = -f7;
            }

            if (jumpRotation) {
               return RotationUtils.fixSensitivity(PlayerUtils.movementAngle() + f7 + RotationUtils.randomOffset(), f8, f, f2, false);
            }
         }

         if (rotation == ScaffoldModule.Rotation.Smooth && lastPlaced != null && PlayerUtils.groundTicks <= 3L) {
            float yaw = aimYaw;
            float pitch = aimPitch;
            float f7 = smoothLimit;
            if (smoothSnap) {
               smoothSnap = false;
               f7 = 81.0F;
               f7 += randomFloat(-2.0F, 2.0F);
            }

            float f8 = MathHelper.func_76142_g(yaw - f);
            if (Math.abs(f8) > f7) {
               yaw = f + (!(f8 > 0.0F) ? -f7 : f7);
            }

            float[] r = RotationUtils.fixSensitivity(yaw, pitch, f, f2, false);
            return new float[]{r[0], r[1]};
         } else {
            float yaw;
            float pitch;
            if (aimPitch != 100.0F && l < holdTime()) {
               yaw = aimYaw;
               pitch = aimPitch;
               if (l > 5L && PlayerUtils.isMoving() && Math.random() > 0.3) {
                  yaw = (float)(yaw + MathUtils.randomBetween(0.05, 0.5) * (!(Math.random() < 0.5) ? 1 : -1));
                  pitch += RotationUtils.randomOffset();
               }

               float[] r = RotationUtils.fixSensitivity(yaw, pitch, f, f2, false);
               yaw = r[0];
               pitch = r[1];
            } else {
               if (aimPitch != 100.0F) {
                  aimPitch = 100.0F;
               }

               int n = mc.field_71439_g.field_70173_aa - startTick;
               float f8 = !SafeWalkModule.scaffoldActive ? PlayerUtils.movementAngle() : mc.field_71439_g.field_70177_z;
               float f9 = rotation != ScaffoldModule.Rotation.Simple ? restPitch : 82.5F;
               f8 += (float)yawOffset;
               f9 += RotationUtils.randomOffset();
               if (n <= 2 && !mc.field_71439_g.field_70122_E && mc.field_71439_g.field_70173_aa - jumpTick > 3) {
                  BlockPos target = search(null);
                  if (target != null) {
                     EnumFacing facing = faceFor(target, null);
                     if (facing != null && facing != EnumFacing.UP) {
                        BlockPos against = target.func_177972_a(facing.func_176734_d());
                        float[] r = RotationUtils.searchBlockRotation(against, facing, -170.0F, precision, f, SafeWalkModule.scaffoldActive);
                        if (r != null) {
                           f8 = r[0];
                           f9 = r[1];
                        }
                     }
                  }
               } else if (rotation == ScaffoldModule.Rotation.Offset) {
                  f8 = aimYaw;
               }

               yaw = f8;
               pitch = f9;
               if (n <= 2) {
                  float f10 = n != 0 ? (n != 2 ? 0.8F : 0.55F) : 0.3F;
                  f10 = (float)(f10 + MathUtils.randomBetween(-0.02, 0.02));
                  yaw = f + f10 * (f8 - f);
                  pitch = f2 + f10 * (f9 - f2);
                  if (Math.abs(yaw - f8) < 5.0F) {
                     delay = 0;
                  }
               }

               float[] r = RotationUtils.fixSensitivity(yaw, pitch, f, f2, false);
               yaw = r[0];
               if (yaw != f) {
                  pitch = r[1];
                  yawOffset = RotationUtils.randomOffset();
               } else {
                  pitch = f2;
               }
            }

            return new float[]{yaw, pitch};
         }
      } else {
         return null;
      }
   }

   public static void resetBlockHudSettings() {
      blockHudX.setValue(blockHudX.defaultValue);
      blockHudY.setValue(blockHudY.defaultValue);
      blockHudColor.setAppearance(-1, true);
   }

   public static void renderCount() {
      if (instance != null && showBlockCount != null && mc.field_71439_g != null) {
         boolean softBurst = blockCountStyle != null && blockCountStyle.getInput() == 1.0;
         boolean visible = instance.isEnabled() && showBlockCount.isToggled() && (softBurst || countText != null);
         COUNT_TRANSITION.render(visible, () -> drawCount(softBurst, visible));
         if (!visible && COUNT_TRANSITION.reveal() <= 0.0F) {
            countText = null;
         }
      }
   }

   private static void drawCount(boolean softBurst, boolean visible) {
      if (softBurst) {
         BLOCK_HUD.render(
            mc, AutoSwapModule.countBlocks(), (float)blockHudScale.getInput(), COUNT_TRANSITION.reveal(), blockHudColor, blockHudX, blockHudY, visible
         );
      } else if (countText != null) {
         long now = System.currentTimeMillis();
         int alpha;
         if (!instance.isEnabled() || !showBlockCount.isToggled()) {
            alpha = 240;
         } else if (active) {
            long l = now - startedAt;
            alpha = l < 125L ? (int)((float)l / 125.0F * 240.0F) : 240;
         } else {
            long l = now - stoppedAt;
            if (l < 125L) {
               alpha = (int)(240.0F - (float)l / 125.0F * 240.0F);
            } else {
               alpha = 0;
               countText = null;
            }
         }

         if (alpha > 0) {
            ScaffoldBlockHud.drawClassic(mc, countText, alpha);
         }
      }
   }

   private static void jumpWith(double d) {
      if (!legitMotion.isToggled()) {
         PlayerUtils.jump(boosted(d));
      }
   }

   private static boolean placeExtra(ItemStack itemStack) {
      BlockPos target = search(lastPlaced);
      if (target == null) {
         return false;
      }

      EnumFacing facing = faceFor(target, lastPlaced);
      if (facing == null) {
         return false;
      }

      BlockPos against = target.func_177972_a(facing.func_176734_d());
      float[] r = RotationUtils.searchBlockRotation(against, facing, -170.0F, precision, RotationManager.lastYaw, SafeWalkModule.scaffoldActive);
      if (r == null) {
         return false;
      }

      MovingObjectPosition hit = PlayerUtils.rayTraceBlock(against, null, mc.field_71442_b.func_78757_d(), r[0], r[1]);
      if (hit == null) {
         return false;
      }

      PlayerUtils.place(hit, itemStack);
      PlayerUtils.swing(silentSwing.isToggled(), true);
      lastPlaced = target;
      placedAt = System.currentTimeMillis();
      placed.put(target, placedAt);
      return true;
   }

   private static void fastScaffoldTick() {
      rightHeld = Mouse.isButtonDown(1) && mc.field_71462_r == null;
      fastScaffold = ScaffoldModule.FastScaffold.values()[(int)(!rightHeld ? fastScaffoldSetting.getInput() : fastScaffoldRmbSetting.getInput())];
      boolean moving = PlayerUtils.isMoving();
      boolean groundMoving = mc.field_71439_g.field_70122_E && moving;
      boolean can = fastScaffold.canFastScaffold();
      boolean sprintForward = fastScaffold.sprint && PlayerUtils.direction().forward;
      boolean applied = false;
      if (fastScaffold == lastFastScaffold) {
         if (!can) {
            if (fastEnabled) {
               fastEnabled = false;
               fastScaffold.onDisable(false);
            }
         } else if (!fastEnabled) {
            fastEnabled = true;
            fastScaffold.onEnable();
         }
      } else {
         if (fastEnabled && lastFastScaffold != null) {
            lastFastScaffold.onDisable(false);
         }

         if (can) {
            fastScaffold.onEnable();
         }

         fastEnabled = can;
         lastFastScaffold = fastScaffold;
      }

      if (!can) {
         if (!TowerModule.towering && legitTicks > 0 && mc.field_71439_g.field_70122_E) {
            delay = 0;
            legitTicks = 0;
         }
      } else {
         switch (fastScaffold) {
            case Constant_A:
               if (groundMoving) {
                  double d = 0.153 + PlayerUtils.perSpeedLevel(0.034);
                  if (PlayerUtils.speedLevel() == 0 && PlayerUtils.isDiagonal()) {
                     d *= 0.87;
                  }

                  MoveUtils.strafe(d);
               }
               break;
            case Constant_B:
               if (groundMoving) {
                  MoveUtils.strafe(0.181);
               }
               break;
            case Jump_A:
            case Jump_B:
            case Jump_C:
            case Jump_D:
               if (!groundMoving) {
                  if (moving && jumpFacingForward.isToggled() && mc.field_71439_g.field_70181_x < 0.0) {
                     double d = Math.floor(mc.field_71439_g.field_70163_u);
                     if (d - 2.0 == keptY && mc.field_71439_g.field_70163_u + mc.field_71439_g.field_70181_x < d) {
                        legitTicks = !legitMotion.isToggled() ? 1 : 5;
                     }
                  }
                  break;
               }

               if (fastScaffold.state != 2) {
                  boolean newY = false;
                  if (mc.field_71439_g.field_70173_aa - fastScaffold.ticks > 10) {
                     keptY = (int)Math.floor(mc.field_71439_g.field_70163_u) - 1;
                     newY = true;
                  }

                  if ((jumpFacingForward.isToggled() || ScaffoldModule.FastScaffold.Float_A.state == 1 || ScaffoldModule.FastScaffold.Float_B.state == 1)
                     && newY) {
                     if (jumpFacingForward.isToggled()) {
                        legitTicks = !legitMotion.isToggled() ? 1 : 5;
                     }

                     fastScaffold.state = 1;
                  }

                  if (fastScaffold.state == 0) {
                     double speed;
                     if (fastScaffold != ScaffoldModule.FastScaffold.Jump_A) {
                        if (!sprintForward) {
                           speed = !newY ? 0.545 : 0.4;
                        } else {
                           speed = !newY ? 0.3 : 0.25;
                        }
                     } else {
                        speed = !PlayerUtils.isDiagonal() ? 0.53 : 0.37;
                     }

                     jumpWith(speed);
                  }
               } else {
                  fastScaffold.state = 0;
               }

               multiplyMotion(0.95, false);
               break;
            case Keep_Y_A:
            case Keep_Y_B:
               if (!groundMoving) {
                  if (moving && jumpFacingForward.isToggled() && mc.field_71439_g.field_70181_x < 0.0) {
                     double d = Math.floor(mc.field_71439_g.field_70163_u);
                     if (d - 1.0 == keptY && mc.field_71439_g.field_70163_u + mc.field_71439_g.field_70181_x < d) {
                        legitTicks = !legitMotion.isToggled() ? 1 : 5;
                     }
                  }
               } else {
                  if (fastScaffold.state != 2) {
                     boolean newY = false;
                     if (mc.field_71439_g.field_70173_aa - fastScaffold.ticks > 10) {
                        keptY = (int)Math.floor(mc.field_71439_g.field_70163_u) - 1;
                        newY = true;
                     }

                     if ((jumpFacingForward.isToggled() || ScaffoldModule.FastScaffold.Float_A.state == 1 || ScaffoldModule.FastScaffold.Float_B.state == 1)
                        && newY) {
                        if (jumpFacingForward.isToggled() && legitTicks == 0) {
                           legitTicks = !legitMotion.isToggled() ? 1 : 5;
                        }

                        fastScaffold.state = 1;
                        multiplyMotion(PlayerUtils.speedLevel() <= 0 ? 0.8 : 0.4, false);
                     }

                     if (fastScaffold.state == 0) {
                        double speed;
                        if (!sprintForward) {
                           speed = !newY ? 0.545 : 0.54;
                        } else {
                           speed = !newY ? 0.3 : 0.25;
                        }

                        jumpWith(speed);
                     }
                  } else {
                     fastScaffold.state = 0;
                  }

                  multiplyMotion(0.95, false);
               }
         }

         if (!mc.field_71439_g.field_70122_E
            && (fastScaffold == ScaffoldModule.FastScaffold.Jump_D || fastScaffold == ScaffoldModule.FastScaffold.Keep_Y_B)
            && PlayerUtils.motionYDecimals() == 30) {
            mc.field_71439_g.field_70181_x -= 0.14;
         }

         if (groundMoving) {
            double d = fastScaffoldMotion.getInput();
            if (!legitMotion.isToggled() && PlayerUtils.direction().diagonal) {
               d -= 0.02;
            }

            multiplyMotion(d, true);
            applied = true;
         }
      }

      if (!applied && groundMoving) {
         double d = motion.getInput();
         if (!legitMotion.isToggled()) {
            if (slowSpeedPotion.isToggled()) {
               d -= PlayerUtils.perSpeedLevel(0.17);
            }

            if (PlayerUtils.direction().diagonal) {
               d -= 0.02;
            }

            if (mc.field_71439_g.field_70173_aa - startTick <= 2) {
               d -= 0.05;
            }
         }

         multiplyMotion(d, true);
      }
   }

   private static long holdTime() {
      if (!SafeWalkModule.scaffoldActive) {
         if (mc.field_71439_g.func_70051_ag()) {
            return 710L;
         }

         if (!PlayerUtils.isMoving()) {
            return 460L;
         }
      }

      return 110L;
   }

   private static void stop() {
      if (active) {
         stoppedAt = System.currentTimeMillis();
         rotation.onDisable();
         if (!Overlay.screenOpen()) {
            AutoSwapModule.restore(SwapSlot.Scaffold, autoSwap.isToggled());
         }

         if (fastEnabled) {
            fastScaffold.onDisable(true);
            fastEnabled = false;
         }

         TowerModule.stop();
         sneakQueued = false;
         smoothSnap = false;
         rightHeld = false;
         active = false;
         RotationManager.smoothYaw = null;
         jumpState = 1;
         if (mc.field_71439_g.field_70122_E && rotation != ScaffoldModule.Rotation.Offset) {
            multiplyMotion(0.75, false);
         }
      }

      keptY = -1;
      lastPlaced = null;
      aimPitch = 100.0F;
   }

   public static boolean pauseForKillAura() {
      if (instance != null && instance.isEnabled() && AutoSwapModule.countBlocks() > 0) {
         if (KillAuraModule.stopBlocking(false)) {
            pausedTicks = 2;
         }

         return false;
      } else {
         return true;
      }
   }

   public static void resetKeepY() {
      keptY = -1;
   }

   private static boolean stopOnEdge() {
      if (active) {
         if (safeWalk.isToggled()) {
            if (!fastScaffold.jump && !fastScaffold.keepY) {
               return true;
            }

            return !fastScaffold.canFastScaffold();
         }

         if ((fastScaffold == ScaffoldModule.FastScaffold.Float_A || fastScaffold == ScaffoldModule.FastScaffold.Float_B) && fastScaffold.canFastScaffold()) {
            return true;
         }
      }

      return false;
   }

   public static EnumFacing faceFor(BlockPos pos, BlockPos only) {
      BlockPos down = pos.func_177977_b();
      if (!canPlaceAgainst(down) || only != null && !down.equals(only)) {
         double d = mc.field_71439_g.field_70165_t - (pos.func_177958_n() + 0.5);
         double d2 = mc.field_71439_g.field_70161_v - (pos.func_177952_p() + 0.5);
         EnumFacing facing = Math.abs(d) > Math.abs(d2) ? (d > 0.0 ? EnumFacing.EAST : EnumFacing.WEST) : (d2 > 0.0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
         BlockPos toward = pos.func_177972_a(facing);
         if (!canPlaceAgainst(toward) || only != null && !toward.equals(only)) {
            for (EnumFacing side : SIDES) {
               if (side != facing) {
                  BlockPos other = pos.func_177972_a(side);
                  if (canPlaceAgainst(other) && (only == null || other.equals(only))) {
                     return side.func_176734_d();
                  }
               }
            }

            return null;
         } else {
            return facing.func_176734_d();
         }
      } else {
         return EnumFacing.UP;
      }
   }

   public static void multiplyMotion(double d, boolean always) {
      if (always || !legitMotion.isToggled()) {
         PlayerUtils.multiplyMotion(d);
      }
   }

   private static double speedBonus() {
      int n = PlayerUtils.speedLevel();
      switch (n) {
         case 0:
            return 0.0;
         case 1:
            return 0.05;
         case 2:
            return speedBoost.getInput() / 10.0;
         default:
            return 0.06 * n;
      }
   }

   private static void afterPlace(BlockPos pos, ItemStack itemStack) {
      if (fastScaffold == ScaffoldModule.FastScaffold.Side
         && fastScaffold.canFastScaffold()
         && (fastScaffold.ticks == -1 || ++fastScaffold.ticks == 2 || fastScaffold.ticks >= 5)) {
         if (fastScaffold.ticks >= 5) {
            fastScaffold.ticks = 0;
         }

         double cx = pos.func_177958_n() + 0.5;
         double cz = pos.func_177952_p() + 0.5;
         EnumFacing facing = null;
         switch (PlayerUtils.facing()) {
            case NORTH:
            case SOUTH:
               facing = mc.field_71439_g.field_70165_t > cx ? EnumFacing.EAST : EnumFacing.WEST;
               break;
            case WEST:
            case EAST:
               facing = mc.field_71439_g.field_70161_v > cz ? EnumFacing.SOUTH : EnumFacing.NORTH;
         }

         Vec3 vec3 = BlockUtils.hitVec(pos, facing);
         MovingObjectPosition hit = new MovingObjectPosition(MovingObjectType.BLOCK, vec3, facing, pos);
         if (BlockUtils.isReplaceable(BlockUtils.placedPos(hit))) {
            PlayerUtils.place(hit, itemStack);
            PlayerUtils.swing(silentSwing.isToggled(), true);
            placedAt = System.currentTimeMillis();
            placed.put(pos, placedAt);
            if (fastScaffold.ticks == -1) {
               fastScaffold.ticks = 0;
            }

            return;
         }

         fastScaffold.ticks = -1;
      }

      if (multiPlace != ScaffoldModule.MultiPlace.Disabled
         && itemStack.field_77994_a > 0
         && (TowerModule.towering || fastScaffold.canFastScaffold())
         && placeExtra(itemStack)
         && multiPlace == ScaffoldModule.MultiPlace._2_extra
         && itemStack.field_77994_a > 0) {
         placeExtra(itemStack);
      }
   }

   private static boolean canPlaceAgainst(BlockPos pos) {
      if (!placed.isEmpty() && !placed.containsKey(pos) && sincePlace() < 250L) {
         boolean near = false;

         for (Entry<BlockPos, Long> entry : placed.entrySet()) {
            if (mc.field_71439_g.func_174818_b(entry.getKey()) < 12.0) {
               near = true;
               break;
            }
         }

         if (near) {
            return false;
         }
      }

      return !BlockUtils.isReplaceable(pos) && !BlockUtils.isInteractable(BlockUtils.getBlock(pos));
   }

   private static void postPlayerInput() {
      if (sneakQueued && sincePlace() > 90L) {
         sneakQueued = false;
         PlayerUtils.setSneak(true);
      }

      if (jumpState == 1) {
         if (PlayerUtils.jumpKeyDown()) {
            PlayerUtils.setJump(false);
            jumpState = 2;
         } else {
            jumpState = 0;
         }
      } else if (jumpState == 2) {
         PlayerUtils.setJump(true);
         jumpState = 0;
      }

      if (fastScaffold != ScaffoldModule.FastScaffold.Float_A && fastScaffold != ScaffoldModule.FastScaffold.Float_B) {
         if ((fastScaffold.jump || fastScaffold.keepY)
            && legitMotion.isToggled()
            && fastScaffold.canFastScaffold()
            && mc.field_71439_g.field_70122_E
            && fastScaffold.state == 0) {
            PlayerUtils.setJump(true);
         }
      } else if (!fastScaffold.canFastScaffold() && fastScaffold.state == 1) {
         fastScaffold.state = 0;
      }
   }

   private static double boosted(double d) {
      d += speedBonus();
      d += 1.0E-4 * Math.random();
      if (NoRotateModule.sinceSetback(500L)) {
         d *= PlayerUtils.speedLevel() > 0 ? 0.85 : 0.95;
      }

      return d;
   }

   private static void update() {
      if (showBlockCount.isToggled()) {
         updateCount();
      }

      if (pausedTicks > 0 && --pausedTicks != 0) {
         stop();
      } else if (!PacketUtils.sentCloseWindow && !Overlay.screenOpen() && !PlayerUtils.isAdventure()) {
         if (autoSwap.isToggled()) {
            AutoSwapModule.swap(SwapSlot.Scaffold);
         }

         ItemStack itemStack = mc.field_71439_g.func_70694_bm();
         if (ItemUtils.isScaffoldBlock(itemStack)) {
            long l = System.currentTimeMillis();
            if (!active) {
               startTick = mc.field_71439_g.field_70173_aa;
               startedAt = l;
               startPitch = mc.field_71439_g.field_70125_A;
               KeyUtils.release(mc.field_71474_y.field_74312_F);
               KeyUtils.release(mc.field_71474_y.field_74313_G);
               if (slowOnEnable.isToggled()) {
                  multiplyMotion(0.2, true);
               }
            }

            active = true;
            fastScaffoldTick();
            if (LongJumpModule.throwTicks > 0) {
               delay = 0;
            } else if (delay > 0) {
               delay--;
               return;
            }

            if (PacketUtils.noUseOrDig()) {
               BlockPos below = BlockUtils.below(1.0);
               airBelowTicks = BlockUtils.isReplaceable(below) ? ++airBelowTicks : 0;
               BlockPos pos = place(null, itemStack);
               if (pos != null) {
                  placedCount++;
                  if (!sneakEvery.isAtMin() && placedCount % (int)sneakEvery.getInput() == 0) {
                     sneakQueued = true;
                  }

                  Irc.onScaffoldPlace();
                  if (itemStack.field_77994_a > 0) {
                     afterPlace(pos, itemStack);
                  }
               }
            }
         } else {
            if (!autoSwap.isToggled() || AutoSwapModule.countBlocks() == 0) {
               stop();
            }
         }
      } else {
         stop();
      }
   }

   private static MovingObjectPosition aim(BlockPos pos, EnumFacing facing, float offset, float lastYaw) {
      float[] r = RotationUtils.searchBlockRotation(pos, facing, offset, precision, lastYaw, SafeWalkModule.scaffoldActive);
      if (r == null) {
         return null;
      }

      aimYaw = r[0];
      aimPitch = r[1];
      if (rotation == ScaffoldModule.Rotation.Smooth && lastPlaced != null && PlayerUtils.groundTicks <= 3L) {
         smoothLimit = 35.0F + (float)(1.0 * Math.random());
         smoothAt = System.currentTimeMillis();
         float f3 = MathHelper.func_76142_g(aimYaw - lastYaw);
         if (Math.abs(f3) > smoothLimit) {
            return null;
         }
      }

      return PlayerUtils.rayTraceBlock(pos, null, mc.field_71442_b.func_78757_d(), aimYaw, aimPitch);
   }

   private static long sincePlace() {
      return Math.abs(System.currentTimeMillis() - placedAt);
   }

   public static boolean towerAllowed() {
      long l;
      return tower.isToggled() && active && ((l = sincePlace()) < 400L || l > 700L);
   }

   private static void preMotion(MotionEvent e) {
      boolean floatWasSet = ScaffoldModule.FastScaffold.Float_A.state == 1 || ScaffoldModule.FastScaffold.Float_B.state == 1;
      ScaffoldModule.FastScaffold.Float_A.state = 0;
      ScaffoldModule.FastScaffold.Float_B.state = 0;
      if (fastScaffold.canFastScaffold()) {
         if (fastScaffold == ScaffoldModule.FastScaffold.Float_A) {
            if (e.y % 1.0 == 0.0 && mc.field_71439_g.field_70181_x == -0.0784000015258789) {
               if (Hypixel.onHypixel()) {
                  e.y += 1.0E-13;
               }

               fastScaffold.state = 1;
               if (PlayerUtils.isMoving() && !mc.field_71439_g.func_70093_af() && !NoRotateModule.sinceSetback(3000L)) {
                  double d = fastScaffold.sprint
                     ? 0.2 + PlayerUtils.perSpeedLevel(PlayerUtils.isDiagonal() ? 0.035 : 0.043)
                     : 0.23 + PlayerUtils.perSpeedLevel(PlayerUtils.isDiagonal() ? 0.042 : 0.05);
                  if (PlayerUtils.speedLevel() == 0 && PlayerUtils.isDiagonal()) {
                     d *= 0.87;
                  }

                  MoveUtils.strafe(d);
                  if (!fastScaffold.sprint) {
                     mc.field_71439_g.func_70031_b(true);
                     mc.field_71439_g.func_174830_Y();
                  }
               }
            }
         } else if (fastScaffold == ScaffoldModule.FastScaffold.Float_B) {
            if (e.y % 1.0 == 0.0
               && mc.field_71439_g.field_70181_x == -0.0784000015258789
               && PlayerUtils.isMoving()
               && !mc.field_71439_g.func_70093_af()
               && !NoRotateModule.sinceSetback(3000L)) {
               double d;
               if (!floatWasSet && (PlayerUtils.isDiagonal() || !PlayerUtils.isAirBelow())) {
                  if (Hypixel.onHypixel()) {
                     e.y = e.y + (0.001 + Double.parseDouble("0.0000" + PlayerUtils.idOffset()));
                     e.onGround = false;
                  }

                  fastScaffold.state = 1;
                  d = 0.153;
               } else {
                  d = 0.245 + PlayerUtils.perSpeedLevel(0.025);
               }

               MoveUtils.strafe(d);
            }
         } else if ((fastScaffold.jump || fastScaffold.keepY) && mc.field_71439_g.field_70122_E && (jumpFacingForward.isToggled() || floatWasSet)) {
            if (fastScaffold.state == 1) {
               fastScaffold.state = 2;
               double d = fastScaffold.sprint && PlayerUtils.direction().forward ? 0.25 : (fastScaffold.keepY ? 0.54 : 0.4);
               jumpWith(d);
            }

            delay = legitTicks;
         }
      }
   }

   private static float randomFloat(float a, float b) {
      return (float)(a + (b - a) * Math.random());
   }

   public enum FastScaffold {
      Disabled(false, false, false),
      Vanilla(true, false, false),
      Constant_A(true, false, false),
      Constant_B(false, false, false),
      Float_A(true, false, false),
      Float_B(true, false, false),
      Jump_A(false, true, false),
      Jump_B(false, true, false),
      Jump_C(true, true, false),
      Jump_D(true, true, false),
      Keep_Y_A(false, false, true),
      Keep_Y_B(false, false, true),
      Side(true, false, false);

      public final boolean sprint;
      public final boolean jump;
      public final boolean keepY;
      public int state;
      public int ticks;
      public double height;

      FastScaffold(boolean sprint, boolean jump, boolean keepY) {
         this.sprint = sprint;
         this.jump = jump;
         this.keepY = keepY;
      }

      public boolean canSprint() {
         if (!this.canFastScaffold()) {
            return ScaffoldModule.mc.field_71439_g.field_70173_aa == ScaffoldModule.startTick && ScaffoldModule.jumpState == 2
               ? false
               : SettingsModule.movementFix.isToggled();
         } else if (!ScaffoldModule.legitMotion.isToggled() || !this.jump && !this.keepY) {
            return !this.sprint ? false : this != Side || this.ticks != -1;
         } else {
            return ScaffoldModule.legitTicks > 0;
         }
      }

      public void onEnable() {
         ScaffoldModule.enableTick = ScaffoldModule.mc.field_71439_g.field_70173_aa;
         this.state = 0;
         if (this == Float_A) {
            if (ScaffoldModule.mc.field_71439_g.field_70122_E) {
               this.ticks = 1;
               ScaffoldModule.delay = 1;
               if (ScaffoldModule.mc.field_71439_g.field_70181_x == -0.0784000015258789) {
                  PlayerUtils.jump();
               }

               ScaffoldModule.keptY = (int)Math.floor(ScaffoldModule.mc.field_71439_g.field_70163_u) - 1;
            }
         } else if (this == Jump_B || this == Jump_C) {
            this.height = 2.2;
         } else if (this == Jump_D) {
            this.height = 2.5;
         } else if (this == Side) {
            this.ticks = 4;
         }
      }

      public boolean canFastScaffold() {
         if (!ScaffoldModule.active || this == Disabled) {
            return false;
         }

         if (!TowerModule.towering && !PlayerUtils.jumpKeyDown()) {
            if (this != Float_A) {
               if (!PlayerUtils.isMoving() || ScaffoldModule.mc.field_71439_g.func_70093_af()) {
                  return false;
               }

               if (this.sprint && !this.jump && !PlayerUtils.direction().forward) {
                  return false;
               }
            }

            return this == Side ? !PlayerUtils.isDiagonal() : true;
         } else {
            return false;
         }
      }

      public void onDisable(boolean disabling) {
         if (this.jump || this.keepY) {
            ScaffoldModule.keptY = -1;
         }

         if (this.jump && !disabling && !TowerModule.towering && TowerModule.slowedTicks.getInput() > 0.0) {
            MoveUtils.setSpeed(0.05);
         }

         if (this == Float_A) {
            if (ScaffoldModule.disablingModule) {
               if (ScaffoldModule.mc.field_71439_g.field_70122_E && PlayerUtils.isAirBelow()) {
                  PlayerUtils.jump();
               }

               if (ScaffoldModule.rotation != ScaffoldModule.Rotation.Offset) {
                  ScaffoldModule.multiplyMotion(0.58, false);
               }
            }
         } else if (this == Float_B && ScaffoldModule.disablingModule) {
            ScaffoldModule.multiplyMotion(0.85, false);
         }

         this.ticks = 0;
      }
   }

   public enum MultiPlace {
      Disabled,
      _1_extra,
      _2_extra;
   }

   public enum Rotation {
      None,
      Strict,
      Smooth,
      Simple,
      Lazy,
      Offset;

      public float side;
      public float sideJitter;
      public float groundSide;

      public void onDisable() {
         this.groundSide = 0.0F;
         this.sideJitter = 0.0F;
         this.side = 0.0F;
      }
   }
}
