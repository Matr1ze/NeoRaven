package xyz.daikirai.module.minigames;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockDaylightDetector;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockEndPortalFrame;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockHay;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.BlockQuartz;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockTripWireHook;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.BlockDoor.EnumDoorHalf;
import net.minecraft.block.BlockLever.EnumOrientation;
import net.minecraft.block.BlockLog.EnumAxis;
import net.minecraft.block.BlockQuartz.EnumType;
import net.minecraft.block.BlockSlab.EnumBlockHalf;
import net.minecraft.block.BlockStairs.EnumHalf;
import net.minecraft.block.BlockTrapDoor.DoorHalf;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.event.HoverEvent;
import net.minecraft.event.HoverEvent.Action;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemDoor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.EnumFacing.Axis;
import net.minecraft.util.EnumFacing.Plane;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.InfoHud;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Strings;
import xyz.daikirai.util.Theme;

public class SpeedBuildersModule extends Module {
   public static SliderSetting activation;
   public static SliderSetting autoPlaceSetting;
   public static SliderSetting placeDelay;
   public static SliderSetting autoSwapSetting;
   public static SliderSetting renderBlocksSetting;
   public static SliderSetting showStatsSetting;
   public static ButtonSetting infoHud;
   public static ButtonSetting saveStats;
   public static ButtonSetting showTime;
   public static ButtonSetting strictPlacements;
   private static SpeedBuildersModule.AutoPlace autoPlace = SpeedBuildersModule.AutoPlace.Disabled;
   private static SpeedBuildersModule.AutoSwap autoSwap = SpeedBuildersModule.AutoSwap.Disabled;
   private static SpeedBuildersModule.RenderBlocks renderBlocks = SpeedBuildersModule.RenderBlocks.Holding;
   private static SpeedBuildersModule.ShowStats showStats = SpeedBuildersModule.ShowStats.Chat;
   private static int ticks;
   private static int state;
   private static int lastState;
   private static int judgedAt;
   private static BlockPos center;
   private static Map<BlockPos, IBlockState> build;
   private static List<BlockPos> waiting;
   private static String status;
   private static String theme;
   private static String themeKey;
   private static int timeTicks;
   private static ItemStack lastItem;
   private static Map<BlockPos, Integer> highlights;
   private static Map<IBlockState, Integer> missing;
   private static boolean auto;
   private static int lastPlaceTick;
   private static int placeWait;
   private static boolean halfTick = true;
   private static int totalBlocks;
   private static int blocksLeft;
   private static final Map<String, Double> bestTimes = new HashMap<>();
   private static final File FILE = new File(ClientConfig.DIR, "speedbuilders.txt");
   private static final HudTransition TIMER_TRANSITION = new HudTransition();
   private static String timerText = "";

   public SpeedBuildersModule(int key) {
      super("Speed Builders", Category.minigames, key);
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      activation = (SliderSetting)ModuleManager.setting(this, "Activation");
      autoPlaceSetting = (SliderSetting)ModuleManager.setting(this, "Auto place");
      placeDelay = (SliderSetting)ModuleManager.setting(this, "Place delay");
      autoSwapSetting = (SliderSetting)ModuleManager.setting(this, "Auto swap");
      renderBlocksSetting = (SliderSetting)ModuleManager.setting(this, "Render blocks");
      showStatsSetting = (SliderSetting)ModuleManager.setting(this, "Show stats");
      infoHud = (ButtonSetting)ModuleManager.setting(this, "Info HUD");
      saveStats = (ButtonSetting)ModuleManager.setting(this, "Save stats");
      showTime = (ButtonSetting)ModuleManager.setting(this, "Show time");
      strictPlacements = (ButtonSetting)ModuleManager.setting(this, "Strict placements");
   }

   private static int facingCase(EnumFacing f) {
      switch (f) {
         case DOWN:
            return 6;
         case UP:
            return 5;
         case NORTH:
            return 1;
         case SOUTH:
            return 2;
         case WEST:
            return 3;
         default:
            return 4;
      }
   }

