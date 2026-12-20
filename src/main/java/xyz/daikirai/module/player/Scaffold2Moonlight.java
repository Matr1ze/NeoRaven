package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.EnumFacing.Axis;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationUtils;

public final class Scaffold2Moonlight {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final int MODE_NORMAL = 0;
   private static final int MODE_TELLY = 1;
   private static final int MODE_SNAP = 2;
   private static final int SWITCH_SILENT = 0;
   private static final int SWITCH_SWITCH = 1;
   private static final int SWITCH_SPOOF = 2;
   private static final int PLACE_SIMULATE = 0;
   private static final int PLACE_PACKET = 1;
   private static final int HOVER_JUMP = 0;
   private static final int HOVER_FALL = 1;
   private static final int HOVER_DONE = 2;
   private final Scaffold2Module host;
   private final List<Setting> settings = new ArrayList<>();
   private final SliderSetting mode = this.mode("Mode", 1, "Normal", "Telly", "Snap");
   private final SliderSetting switchBlock = this.mode("Switch Block", 2, "Silent", "Switch", "Spoof");
   private final ButtonSetting biggestStack = this.flag("Biggest Stack", false);
   private final SliderSetting placeMode = this.mode("Place Block Mode", 0, "Simulate", "Packet");
   private final ButtonSetting extraSearch = this.flag("Extra Search", true);
   private final ButtonSetting fallFix = this.flag("Fall Fix", false);
   private final ButtonSetting stuckRescue = this.flag("Stuck Rescue", false);
   private final ButtonSetting knockbackRescue = this.flag("Knockback Rescue", true);
   private final SliderSetting minTellyTicks = this.slider("Min Telly Ticks", 1.0, 1.0, 5.0, 1.0, "");
   private final SliderSetting maxTellyTicks = this.slider("Max Telly Ticks", 1.0, 1.0, 5.0, 1.0, "");
   private final SliderSetting tellyTiming = this.mode("Telly Timing", 0, "Fixed", "Flux");
   private final ButtonSetting earlyRotation = this.flag("Early Rotation", false);
   private final ButtonSetting smoothRotations = this.flag("Smooth Rotations", false);
   private final SliderSetting rotations = this.mode(
      "Rotations",
      11,
      "Normal",
      "Normal 2",
      "Normal 3",
      "Smart Center",
      "Back",
      "Strict",
      "God Bridge",
      "Custom",
      "Unfair Pitch",
      "Hypixel",
      "Derp",
      "Unfair Smart Center"
   );
   private final ButtonSetting applyGcd = this.flag("Rotation Apply GCD", false);
   private final SliderSetting customYaw = this.slider("Custom Yaw", 180.0, 0.0, 180.0, 1.0, "");
   private final SliderSetting minPitch = this.slider("Min Pitch Range", 55.0, 50.0, 90.0, 0.1, "");
   private final SliderSetting maxPitch = this.slider("Max Pitch Range", 75.0, 50.0, 90.0, 0.1, "");
   private final SliderSetting minYawSpeed = this.slider("Min Yaw Rotation Speed", 45.0, 1.0, 180.0, 1.0, "");
   private final SliderSetting minPitchSpeed = this.slider("Min Pitch Rotation Speed", 45.0, 1.0, 180.0, 1.0, "");
   private final SliderSetting maxYawSpeed = this.slider("Max Yaw Rotation Speed", 90.0, 1.0, 180.0, 1.0, "");
   private final SliderSetting maxPitchSpeed = this.slider("Max Pitch Rotation Speed", 90.0, 1.0, 180.0, 1.0, "");
   private final ButtonSetting addonSprint = this.flag("Addon: Sprint", true);
   private final ButtonSetting addonSwing = this.flag("Addon: Swing", true);
   private final ButtonSetting addonMovementFix = this.flag("Addon: Movement Fix", false);
   private final ButtonSetting addonRayTrace = this.flag("Addon: Ray Trace", false);
   private final ButtonSetting addonKeepY = this.flag("Addon: Keep Y", true);
   private final ButtonSetting addonSpeedKeepY = this.flag("Addon: Speed Keep Y", false);
   private final ButtonSetting addonSafeWalk = this.flag("Addon: Safe Walk", false);
   private final ButtonSetting addonSafeWalkNoData = this.flag("Addon: Safe Walk When No Data", false);
   private final ButtonSetting addonAdStrafe = this.flag("Addon: AD Strafe", false);
   private final ButtonSetting addonHover = this.flag("Addon: Hover", true);
   private final ButtonSetting addonSneak = this.flag("Addon: Sneak", false);
   private final ButtonSetting addonJump = this.flag("Addon: Jump", false);
   private final ButtonSetting addonTargetEsp = this.flag("Addon: Target Block ESP", false);
   private final SliderSetting keepYMode = this.mode("Keep Y Mode", 0, "Extra", "Vanilla");
   private final SliderSetting blocksToJump = this.slider("Blocks To Jump", 7.0, 1.0, 8.0, 1.0, "");
   private final SliderSetting blocksToSneak = this.slider("Blocks To Sneak", 7.0, 1.0, 8.0, 1.0, "");
   private final SliderSetting sneakDistance = this.slider("Sneak Distance", 0.0, 0.0, 0.5, 0.01, "");
   private final SliderSetting straightSpeed = this.slider("Keep Y Straight Speed", 1.0, 0.5, 1.0, 0.01, "x");
   private final SliderSetting diagonalSpeed = this.slider("Keep Y Diagonal Speed", 0.95, 0.5, 1.0, 0.01, "x");
   private final ButtonSetting sprintBoost = this.flag("Sprint Boost Test", true);
   private final SliderSetting tower = this.mode("Tower", 0, "Jump", "Vanilla");
   private final SliderSetting towerMove = this.mode("Tower Move", 0, "Jump", "Vanilla", "Low");
   private final ButtonSetting towerMoveNoSpeed = this.flag("Tower Move No Speed", false);
   private final ButtonSetting keepFov = this.flag("Keep fov", false);
   private final SliderSetting fovValue = this.slider("Fov", 1.2, 0.8, 1.5, 0.05, "");
   private final SliderSetting counter = this.mode("Counter", 2, "None", "Basic", "Normal");
   private boolean active;
   private int blockSlot = -1;
   private int oldSlot = -1;
   private double onGroundY;
   private double smoothY;
   private BlockPos targetBlock;
   private BlockPos underPos;
   private BlockPos previousBlock;
   private Scaffold2Moonlight.PlaceData data;
   private float[] rotation = new float[]{0.0F, 85.0F};
   private float[] previousRotation = new float[]{0.0F, 85.0F};
   private float[] smoothRotation = new float[]{0.0F, 85.0F};
   private float derpYaw;
   private int tellyTicks = 1;
   private int offGroundTicks;
   private int onGroundTicks;
   private int blocksPlaced;
   private int hoverState = 2;
   private boolean canPlace;
   private boolean placed;
   private boolean rescuing;
   private int rescueBlocks;
   private int stuckBudget = 16;
   private int bigVelocityTicks;
   private float fovOriginal = -1.0F;
   private double lastFovValue;
   private final List<BlockPos> sortedSearch = new ArrayList<>();
   private static final EnumFacing[] PLACE_FACINGS = new EnumFacing[]{EnumFacing.EAST, EnumFacing.WEST, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.UP};
   private static final BlockPos[] PLACE_OFFSETS = new BlockPos[]{
      new BlockPos(-1, 0, 0), new BlockPos(1, 0, 0), new BlockPos(0, 0, 1), new BlockPos(0, 0, -1), new BlockPos(0, -1, 0)
   };

