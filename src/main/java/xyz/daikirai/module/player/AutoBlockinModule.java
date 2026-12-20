package xyz.daikirai.module.player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationUtils;

public class AutoBlockinModule extends Module {
   public static AutoBlockinModule instance;
   public static SliderSetting delay;
   public static ButtonSetting disableInCreative;
   public static ButtonSetting disableObsidian;
   public static ButtonSetting disableWhenComplete;
   public static ButtonSetting onlyWhileMiddleClicking;
   public static ButtonSetting prioritizeStrongerBlocks;
   public static ButtonSetting silentAim;
   public static ButtonSetting silentSwing;
   public static ButtonSetting skipNearBed;
   public static boolean active;
   private static float enclosed;
   private static boolean middleHeld;
   private static boolean waitRelease;
   private static int previousSlot = -1;
   private static int blockSlot = -1;
   private static BlockPos against;
   private static EnumFacing face;
   private static BlockPos targetPos;
   private static BlockPos aimedAgainst;
   private static EnumFacing aimedFace;
   private static List<BlockPos> path;
   private static final Deque<BlockPos> retry = new ArrayDeque<>();
   private static final Set<BlockPos> retrySet = new HashSet<>();
   private static final Set<BlockPos> failed = new HashSet<>();
   private static EnumFacing[] facings;
   private static EnumFacing startFacing;
   private static final EnumFacing[] ORDER = new EnumFacing[]{
      EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST, EnumFacing.UP, EnumFacing.DOWN
   };
   private static final EnumFacing[] ORDER_UP = new EnumFacing[]{
      EnumFacing.UP, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST, EnumFacing.DOWN
   };
   private static final MutableBlockPos MUTABLE = new MutableBlockPos();
   private static float aimYaw;
   private static float aimPitch;
   private static Float fromYaw;
   private static Float fromPitch;
   private static Float lastYaw;
   private static Float lastPitch;
   private static Float refYaw;
   private static int steps;
   private static int step;
   private static boolean roundUp = true;

   public AutoBlockinModule(int key) {
      super("AutoBlockin", Category.player, key);
      instance = this;
      this.lite = true;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      delay = (SliderSetting)ModuleManager.setting(this, "Delay");
      disableInCreative = (ButtonSetting)ModuleManager.setting(this, "Disable in creative");
      disableObsidian = (ButtonSetting)ModuleManager.setting(this, "Disable obsidian");
      disableWhenComplete = (ButtonSetting)ModuleManager.setting(this, "Disable when complete");
      onlyWhileMiddleClicking = (ButtonSetting)ModuleManager.setting(this, "Only while middle clicking");
      prioritizeStrongerBlocks = (ButtonSetting)ModuleManager.setting(this, "Prioritize stronger blocks");
      silentAim = (ButtonSetting)ModuleManager.setting(this, "Silent aim");
      silentSwing = (ButtonSetting)ModuleManager.setting(this, "Silent swing");
      skipNearBed = (ButtonSetting)ModuleManager.setting(this, "Skip near bed");
   }