   private static void findCenter() {
      Minecraft mc = mc();

      for (int i = -5; i <= 5; i++) {
         label37:
         for (int j = -5; j <= 5; j++) {
            BlockPos pos = new BlockPos(mc.field_71439_g.field_70165_t + i, 71.0, mc.field_71439_g.field_70161_v + j);
            IBlockState s = mc.field_71441_e.func_180495_p(pos);
            if (s.func_177230_c() == Blocks.field_150371_ca && s.func_177230_c().func_176201_c(s) == 1) {
               for (EnumFacing f : EnumFacing.field_176754_o) {
                  if (BlockUtils.getBlock(pos.func_177972_a(f)) != Blocks.field_150349_c) {
                     continue label37;
                  }
               }

               center = pos;
               return;
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (state == 4 && renderBlocks != SpeedBuildersModule.RenderBlocks.Disabled && highlights != null && Chat.inWorld()) {
         for (Entry<BlockPos, Integer> entry : highlights.entrySet()) {
            this.renderBlock(entry.getKey(), entry.getValue());
         }
      }
   }

   private static int pickSlot(ItemStack held, List<Entry<IBlockState, Integer>> sorted) {
      Minecraft mc = mc();
      if (sorted.isEmpty() && held == null) {
         for (int i = 0; i < 9; i++) {
            if (mc.field_71439_g.field_71071_by.func_70301_a(i) != null) {
               return i;
            }
         }

         return -1;
      } else {
         if (autoSwap == SpeedBuildersModule.AutoSwap.Hover && mc.field_71476_x != null && mc.field_71476_x.field_72313_a == MovingObjectType.BLOCK) {
            BlockPos pos = BlockUtils.placedPos(mc.field_71476_x);
            IBlockState expected = build != null ? build.get(pos) : null;
            if (expected != null) {
               for (int n = 0; n < 9; n++) {
                  if (matches(mc.field_71439_g.field_71071_by.func_70301_a(n), expected)) {
                     return n;
                  }
               }
            }
         }

         if (lastState == 4 && held != null) {
            for (Entry<IBlockState, Integer> entry : sorted) {
               if (matches(held, entry.getKey())) {
                  return -1;
               }
            }
         }

         if (lastItem != null && held == null) {
            for (int i = 0; i < 9; i++) {
               ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
               if (ItemUtils.sameItem(lastItem, stack) && lastItem.func_77952_i() == stack.func_77952_i()) {
                  return i;
               }
            }
         }

         for (Entry<IBlockState, Integer> entry : sorted) {
            for (int n = 0; n < 9; n++) {
               if (matches(mc.field_71439_g.field_71071_by.func_70301_a(n), entry.getKey())) {
                  return n;
               }
            }
         }

         return -1;
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc().field_71439_g) {
         this.onDisable();
      }
   }

   @Override
   public void onPreMotion(MotionEvent ev) {
      Minecraft mc = mc();

      try {
         ticks++;
         state = Hypixel.buildBattle();
         if (state == 0) {
            return;
         }

         if (state == 1 || state == 2 || state == 5) {
            if (build != null) {
               build = null;
            }

            if (waiting != null) {
               waiting = null;
            }
         }

         switch (state) {
            case 1:
               status = "Queueing";
               break;
            case 2:
               status = "Waiting";
               if (ticks % 2 == 0 && center == null) {
                  findCenter();
               }
               break;
            case 3:
               status = "Showing";
               if (ticks - judgedAt < 10 || ticks % 5 != 0) {
                  break;
               }

               if (center == null) {
                  findCenter();
                  if (center == null) {
                     break;
                  }
               }

               if (build == null) {
                  build = new HashMap<>();
               }

               List<String> lines;
               if ((lines = Hypixel.sidebar()) != null && lines.size() > 6) {
                  for (String s : lines) {
                     if (s.startsWith("Theme: ")) {
                        theme = Chat.strip(s).replace("Theme: ", "");
                     } else if (s.startsWith("Difficulty: ")) {
                        themeKey = theme + "-" + Chat.strip(s).replace("Difficulty: ", "");
                        break;
                     }
                  }
               }

               for (int i = 1; i <= 13; i++) {
                  for (int j = -3; j <= 3; j++) {
                     for (int k = -3; k <= 3; k++) {
                        BlockPos pos = new BlockPos(center.func_177958_n() + j, center.func_177956_o() + i, center.func_177952_p() + k);
                        IBlockState s = build.get(pos);
                        if (s == null || s.func_177230_c() == Blocks.field_150350_a) {
                           build.put(pos, BlockUtils.getState(pos));
                        }
                     }
                  }
               }
               break;
            case 4:
               status = "Building";
               if (lastState == 3) {
                  timeTicks = 1;
               } else if (timeTicks > 0) {
                  timeTicks++;
               }

               if (build == null) {
                  break;
               }

               if (waiting == null) {
                  waiting = new ArrayList<>();
                  lastItem = null;
               }

               highlights = new HashMap<>();
               missing = new HashMap<>();
               ItemStack held = mc.field_71439_g.func_70694_bm();

               for (Entry<BlockPos, IBlockState> entry : build.entrySet()) {
                  IBlockState current = BlockUtils.getState(entry.getKey());
                  IBlockState wanted = entry.getValue();
                  Block now = current.func_177230_c();
                  Block block = wanted.func_177230_c();
                  if (block == Blocks.field_150350_a) {
                     if (now != block) {
                        highlights.put(entry.getKey(), 3);
                     }
                  } else {
                     boolean halfOfDouble = now instanceof BlockSlab
                        && !now.func_149730_j()
                        && block instanceof BlockSlab
                        && block.func_149730_j()
                        && now == BlockUtils.singleSlab(block)
                        && now.func_176201_c(current) == block.func_176201_c(wanted);
                     if (now == Blocks.field_150350_a || halfOfDouble) {
                        boolean placeable = canPlaceAt(entry.getKey(), wanted);
                        if (placeable) {
                           missing.merge(wanted, 1, Integer::sum);
                        }

                        if (renderBlocks == SpeedBuildersModule.RenderBlocks.All) {
                           highlights.put(entry.getKey(), placeable ? 1 : 2);
                        } else if (renderBlocks == SpeedBuildersModule.RenderBlocks.Holding
                           || placeable && renderBlocks == SpeedBuildersModule.RenderBlocks.Placeable) {
                           if (held == null) {
                              highlights.put(entry.getKey(), 0);
                           } else if (matches(held, wanted)) {
                              highlights.put(entry.getKey(), placeable ? 1 : 2);
                           }
                        }
                     } else if (now != block) {
                        highlights.put(entry.getKey(), 3);
                     } else if (now.func_176201_c(current) != block.func_176201_c(wanted)
                        && block != Blocks.field_150362_t
                        && block != Blocks.field_150398_cm
                        && !(block instanceof BlockRailBase)) {
                        highlights.put(entry.getKey(), 4);
                        if (!strictPlacements.isToggled()) {
                           boolean lenient = false;
                           if (block == Blocks.field_150442_at
                              || block instanceof BlockButton
                              || block instanceof BlockDaylightDetector
                              || block == Blocks.field_150356_k) {
                              lenient = true;
                           } else if (block instanceof BlockStairs) {
                              EnumHalf h1 = (EnumHalf)current.func_177229_b(BlockStairs.field_176308_b);
                              EnumHalf h2 = (EnumHalf)wanted.func_177229_b(BlockStairs.field_176308_b);
                              EnumFacing f1;
                              EnumFacing f2;
                              if (h1 == h2
                                 && (
                                    (f1 = (EnumFacing)current.func_177229_b(BlockStairs.field_176309_a))
                                          == (f2 = (EnumFacing)wanted.func_177229_b(BlockStairs.field_176309_a))
                                       || f1 == f2.func_176746_e()
                                       || f1 == f2.func_176735_f()
                                 )) {
                                 lenient = true;
                              }
                           } else if (block instanceof BlockDoor && wanted.func_177229_b(BlockDoor.field_176523_O) == EnumDoorHalf.UPPER) {
                              lenient = true;
                           }

                           if (lenient) {
                              highlights.remove(entry.getKey());
                           }
                        }
                     }
                  }
               }

               ArrayList<Entry<IBlockState, Integer>> sorted = new ArrayList<>(missing.entrySet());
               sorted.sort(SpeedBuildersModule::compareMissing);
               if (auto) {
                  if (autoSwap != SpeedBuildersModule.AutoSwap.Disabled) {
                     int n = pickSlot(held, sorted);
                     if (n >= 0) {
                        PlayerUtils.setSlot(n, false);
                        mc.field_71439_g.field_71071_by.field_70461_c = n;
                        lastItem = held;
                        held = mc.field_71439_g.func_70694_bm();
                     } else {
                        lastItem = held;
                     }
                  }

                  if (PacketUtils.noUseOrDig() && ticks - lastPlaceTick >= placeWait && autoPlace == SpeedBuildersModule.AutoPlace.Hover) {
                     MovingObjectPosition hit = mc.field_71476_x;
                     if (mc.field_71476_x != null && hit.field_72313_a == MovingObjectType.BLOCK) {
                        BlockPos pos = BlockUtils.placedPos(hit);
                        IBlockState expected = build.get(pos);
                        boolean fullSlab = expected != null && expected.func_177230_c() instanceof BlockSlab && expected.func_177230_c().func_149730_j();
                        if (fullSlab) {
                           Chat.print("&efull slab expected");
                        }

                        if (BlockUtils.isPassable(pos) && !BlockUtils.opensOnClick(hit.func_178782_a())) {
                           IBlockState target = build.get(pos);
                           if (fullSlab) {
                              Chat.print("&7 - can place at and no interact");
                           }

                           if (target != null
                              && matches(held, target)
                              && !ItemUtils.is(held, Items.field_151131_as)
                              && !ItemUtils.is(held, Items.field_151129_at)) {
                              if (fullSlab) {
                                 Chat.print("&7 - stack target");
                              }

                              boolean canPlace = !(held.func_77973_b() instanceof ItemBlock) || BlockUtils.canPlace(hit, held);
                              if (waiting.contains(pos)) {
                                 if (canPlace) {
                                    waiting.remove(pos);
                                 }
                              } else if (!canPlace) {
                                 waiting.add(pos);
                              } else if (placesAs(target, hit, held)
                                 && mc.field_71442_b
                                    .func_178890_a(mc.field_71439_g, mc.field_71441_e, held, hit.func_178782_a(), hit.field_178784_b, hit.field_72307_f)) {
                                 if (fullSlab) {
                                    Chat.print("&7 - &aplaced");
                                 }

                                 PlayerUtils.swing(false, true);
                                 afterPlace();
                              } else if (fullSlab) {
                                 Chat.print("&7 - &cplace failed &7" + placesAs(target, hit, held));
                              }
                           } else if (fullSlab) {
                              Chat.print("&7 - &cokay &7" + matches(held, target));
                           }
                        } else if (fullSlab) {
                           Chat.print("&7 - &cbruh &7" + BlockUtils.isPassable(pos) + " " + !BlockUtils.opensOnClick(hit.func_178782_a()));
                        }
                     }
                  }
               }

               int n = 0;

               for (int i = 0; i < 9; i++) {
                  ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
                  if (stack != null) {
                     n += stack.field_77994_a;
                  }
               }

               if (lastState == 3) {
                  totalBlocks = n;
               } else {
                  blocksLeft = n;
               }
               break;
            case 5:
               status = "Judging";
               judgedAt = ticks;
         }

         lastState = state;
      } catch (Exception var16) {
      }
   }

   private static Comparable<?> axisFor(MovingObjectPosition hit, IProperty<?> prop) {
      Class<?> c = prop.func_177699_b();
      if (c == Axis.class) {
         return hit.field_178784_b.func_176740_k();
      }

      if (c != EnumAxis.class) {
         return null;
      }

      if (hit.field_178784_b == EnumFacing.UP || hit.field_178784_b == EnumFacing.DOWN) {
         return EnumAxis.Y;
      }

      EnumFacing f = mc().field_71439_g.func_174811_aO();
      switch (facingCase(f)) {
         case 1:
         case 2:
            return EnumAxis.Z;
         case 3:
         case 4:
            return EnumAxis.X;
         default:
            break;
      }

      return null;
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (state != 0 && e.button != -1) {
         int n = (int)activation.getInput();
         if (n == 0) {
            if (e.button == 2 && e.buttonstate) {
               auto = !auto;
            }
         } else if (n == 1 && e.button == 1 && (auto = e.buttonstate) && (state != 4 || missing != null && !missing.isEmpty())) {
            e.setCanceled(true);
         }
      }
   }

   private static IBlockState with(IBlockState s, IProperty prop, Object value) {
      if (prop.func_177699_b().isInstance(value)) {
         Comparable c = (Comparable)prop.func_177699_b().cast(value);
         return s.func_177226_a(prop, c);
      } else {
         return s;
      }
   }

   private static boolean canPlaceAt(BlockPos pos, IBlockState s) {
      try {
         EnumSet<EnumFacing> sides = EnumSet.allOf(EnumFacing.class);
         Block block = s.func_177230_c();
         if (block instanceof BlockSlab) {
            if (block.func_149730_j()) {
               Block there = BlockUtils.getBlock(pos);
               if (there instanceof BlockSlab && !there.func_149730_j()) {
                  return true;
               }
            } else {
               EnumBlockHalf half = (EnumBlockHalf)s.func_177229_b(BlockSlab.field_176554_a);
               sides.remove(half == EnumBlockHalf.TOP ? EnumFacing.DOWN : EnumFacing.UP);
            }
         } else if (block instanceof BlockStairs) {
            EnumHalf half = (EnumHalf)s.func_177229_b(BlockStairs.field_176308_b);
            if (strictPlacements.isToggled()) {
               sides.clear();
               sides.add(half == EnumHalf.TOP ? EnumFacing.UP : EnumFacing.DOWN);
               sides.add(s.func_177229_b(BlockStairs.field_176309_a));
            } else {
               sides.remove(half == EnumHalf.TOP ? EnumFacing.DOWN : EnumFacing.UP);
            }
         } else if (block instanceof BlockTorch) {
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockTorch.field_176596_a);
            sides.clear();
            sides.add(f.func_176734_d());
         } else if (block instanceof BlockButton) {
            if (strictPlacements.isToggled()) {
               EnumFacing f = (EnumFacing)s.func_177229_b(BlockButton.field_176585_a);
               sides.clear();
               sides.add(f.func_176734_d());
            }
         } else if (block instanceof BlockTrapDoor) {
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockTrapDoor.field_176284_a);
            sides.clear();
            sides.add(f.func_176734_d());
         } else if (block instanceof BlockRailBase) {
            sides.clear();
            sides.add(EnumFacing.DOWN);
         }

         Iterator var16 = sides.iterator();

         while (true) {
            if (!var16.hasNext()) {
               return false;
            }

            EnumFacing f = (EnumFacing)var16.next();
            BlockPos p = pos.func_177972_a(f);
            if (!BlockUtils.isReplaceable(p)) {
               IBlockState other;
               if (!(block instanceof BlockSlab)
                  || block.func_149730_j()
                  || !((other = BlockUtils.getState(p)).func_177230_c() instanceof BlockSlab)
                  || other.func_177230_c().func_149730_j()) {
                  break;
               }

               EnumBlockHalf h = (EnumBlockHalf)other.func_177229_b(BlockSlab.field_176554_a);
               EnumBlockHalf mine = (EnumBlockHalf)s.func_177229_b(BlockSlab.field_176554_a);
               if (f == EnumFacing.UP ? h == EnumBlockHalf.BOTTOM : (f == EnumFacing.DOWN ? h == EnumBlockHalf.TOP : h == mine)) {
                  break;
               }
            }
         }

         return true;
      } catch (Exception e) {
         return false;
      }
   }

   private static Comparable<?> halfFor(MovingObjectPosition hit, IProperty<?> prop) {
      float f = (float)(hit.field_72307_f.field_72448_b - hit.func_178782_a().func_177956_o());
      if (prop.func_177699_b() == EnumHalf.class) {
         if (hit.field_178784_b == EnumFacing.UP) {
            return EnumHalf.BOTTOM;
         } else if (hit.field_178784_b == EnumFacing.DOWN) {
            return EnumHalf.TOP;
         } else {
            return f > 0.57 ? EnumHalf.TOP : EnumHalf.BOTTOM;
         }
      } else if (prop.func_177699_b() == EnumBlockHalf.class) {
         if (hit.field_178784_b == EnumFacing.UP) {
            IBlockState s;
            if (BlockUtils.getBlock(hit.func_178782_a()) == Blocks.field_150404_cg
               && (s = BlockUtils.getState(BlockUtils.placedPos(hit))).func_177230_c() instanceof BlockSlab
               && !s.func_177230_c().func_149730_j()) {
               EnumBlockHalf h = (EnumBlockHalf)s.func_177229_b(BlockSlab.field_176554_a);
               return h == EnumBlockHalf.BOTTOM ? EnumBlockHalf.TOP : EnumBlockHalf.BOTTOM;
            } else {
               return f == 0.5 ? EnumBlockHalf.TOP : EnumBlockHalf.BOTTOM;
            }
         } else if (hit.field_178784_b == EnumFacing.DOWN) {
            return f == 0.5 ? EnumBlockHalf.BOTTOM : EnumBlockHalf.TOP;
         } else {
            return f > 0.5 ? EnumBlockHalf.TOP : EnumBlockHalf.BOTTOM;
         }
      } else if (prop.func_177699_b() == DoorHalf.class) {
         return f > 0.5 ? DoorHalf.TOP : DoorHalf.BOTTOM;
      } else {
         return null;
      }
   }

   private static int compareMissing(Entry<IBlockState, Integer> a, Entry<IBlockState, Integer> b) {
      boolean la = a.getKey().func_177230_c() instanceof BlockLiquid;
      boolean lb = b.getKey().func_177230_c() instanceof BlockLiquid;
      if (la && !lb) {
         return 1;
      }

      if (!la && lb) {
         return -1;
      }

      int n = Integer.compare(b.getValue(), a.getValue());
      return n != 0 ? n : a.getKey().toString().compareTo(b.getKey().toString());
   }

   private void renderBlock(BlockPos pos, int kind) {
      Minecraft mc = mc();
      IBlockState s;
      if (build != null && (s = build.get(pos)) != null) {
         Block block = s.func_177230_c();
         double d = pos.func_177958_n() - mc.func_175598_ae().field_78730_l;
         double d2 = pos.func_177956_o() - mc.func_175598_ae().field_78731_m;
         double d3 = pos.func_177952_p() - mc.func_175598_ae().field_78728_n;
         AxisAlignedBB bb;
         if (block instanceof BlockStairs) {
            double d4 = 0.5;
            double d5 = 1.0 - d4;
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockStairs.field_176309_a);
            boolean bottom = s.func_177229_b(BlockStairs.field_176308_b) == EnumHalf.BOTTOM;
            switch (facingCase(f)) {
               case 1:
                  bb = bottom ? new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 0.5, d3 + d4) : new AxisAlignedBB(d, d2 + 0.5, d3, d + 1.0, d2 + 1.0, d3 + d4);
                  break;
               case 2:
                  bb = bottom
                     ? new AxisAlignedBB(d, d2, d3 + d5, d + 1.0, d2 + 0.5, d3 + 1.0)
                     : new AxisAlignedBB(d, d2 + 0.5, d3 + d5, d + 1.0, d2 + 1.0, d3 + 1.0);
                  break;
               case 3:
                  bb = bottom ? new AxisAlignedBB(d, d2, d3, d + d4, d2 + 0.5, d3 + 1.0) : new AxisAlignedBB(d, d2 + 0.5, d3, d + d4, d2 + 1.0, d3 + 1.0);
                  break;
               case 4:
                  bb = bottom
                     ? new AxisAlignedBB(d + d5, d2, d3, d + 1.0, d2 + 0.5, d3 + 1.0)
                     : new AxisAlignedBB(d + d5, d2 + 0.5, d3, d + 1.0, d2 + 1.0, d3 + 1.0);
                  break;
               default:
                  bb = new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0);
            }
         } else if (block instanceof BlockSlab) {
            bb = block.func_149730_j()
               ? new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0)
               : (
                  s.func_177229_b(BlockSlab.field_176554_a) == EnumBlockHalf.BOTTOM
                     ? new AxisAlignedBB(
                        d + block.func_149704_x(), d2, d3 + block.func_149706_B(), d + block.func_149753_y(), d2 + 0.5, d3 + block.func_149693_C()
                     )
                     : new AxisAlignedBB(
                        d + block.func_149704_x(), d2 + 0.5, d3 + block.func_149706_B(), d + block.func_149753_y(), d2 + 1.0, d3 + block.func_149693_C()
                     )
               );
         } else if (block instanceof BlockButton) {
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockButton.field_176585_a);
            boolean powered = (Boolean)s.func_177229_b(BlockButton.field_176584_b);
            float t = (powered ? 1 : 2) / 16.0F;
            switch (facingCase(f)) {
               case 1:
                  bb = new AxisAlignedBB(d + 0.3125, d2 + 0.375, d3 + 1.0 - t, d + 0.6875, d2 + 0.625, d3 + 1.0);
                  break;
               case 2:
                  bb = new AxisAlignedBB(d + 0.3125, d2 + 0.375, d3, d + 0.6875, d2 + 0.625, d3 + t);
                  break;
               case 3:
                  bb = new AxisAlignedBB(d + 1.0 - t, d2 + 0.375, d3 + 0.3125, d + 1.0, d2 + 0.625, d3 + 0.6875);
                  break;
               case 4:
                  bb = new AxisAlignedBB(d, d2 + 0.375, d3 + 0.3125, d + t, d2 + 0.625, d3 + 0.6875);
                  break;
               case 5:
                  bb = new AxisAlignedBB(d + 0.3125, d2, d3 + 0.375, d + 0.6875, d2 + t, d3 + 0.625);
                  break;
               default:
                  bb = new AxisAlignedBB(d + 0.3125, d2 + 1.0 - t, d3 + 0.375, d + 0.6875, d2 + 1.0, d3 + 0.625);
            }
         } else if (block instanceof BlockTrapDoor) {
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockTrapDoor.field_176284_a);
            boolean open = (Boolean)s.func_177229_b(BlockTrapDoor.field_176283_b);
            DoorHalf half = (DoorHalf)s.func_177229_b(BlockTrapDoor.field_176285_M);
            double x1 = d;
            double y1 = d2;
            double z1 = d3;
            double x2 = d + 1.0;
            double y2 = d2 + 1.0;
            double z2 = d3 + 1.0;
            double thick = 0.1875;
            double t = open ? thick : 0.5;
            switch (facingCase(f)) {
               case 1:
                  z1 = d3 + 1.0 - t;
                  z2 = d3 + 1.0;
                  break;
               case 2:
                  z1 = d3;
                  z2 = d3 + t;
                  break;
               case 3:
                  x1 = d + 1.0 - t;
                  x2 = d + 1.0;
                  break;
               case 4:
                  x1 = d;
                  x2 = d + t;
            }

            if (half == DoorHalf.BOTTOM) {
               y2 = open ? d2 + 0.5 : d2 + thick;
            } else {
               y1 = open ? d2 + 0.5 : d2 + 1.0 - thick;
            }

            bb = new AxisAlignedBB(x1, y1, z1, x2, y2, z2);
         } else if (block instanceof BlockFenceGate) {
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockFenceGate.field_176387_N);
            double x1 = d;
            double y1 = d2 + 0.3125;
            double z1 = d3;
            double x2 = d + 1.0;
            double y2 = d2 + 1.0;
            double z2 = d3 + 1.0;
            double w = 0.4375;
            switch (facingCase(f)) {
               case 1:
               case 2:
                  z1 = d3 + w;
                  z2 = d3 + 1.0 - w;
                  break;
               case 3:
               case 4:
                  x1 = d + w;
                  x2 = d + 1.0 - w;
            }

            bb = new AxisAlignedBB(x1, y1, z1, x2, y2, z2);
         } else if (block instanceof BlockFence) {
            double w = 0.125;
            bb = new AxisAlignedBB(d + 0.5 - w, d2, d3 + 0.5 - w, d + 0.5 + w, d2 + 1.0, d3 + 0.5 + w);
         } else if (block == Blocks.field_150442_at) {
            EnumOrientation o = (EnumOrientation)s.func_177229_b(BlockLever.field_176360_a);
            double a = 0.1875;
            double b = 1.0 - a;
            double c = 0.3125;
            double e = 0.6875;
            double g = 0.25;
            double h = 0.75;
            bb = o == EnumOrientation.UP_Z
               ? new AxisAlignedBB(d + c, d2, d3 + g, d + e, d2 + a, d3 + h)
               : (
                  o == EnumOrientation.UP_X
                     ? new AxisAlignedBB(d + g, d2, d3 + c, d + h, d2 + a, d3 + e)
                     : (
                        o == EnumOrientation.DOWN_Z
                           ? new AxisAlignedBB(d + c, d2 + b, d3 + g, d + e, d2 + 1.0, d3 + h)
                           : (
                              o == EnumOrientation.DOWN_X
                                 ? new AxisAlignedBB(d + g, d2 + b, d3 + c, d + h, d2 + 1.0, d3 + e)
                                 : (
                                    o == EnumOrientation.NORTH
                                       ? new AxisAlignedBB(d + c, d2 + g, d3 + (1.0 - a), d + e, d2 + h, d3 + 1.0)
                                       : (
                                          o == EnumOrientation.SOUTH
                                             ? new AxisAlignedBB(d + c, d2 + g, d3, d + e, d2 + h, d3 + a)
                                             : (
                                                o == EnumOrientation.EAST
                                                   ? new AxisAlignedBB(d, d2 + g, d3 + c, d + a, d2 + h, d3 + e)
                                                   : (
                                                      o == EnumOrientation.WEST
                                                         ? new AxisAlignedBB(d + (1.0 - a), d2 + g, d3 + c, d + 1.0, d2 + h, d3 + e)
                                                         : new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0)
                                                   )
                                             )
                                       )
                                 )
                           )
                     )
               );
         } else if (block instanceof BlockTripWireHook) {
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockTripWireHook.field_176264_a);
            bb = f == EnumFacing.EAST
               ? new AxisAlignedBB(d, d2 + 0.064, d3 + 0.375, d + 0.124, d2 + 0.56125, d3 + 0.625)
               : (
                  f == EnumFacing.WEST
                     ? new AxisAlignedBB(d + 0.876, d2 + 0.064, d3 + 0.375, d + 1.0, d2 + 0.56125, d3 + 0.625)
                     : (
                        f == EnumFacing.SOUTH
                           ? new AxisAlignedBB(d + 0.375, d2 + 0.064, d3, d + 0.625, d2 + 0.56125, d3 + 0.124)
                           : (
                              f == EnumFacing.NORTH
                                 ? new AxisAlignedBB(d + 0.375, d2 + 0.064, d3 + 0.876, d + 0.625, d2 + 0.56125, d3 + 1.0)
                                 : new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0)
                           )
                     )
               );
         } else if (block instanceof BlockDoor) {
            double t = 0.1875;
            EnumFacing f = (EnumFacing)s.func_177229_b(BlockDoor.field_176520_a);
            boolean open = (Boolean)s.func_177229_b(BlockDoor.field_176519_b);
            bb = f == EnumFacing.NORTH
               ? (open ? new AxisAlignedBB(d, d2, d3, d + t, d2 + 1.0, d3 + 1.0) : new AxisAlignedBB(d, d2, d3 + 1.0 - t, d + 1.0, d2 + 1.0, d3 + 1.0))
               : (
                  f == EnumFacing.SOUTH
                     ? (open ? new AxisAlignedBB(d + 1.0 - t, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0) : new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + t))
                     : (
                        f == EnumFacing.EAST
                           ? (open ? new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + t) : new AxisAlignedBB(d, d2, d3, d + t, d2 + 1.0, d3 + 1.0))
                           : (
                              f == EnumFacing.WEST
                                 ? (
                                    open
                                       ? new AxisAlignedBB(d, d2, d3 + 1.0 - t, d + 1.0, d2 + 1.0, d3 + 1.0)
                                       : new AxisAlignedBB(d + 1.0 - t, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0)
                                 )
                                 : new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0)
                           )
                     )
               );
         } else if (block != Blocks.field_150407_cf && !(block instanceof BlockLog)) {
            if (block == Blocks.field_150468_ap) {
               EnumFacing f = (EnumFacing)s.func_177229_b(BlockLadder.field_176382_a);
               double t = 0.125;
               switch (facingCase(f)) {
                  case 1:
                     bb = new AxisAlignedBB(d, d2, d3 + 1.0 - t, d + 1.0, d2 + 1.0, d3 + 1.0);
                     break;
                  case 2:
                     bb = new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + t);
                     break;
                  case 3:
                     bb = new AxisAlignedBB(d + 1.0 - t, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0);
                     break;
                  default:
                     bb = new AxisAlignedBB(d, d2, d3, d + t, d2 + 1.0, d3 + 1.0);
               }
            } else if (block == Blocks.field_150444_as) {
               EnumFacing f = (EnumFacing)s.func_177229_b(BlockWallSign.field_176412_a);
               double t = 0.125;
               double y1 = d2 + 0.25;
               double y2 = d2 + 0.8;
               switch (facingCase(f)) {
                  case 1:
                     bb = new AxisAlignedBB(d, y1, d3 + 1.0 - t, d + 1.0, y2, d3 + 1.0);
                     break;
                  case 2:
                     bb = new AxisAlignedBB(d, y1, d3, d + 1.0, y2, d3 + t);
                     break;
                  case 3:
                     bb = new AxisAlignedBB(d + 1.0 - t, y1, d3, d + 1.0, y2, d3 + 1.0);
                     break;
                  default:
                     bb = new AxisAlignedBB(d, y1, d3, d + t, y2, d3 + 1.0);
               }
            } else if (block == Blocks.field_150378_br) {
               EnumFacing f = (EnumFacing)s.func_177229_b(BlockEndPortalFrame.field_176508_a);
               double w = 0.25;
               double h = 0.8125;
               switch (facingCase(f)) {
                  case 1:
                  case 2:
                     bb = new AxisAlignedBB(d + 0.5 - w, d2 + 0.5 - w, d3, d + 0.5 + w, d2 + h, d3 + 1.0);
                     break;
                  default:
                     bb = new AxisAlignedBB(d, d2, d3 + 0.5 - w, d + 1.0, d2 + h, d3 + 0.5 + w);
               }
            } else {
               bb = block instanceof BlockPane
                  ? new AxisAlignedBB(d, d2, d3, d + 1.0, d2 + 1.0, d3 + 1.0)
                  : new AxisAlignedBB(
                     d + block.func_149704_x(),
                     d2 + block.func_149665_z(),
                     d3 + block.func_149706_B(),
                     d + block.func_149753_y(),
                     d2 + block.func_149669_A(),
                     d3 + block.func_149693_C()
                  );
            }
         } else {
            String axis = block == Blocks.field_150407_cf
               ? ((Axis)s.func_177229_b(BlockHay.field_176298_M)).name()
               : ((EnumAxis)s.func_177229_b(BlockLog.field_176299_a)).name();
            double w = 0.25;
            switch (axis) {
               case "X":
                  bb = new AxisAlignedBB(d, d2 + 0.5 - w, d3 + 0.5 - w, d + 1.0, d2 + 0.5 + w, d3 + 0.5 + w);
                  break;
               case "Y":
                  bb = new AxisAlignedBB(d + 0.5 - w, d2, d3 + 0.5 - w, d + 0.5 + w, d2 + 1.0, d3 + 0.5 + w);
                  break;
               default:
                  bb = new AxisAlignedBB(d + 0.5 - w, d2 + 0.5 - w, d3, d + 0.5 + w, d2 + 0.5 + w, d3 + 1.0);
            }
         }

         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         GL11.glLineWidth(2.0F);
         GL11.glDisable(3553);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         int color;
         float alpha;
         if (kind == 0) {
            color = Theme.GOLD.getRGB(0.0);
            alpha = 0.23F;
         } else if (kind == 1) {
            color = Theme.VINE.first.getRGB();
            alpha = 0.28F;
         } else if (kind == 2) {
            color = Theme.VINE.second.getRGB();
            alpha = 0.23F;
         } else if (kind == 3) {
            color = Color.red.getRGB();
            alpha = 0.36F;
         } else {
            color = Color.orange.getRGB();
            alpha = 0.36F;
         }

         float r = (color >> 16 & 0xFF) / 255.0F;
         float g = (color >> 8 & 0xFF) / 255.0F;
         float b = (color & 0xFF) / 255.0F;
         Render3D.filledBox(bb, r, g, b, alpha);
         GL11.glEnable(3553);
         GL11.glEnable(2929);
         GL11.glDepthMask(true);
         GlStateManager.func_179084_k();
      }
   }

   @Override
   public void guiUpdate() {
      autoPlace = SpeedBuildersModule.AutoPlace.values()[(int)autoPlaceSetting.getInput()];
      autoSwap = SpeedBuildersModule.AutoSwap.values()[(int)autoSwapSetting.getInput()];
      renderBlocks = SpeedBuildersModule.RenderBlocks.values()[(int)renderBlocksSetting.getInput()];
      showStats = SpeedBuildersModule.ShowStats.values()[(int)showStatsSetting.getInput()];
      if (activation.getInput() == 1.0) {
         auto = false;
      }
   }

   public static void render() {
      if (Overlay.canRender()) {
         renderTimer();
      }

      if (state != 0) {
         if (infoHud.isToggled()) {
            InfoHud.add("&6Speed Builders");
            InfoHud.add("&7Status: &b" + status);
            if (state >= 3) {
               if (themeKey != null) {
                  Double d = bestTimes.get(themeKey);
                  InfoHud.add("&7Theme: &b" + theme + (d != null ? " &7~ &b" + SliderSetting.formatNumber(d) + "s" : ""));
               }

               if (state >= 4) {
                  InfoHud.add(
                     "&7Progress: &b"
                        + (totalBlocks - blocksLeft)
                        + "&7/&b"
                        + totalBlocks
                        + " "
                        + SliderSetting.formatNumber(Strings.round((double)(totalBlocks - blocksLeft) / totalBlocks * 100.0, 0))
                        + "%"
                  );
               }
            }

            if (autoPlace != SpeedBuildersModule.AutoPlace.Disabled || autoSwap != SpeedBuildersModule.AutoSwap.Disabled) {
               InfoHud.add("&7Auto: " + (auto ? "&aENABLED" : "&cDISABLED"));
            }
         }
      }
   }

   private static void renderTimer() {
      boolean show = state != 0 && showTime != null && showTime.isToggled() && state == 4 && timeTicks > 0;
      if (show) {
         timerText = "§b" + Strings.round(Math.abs(timeTicks) / 20.0, 1) + "s";
      }

      TIMER_TRANSITION.render(show, () -> {
         int x = RenderUtils.scaledWidth / 2 - mc.field_71466_p.func_78256_a(timerText) / 2;
         int y = RenderUtils.scaledHeight / 2 + 12;
         UI.drawHudLabelBackdrop(mc.field_71466_p, timerText, x, y, 255);
         mc.field_71466_p.func_175065_a(timerText, x, y, -1, true);
      });
   }

   @Override
   public void onChat(ClientChatReceivedEvent e, String s) {
      if (state == 4 && s.startsWith(PlayerUtils.username())) {
         timeTicks = -timeTicks;
         Module longJump = ModuleManager.get("Long Jump");

         double d;
         try {
            d = Double.parseDouble(s.split(" ")[6].replace("s!", ""));
         } catch (Exception ex) {
            Chat.moduleMessage(longJump, "&cError parsing time!");
            return;
         }

         if (themeKey == null) {
            Chat.moduleMessage(longJump, "&cError parsing theme!");
            return;
         }

         Double best = bestTimes.get(themeKey);
         if (saveStats.isToggled() && (best == null || d < best)) {
            bestTimes.put(themeKey, d);
            saveTimes();
         }

         if (showStats != SpeedBuildersModule.ShowStats.Disabled) {
            e.setCanceled(true);
            String line;
            if (best == null) {
               line = "&7first attempt: &b" + SliderSetting.formatNumber(d) + "s";
            } else {
               line = "&7best: &b"
                  + SliderSetting.formatNumber(best)
                  + "s &7("
                  + (
                     d < best
                        ? "&a-" + SliderSetting.formatNumber(Strings.round(best - d, 1)) + "s &6PB&7)"
                        : "&c+" + SliderSetting.formatNumber(Strings.round(d - best, 1)) + "s&7)"
                  );
            }

            String blocks = "&7blocks: &b" + totalBlocks + " &7~ &b" + SliderSetting.formatNumber(Strings.round(totalBlocks / d, 1)) + " &7bps";
            if (showStats == SpeedBuildersModule.ShowStats.Chat) {
               Chat.raw(e.message.func_150254_d());
               Chat.print(line);
               Chat.print(blocks);
            } else if (showStats == SpeedBuildersModule.ShowStats.Hover) {
               ChatStyle style = new ChatStyle();
               style.func_150209_a(
                  new HoverEvent(
                     Action.SHOW_TEXT, new ChatComponentText(Chat.color("&7theme: &b" + theme) + "\n" + Chat.color(line) + "\n" + Chat.color(blocks))
                  )
               );
               mc().field_71439_g.func_145747_a(e.message.func_150255_a(style));
            }
         }
      }
   }

   private static boolean placesAs(IBlockState wanted, MovingObjectPosition hit, ItemStack held) {
      Minecraft mc = mc();
      Block block = wanted.func_177230_c();
      if (block != Blocks.field_150398_cm && !(block instanceof BlockRailBase)) {
         if (strictPlacements.isToggled() || block != Blocks.field_150442_at && !(block instanceof BlockButton)) {
            IBlockState result = block.func_176223_P();

            for (IProperty prop : result.func_177227_a()) {
               String name = prop.func_177701_a();
               int which = -1;
               switch (name) {
                  case "facing":
                     which = 0;
                     break;
                  case "axis":
                     which = 1;
                     break;
                  case "half":
                     which = 2;
                     break;
                  case "variant":
                     which = 3;
               }

               switch (which) {
                  case 0:
                     EnumFacing facing = null;
                     if (!(block instanceof BlockStairs)) {
                        boolean piston = block == Blocks.field_150367_z || block == Blocks.field_150409_cd || block instanceof BlockPistonBase;
                        if (piston) {
                           facing = BlockPistonBase.func_180695_a(mc.field_71441_e, hit.func_178782_a().func_177972_a(hit.field_178784_b), mc.field_71439_g);
                        } else if (block instanceof BlockTorch) {
                           if (hit.field_178784_b != EnumFacing.DOWN) {
                              facing = hit.field_178784_b;
                           } else {
                              BlockPos at = hit.func_178782_a().func_177972_a(hit.field_178784_b);

                              for (EnumFacing f : Plane.HORIZONTAL) {
                                 if (mc.field_71441_e.isSideSolid(at.func_177972_a(f.func_176734_d()), f, true)) {
                                    facing = f;
                                    at = null;
                                    break;
                                 }
                              }

                              if (at != null) {
                                 return false;
                              }
                           }
                        } else if (block == Blocks.field_150465_bP) {
                           if (hit.field_178784_b == EnumFacing.DOWN) {
                              return false;
                           }

                           if (hit.field_178784_b == EnumFacing.UP && wanted.func_177229_b(BlockSkull.field_176418_a) == EnumFacing.UP) {
                              float yaw = (mc.field_71439_g.field_70177_z % 360.0F + 360.0F) % 360.0F;
                              boolean straight = false;

                              for (float a : new float[]{0.0F, 90.0F, 180.0F, 270.0F}) {
                                 float diff = Math.abs(yaw - a);
                                 diff = Math.min(diff, 360.0F - diff);
                                 if (diff <= 8.0F) {
                                    straight = true;
                                    break;
                                 }
                              }

                              if (!straight) {
                                 return false;
                              }
                           }

                           facing = hit.field_178784_b;
                        } else if (block instanceof BlockButton) {
                           facing = hit.field_178784_b;
                        } else if (block != Blocks.field_150479_bC && block != Blocks.field_150444_as) {
                           if (block == Blocks.field_150438_bZ) {
                              if (hit.field_178784_b != EnumFacing.DOWN) {
                                 facing = hit.field_178784_b.func_176734_d();
                              }
                           } else if (block instanceof BlockFenceGate) {
                              facing = mc.field_71439_g.func_174811_aO();
                           } else {
                              if (block == Blocks.field_150442_at) {
                                 EnumFacing player = mc.field_71439_g.func_174811_aO();
                                 EnumOrientation o;
                                 switch (facingCase(hit.field_178784_b)) {
                                    case 1:
                                       o = EnumOrientation.NORTH;
                                       break;
                                    case 2:
                                       o = EnumOrientation.SOUTH;
                                       break;
                                    case 3:
                                    default:
                                       o = EnumOrientation.WEST;
                                       break;
                                    case 4:
                                       o = EnumOrientation.EAST;
                                       break;
                                    case 5:
                                       o = player.func_176740_k() != Axis.X ? EnumOrientation.UP_Z : EnumOrientation.UP_X;
                                       break;
                                    case 6:
                                       o = player.func_176740_k() != Axis.X ? EnumOrientation.DOWN_Z : EnumOrientation.DOWN_X;
                                 }

                                 result = with(result, BlockLever.field_176360_a, o);
                                 break;
                              }

                              facing = mc.field_71439_g.func_174811_aO().func_176734_d();
                           }
                        } else {
                           if (hit.field_178784_b == EnumFacing.UP || hit.field_178784_b == EnumFacing.DOWN) {
                              return false;
                           }

                           facing = hit.field_178784_b;
                        }
                     } else {
                        facing = mc.field_71439_g.func_174811_aO();
                        if (!strictPlacements.isToggled()) {
                           EnumFacing f = (EnumFacing)wanted.func_177229_b(BlockStairs.field_176309_a);
                           if (f == facing || f == facing.func_176746_e() || f == facing.func_176735_f()) {
                              facing = f;
                           }
                        }
                     }

                     if (facing != null) {
                        result = with(result, prop, facing);
                     }
                     break;
                  case 1:
                     Comparable<?> cx = axisFor(hit, prop);
                     if (cx != null) {
                        result = with(result, prop, cx);
                     }
                     break;
                  case 2:
                     Comparable<?> c = halfFor(hit, prop);
                     if (c != null) {
                        result = with(result, prop, c);
                     }
                     break;
                  case 3:
                     result = with(result, prop, variantFor(hit, prop, wanted));
                     break;
                  default:
                     result = with(result, prop, wanted.func_177229_b(prop));
               }
            }

            return result.equals(wanted);
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   private static void afterPlace() {
      PlayerUtils.clearEmptyStacks();
      lastPlaceTick = ticks;
      placeWait = (int)Math.floor(placeDelay.getInput()) + 1;
      if (placeDelay.getInput() % 1.0 == 0.5) {
         if (halfTick) {
            placeWait++;
         }

         halfTick = !halfTick;
      }
   }

   public static void loadTimes() {
      bestTimes.clear();
      if (FILE.exists()) {
         try (BufferedReader r = new BufferedReader(new FileReader(FILE))) {
            bestTimes.clear();

            String line;
            while ((line = r.readLine()) != null) {
               String[] parts = line.split(": ");
               if (parts.length == 2) {
                  try {
                     double d = Double.parseDouble(parts[1]);
                     if (d >= 0.0) {
                        bestTimes.put(parts[0], d);
                     }
                  } catch (NumberFormatException var15) {
                  }
               }
            }
         } catch (IOException var18) {
         }
      }
   }

   @Override
   public void onDisable() {
      timeTicks = 0;
      placeWait = 0;
      lastPlaceTick = 0;
      judgedAt = 0;
      lastState = 0;
      state = 0;
      ticks = 0;
      status = null;
      lastItem = null;
      center = null;
      build = null;
      missing = null;
      highlights = null;
      waiting = null;
   }

   private static void saveTimes() {
      try (BufferedWriter w = new BufferedWriter(new FileWriter(FILE))) {
         for (Entry<String, Double> entry : bestTimes.entrySet()) {
            w.write(entry.getKey() + ": " + entry.getValue());
            w.newLine();
         }
      } catch (IOException e) {
         Chat.moduleMessage(ModuleManager.get("Long Jump"), "&cError saving scores to file!");
      }
   }

   @Override
   public void onEnable() {
      auto = activation.getInput() == 0.0;
   }

   private static boolean matches(ItemStack stack, IBlockState s) {
      try {
         ItemBlock itemBlock = ItemUtils.isBlock(stack) ? (ItemBlock)stack.func_77973_b() : null;
         Block block = s.func_177230_c();
         if (itemBlock == null) {
            if (stack != null) {
               if (block == Blocks.field_150324_C) {
                  return ItemUtils.is(stack, Items.field_151104_aV);
               }

               if (block == Blocks.field_150382_bo) {
                  return ItemUtils.is(stack, Items.field_151067_bt);
               }

               if (block == Blocks.field_150383_bp) {
                  return ItemUtils.is(stack, Items.field_151066_bu);
               }

               if (block == Blocks.field_150457_bL) {
                  return ItemUtils.is(stack, Items.field_151162_bE);
               }

               if (block == Blocks.field_150465_bP) {
                  return ItemUtils.is(stack, Items.field_151144_bL);
               }

               if (block == Blocks.field_150358_i || block == Blocks.field_150355_j) {
                  return ItemUtils.is(stack, Items.field_151131_as);
               }

               if (block == Blocks.field_150353_l || block == Blocks.field_150356_k) {
                  return ItemUtils.is(stack, Items.field_151129_at);
               }

               if (block instanceof BlockSign) {
                  return ItemUtils.is(stack, Items.field_151155_ap);
               }

               if (block instanceof BlockDoor) {
                  return stack.func_77973_b() instanceof ItemDoor;
               }
            }

            return false;
         } else {
            Block placed = itemBlock.func_179223_d();
            if (placed == block || placed instanceof BlockSlab && block instanceof BlockSlab) {
               boolean byMeta = block == Blocks.field_150325_L
                  || block == Blocks.field_150406_ce
                  || block == Blocks.field_150344_f
                  || block == Blocks.field_150399_cn
                  || block == Blocks.field_150397_co
                  || block == Blocks.field_150348_b
                  || block instanceof BlockSlab;
               if (!byMeta) {
                  return true;
               }

               int n = stack.func_77952_i();
               int n2 = block.func_176201_c(s);
               if (block instanceof BlockSlab) {
                  n &= 7;
                  n2 &= 7;
               }

               return n == n2;
            } else {
               return false;
            }
         }
      } catch (Exception e) {
         return false;
      }
   }

   private static Comparable<?> variantFor(MovingObjectPosition hit, IProperty<?> prop, IBlockState s) {
      EnumType type;
      if (s.func_177230_c() == Blocks.field_150371_ca
         && (type = (EnumType)s.func_177229_b(BlockQuartz.field_176335_a)) != EnumType.DEFAULT
         && type != EnumType.CHISELED) {
         switch (facingCase(hit.field_178784_b)) {
            case 1:
            case 2:
               return EnumType.LINES_Z;
            case 3:
            case 4:
               return EnumType.LINES_X;
            case 5:
            case 6:
               return EnumType.LINES_Y;
         }
      }

      return s.func_177229_b(prop);
   }

   public enum AutoPlace {
      Disabled,
      Hover;
   }

   public enum AutoSwap {
      Disabled,
      Incremental,
      Hover;
   }

   public enum RenderBlocks {
      Disabled,
      All,
      Holding,
      Placeable;
   }

   public enum ShowStats {
      Disabled,
      Chat,
      Hover;
   }
}