   public Scaffold2Moonlight(Scaffold2Module host) {
      this.host = host;

      for (int x = -4; x <= 4; x++) {
         for (int y = -4; y <= -2; y++) {
            for (int z = -4; z <= 4; z++) {
               double d = Math.sqrt(x * x + y * y + z * z);
               if (d <= 4.0) {
                  this.sortedSearch.add(new BlockPos(x, y, z));
               }
            }
         }
      }

      this.sortedSearch
         .sort(
            (a, b) -> Double.compare(
               a.func_177958_n() * a.func_177958_n() + a.func_177956_o() * a.func_177956_o() + a.func_177952_p() * a.func_177952_p(),
               b.func_177958_n() * b.func_177958_n() + b.func_177956_o() * b.func_177956_o() + b.func_177952_p() * b.func_177952_p()
            )
         );
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.settings.add(setting);
      return setting;
   }

   private SliderSetting mode(String name, int value, String... options) {
      SliderSetting setting = new SliderSetting(name, "", "", value, 0.0, options.length - 1, 1.0, options, null);
      this.settings.add(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.settings.add(setting);
      return setting;
   }

   public List<Setting> settings() {
      return this.settings;
   }

   public SliderSetting clientMode() {
      return this.mode;
   }

   public boolean isActive() {
      return this.active;
   }

   public boolean movementFixDisabled() {
      return !this.addonMovementFix.isToggled();
   }

   private boolean keepYActive() {
      return this.addonKeepY.isToggled() || this.addonSpeedKeepY.isToggled();
   }

   private boolean towering() {
      return PlayerUtils.jumpKeyDown() && !PlayerUtils.isMoving();
   }

   private boolean towerMoving() {
      return PlayerUtils.jumpKeyDown() && PlayerUtils.isMoving();
   }

   public void onEnable() {
      this.active = false;
      this.blockSlot = -1;
      this.oldSlot = mc.field_71439_g == null ? -1 : mc.field_71439_g.field_71071_by.field_70461_c;
      this.data = null;
      this.targetBlock = null;
      this.underPos = null;
      this.previousBlock = null;
      this.placed = false;
      this.canPlace = true;
      this.rescuing = false;
      this.rescueBlocks = 0;
      this.stuckBudget = 16;
      this.bigVelocityTicks = 0;
      this.blocksPlaced = 0;
      this.offGroundTicks = 0;
      this.onGroundTicks = 0;
      this.tellyTicks = 1;
      this.derpYaw = 0.0F;
      this.hoverState = this.addonHover.isToggled() && mc.field_71439_g != null && mc.field_71439_g.field_70122_E ? 0 : 2;
      this.onGroundY = mc.field_71439_g == null ? 0.0 : mc.field_71439_g.func_174813_aQ().field_72338_b;
      this.smoothY = mc.field_71439_g == null ? 0.0 : mc.field_71439_g.field_70163_u;
      this.previousRotation = new float[]{(mc.field_71439_g == null ? 0.0F : mc.field_71439_g.field_70177_z) + 180.0F, 82.0F};
      this.smoothRotation = new float[]{(mc.field_71439_g == null ? 0.0F : mc.field_71439_g.field_70177_z) - 125.0F, 85.0F};
      this.fovOriginal = mc.field_71474_y.field_74334_X;
   }

   public void onDisable() {
      this.restoreFov();
      this.active = false;
      this.data = null;
      this.targetBlock = null;
      this.underPos = null;
      this.restorSlot();
      if (mc.field_71439_g != null) {
         mc.field_71439_g.field_71158_b.field_78899_d = false;
      }
   }

   private void restoreFov() {
      if (this.fovOriginal > 0.0F) {
         mc.field_71474_y.field_74334_X = this.fovOriginal;
         this.fovOriginal = -1.0F;
      }
   }

   private void restorSlot() {
      if (mc.field_71439_g != null && this.oldSlot != -1) {
         if (this.silentSwitch()) {
            PlayerUtils.sendSlot(this.oldSlot);
         } else if (mc.field_71439_g.field_71071_by.field_70461_c != this.oldSlot) {
            PlayerUtils.setSlot(this.oldSlot, true);
         }
      }

      this.oldSlot = -1;
   }

   private boolean silentSwitch() {
      int index = (int)this.switchBlock.getInput();
      return index == 0 || index == 2;
   }

   public void tick() {
      if (mc.field_71439_g == null || mc.field_71441_e == null) {
         this.active = false;
      } else if (!Overlay.screenOpen() && !PlayerUtils.isAdventure()) {
         if (mc.field_71439_g.field_70122_E) {
            this.onGroundTicks++;
            this.offGroundTicks = 0;
         } else {
            this.offGroundTicks++;
            this.onGroundTicks = 0;
         }

         int slot = this.findBlockSlot();
         if (slot == -1) {
            if (this.active) {
               this.stop();
            }
         } else {
            if (!this.active) {
               this.begin();
            }

            this.applySlot(slot);
            if (this.bigVelocityTicks > 0) {
               this.bigVelocityTicks--;
            }

            if (mc.field_71439_g.field_70122_E) {
               this.stuckBudget = 16;
            }

            if (mc.field_71439_g.field_70122_E) {
               this.onGroundY = mc.field_71439_g.func_174813_aQ().field_72338_b;
            }

            double targetY = mc.field_71439_g.func_174813_aQ().field_72338_b;
            if ((this.hoverState != 2 || this.keepYActive()) && !mc.field_71474_y.field_74314_A.func_151470_d()) {
               targetY = this.onGroundY;
            }

            if (this.keepYActive()
               && this.keepYModeIndex() == 0
               && !this.towering()
               && !mc.field_71474_y.field_74314_A.func_151470_d()
               && mc.field_71439_g.field_70173_aa % 6 == 0
               && mc.field_71439_g.func_174813_aQ().field_72338_b < this.onGroundY + 1.0) {
               targetY = this.onGroundY;
            }

            if (this.towering() || this.towerMoving()) {
               this.onGroundY = targetY = mc.field_71439_g.func_174813_aQ().field_72338_b;
            }

            if (this.fallFix.isToggled() && !mc.field_71439_g.field_70122_E && mc.field_71439_g.func_174813_aQ().field_72338_b < targetY - 1.0E-4) {
               targetY = mc.field_71439_g.func_174813_aQ().field_72338_b;
            }

            this.targetBlock = new BlockPos(mc.field_71439_g.field_70165_t, targetY, mc.field_71439_g.field_70161_v).func_177977_b();
            this.underPos = new BlockPos(mc.field_71439_g.field_70165_t, this.smoothY, mc.field_71439_g.field_70161_v);
            if (mc.field_71474_y.field_74314_A.func_151470_d() || mc.field_71439_g.field_70122_E) {
               this.smoothY = mc.field_71439_g.field_70163_u;
            }

            this.data = this.getPlaceData(this.targetBlock);
            if (this.data != null && isContainer(BlockUtils.getBlock(this.data.blockPos))) {
               this.data = null;
            }

            if (this.data == null && this.underPos != null) {
               this.data = this.grab(this.underPos);
               if (this.data != null && isContainer(BlockUtils.getBlock(this.data.blockPos))) {
                  this.data = null;
               }
            }

            if (this.extraSearch.isToggled() && this.data == null) {
               for (BlockPos offset : this.sortedSearch) {
                  BlockPos candidate = new BlockPos(
                     Math.floor(mc.field_71439_g.field_70165_t + offset.func_177958_n()),
                     (int)(mc.field_71439_g.field_70163_u + offset.func_177956_o() + mc.field_71439_g.func_70047_e()),
                     Math.floor(mc.field_71439_g.field_70161_v + offset.func_177952_p())
                  );
                  if (this.getPlaceData(candidate) != null && !BlockUtils.isContainer(BlockUtils.getBlock(candidate))) {
                     this.data = this.getPlaceData(candidate.func_177977_b());
                     if (this.data != null) {
                        break;
                     }
                  }
               }
            }

            if (this.fallFix.isToggled() && this.data == null && !mc.field_71439_g.field_70122_E) {
               Scaffold2Moonlight.PlaceData fall = this.fallSearch();
               if (fall != null) {
                  this.data = fall;
               }
            }

            if (this.modeIndex() == 1 && mc.field_71439_g.field_70122_E) {
               this.tellyTicks = MathUtils.randomInt((int)this.minTellyTicks.getInput(), (int)this.maxTellyTicks.getInput());
            }

            this.canPlace = true;
            if (this.modeIndex() == 1) {
               this.canPlace = this.tellyReady();
            } else if (this.modeIndex() == 2) {
               this.canPlace = this.data != null && (mc.field_71439_g.func_70644_a(Potion.field_76424_c) || this.doesNotContainBlock(1));
            }

            this.hoverTick();
            if (this.keepFov.isToggled()) {
               this.applyFov();
            }

            if (this.data == null) {
               this.previousRotation = this.rotation;
            } else {
               this.computeRotation();
               if (this.rescueCheck()) {
                  this.previousRotation = this.rotation;
               } else {
                  this.placeNow();
                  this.previousRotation = this.rotation;
               }
            }
         }
      } else {
         this.stop();
      }
   }

   private void begin() {
      this.active = true;
      this.oldSlot = mc.field_71439_g.field_71071_by.field_70461_c;
      this.onGroundY = mc.field_71439_g.func_174813_aQ().field_72338_b;
      this.smoothY = mc.field_71439_g.field_70163_u;
      this.offGroundTicks = mc.field_71439_g.field_70122_E ? 0 : 1;
      this.onGroundTicks = mc.field_71439_g.field_70122_E ? 1 : 0;
      this.previousRotation = new float[]{mc.field_71439_g.field_70177_z + 180.0F, 82.0F};
      this.smoothRotation = new float[]{mc.field_71439_g.field_70177_z - 125.0F, 85.0F};
   }

   private void stop() {
      if (this.active) {
         this.active = false;
         this.restorSlot();
         if (mc.field_71439_g != null) {
            mc.field_71439_g.field_71158_b.field_78899_d = false;
         }

         this.restoreFov();
      }

      this.data = null;
      this.targetBlock = null;
      this.underPos = null;
      this.placed = false;
      this.canPlace = false;
      this.blocksPlaced = 0;
      this.rescueBlocks = 0;
   }

   public void onDisableState() {
      this.stop();
   }

   private void hoverTick() {
      if (this.hoverState == 0) {
         if (mc.field_71439_g.field_70122_E && !mc.field_71474_y.field_74314_A.func_151470_d()) {
            PlayerUtils.jump();
         }

         this.hoverState = 1;
      } else if (this.hoverState == 1 && mc.field_71439_g.field_70122_E) {
         this.hoverState = 2;
      }
   }

   private boolean tellyReady() {
      if (this.tellyTimingIndex() == 0) {
         return this.offGroundTicks >= this.tellyTicks;
      }

      if (mc.field_71439_g.field_70122_E) {
         return false;
      }

      if (mc.field_71439_g.func_174813_aQ().field_72338_b < this.onGroundY - 0.5) {
         return true;
      }

      float f = (mc.field_71439_g.field_70177_z % 360.0F + 360.0F) % 360.0F % 90.0F;
      boolean diagonal = f > 10.0F && f < 80.0F;
      boolean jump = mc.field_71474_y.field_74314_A.func_151470_d();
      int need = jump ? (diagonal ? 1 : 2) : (diagonal ? 3 : 4);
      double mx = Math.abs(mc.field_71439_g.field_70159_w);
      double mz = Math.abs(mc.field_71439_g.field_70179_y);
      if (Math.max(mx, mz) <= 0.4) {
         need = Math.max(need, mx >= 0.03 && mz >= 0.03 ? 2 : 3);
      }

      return this.offGroundTicks >= need;
   }

   private boolean doesNotContainBlock(int down) {
      BlockPos pos = new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u - down, mc.field_71439_g.field_70161_v);
      return BlockUtils.isReplaceable(pos);
   }

