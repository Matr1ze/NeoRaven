package xyz.daikirai.module.player;

import java.util.HashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWall;
import net.minecraft.block.BlockBed.EnumPartType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.minigames.BedWarsModule;
import xyz.daikirai.module.render.BedESPModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockBreaker;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RotationUtils;

public class BedAuraModule extends Module {
   public static BedAuraModule instance;
   public static SliderSetting breakModeSetting;
   public static SliderSetting breakSpeed;
   public static SliderSetting fov;
   public static SliderSetting rangeSetting;
   public static SliderSetting rate;
   public static ButtonSetting allowKillAura;
   public static ButtonSetting breakNearBlock;
   public static ButtonSetting cancelKnockback;
   public static ButtonSetting disableBhop;
   public static ButtonSetting disableBreakEffects;
   public static ButtonSetting disableRightClick;
   public static ButtonSetting groundSpoof;
   public static ButtonSetting ignoreSlow;
   public static ButtonSetting maximizeSpeed;
   public static ButtonSetting onlyWhileVisible;
   public static ButtonSetting prioritizeKillAura;
   public static ButtonSetting renderBlockOutline;
   public static ButtonSetting sendAnimations;
   public static ButtonSetting silentSwing;
   public static ButtonSetting skipBreakVerification;
   public static BedAuraModule.Mode mode = BedAuraModule.Mode.Legit;
   public static BlockPos target;
   public static BlockPos nearBlock;
   private static BlockPos nearBed;
   private static BlockPos quickBlock;
   private static boolean targetIsBed;
   public static double range;
   private static int radius;
   private static double rateSeconds;
   private static long rateTicks;
   private static long rateCounter;
   public static float progress;
   public static float progressPerTick;
   public static float vanillaProgress;
   public static int rotateTick = -1;
   private static long waitTicks;
   private static long counter;
   private static int quickTicks;
   private static int quickTotal;
   private static int quickBreakTicks = 4;
   private static int swapBack = -1;
   private static int sentSlot = -1;
   private static boolean skipVerification;
   private static final HashMap<Double, BlockPos> chosen = new HashMap<>();