   private static float clamp01(float f) {
      return f < 0.0F ? 0.0F : Math.min(f, 1.0F);
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      Minecraft mc = mc();
      if (Chat.inWorld()
         && mc.field_71415_G
         && !PlayerUtils.isAdventure()
         && (mc.field_71462_r == null || Overlay.ownScreen())
         && PacketUtils.noUseOrDig()
         && !ScaffoldModule.active
         && (!disableInCreative.isToggled() || !PlayerUtils.isCreative())) {
         if (onlyWhileMiddleClicking.isToggled() && waitRelease) {
            if (Mouse.isButtonDown(2)) {
               return null;
            }

            waitRelease = false;
         }

         boolean run = !onlyWhileMiddleClicking.isToggled() || Mouse.isButtonDown(2);
         if (!run && middleHeld) {
            stop();
         }

         middleHeld = run;
         if (!run) {
            return null;
         }

         if (!active) {
            blockSlot = findSlot();
            if (blockSlot == -1) {
               return null;
            }

            previousSlot = mc.field_71439_g.field_71071_by.field_70461_c;
            if (AutoToolModule.previousSlot != -1) {
               previousSlot = AutoToolModule.previousSlot;
            }

            PlayerUtils.setSlot(blockSlot, false);
            active = true;
            resetSteps();
            resetAim();
            captureFacings();
            KeyBinding.func_74510_a(mc.field_71474_y.field_74312_F.func_151463_i(), false);
            KeyBinding.func_74510_a(mc.field_71474_y.field_74313_G.func_151463_i(), false);
         }

         ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(mc.field_71439_g.field_71071_by.field_70461_c);
         if (active && !usable(itemStack)) {
            int n = findSlot();
            if (n == -1) {
               stop();
               return null;
            }

            blockSlot = n;
            PlayerUtils.setSlot(blockSlot, false);
         }

         failed.clear();
         RotationUtils.AimPoint last = null;

         for (int i = 0; i < 5; i++) {
            if (!hasTarget() && !findTarget() && !retryTarget()) {
               clearTarget();
               break;
            }

            RotationUtils.AimPoint aim = RotationUtils.aimAtFace(against, face);
            if (aim == null) {
               markFailed();
               clearTarget();
            } else if (!canPlace(aim, itemStack)) {
               markFailed();
               clearTarget();
            } else {
               aimAt(aim);
               if (steps > 0 && step < steps) {
                  float t = clamp01((step + 1.0F) / steps);
                  float startYaw = fromYaw != null
                     ? fromYaw
                     : (lastYaw != null ? unwrap(lastYaw, refYaw != null ? refYaw : mc.field_71439_g.field_70177_z) : mc.field_71439_g.field_70177_z);
                  float startPitch = fromPitch != null ? fromPitch : (lastPitch != null ? lastPitch : mc.field_71439_g.field_70125_A);
                  float y = lerp(startYaw, aimYaw, t);
                  float p = lerp(startPitch, aimPitch, t);
                  step++;
                  return finish(y, p, yaw, pitch);
               }

               double reach = mc.field_71442_b.func_78757_d();
               float wrappedYaw = MathHelper.func_76142_g(aimYaw);
               float aimP = aimPitch;
               MovingObjectPosition hit = PlayerUtils.rayTraceBlock(against, face, reach, wrappedYaw, aimP);
               if (hit != null && mc.field_71442_b.func_178890_a(mc.field_71439_g, mc.field_71441_e, itemStack, against, face, aim.point)) {
                  PlayerUtils.swing(silentSwing.isToggled(), true);
                  if (path != null && !path.isEmpty() && path.get(0).equals(targetPos)) {
                     path.remove(0);
                  }

                  clearTarget();
                  resetSteps();
                  float y = lastYaw != null ? lastYaw : wrappedYaw;
                  if (refYaw == null) {
                     refYaw = y;
                  }

                  float u = unwrap(y, refYaw);
                  setFrom(u, lastPitch != null ? lastPitch : aimP);
                  return finish(aimYaw, aimPitch, yaw, pitch);
               }

               last = aim;
               markFailed();
               clearTarget();
            }
         }

         if (fromYaw == null && lastYaw == null) {
            return last == null ? null : finish(last.yaw, last.pitch, yaw, pitch);
         } else {
            int n = delay != null ? (int)delay.getInput() : 0;
            if (n > 0 && step < n) {
               float t = clamp01((step + 1.0F) / n);
               float startYaw = fromYaw != null
                  ? fromYaw
                  : (lastYaw != null ? unwrap(lastYaw, refYaw != null ? refYaw : mc.field_71439_g.field_70177_z) : mc.field_71439_g.field_70177_z);
               float startPitch = fromPitch != null ? fromPitch : (lastPitch != null ? lastPitch : mc.field_71439_g.field_70125_A);
               float y = lerp(startYaw, aimYaw, t);
               float p = lerp(startPitch, aimPitch, t);
               step++;
               return finish(y, p, yaw, pitch);
            } else {
               return finish(aimYaw, aimPitch, yaw, pitch);
            }
         }
      } else {
         if (middleHeld) {
            stop();
         } else if (active) {
            reset();
         }

         return null;
      }
   }

   private static void aimAt(RotationUtils.AimPoint aim) {
      Minecraft mc = mc();
      boolean changed = aimedAgainst == null || !aimedAgainst.equals(against) || aimedFace != face;
      float dYaw = Math.abs(wrap(aim.yaw - aimYaw));
      float dPitch = Math.abs(aim.pitch - aimPitch);
      boolean moved = dYaw > 1.0F || dPitch > 1.0F;
      if (!changed && !moved && fromYaw != null) {
         float ref = refYaw != null ? refYaw : mc.field_71439_g.field_70177_z;
         aimYaw = unwrap(aim.yaw, ref);
         aimPitch = aim.pitch;
      } else {
         float y = lastYaw != null ? lastYaw : mc.field_71439_g.field_70177_z;
         float p = lastPitch != null ? lastPitch : mc.field_71439_g.field_70125_A;
         if (refYaw == null) {
            refYaw = y;
         }

         float u = unwrap(y, refYaw);
         float target = unwrap(aim.yaw, refYaw);
         setFrom(u, p);
         aimYaw = target;
         aimPitch = aim.pitch;
         aimedAgainst = against;
         aimedFace = face;
      }
   }