   private int findBlockSlot() {
      if (mc.field_71439_g == null) {
         return -1;
      }

      boolean biggest = this.biggestStack.isToggled();
      int found = -1;
      int best = -1;

      for (int slot = 0; slot <= 8; slot++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
         if (ItemUtils.isScaffoldBlock(stack)) {
            if (!biggest) {
               return slot;
            }

            if (stack.field_77994_a > best) {
               best = stack.field_77994_a;
               found = slot;
            }
         }
      }

      return found;
   }

   private void applySlot(int slot) {
      this.blockSlot = slot;
      if (this.silentSwitch()) {
         if (mc.field_71439_g.field_71071_by.field_70461_c != slot) {
            Scaffold2Moonlight.PacketUtilsBridge.sendSlot(slot);
         }
      } else if (mc.field_71439_g.field_71071_by.field_70461_c != slot) {
         PlayerUtils.setSlot(slot, true);
      }
   }

   public int countBlocks() {
      if (mc.field_71439_g == null) {
         return 0;
      }

      int total = 0;

      for (int slot = 0; slot <= 8; slot++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
         if (ItemUtils.isScaffoldBlock(stack)) {
            total += stack.field_77994_a;
         }
      }

      return total;
   }

   private Scaffold2Moonlight.PlaceData getPlaceData(BlockPos target) {
      if (target == null) {
         return null;
      }

      for (int i = 0; i < PLACE_OFFSETS.length; i++) {
         BlockPos anchor = target.func_177971_a(PLACE_OFFSETS[i]);
         if (canBePlacedOn(anchor)) {
            return new Scaffold2Moonlight.PlaceData(anchor, PLACE_FACINGS[i]);
         }
      }

      for (int ring = 0; ring < 2; ring++) {
         for (int i = 0; i < PLACE_OFFSETS.length; i++) {
            BlockPos near = target.func_177971_a(PLACE_OFFSETS[i]);

            for (int j = 0; j < PLACE_OFFSETS.length; j++) {
               BlockPos anchor = near.func_177971_a(PLACE_OFFSETS[j]);
               if (canBePlacedOn(anchor)) {
                  return new Scaffold2Moonlight.PlaceData(anchor, PLACE_FACINGS[j]);
               }
            }
         }
      }

      return null;
   }