   public BedAuraModule(int key) {
      super("BedAura", Category.player, key);
      instance = this;
      this.queueAfterDisable = true;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      breakModeSetting = (SliderSetting)ModuleManager.setting(this, "Break mode");
      breakSpeed = (SliderSetting)ModuleManager.setting(this, "Break speed");
      fov = (SliderSetting)ModuleManager.setting(this, "FOV");
      rangeSetting = (SliderSetting)ModuleManager.setting(this, "Range");
      rate = (SliderSetting)ModuleManager.setting(this, "Rate");
      allowKillAura = (ButtonSetting)ModuleManager.setting(this, "Allow KillAura");
      breakNearBlock = (ButtonSetting)ModuleManager.setting(this, "Break near block");
      cancelKnockback = (ButtonSetting)ModuleManager.setting(this, "Cancel knockback");
      disableBhop = (ButtonSetting)ModuleManager.setting(this, "Disable bhop");
      disableBreakEffects = (ButtonSetting)ModuleManager.setting(this, "Disable break effects");
      disableRightClick = (ButtonSetting)ModuleManager.setting(this, "Disable right click");
      groundSpoof = (ButtonSetting)ModuleManager.setting(this, "Ground spoof");
      ignoreSlow = (ButtonSetting)ModuleManager.setting(this, "Ignore slow");
      maximizeSpeed = (ButtonSetting)ModuleManager.setting(this, "Maximize speed");
      onlyWhileVisible = (ButtonSetting)ModuleManager.setting(this, "Only while visible");
      prioritizeKillAura = (ButtonSetting)ModuleManager.setting(this, "Prioritize KillAura");
      renderBlockOutline = (ButtonSetting)ModuleManager.setting(this, "Render block outline");
      sendAnimations = (ButtonSetting)ModuleManager.setting(this, "Send animations");
      silentSwing = (ButtonSetting)ModuleManager.setting(this, "Silent swing");
      skipBreakVerification = (ButtonSetting)ModuleManager.setting(this, "Skip break verification");
      this.guiUpdate();
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.button == 1 && e.buttonstate && Chat.inWorld() && mc().field_71462_r == null) {
         if (disableRightClick.isToggled() && target != null) {
            e.setCanceled(true);
         }
      }
   }

   private static void clear() {
      quickBlock = null;
      nearBlock = null;
      target = null;
      quickTicks = 0;
      counter = 0L;
      vanillaProgress = 0.0F;
      progress = 0.0F;
      skipVerification = false;
   }

   @Override
   public String getInfo() {
      return breakModeSetting.getDisplay(false);
   }

   private static boolean open(BlockPos pos) {
      if (skipVerification) {
         skipVerification = false;
         return true;
      }

      boolean bed = BlockUtils.is(pos, Blocks.field_150324_C);
      boolean glass = maximizeSpeed.isToggled() && Hypixel.onHypixel();
      int i = 0;

      while (i < 6) {
         Block block = BlockUtils.getBlock(BlockUtils.offset(i, pos));
         if (block != Blocks.field_150350_a
            && !(block instanceof BlockLiquid)
            && block != Blocks.field_150480_ab
            && block != Blocks.field_150468_ap
            && block != Blocks.field_150411_aY) {
            if (block != Blocks.field_150477_bB
               && block != Blocks.field_150381_bn
               && block != Blocks.field_150465_bP
               && block != Blocks.field_150467_bQ
               && block != Blocks.field_150473_bD
               && block != Blocks.field_150395_bd) {
               if (block == Blocks.field_150457_bL) {
                  return true;
               }

               if (!(block instanceof BlockChest)
                  && !(block instanceof BlockDoor)
                  && !(block instanceof BlockTrapDoor)
                  && !(block instanceof BlockFence)
                  && !(block instanceof BlockFenceGate)
                  && !(block instanceof BlockWall)
                  && !(block instanceof BlockStairs)) {
                  if (!glass || block != Blocks.field_150359_w && block != Blocks.field_150399_cn) {
                     if (i != 1 && block instanceof BlockSlab) {
                        return true;
                     }

                     if (i < 2 || (bed || block != Blocks.field_150324_C) && block != Blocks.field_150378_br) {
                        i++;
                        continue;
                     }

                     return true;
                  }

                  return true;
               }

               return true;
            }

            return true;
         }

         return true;
      }

      return false;
   }

   private static float slowFor(Block block, float f) {
      if (ignoreSlow.isToggled()) {
         double d = 1.0;
         if (PlayerUtils.miningFatigueLevel() > 0) {
            if (block == Blocks.field_150377_bs) {
               if (f == 0.044444446F) {
                  d = 0.4;
               }
            } else if (block != Blocks.field_150405_ch && block != Blocks.field_150406_ce) {
               if ((block == Blocks.field_150344_f || block == Blocks.field_150364_r || block == Blocks.field_150363_s) && f == 0.06666667F) {
                  d = 0.6;
               }
            } else if (f == 0.10666667F) {
               d = 0.3;
            }
         } else if (block == Blocks.field_150343_Z && f == 0.012F) {
            d = 0.999;
         }

         if (d != 1.0) {
            f = (float)(f * d);
         }
      }

      return f;
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (renderBlockOutline.isToggled() && target != null && Chat.inWorld()) {
         float h = !targetIsBed || ModuleManager.enabled("BedESP") != null && BedESPModule.renderFullBlock.isToggled() ? 1.0F : 0.5625F;
         Render3D.blockBox(
            target.func_177958_n(),
            target.func_177956_o(),
            target.func_177952_p(),
            0.0F,
            0.0F,
            0.0F,
            1.0F,
            h,
            1.0F,
            BedESPModule.theme.getRGB(0.0),
            true,
            false
         );
      }
   }

   private static void swapTicks() {
      if (mode == BedAuraModule.Mode.Swap) {
         if (rotateTick == 4) {
            rotateTick = -1;
            if (ModuleManager.enabled("KillAura") != null) {
               KillAuraModule.bedAuraRotated = true;
            }

            if (target != null) {
               if (BlockUtils.is(target, Blocks.field_150324_C)) {
                  quickBreak(target, PlayerUtils.miningFatigueLevel() == 0 ? quickBreakTicks : 17);
               } else {
                  BlockBreaker.start(target);
               }
            }
         } else if (rotateTick == 5) {
            rotateTick = -1;
            if (ModuleManager.enabled("KillAura") != null) {
               KillAuraModule.bedAuraRotated = true;
            }

            if (target != null) {
               BlockBreaker.stop(target);
               if (skipBreakVerification.isToggled()) {
                  skipVerification = true;
               }
            }
         }
      }
   }

   private static void swapToTool(BlockPos pos) {
      int n = ItemUtils.bestToolSlot(BlockUtils.getBlock(pos));
      if (n != -1 && n != PlayerUtils.currentSlot()) {
         swapBack = PlayerUtils.currentSlot();
         sendSlot(n);
      }
   }

   private static void tick(MotionEvent e) {
      Minecraft mc = mc();
      if (waitTicks > 0L && --waitTicks != 0L) {
         if (waitTicks == 1L && mode == BedAuraModule.Mode.Instant && BlockBreaker.lastAction == Action.STOP_DESTROY_BLOCK) {
            swapBackNow();
         }
      } else {
         BlockPos pos = target;
         if (pos != null) {
            boolean air = BlockUtils.is(pos, Blocks.field_150350_a);
            if (breakNearBlock.isToggled() && !air && !BlockUtils.is(pos, Blocks.field_150324_C) && BlockUtils.is(nearBed, Blocks.field_150324_C)) {
               BlockPos other = BlockUtils.otherBedHalf(nearBed);
               if (skipVerification) {
                  swapBackNow();
                  clear();
                  skipVerification = true;
                  return;
               }

               if (open(nearBed) || open(other)) {
                  swapBackNow();
                  if (progress != 0.0F) {
                     BlockBreaker.abort(target);
                  }

                  clear();
                  return;
               }
            }

            if (!air && PlayerUtils.canReach(pos, range)) {
               if (mode == BedAuraModule.Mode.Legit) {
                  if (counter >= 2L) {
                     if (++counter >= 10L) {
                        clear();
                     }

                     return;
                  }

                  boolean started = false;
                  if (progress == 0.0F) {
                     if (Mouse.isButtonDown(0) && mc.field_71476_x != null && BlockUtils.is(mc.field_71476_x.func_178782_a(), Blocks.field_150324_C)) {
                        BlockBreaker.abort(target);
                     }

                     started = true;
                     swapToTool(target);
                     BlockBreaker.start(target);
                  } else if (onlyWhileVisible.isToggled() && !BlockUtils.isVisible(pos)) {
                     BlockBreaker.abort(target);
                     clear();
                     return;
                  }

                  progressPerTick = BlockUtils.breakSpeed(
                     BlockUtils.getBlock(pos),
                     mc.field_71439_g.field_71071_by.func_70301_a(sentSlot == -1 ? mc.field_71439_g.field_71071_by.field_70461_c : sentSlot),
                     ignoreSlow.isToggled()
                  );
                  double d = breakSpeed.getInput();
                  if (d != 1.0 && (progress = progress + progressPerTick) < (d = 1.0 - (2.0 - d))) {
                     progress = (float)d;
                  }

                  if (progress >= 1.0F) {
                     BlockBreaker.stop(target);
                     if (e != null && groundSpoof.isToggled() && !e.onGround) {
                        e.onGround = true;
                     }

                     waitTicks = 2L;
                     counter = 2L;
                     return;
                  }

                  if (!started && sendAnimations.isToggled() && !PacketUtils.sentSwing) {
                     BlockBreaker.swing();
                  }

                  mc.field_71441_e.func_175715_c(mc.field_71439_g.func_145782_y(), target, (int)(progress * 10.0F) - 1);
                  return;
               }

               if (mode == BedAuraModule.Mode.Instant) {
                  if (rotateTick == 0) {
                     rotateTick = 1;
                     swapToTool(target);
                     quickBreak(target, quickBreakTicks);
                  } else {
                     clear();
                  }

                  return;
               }

               if (mode == BedAuraModule.Mode.Swap) {
                  if (BlockUtils.is(pos, Blocks.field_150324_C)) {
                     if (++counter % 10L == 0L) {
                        target = null;
                        counter = 0L;
                     }
                  } else {
                     int n = ItemUtils.bestToolSlot(BlockUtils.getBlock(pos));
                     Block block = BlockUtils.getBlock(pos);
                     ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(n == -1 ? PlayerUtils.currentSlot() : n);
                     double d = 1.0 - (2.0 - breakSpeed.getInput());
                     double cap = (1.0 - d) / 2.0 - 0.01;
                     progressPerTick = (float)Math.min(BlockUtils.breakSpeed(block, itemStack, ignoreSlow.isToggled()), cap);
                     float vanilla = (float)Math.min(BlockUtils.breakSpeed(block, itemStack, false), cap);
                     float slowed = slowFor(block, progressPerTick);
                     if (progressPerTick == slowed) {
                        if (progress < d) {
                           if (progress == 0.0F) {
                              vanillaProgress = 0.0F;
                           }

                           progress = (float)d;
                        }
                     } else {
                        progressPerTick = slowed;
                     }

                     if (progress < 1.0F && progress + progressPerTick >= 1.0F) {
                        if (n != -1 && n != PlayerUtils.currentSlot()) {
                           swapBack = PlayerUtils.currentSlot();
                           sendSlot(n);
                        }

                        rotateTick = 1;
                     } else if (e != null && groundSpoof.isToggled() && !e.onGround && rotateTick == 3) {
                        e.onGround = true;
                     } else if (vanillaProgress >= 1.1F && mc.field_71439_g.field_70122_E && BlockBreaker.lastAction == Action.STOP_DESTROY_BLOCK) {
                        clear();
                        swapBackNow();
                        return;
                     }

                     progress = progress + progressPerTick;
                     vanillaProgress += vanilla;
                     if (sendAnimations.isToggled() && !PacketUtils.sentSwing && BlockBreaker.lastAction == Action.START_DESTROY_BLOCK && rotateTick != 5) {
                        BlockBreaker.swing();
                     }
                  }

                  return;
               }
            } else {
               swapBackNow();
               if (progress != 0.0F && BlockBreaker.lastAction == Action.START_DESTROY_BLOCK) {
                  BlockBreaker.abort(target);
               }

               clear();
            }
         }

         if (++rateCounter % rateTicks == 0L && target == null) {
            for (int y = radius; y >= -radius; y--) {
               for (int x = -radius; x <= radius; x++) {
                  for (int z = -radius; z <= radius; z++) {
                     if (mc.field_71441_e == null) {
                        return;
                     }

                     BlockPos p = new BlockPos(mc.field_71439_g.field_70165_t + x, mc.field_71439_g.field_70163_u + y, mc.field_71439_g.field_70161_v + z);
                     IBlockState state = BlockUtils.getState(p);
                     BlockPos[] halves;
                     if (state.func_177230_c() == Blocks.field_150324_C
                        && state.func_177229_b(BlockBed.field_176472_a) == EnumPartType.FOOT
                        && !BedWarsModule.isOwnBed(p)
                        && (
                           PlayerUtils.canReach(
                                 (halves = new BlockPos[]{p, p.func_177972_a((EnumFacing)state.func_177229_b(BlockBed.field_176387_N))})[0], range
                              )
                              || PlayerUtils.canReach(halves[1], range)
                        )) {
                        float f = (float)fov.getInput();
                        if (f == 360.0F || PlayerUtils.inFov(f, halves[0]) || PlayerUtils.inFov(f, halves[1])) {
                           if (onlyWhileVisible.isToggled()) {
                              BlockPos visible = null;
                              if (BlockUtils.isVisible(halves[0])) {
                                 visible = halves[0];
                              }

                              if (BlockUtils.isVisible(halves[1])) {
                                 visible = visible == null ? halves[1] : PlayerUtils.closer(halves[0], halves[1]);
                              }

                              if (visible != null) {
                                 setTarget(visible);
                              }

                              return;
                           }

                           double key = Hypixel.positionHash(halves[0].func_177958_n(), halves[0].func_177956_o(), halves[0].func_177952_p())
                              * Hypixel.positionHash(halves[1].func_177958_n(), halves[1].func_177956_o(), halves[1].func_177952_p());
                           BlockPos half = chosen.get(key);
                           if (half == null || !PlayerUtils.canReach(half, range)) {
                              half = PlayerUtils.closer(halves[0], halves[1]);
                              chosen.put(key, half);
                           }

                           if (breakNearBlock.isToggled() && nearBlock == null) {
                              if (!open(halves[0]) && !open(halves[1])) {
                                 nearBed = half;
                                 nearBlock = BlockUtils.fastestAround(halves, range);
                                 setTarget(nearBlock);
                              } else {
                                 setTarget(half);
                              }

                              return;
                           }

                           setTarget(half);
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void quickBreak(BlockPos pos, int ticks) {
      BlockBreaker.start(pos);
      quickBlock = pos;
      quickTicks = ticks;
      quickTotal = ticks;
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      run(e);
   }

   private static void run(MotionEvent e) {
      Minecraft mc = mc();
      if (!PlayerUtils.isAdventure() && Hypixel.state != Hypixel.State.BRIDGE_PRACTICE) {
         if (Overlay.screenOpen()
            || ScaffoldModule.active
            || AutoLadderModule.target != null
            || AutoBlockinModule.active
            || prioritizeKillAura.isToggled() && KillAuraModule.target != null) {
            if (target != null) {
               if (progress != 0.0F) {
                  BlockBreaker.abort(target);
               }

               clear();
            }
         } else {
            if (quickBlock != null) {
               if (!mc.field_71439_g.field_71075_bZ.field_75098_d) {
                  if (quickTicks > 0) {
                     quickTicks--;
                     if (sendAnimations.isToggled()) {
                        BlockBreaker.swing();
                     }

                     if (mode == BedAuraModule.Mode.Swap && quickTicks == 1) {
                        rotateTick = 6;
                     }
                  } else {
                     BlockBreaker.stop(quickBlock);
                     quickBlock = null;
                     if (e != null && groundSpoof.isToggled() && !e.onGround) {
                        e.onGround = true;
                     }

                     if (mode == BedAuraModule.Mode.Swap) {
                        rotateTick = -1;
                     } else {
                        waitTicks = 2L;
                     }
                  }

                  return;
               }

               quickBlock = null;
            }

            tick(e);
            swapTicks();
         }
      }
   }

   @Override
   public void onPreUpdate() {
      if (mc().field_71439_g.func_70115_ae()) {
         run(null);
      }
   }

   @Override
   public void afterDisable() {
      if (target != null) {
         swapBackNow();
         if (BlockBreaker.lastAction == Action.START_DESTROY_BLOCK) {
            BlockBreaker.abort(target);
         }
      }

      target = null;
      targetIsBed = false;
      BlockBreaker.lastAction = null;
      swapBack = -1;
   }

   private static void swapBackNow() {
      if (swapBack != -1) {
         sendSlot(swapBack);
         swapBack = -1;
      }
   }

   private static void sendSlot(int n) {
      if (sentSlot != n) {
         sentSlot = n;
         PacketUtils.send(new C09PacketHeldItemChange(sentSlot));
         ItemStack itemStack;
         if (mode == BedAuraModule.Mode.Swap
            && PlayerUtils.isBlocking()
            && ModuleManager.enabled("KillAura") != null
            && !KillAuraModule.autoBlock.packet
            && (itemStack = mc().field_71439_g.field_71071_by.func_70301_a(n)) != null
            && itemStack.func_77973_b() instanceof ItemSword) {
            KillAuraModule.setBlocking(true, true);
         }
      }
   }

   @Override
   public void guiUpdate() {
      if (range != rangeSetting.getInput()) {
         range = rangeSetting.getInput();
         radius = (int)(Math.ceil(range) + 2.0);
      }

      if (rateSeconds != rate.getInput()) {
         rateSeconds = rate.getInput();
         rateTicks = (long)(rateSeconds * 20.0);
      }

      if (nearBlock != null && !breakNearBlock.isToggled()) {
         nearBlock = null;
      }

      if (mode.ordinal() != (int)breakModeSetting.getInput()) {
         if (this.isEnabled()) {
            this.onDisable();
         }

         mode = BedAuraModule.Mode.values()[(int)breakModeSetting.getInput()];
      }

      quickBreakTicks = maximizeSpeed.isToggled() ? 2 : 4;
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc().field_71439_g) {
         chosen.clear();
         clear();
      }
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      switch (mode) {
         case Legit:
            if (counter <= 2L) {
               if (nearBlock != null) {
                  return RotationUtils.toBlockFixed(nearBlock, null, yaw, pitch);
               }

               if (target != null) {
                  return RotationUtils.toBlockFixed(target, null, yaw, pitch);
               }
            }
            break;
         case Instant:
            if (rotateTick != -1) {
               if (rotateTick == 0) {
                  if (target != null) {
                     return RotationUtils.toBlockFixed(target, null, yaw, pitch);
                  }
               } else if (rotateTick == 1 && quickBlock != null) {
                  return RotationUtils.toBlockFixed(quickBlock, null, yaw, pitch);
               }

               rotateTick = -1;
            }
            break;
         case Swap:
            if (rotateTick != -1) {
               rotateTick += 2;
               return target == null ? null : RotationUtils.toBlockFixed(target, null, yaw, pitch);
            }
      }

      return null;
   }

   @Override
   public void onDisable() {
      counter = 0L;
      waitTicks = 0L;
      rateCounter = 0L;
      quickBlock = null;
      nearBed = null;
      nearBlock = null;
      rotateTick = -1;
      sentSlot = -1;
      quickTotal = 0;
      quickTicks = 0;
      vanillaProgress = 0.0F;
      progress = 0.0F;
      skipVerification = false;
      BlockBreaker.sending = false;
      chosen.clear();
   }

   public static boolean allowsKillAura(boolean attack) {
      if (ModuleManager.enabled("BedAura") != null) {
         if (prioritizeKillAura.isToggled() && KillAuraModule.target != null) {
            return true;
         }

         if (attack) {
            return allowKillAura.isToggled() || target == null && nearBlock == null;
         }

         if (allowKillAura.isToggled()) {
            if (mode == BedAuraModule.Mode.Swap && (rotateTick != -1 || progress > 0.0F && progress + progressPerTick >= 1.0F)) {
               if (KillAuraModule.stopBlocking(true)) {
                  waitTicks = 2L;
               }

               return false;
            }
         } else if (target != null || nearBlock != null) {
            if (KillAuraModule.stopBlocking(false) && mode != BedAuraModule.Mode.Swap) {
               waitTicks = 2L;
            }

            return false;
         }
      }

      return true;
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (!(packet instanceof C07PacketPlayerDigging)) {
         return true;
      }

      C07PacketPlayerDigging p = (C07PacketPlayerDigging)packet;
      return target == null || BlockBreaker.sending || p.func_180762_c() == Action.RELEASE_USE_ITEM;
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      return !(packet instanceof S12PacketEntityVelocity) && !(packet instanceof S27PacketExplosion) ? true : !cancelKnockback.isToggled() || target == null;
   }

   private static void setTarget(BlockPos pos) {
      target = pos;
      targetIsBed = BlockUtils.getBlock(pos) == Blocks.field_150324_C;
      switch (mode) {
         case Instant:
            rotateTick = 0;
            break;
         case Swap:
            rotateTick = 0;
      }
   }

   public enum Mode {
      Legit,
      Instant,
      Swap;
   }
}