   private static boolean ownVertical(BlockPos pos, EnumFacing facing) {
      BlockPos own = BlockUtils.playerPos();
      return pos.equals(own) && (facing == EnumFacing.UP || facing == EnumFacing.DOWN);
   }

   private static boolean retryTarget() {
      int n = retry.size();

      while (n-- > 0 && !retry.isEmpty()) {
         BlockPos pos = retry.pollFirst();
         if (pos != null) {
            if (!skip(pos) && BlockUtils.isReplaceable(pos)) {
               if (findSupport(pos)) {
                  retrySet.remove(pos);
                  return true;
               }

               retry.addLast(pos);
            } else {
               retrySet.remove(pos);
            }
         }
      }

      return false;
   }

   private static boolean findTarget() {
      BlockPos own = BlockUtils.playerPos();
      BlockPos roof = own.func_177981_b(2);
      if (path != null && !path.isEmpty()) {
         while (!path.isEmpty() && (retrySet.contains(path.get(0)) || BlockUtils.isPlayerBlock(path.get(0)))) {
            path.remove(0);
         }

         BlockPos next;
         if (!path.isEmpty() && !skip(next = path.get(0)) && findSupport(next)) {
            return true;
         }
      }

      if (BlockUtils.isReplaceable(roof) && BlockUtils.hasSupport(roof) && !skip(roof) && findSupport(roof)) {
         return true;
      }

      List<BlockPos> list;
      if (BlockUtils.isReplaceable(roof) && (list = findPath(roof, own, 8, -2, 6)) != null && !list.isEmpty()) {
         path = list;

         while (!path.isEmpty() && BlockUtils.isPlayerBlock(path.get(0))) {
            path.remove(0);
         }

         BlockPos next;
         if (!path.isEmpty() && !skip(next = path.get(0)) && findSupport(next)) {
            return true;
         }
      }

      for (EnumFacing facing : facings()) {
         BlockPos below = own.func_177977_b().func_177972_a(facing);
         BlockPos feet = own.func_177972_a(facing);
         BlockPos head = feet.func_177984_a();
         if (BlockUtils.isReplaceable(below)) {
            if (BlockUtils.hasSupport(below)) {
               if (!skip(below) && findSupportUp(below)) {
                  return true;
               }
            } else {
               list = findPath(below, own, Math.max(3, 4), -6, 0);
               if (list != null && !list.isEmpty()) {
                  path = list;

                  while (!path.isEmpty() && BlockUtils.isPlayerBlock(path.get(0))) {
                     path.remove(0);
                  }

                  BlockPos next;
                  if (!path.isEmpty() && !skip(next = path.get(0)) && findSupport(next)) {
                     return true;
                  }
               }
            }
         }

         if (BlockUtils.isReplaceable(feet)) {
            if (!skip(feet) && findSupportBeside(feet, own, facing)) {
               return true;
            }

            if (BlockUtils.hasSupport(feet)) {
               if (!skip(feet) && findSupport(feet, ORDER)) {
                  return true;
               }
            } else {
               list = findPath(feet, own, Math.max(2, 4), -3, 1);
               if (list != null && !list.isEmpty()) {
                  path = list;

                  while (!path.isEmpty() && BlockUtils.isPlayerBlock(path.get(0))) {
                     path.remove(0);
                  }

                  BlockPos next;
                  if (!path.isEmpty() && !skip(next = path.get(0)) && findSupport(next)) {
                     return true;
                  }
               }
            }
         }

         if (BlockUtils.isReplaceable(head)) {
            if (BlockUtils.hasSupport(head)) {
               if (!skip(head) && findSupport(head, ORDER)) {
                  return true;
               }
            } else {
               list = findPath(head, own, Math.max(2, 4), -2, 2);
               if (list != null && !list.isEmpty()) {
                  path = list;

                  while (!path.isEmpty() && BlockUtils.isPlayerBlock(path.get(0))) {
                     path.remove(0);
                  }

                  BlockPos next;
                  if (!path.isEmpty() && !skip(next = path.get(0)) && findSupport(next)) {
                     return true;
                  }
               }
            }
         }
      }

      return BlockUtils.isReplaceable(roof) && BlockUtils.hasSupport(roof) && !skip(roof) && findSupport(roof);
   }