   private Scaffold2Moonlight.PlaceData grab(BlockPos under) {
      BlockPos below = under.func_177977_b();
      if (!isAir(below)) {
         return null;
      }

      for (EnumFacing facing : EnumFacing.values()) {
         BlockPos anchor = below.func_177972_a(facing);
         if (!isAir(anchor)) {
            return new Scaffold2Moonlight.PlaceData(anchor, facing.func_176734_d());
         }
      }

      BlockPos[] sides = new BlockPos[]{new BlockPos(-1, 0, 0), new BlockPos(1, 0, 0), new BlockPos(0, 0, -1), new BlockPos(0, 0, 1)};

      for (BlockPos side : sides) {
         BlockPos pos = below.func_177971_a(side);
         if (isAir(pos)) {
            for (EnumFacing facing : EnumFacing.values()) {
               BlockPos anchor = pos.func_177972_a(facing);
               if (!isAir(anchor)) {
                  return new Scaffold2Moonlight.PlaceData(anchor, facing.func_176734_d());
               }
            }
         }
      }

      return null;
   }

   private Scaffold2Moonlight.PlaceData fallSearch() {
      AxisAlignedBB box = mc.field_71439_g.func_174813_aQ();
      double cx = (box.field_72340_a + box.field_72336_d) / 2.0;
      double cz = (box.field_72339_c + box.field_72334_f) / 2.0;
      Vec3 eye = new Vec3(cx, box.field_72338_b + mc.field_71439_g.func_70047_e(), cz);
      int baseY = MathHelper.func_76128_c(box.field_72338_b);
      Scaffold2Moonlight.PlaceData best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int down = 1; down <= 3; down++) {
         for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
               BlockPos pos = new BlockPos(MathHelper.func_76128_c(cx) + dx, baseY - down, MathHelper.func_76128_c(cz) + dz);
               if (isAir(pos)) {
                  AxisAlignedBB blockBox = new AxisAlignedBB(pos, pos.func_177982_a(1, 1, 1));
                  if (!box.func_72326_a(blockBox)
                     && !(eye.func_72436_e(new Vec3(pos.func_177958_n() + 0.5, pos.func_177956_o() + 0.5, pos.func_177952_p() + 0.5)) > 20.25)) {
                     for (EnumFacing facing : EnumFacing.values()) {
                        BlockPos anchor = pos.func_177972_a(facing);
                        if (canBePlacedOn(anchor) && !isContainer(BlockUtils.getBlock(anchor))) {
                           double distance = eye.func_72436_e(
                              new Vec3(anchor.func_177958_n() + 0.5, anchor.func_177956_o() + 0.5, anchor.func_177952_p() + 0.5)
                           );
                           if (distance < bestDistance) {
                              bestDistance = distance;
                              best = new Scaffold2Moonlight.PlaceData(anchor, facing.func_176734_d());
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private static boolean isAir(BlockPos pos) {
      if (mc.field_71441_e == null) {
         return false;
      }

      Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
      return block == Blocks.field_150350_a || block.func_149688_o().func_76222_j();
   }

   private static boolean canBePlacedOn(BlockPos pos) {
      if (mc.field_71441_e == null) {
         return false;
      }

      Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
      return block.func_149688_o().func_76230_c() && block.func_149688_o().func_76220_a() && block != Blocks.field_150350_a;
   }

   private static boolean isContainer(Block block) {
      return BlockUtils.isContainer(block) || block == Blocks.field_150462_ai;
   }

   private void computeRotation() {
      if (this.data != null) {
         switch (this.rotationIndex()) {
            case 0:
               this.rotation = RotationUtils.toBlock(this.data.blockPos, this.data.facing);
               break;
            case 1:
               this.rotation = RotationUtils.toBlock(this.data.blockPos);
               break;
            case 2:
               this.rotation = this.bestRotation(this.data);
               break;
            case 3:
               this.rotation = RotationUtils.toVec(this.smartCenter(this.data));
               break;
            case 4:
               this.rotation = new float[]{
                  MathHelper.func_76142_g(PlayerUtils.movementAngle() + 180.0F), (float)(75.0 + Math.random() + this.offGroundTicks * 0.2)
               };
               break;
            case 5:
               this.rotation = RotationUtils.toVec(this.hitVecOptimized(this.data));
               break;
            case 6:
               float god = PlayerUtils.movementAngle() + 180.0F;
               if (PlayerUtils.direction().diagonal) {
                  god += 0.0F;
               }

               god = Math.round(god / 45.0F) * 45.0F;
               this.rotation = this.pitchSearch(god, this.data);
               break;
            case 7:
               this.rotation = this.pitchSearch(PlayerUtils.movementAngle() + (float)this.customYaw.getInput(), this.data);
               break;
            case 8:
               float[] smart = RotationUtils.toVec(this.smartCenter(this.data));
               this.rotation = new float[]{mc.field_71439_g.field_70177_z, 180.0F - smart[1]};
               break;
            case 9:
               float dir = PlayerUtils.movementAngle();
               float faceYaw = RotationUtils.toBlock(this.data.blockPos, this.data.facing)[0];
               float plus = MathHelper.func_76142_g(faceYaw - dir - 118.0F);
               float minus = MathHelper.func_76142_g(faceYaw - dir + 118.0F);
               this.rotation = new float[]{Math.abs(plus) < Math.abs(minus) ? dir + 118.0F : dir - 118.0F, this.bestRotation(this.data)[1]};
               break;
            case 10:
               this.derpYaw += 30.0F;
               this.rotation = new float[]{this.derpYaw, 85.0F};
               break;
            case 11:
               float[] target = RotationUtils.toVec(this.smartCenter(this.data));
               if (Math.abs(MathHelper.func_76142_g(target[0] - mc.field_71439_g.field_70177_z)) > 135.0F) {
                  this.rotation = new float[]{target[0] + 180.0F, 180.0F - target[1]};
               } else {
                  this.rotation = target;
               }
               break;
            default:
               this.rotation = RotationUtils.toBlock(this.data.blockPos, this.data.facing);
         }

         if (this.smoothRotations.isToggled() && this.modeIndex() == 1) {
            this.smoothRotation = this.smoothToward(this.smoothRotation, this.rotation);
         }

         if (this.applyGcd.isToggled()) {
            this.rotation = gcd(this.rotation);
         }

         if (this.rotation != null) {
            this.rotation[1] = MathHelper.func_76131_a(this.rotation[1], -90.0F, 90.0F);
         }
      }
   }

   private float[] pitchSearch(float yaw, Scaffold2Moonlight.PlaceData placeData) {
      float start = (float)this.minPitch.getInput();
      float end = (float)this.maxPitch.getInput();
      float[] fallback = new float[]{yaw, start};

      for (float pitch = start; pitch < end; pitch += 0.5F) {
         if (PlayerUtils.rayTraceBlock(placeData.blockPos, placeData.facing, mc.field_71442_b.func_78757_d(), yaw, pitch) != null) {
            return new float[]{yaw, pitch};
         }

         fallback[1] = pitch;
      }

      return fallback;
   }

   private float[] bestRotation(Scaffold2Moonlight.PlaceData placeData) {
      float[] base = RotationUtils.toBlock(placeData.blockPos, placeData.facing);
      float[] best = base;
      double bestDiff = this.rotationDifference(base);

      for (Vec3 point : RotationUtils.facePoints(placeData.blockPos, placeData.facing)) {
         float[] candidate = RotationUtils.toVec(point);
         if (PlayerUtils.rayTraceBlock(placeData.blockPos, placeData.facing, mc.field_71442_b.func_78757_d(), candidate[0], candidate[1]) != null) {
            double diff = this.rotationDifference(candidate);
            if (diff < bestDiff) {
               bestDiff = diff;
               best = candidate;
            }
         }
      }

      return best;
   }

   private double rotationDifference(float[] target) {
      float[] current = RotationUtils.currentRotation();
      double dy = Math.abs(MathHelper.func_76142_g(target[0] - current[0]));
      double dp = Math.abs(target[1] - current[1]);
      return dy * dy + dp * dp;
   }

   private Vec3 hitVecOptimized(Scaffold2Moonlight.PlaceData placeData) {
      Vec3 eye = mc.field_71439_g.func_174824_e(1.0F);
      AxisAlignedBB box = new AxisAlignedBB(placeData.blockPos, placeData.blockPos.func_177982_a(1, 1, 1));
      double x = MathHelper.func_151237_a(eye.field_72450_a, box.field_72340_a + 0.05, box.field_72336_d - 0.05);
      double y = MathHelper.func_151237_a(eye.field_72448_b, box.field_72338_b + 0.05, box.field_72337_e - 0.05);
      double z = MathHelper.func_151237_a(eye.field_72449_c, box.field_72339_c + 0.05, box.field_72334_f - 0.05);
      if (placeData.facing.func_176740_k() == Axis.X) {
         x = placeData.facing.func_82601_c() > 0 ? box.field_72336_d : box.field_72340_a;
      } else if (placeData.facing.func_176740_k() == Axis.Y) {
         y = placeData.facing.func_96559_d() > 0 ? box.field_72337_e : box.field_72338_b;
      } else {
         z = placeData.facing.func_82599_e() > 0 ? box.field_72334_f : box.field_72339_c;
      }

      return new Vec3(x, y, z);
   }

   private Vec3 facePoint(Scaffold2Moonlight.PlaceData placeData) {
      BlockPos pos = placeData.blockPos;
      return new Vec3(
         pos.func_177958_n() + 0.5 + placeData.facing.func_82601_c() * 0.5,
         pos.func_177956_o() + 0.5 + placeData.facing.func_96559_d() * 0.5,
         pos.func_177952_p() + 0.5 + placeData.facing.func_82599_e() * 0.5
      );
   }

   private Vec3 smartCenter(Scaffold2Moonlight.PlaceData placeData) {
      AxisAlignedBB box = BlockUtils.getBlock(placeData.blockPos).func_180646_a(mc.field_71441_e, placeData.blockPos);
      double x = (box.field_72340_a + box.field_72336_d) / 2.0;
      double y = (box.field_72338_b + box.field_72337_e) / 2.0;
      double z = (box.field_72339_c + box.field_72334_f) / 2.0;
      switch (placeData.facing) {
         case UP:
            return new Vec3(x, box.field_72337_e, z);
         case DOWN:
            return new Vec3(x, box.field_72338_b, z);
         case NORTH:
            return new Vec3(x, y, box.field_72339_c);
         case SOUTH:
            return new Vec3(x, y, box.field_72334_f);
         case WEST:
            return new Vec3(box.field_72340_a, y, z);
         case EAST:
            return new Vec3(box.field_72336_d, y, z);
         default:
            return new Vec3(x, y, z);
      }
   }

   private float[] smoothToward(float[] current, float[] target) {
      float yaw = approach(current[0], target[0], (float)this.maxYawSpeed.getInput());
      float pitch = approach(current[1], target[1], (float)this.maxPitchSpeed.getInput());
      return new float[]{yaw, pitch};
   }

   private static float approach(float from, float to, float speed) {
      float diff = MathHelper.func_76142_g(to - from);
      return Math.abs(diff) <= speed ? to : from + Math.signum(diff) * speed;
   }

   private static float[] gcd(float[] rot) {
      float sensitivity = mc.field_71474_y.field_74341_c * 0.6F + 0.2F;
      double step = sensitivity * sensitivity * sensitivity * 1.2;
      float[] current = RotationUtils.currentRotation();
      float yaw = current[0] + (float)(Math.round(MathHelper.func_76142_g(rot[0] - current[0]) / step) * step);
      float pitch = current[1] + (float)(Math.round((rot[1] - current[1]) / step) * step);
      return new float[]{yaw, pitch};
   }

   public float[] serverRotation() {
      if (this.active && this.data != null && this.canPlace) {
         float[] out = this.smoothRotations.isToggled() && this.modeIndex() == 1 ? this.smoothRotation : this.rotation;
         return out == null ? null : new float[]{out[0], out[1]};
      } else {
         return null;
      }
   }

   private boolean placeNow() {
      if (this.canPlace && this.data != null) {
         if (this.addonRayTrace.isToggled()
            && PlayerUtils.rayTraceBlock(this.data.blockPos, this.data.facing, mc.field_71442_b.func_78757_d(), this.rotation[0], this.rotation[1]) == null) {
            return false;
         }

         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(this.blockSlot);
         if (stack != null && stack.field_77994_a > 0) {
            Vec3 hitVec = this.facePoint(this.data);
            MovingObjectPosition hit = new MovingObjectPosition(MovingObjectType.BLOCK, hitVec, this.data.facing, this.data.blockPos);
            if (this.placeModeIndex() == 1) {
               PlayerUtils.sendPlace(hit, stack);
            } else {
               PlayerUtils.place(hit, stack);
            }

            if (this.addonSwing.isToggled()) {
               mc.field_71439_g.func_71038_i();
               mc.func_175597_ag().func_78444_b();
            } else {
               PlayerUtils.swing(true, true);
            }

            this.blocksPlaced++;
            this.placed = true;
            this.previousBlock = this.data.blockPos;
            this.underPos = null;
            if (this.towering() && mc.field_71439_g.field_70122_E) {
               PlayerUtils.jump();
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean rescueCheck() {
      if (this.stuckRescue.isToggled() && !mc.field_71439_g.field_70122_E && this.stuckBudget > 0) {
         boolean knockback = this.knockbackRescue.isToggled() && this.bigVelocityTicks > 0 && mc.field_71439_g.field_70181_x < 0.0;
         if (knockback || this.data != null && !(mc.field_71439_g.field_70181_x >= -0.1)) {
            if (this.landsWithin(2)) {
               return false;
            }

            Scaffold2Moonlight.PlaceData rescue = this.fallSearch();
            if (rescue == null) {
               return false;
            }

            if (!knockback) {
               Scaffold2Moonlight.Fall fall = new Scaffold2Moonlight.Fall();
               fall.advance();
               fall.advance();
               if (rescue.blockPos.func_177956_o() <= fall.y) {
                  return false;
               }
            }

            ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(this.blockSlot);
            if (stack == null) {
               return false;
            }

            MovingObjectPosition hit = new MovingObjectPosition(MovingObjectType.BLOCK, this.facePoint(rescue), rescue.facing, rescue.blockPos);
            PlayerUtils.sendPlace(hit, stack);
            this.rescueBlocks++;
            this.stuckBudget--;
            this.rotation = new float[]{RotationUtils.toVec(this.facePoint(rescue))[0], (float)(80.0 + Math.random())};
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean landsWithin(int ticks) {
      AxisAlignedBB box = mc.field_71439_g.func_174813_aQ();
      double mx = mc.field_71439_g.field_70159_w;
      double my = mc.field_71439_g.field_70181_x;
      double mz = mc.field_71439_g.field_70179_y;
      double dx = 0.0;
      double dy = 0.0;
      double dz = 0.0;

      for (int i = 0; i < ticks; i++) {
         dx += mx;
         dy += my;
         dz += mz;
         mx *= 0.91;
         mz *= 0.91;
         my = (my - 0.08) * 0.98;
      }

      AxisAlignedBB moved = box.func_72317_d(dx, 0.0, dz).func_72321_a(0.0, dy, 0.0);

      for (AxisAlignedBB other : mc.field_71441_e.func_72945_a(mc.field_71439_g, moved)) {
         if (other.field_72337_e <= box.field_72338_b + 0.001) {
            return true;
         }
      }

      return false;
   }

   public void onVelocity(double motionX, double motionZ) {
      if (Math.hypot(motionX, motionZ) >= 1.5) {
         this.bigVelocityTicks = 60;
      }
   }

   public void postInput() {
      if (this.active) {
         if (this.addonSprint.isToggled()) {
            mc.field_71439_g.func_70031_b(true);
         }

         if (this.addonKeepY.isToggled() && mc.field_71439_g.field_70122_E && PlayerUtils.isMoving() && !this.towering() && !this.towerMoving()) {
            PlayerUtils.jump();
         }

         if (this.addonJump.isToggled()
            && mc.field_71439_g.field_70122_E
            && !mc.field_71474_y.field_74314_A.func_151470_d()
            && PlayerUtils.isMoving()
            && !mc.field_71439_g.func_70093_af()
            && this.blocksPlaced >= (int)this.blocksToJump.getInput()) {
            PlayerUtils.jump();
            this.blocksPlaced = 0;
         }

         if (this.addonSneak.isToggled()) {
            this.sneakAddon();
         }

         if (this.addonSafeWalk.isToggled() && mc.field_71439_g.field_70122_E) {
            mc.field_71439_g.field_71158_b.field_78899_d = true;
         } else if (this.addonSafeWalkNoData.isToggled() && this.data == null) {
            mc.field_71439_g.field_71158_b.field_78899_d = true;
         }

         if (this.addonAdStrafe.isToggled()
            && PlayerUtils.isMoving()
            && !PlayerUtils.direction().diagonal
            && mc.field_71462_r == null
            && !mc.field_71474_y.field_74314_A.func_151470_d()
            && mc.field_71439_g.field_70122_E) {
            this.adStrafe();
         }

         if (this.sprintBoost.isToggled() && mc.field_71439_g.field_70122_E && this.modeIndex() != 1) {
            mc.field_71439_g.field_70159_w *= 1.14;
            mc.field_71439_g.field_70179_y *= 1.14;
         }

         if (this.towerModeIndex() == 1 && this.towering() && !mc.field_71439_g.func_70644_a(Potion.field_76430_j)) {
            mc.field_71439_g.field_70181_x = 0.42;
         }

         if (this.towerMoveIndex() == 1 && this.towerMoving() && !mc.field_71439_g.func_70644_a(Potion.field_76430_j)) {
            mc.field_71439_g.field_70181_x = 0.42;
         }

         if (this.towerMoveIndex() == 2 && this.towerMoving() && this.offGroundTicks == 1) {
            mc.field_71439_g.field_70181_x += 0.057;
            if (!this.towerMoveNoSpeed.isToggled()) {
               Scaffold2Moonlight.MoveUtilsBridge.strafe(Math.max(Scaffold2Moonlight.MoveUtilsBridge.speed(), 0.33));
            }
         }
      }
   }

   private void sneakAddon() {
      BlockPos below = new BlockPos(mc.field_71439_g).func_177977_b();
      double distance = 0.5;

      for (EnumFacing facing : EnumFacing.values()) {
         if (facing.func_176740_k() != Axis.Y) {
            BlockPos neighbor = below.func_177972_a(facing);
            if (!BlockUtils.isReplaceable(neighbor)) {
               double d = facing.func_176740_k() == Axis.Z
                  ? Math.abs(neighbor.func_177952_p() + 0.5 - mc.field_71439_g.field_70161_v)
                  : Math.abs(neighbor.func_177958_n() + 0.5 - mc.field_71439_g.field_70165_t) - 0.5;
               if (d < distance) {
                  distance = d;
               }
            }
         }
      }

      if (mc.field_71439_g.field_70122_E
         && (BlockUtils.isReplaceable(below) || distance < this.sneakDistance.getInput())
         && this.blocksPlaced == (int)this.blocksToSneak.getInput()) {
         mc.field_71439_g.field_71158_b.field_78899_d = true;
      }

      if (this.blocksPlaced > (int)this.blocksToSneak.getInput()) {
         this.blocksPlaced = 0;
      }
   }

   private void adStrafe() {
      BlockPos pos = new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u - 0.5, mc.field_71439_g.field_70161_v);
      EnumFacing facing = horizontalFacing(mc.field_71439_g.field_70177_z + 180.0F);
      float strafe = 0.0F;
      if (facing == EnumFacing.EAST) {
         strafe = pos.func_177952_p() + 0.5 > mc.field_71439_g.field_70161_v ? 1.0F : -1.0F;
      } else if (facing == EnumFacing.WEST) {
         strafe = pos.func_177952_p() + 0.5 < mc.field_71439_g.field_70161_v ? 1.0F : -1.0F;
      } else if (facing == EnumFacing.SOUTH) {
         strafe = pos.func_177958_n() + 0.5 < mc.field_71439_g.field_70165_t ? 1.0F : -1.0F;
      } else {
         strafe = pos.func_177958_n() + 0.5 > mc.field_71439_g.field_70165_t ? 1.0F : -1.0F;
      }

      mc.field_71439_g.field_71158_b.field_78902_a = strafe;
   }

   private void applyFov() {
      if (PlayerUtils.isMoving()) {
         double value = this.fovValue.getInput() + PlayerUtils.speedLevel() * 0.13;
         if (Math.abs(value - this.lastFovValue) > 0.001) {
            this.lastFovValue = value;
            mc.field_71474_y.field_74334_X = (float)value;
         }
      }
   }

   public void render3d() {
      if (this.active && this.addonTargetEsp.isToggled() && this.data != null) {
         Render3D.block(this.data.blockPos, RenderUtils.withAlpha(Theme.scheme().primary, 120), true, true);
      }
   }

   boolean countVisible() {
      return this.active && this.counterIndex() != 0;
   }

   public void renderCount(boolean transitioning) {
      if ((this.active || transitioning) && this.counterIndex() != 0) {
         int count = this.countBlocks();
         float centerX = RenderUtils.scaledWidth / 2.0F;
         float y = RenderUtils.scaledHeight / 2.0F + 15.0F;
         if (this.counterIndex() == 1) {
            String text = count + " Blocks";
            int textWidth = mc.field_71466_p.func_78256_a(text);
            float left = centerX - textWidth / 2.0F;
            UI.drawHudLabelBackdrop(mc.field_71466_p, text, left, y, 255);
            mc.field_71466_p.func_175065_a(text, left, y, count < 16 ? -44976 : (count < 32 ? -9136 : -1), true);
         } else {
            ItemStack stack = mc.field_71439_g.func_70694_bm();
            String label = "Blocks";
            String value = String.valueOf(count);
            float labelWidth = mc.field_71466_p.func_78256_a(label);
            float valueWidth = mc.field_71466_p.func_78256_a(value);
            float pad = 5.0F;
            float width = 22.0F + pad + labelWidth + 3.0F + valueWidth + pad;
            float height = 26.0F;
            float x = centerX - width / 2.0F;
            if (!UI.drawSoftHudBackdrop(x, y, width, height, 6.0F, -15395555)) {
               RenderUtils.roundedRect(x, y, x + width, y + height, 6.0F, -1778384896);
            }

            if (ItemUtils.isScaffoldBlock(stack)) {
               RenderUtils.drawItem(stack, x + 4.0F, y + 5.0F);
            }

            float textY = y + height / 2.0F - 3.0F;
            mc.field_71466_p.func_175065_a(label, x + 4.0F + 18.0F + pad, textY, -2302756, true);
            mc.field_71466_p.func_175065_a(value, x + 4.0F + 18.0F + pad + labelWidth + 3.0F, textY, count < 16 ? -44976 : (count < 32 ? -9136 : -1), true);
         }
      }
   }

   private static EnumFacing horizontalFacing(float yaw) {
      return EnumFacing.func_176731_b(MathHelper.func_76128_c(yaw * 4.0F / 360.0F + 0.5) & 3);
   }

   private int modeIndex() {
      return (int)this.mode.getInput();
   }

   private int switchIndex() {
      return (int)this.switchBlock.getInput();
   }

   private int placeModeIndex() {
      return (int)this.placeMode.getInput();
   }

   private int tellyTimingIndex() {
      return (int)this.tellyTiming.getInput();
   }

   private int rotationIndex() {
      return (int)this.rotations.getInput();
   }

   private int keepYModeIndex() {
      return (int)this.keepYMode.getInput();
   }

   private int towerModeIndex() {
      return (int)this.tower.getInput();
   }

   private int towerMoveIndex() {
      return (int)this.towerMove.getInput();
   }

   private int counterIndex() {
      return (int)this.counter.getInput();
   }

   private static final class Fall {
      double y = Scaffold2Moonlight.mc.field_71439_g.field_70163_u;
      double motionY = Scaffold2Moonlight.mc.field_71439_g.field_70181_x;

      Fall() {
      }

      void advance() {
         this.y = this.y + this.motionY;
         this.motionY = (this.motionY - 0.08) * 0.98;
      }
   }

   private static final class MoveUtilsBridge {
      static void strafe(double speed) {
         MoveUtils.strafe(speed);
      }

      static double speed() {
         return MoveUtils.speed();
      }
   }

   private static final class PacketUtilsBridge {
      static void sendSlot(int slot) {
         PlayerUtils.sendSlot(slot);
      }
   }

   private static final class PlaceData {
      final BlockPos blockPos;
      final EnumFacing facing;

      PlaceData(BlockPos blockPos, EnumFacing facing) {
         this.blockPos = blockPos;
         this.facing = facing;
      }
   }
}