   private static int score(AutoBlockinModule.Node n) {
      return n.score;
   }

   private static void captureFacings() {
      EnumFacing f = startFacing = mc().field_71439_g.func_174811_aO();
      facings = new EnumFacing[]{f, f.func_176746_e(), f.func_176734_d(), f.func_176735_f()};
   }

   private static int findSlot() {
      int slot = -1;
      int most = 0;
      float best = -1.0F;

      for (int i = 0; i < 9; i++) {
         ItemStack itemStack = mc().field_71439_g.field_71071_by.func_70301_a(i);
         if (usable(itemStack)) {
            Block block = BlockUtils.blockOf(itemStack);
            int size = itemStack.field_77994_a;
            if (prioritizeStrongerBlocks.isToggled()) {
               float f = BlockUtils.breakTicks(block, null, true);
               if (!(f < 0.0F) && (f > best || f == best && size > most)) {
                  best = f;
                  most = size;
                  slot = i;
               }
            } else if (size > most) {
               most = size;
               slot = i;
            }
         }
      }

      return slot;
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private static boolean usable(ItemStack itemStack) {
      if (!BlockUtils.isBlockItem(itemStack)) {
         return false;
      } else {
         Block block = BlockUtils.blockOf(itemStack);
         if (!BlockUtils.isPlaceable(block)) {
            return false;
         } else {
            return block != Blocks.field_150423_aK && (!disableObsidian.isToggled() || block != Blocks.field_150343_Z) ? itemStack.field_77994_a > 0 : false;
         }
      }
   }

   private static boolean findSupportBeside(BlockPos pos, BlockPos own, EnumFacing facing) {
      if (BlockUtils.isPlayerBlock(pos)) {
         return false;
      }

      if (pos.func_177956_o() == own.func_177956_o()) {
         if (!ownVertical(own, facing) && BlockUtils.isSupport(BlockUtils.getBlock(own))) {
            against = own;
            face = facing;
            targetPos = pos;
            return true;
         }

         BlockPos below = pos.func_177977_b();
         if (!ownVertical(below, EnumFacing.UP) && BlockUtils.isSupport(BlockUtils.getBlock(below))) {
            against = below;
            face = EnumFacing.UP;
            targetPos = pos;
            return true;
         }
      }

      return findSupport(pos, ORDER);
   }

   private static boolean skip(BlockPos pos) {
      return failed.contains(pos) || BlockUtils.isPlayerBlock(pos) || skipNearBed.isToggled() && BlockUtils.bedAdjacent(pos);
   }

   private static void stop() {
      if (previousSlot >= 0 && previousSlot < 9) {
         PlayerUtils.setSlot(previousSlot, false);
      }

      reset();
   }

   private static boolean canPlace(RotationUtils.AimPoint aim, ItemStack itemStack) {
      if (!BlockUtils.isBlockItem(itemStack)) {
         return false;
      } else if (against != null && face != null && targetPos != null) {
         double reach = mc().field_71442_b.func_78757_d();
         MovingObjectPosition hit = PlayerUtils.rayTraceBlock(against, face, reach, aim.yaw, aim.pitch);
         return hit != null && BlockUtils.canPlace(hit, itemStack);
      } else {
         return false;
      }
   }

   private static List<BlockPos> findPath(BlockPos pos, BlockPos own, int r, int minY, int maxY) {
      HashSet<BlockPos> solids = new HashSet<>();
      HashSet<BlockPos> open = new HashSet<>();
      BlockUtils.scan(solids, open, retrySet, own, r, minY, maxY);
      if (open.isEmpty()) {
         return null;
      }

      for (EnumFacing f : EnumFacing.field_82609_l) {
         if (solids.contains(pos.func_177972_a(f.func_176734_d()))) {
            return null;
         }
      }

      ArrayList<BlockPos> starts = new ArrayList<>();
      BlockUtils.touching(starts, solids, open, own);
      if (starts.isEmpty()) {
         return null;
      }

      HashSet<BlockPos> goals = new HashSet<>();

      for (EnumFacing f : EnumFacing.field_82609_l) {
         BlockPos p = pos.func_177972_a(f.func_176734_d());
         if (open.contains(p) && !retrySet.contains(p)) {
            goals.add(p);
         }
      }

      if (goals.isEmpty()) {
         return null;
      }

      int size = open.size();
      int limit = Math.min(8000, Math.max(500, size * 2));
      PriorityQueue<AutoBlockinModule.Node> queue = new PriorityQueue<>(Comparator.comparingInt(AutoBlockinModule::score));
      HashMap<BlockPos, Integer> cost = new HashMap<>(size);
      HashMap<BlockPos, BlockPos> parent = new HashMap<>(size);

      for (BlockPos p : starts) {
         int h = BlockUtils.nearestDistance(p, goals);
         cost.put(p, 0);
         queue.add(new AutoBlockinModule.Node(p, h, 0));
         parent.put(p, null);
      }

      HashSet<BlockPos> closed = new HashSet<>();
      int visited = 0;
      BlockPos found = null;

      while (!queue.isEmpty()) {
         AutoBlockinModule.Node node = queue.poll();
         BlockPos p = node.pos;
         if (!closed.contains(p)) {
            closed.add(p);
            if (goals.contains(p)) {
               found = p;
               break;
            }

            if (++visited > limit) {
               break;
            }

            int c = cost.get(p);

            for (EnumFacing f : EnumFacing.field_82609_l) {
               BlockPos n = p.func_177972_a(f);
               if (open.contains(n) && !closed.contains(n)) {
                  int step = 1 + (p.func_177956_o() != n.func_177956_o() ? 1 : 0);
                  int nc = c + step;
                  Integer old = cost.get(n);
                  if (old == null || nc < old) {
                     cost.put(n, nc);
                     parent.put(n, p);
                     int h = BlockUtils.nearestDistance(n, goals);
                     queue.add(new AutoBlockinModule.Node(n, nc + h, nc));
                  }
               }
            }
         }
      }

      if (found == null) {
         return null;
      }

      ArrayList<BlockPos> route = new ArrayList<>();

      for (BlockPos p = found; p != null; p = parent.get(p)) {
         route.add(p);
      }

      Collections.reverse(route);
      ArrayList<BlockPos> out = new ArrayList<>();

      for (BlockPos p : route) {
         if (!BlockUtils.isSupport(BlockUtils.getBlock(p)) && !BlockUtils.isPlayerBlock(p)) {
            out.add(p);
         }
      }

      return out;
   }

   private static void markFailed() {
      if (targetPos != null) {
         failed.add(targetPos);
         if (path != null && !path.isEmpty() && targetPos.equals(path.get(0))) {
            if (!retrySet.contains(targetPos)) {
               addRetry(targetPos);
            }

            path = null;
         }

         if (!retrySet.contains(targetPos) && !BlockUtils.isPlayerBlock(targetPos)) {
            addRetry(targetPos);
         }
      }
   }

   private static void addRetry(BlockPos pos) {
      if (retry.size() >= 3) {
         BlockPos old = retry.pollFirst();
         if (old != null) {
            retrySet.remove(old);
         }
      }

      retry.addLast(pos);
      retrySet.add(pos);
   }

   private static void resetAim() {
      fromYaw = null;
      fromPitch = null;
      aimYaw = 0.0F;
      aimPitch = 0.0F;
      aimedAgainst = null;
      aimedFace = null;
   }

   private static boolean hasTarget() {
      return against != null && face != null && targetPos != null && !BlockUtils.isPlayerBlock(targetPos) && BlockUtils.isReplaceable(targetPos);
   }

   private static float wrap(float f) {
      f %= 360.0F;
      if (f >= 180.0F) {
         f -= 360.0F;
      }

      if (f < -180.0F) {
         f += 360.0F;
      }

      return f;
   }

   private static void reset() {
      if (active) {
         active = false;
      }

      middleHeld = false;
      roundUp = true;
      previousSlot = -1;
      blockSlot = -1;
      path = null;
      retry.clear();
      retrySet.clear();
      failed.clear();
      step = 0;
      resetAim();
      lastPitch = null;
      lastYaw = null;
      refYaw = null;
      clearTarget();
      startFacing = null;
      facings = null;
   }

   private static void setFrom(float yaw, float pitch) {
      fromYaw = yaw;
      fromPitch = pitch;
   }

   private static float[] finish(float yaw, float pitch, float prevYaw, float prevPitch) {
      float[] rot = RotationUtils.fixSensitivity(yaw, pitch, prevYaw, prevPitch);
      lastYaw = rot[0];
      lastPitch = rot[1];
      if (refYaw == null) {
         refYaw = lastYaw;
      }

      refYaw = unwrap(lastYaw, refYaw);
      return new float[]{lastYaw, lastPitch};
   }

   private static void clearTarget() {
      against = null;
      face = null;
      targetPos = null;
   }

   private static void resetSteps() {
      double d = delay.getInput();
      if (d % 1.0 == 0.5) {
         d = Math.floor(d);
         if (roundUp) {
            d++;
         }

         roundUp = !roundUp;
      }

      steps = (int)d;
      step = 0;
   }

   private static boolean findSupportUp(BlockPos pos) {
      return BlockUtils.isPlayerBlock(pos) ? false : findSupport(pos, ORDER_UP);
   }

   private static float enclosure(int x, int y, int z) {
      int n = 0;
      if (solid(x, y + 2, z)) {
         n++;
      }

      if (solid(x + 1, y, z)) {
         n++;
      }

      if (solid(x - 1, y, z)) {
         n++;
      }

      if (solid(x, y, z + 1)) {
         n++;
      }

      if (solid(x, y, z - 1)) {
         n++;
      }

      if (solid(x + 1, y + 1, z)) {
         n++;
      }

      if (solid(x - 1, y + 1, z)) {
         n++;
      }

      if (solid(x, y + 1, z + 1)) {
         n++;
      }

      if (solid(x, y + 1, z - 1)) {
         n++;
      }

      return n / 9.0F;
   }

   @Override
   public void onUpdate() {
      Minecraft mc = mc();
      if (lastYaw != null && !silentAim.isToggled()) {
         mc.field_71439_g.field_70177_z = lastYaw;
         mc.field_71439_g.field_70125_A = lastPitch;
      }

      if (active) {
         int x = MathHelper.func_76128_c(mc.field_71439_g.field_70165_t);
         int y = MathHelper.func_76128_c(mc.field_71439_g.field_70163_u);
         int z = MathHelper.func_76128_c(mc.field_71439_g.field_70161_v);
         enclosed = enclosure(x, y, z);
         int percent = Math.round(enclosed * 100.0F);
         if (percent == 100 && disableWhenComplete.isToggled()) {
            if (!onlyWhileMiddleClicking.isToggled()) {
               this.disable();
            } else {
               stop();
               waitRelease = true;
            }
         }
      }
   }

   private static EnumFacing[] facings() {
      return facings != null ? facings : new EnumFacing[]{EnumFacing.EAST, EnumFacing.WEST, EnumFacing.NORTH, EnumFacing.SOUTH};
   }

   private static float unwrap(float yaw, float ref) {
      float d = wrap(yaw - ref);
      return ref + d;
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.buttonstate && e.button != 0 && active) {
         e.setCanceled(true);
      }
   }

   private static boolean solid(int x, int y, int z) {
      MUTABLE.func_181079_c(x, y, z);
      return BlockUtils.isSupport(BlockUtils.getBlock(MUTABLE));
   }

   public static float progress() {
      return enclosed;
   }

   @Override
   public void onDisable() {
      reset();
      waitRelease = false;
   }

   private static boolean findSupport(BlockPos pos) {
      BlockPos own = BlockUtils.playerPos();
      if (!pos.equals(own.func_177978_c()) && !pos.equals(own.func_177968_d())) {
         BlockPos below = own.func_177977_b();
         return !pos.equals(below.func_177974_f())
               && !pos.equals(below.func_177976_e())
               && !pos.equals(below.func_177978_c())
               && !pos.equals(below.func_177968_d())
            ? findSupport(pos, ORDER)
            : findSupportUp(pos);
      } else {
         return false;
      }
   }

   private static boolean findSupport(BlockPos pos, EnumFacing[] order) {
      if (BlockUtils.isPlayerBlock(pos)) {
         return false;
      }

      for (EnumFacing f : order) {
         BlockPos n = pos.func_177972_a(f.func_176734_d());
         if (!ownVertical(n, f)) {
            Block block = BlockUtils.getBlock(n);
            if (BlockUtils.isSupport(block)) {
               against = n;
               face = f;
               targetPos = pos;
               return true;
            }
         }
      }

      return false;
   }

   private static final class Node {
      final BlockPos pos;
      final int score;
      final int cost;

      Node(BlockPos pos, int score, int cost) {
         this.pos = pos;
         this.score = score;
         this.cost = cost;
      }
   }
}
