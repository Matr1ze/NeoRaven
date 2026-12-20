package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;

public final class Scaffold2Rise {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final int MODE_NORMAL = 0;
   private static final int MODE_GODBRIDGE = 1;
   private static final int MODE_BREESILY = 2;
   private static final int MODE_SNAP = 3;
   private static final int MODE_TELLY = 4;
   private static final int MODE_EAGLE = 5;
   private static final int SAME_Y_OFF = 0;
   private static final int SAME_Y_ON = 1;
   private static final int SAME_Y_AUTO_JUMP = 2;
   private static final int RAY_OFF = 0;
   private static final int RAY_NORMAL = 1;
   private static final int RAY_STRICT = 2;
   private final Scaffold2Module host;
   private final List<Setting> settings = new ArrayList<>();
   private final SliderSetting mode = this.mode("Mode", 4, "Normal", "Godbridge", "Breesily", "Snap", "Telly", "Eagle");
   private final SliderSetting rotationMode = this.mode("Rotation Mode", 0, "Normal", "Grim");
   private final SliderSetting rayCast = this.mode("Ray Cast", 2, "Off", "Normal", "Strict");
   private final SliderSetting sprint = this.mode("Sprint", 1, "Disabled", "Normal", "Legit");
   private final SliderSetting tower = this.mode("Tower", 0, "Disabled", "Normal", "Vanilla");
   private final SliderSetting sameY = this.mode("Same Y", 0, "Off", "On", "Auto Jump");
   private final SliderSetting rotationSpeedMin = this.slider("Rotation Speed (min)", 5.0, 1.0, 10.0, 1.0, "");
   private final SliderSetting rotationSpeedMax = this.slider("Rotation Speed (max)", 10.0, 1.0, 10.0, 1.0, "");
   private final SliderSetting placeDelayMin = this.slider("Place Delay (min)", 0.0, 0.0, 5.0, 1.0, "");
   private final SliderSetting placeDelayMax = this.slider("Place Delay (max)", 0.0, 0.0, 5.0, 1.0, "");
   private final SliderSetting expand = this.slider("Expand", 0.0, 0.0, 4.0, 1.0, "");
   private final ButtonSetting movementCorrection = this.flag("Movement Correction", true);
   private final ButtonSetting safeWalk = this.flag("Safe Walk", true);
   private final ButtonSetting sneak = this.flag("Sneak", false);
   private final SliderSetting startSneaking = this.slider("Start Sneaking", 0.0, 0.0, 5.0, 1.0, "");
   private final SliderSetting stopSneaking = this.slider("Stop Sneaking", 0.0, 0.0, 5.0, 1.0, "");
   private final SliderSetting sneakEvery = this.slider("Sneak every x blocks", 1.0, 1.0, 10.0, 1.0, "");
   private final SliderSetting sneakingSpeed = this.slider("Sneaking Speed", 0.2, 0.2, 1.0, 0.05, "x");
   private final ButtonSetting tellyOnlyOnRightClick = this.flag("Telly Only on Right Click", false);
   private final ButtonSetting render = this.flag("Render", true);
   private final SliderSetting yawOffset = this.mode("Yaw Offset", 0, "0", "45", "-45");
   private final ButtonSetting upSideDown = this.flag("Up Side Down", false);
   private final ButtonSetting bypassRaycastWhenFalling = this.flag("Bypass Raycast When Falling", false);
   private final ButtonSetting advanced = this.flag("Advanced", false);
   private boolean active;
   private int blockSlot = -1;
   private int oldSlot = -1;
   private double startY;
   private int tellyTicks;
   private int offGroundTicks;
   private int onGroundTicks;
   private int blocksPlaced;
   private int placeCooldown;
   private int sneakTicks;
   private int blocksUntilSneak;
   private BlockPos targetBlock;
   private Scaffold2Rise.PlaceData data;
   private float targetYaw;
   private float targetPitch = 90.0F;
   private float currentYaw;
   private float currentPitch = 90.0F;
   private float randomYawOffset;
   private float randomPitchOffset;
   private boolean canPlace;
   private boolean placedThisTick;
   private int renderTicks;
   private static Scaffold2Rise last;
   private static final EnumFacing[] RISE_FACINGS = new EnumFacing[]{EnumFacing.EAST, EnumFacing.WEST, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.UP};
   private static final BlockPos[] RISE_OFFSETS = new BlockPos[]{
      new BlockPos(-1, 0, 0), new BlockPos(1, 0, 0), new BlockPos(0, 0, 1), new BlockPos(0, 0, -1), new BlockPos(0, -1, 0)
   };

   public Scaffold2Rise(Scaffold2Module host) {
      this.host = host;
      last = this;
   }

   public static String instanceState() {
      return last == null ? "none" : last.debugState();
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

   public boolean isActive() {
      return this.active;
   }

   public boolean movementFixDisabled() {
      return !this.movementCorrection.isToggled();
   }

   public int modeIndex() {
      return (int)this.mode.getInput();
   }

   private int sameYIndex() {
      return (int)this.sameY.getInput();
   }

   private int rayIndex() {
      return (int)this.rayCast.getInput();
   }

   private int towerIndex() {
      return (int)this.tower.getInput();
   }

   private int yawOffsetIndex() {
      return (int)this.yawOffset.getInput();
   }

   public void onEnable() {
      if (mc.field_71439_g != null) {
         this.active = false;
         this.blockSlot = -1;
         this.oldSlot = mc.field_71439_g.field_71071_by.field_70461_c;
         this.startY = Math.floor(mc.field_71439_g.field_70163_u);
         this.tellyTicks = 0;
         this.offGroundTicks = 0;
         this.onGroundTicks = 0;
         this.blocksPlaced = 0;
         this.placeCooldown = 0;
         this.sneakTicks = -1;
         this.blocksUntilSneak = 0;
         this.targetBlock = null;
         this.data = null;
         this.targetYaw = mc.field_71439_g.field_70177_z - 180.0F + this.yawOffsetDegrees();
         this.targetPitch = 90.0F;
         this.currentYaw = this.targetYaw;
         this.currentPitch = this.targetPitch;
         this.randomYawOffset = (float)((Math.random() - 0.5) * 3.0);
         this.randomPitchOffset = (float)((Math.random() - 0.5) * 3.0);
         this.canPlace = true;
         this.placedThisTick = false;
      }
   }

   public void onDisable() {
      if (mc.field_71439_g != null) {
         mc.field_71439_g.field_71158_b.field_78899_d = false;
         if (this.oldSlot != -1 && mc.field_71439_g.field_71071_by.field_70461_c != this.oldSlot) {
            PlayerUtils.setSlot(this.oldSlot, true);
         }
      }

      this.oldSlot = -1;
      this.active = false;
      this.data = null;
      this.targetBlock = null;
      this.blocksPlaced = 0;
      this.sneakTicks = -1;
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

            this.blockSlot = slot;
            if (mc.field_71439_g.field_71071_by.field_70461_c != this.blockSlot) {
               PlayerUtils.setSlot(this.blockSlot, true);
            }

            if (mc.field_71439_g.field_70122_E) {
               this.startY = Math.floor(mc.field_71439_g.field_70163_u);
            }

            this.applySprint();
            this.applySameY();
            this.computeTarget();
            this.computeCanPlace();
            this.updateRotation();
            this.place();
            this.applySneak();
            if (this.placeCooldown > 0) {
               this.placeCooldown--;
            }

            this.renderTicks++;
         }
      } else {
         this.stop();
      }
   }

   private void begin() {
      this.active = true;
      this.oldSlot = mc.field_71439_g.field_71071_by.field_70461_c;
      this.startY = Math.floor(mc.field_71439_g.field_70163_u);
      this.currentYaw = this.targetYaw = mc.field_71439_g.field_70177_z - 180.0F + this.yawOffsetDegrees();
      this.currentPitch = this.targetPitch = 90.0F;
      this.blocksPlaced = 0;
      this.placeCooldown = 0;
      this.sneakTicks = -1;
      this.blocksUntilSneak = 0;
   }

   private void stop() {
      this.active = false;
      if (mc.field_71439_g != null) {
         mc.field_71439_g.field_71158_b.field_78899_d = false;
         if (this.oldSlot != -1 && mc.field_71439_g.field_71071_by.field_70461_c != this.oldSlot) {
            PlayerUtils.setSlot(this.oldSlot, true);
         }
      }

      this.oldSlot = -1;
      this.data = null;
      this.targetBlock = null;
      this.canPlace = false;
      this.blocksPlaced = 0;
   }

   private float yawOffsetDegrees() {
      String name = this.yawOffset.options == null ? "0" : this.yawOffset.options[this.yawOffsetIndex()];
      return Float.parseFloat(name);
   }

   private void computeTarget() {
      double baseY = mc.field_71439_g.func_174813_aQ().field_72338_b;
      boolean keepLayer = this.sameYIndex() != 0 || this.modeIndex() != 0;
      if (keepLayer && !mc.field_71474_y.field_74314_A.func_151470_d() && !this.towering()) {
         baseY = this.startY;
      }

      this.targetBlock = new BlockPos(mc.field_71439_g.field_70165_t, baseY, mc.field_71439_g.field_70161_v).func_177977_b();
      this.data = this.risePlaceData(this.targetBlock);
      if (this.data == null) {
         this.data = Scaffold2Rise.PlaceData.INVALID;
      }
   }

   private void computeCanPlace() {
      this.canPlace = true;
      if (!this.data.getValid()) {
         this.canPlace = false;
      } else {
         switch (this.modeIndex()) {
            case 3:
               this.canPlace = !mc.field_71439_g.field_70122_E || mc.field_71439_g.field_70181_x < -0.1;
               break;
            case 4:
               this.canPlace = this.tellyReady();
               break;
            case 5:
               this.canPlace = !mc.field_71439_g.func_70093_af();
         }

         if (this.tellyOnlyOnRightClick.isToggled() && this.modeIndex() == 4 && !mc.field_71474_y.field_74313_G.func_151470_d()) {
            this.canPlace = false;
         }
      }
   }

   private boolean tellyReady() {
      if (mc.field_71439_g.field_70122_E) {
         return false;
      } else if (this.modeIndex() != 4) {
         return true;
      } else {
         return this.offGroundTicks >= 1 + this.tellyTicks ? true : mc.field_71439_g.func_174813_aQ().field_72338_b < this.startY - 0.5;
      }
   }

   private void applySameY() {
      if (this.sameYIndex() == 2
         && mc.field_71439_g.field_70122_E
         && PlayerUtils.isMoving()
         && !mc.field_71474_y.field_74314_A.func_151470_d()
         && !this.towering()) {
         PlayerUtils.jump();
      }

      if (this.modeIndex() == 4 && mc.field_71439_g.field_70122_E && PlayerUtils.isMoving() && !mc.field_71474_y.field_74314_A.func_151470_d()) {
         this.tellyTicks = MathUtils.randomInt(0, 1);
         PlayerUtils.jump();
      }
   }

   private void applySprint() {
      int index = (int)this.sprint.getInput();
      if (index == 0) {
         mc.field_71439_g.func_70031_b(false);
      } else if (index == 1) {
         mc.field_71439_g.func_70031_b(true);
      } else if (index == 2) {
         mc.field_71439_g.func_70031_b(mc.field_71439_g.field_70122_E && PlayerUtils.isMoving());
      }
   }

   private boolean towering() {
      return this.towerIndex() != 0 && PlayerUtils.jumpKeyDown() && !PlayerUtils.isMoving();
   }

   private Scaffold2Rise.PlaceData risePlaceData(BlockPos target) {
      if (target != null && mc.field_71441_e != null) {
         Scaffold2Rise.PlaceData best = null;
         double bestScore = -Double.MAX_VALUE;
         Vec3 player = new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v);

         for (int i = 0; i < RISE_OFFSETS.length; i++) {
            BlockPos anchor = target.func_177971_a(RISE_OFFSETS[i]);
            if (isSolid(anchor)) {
               EnumFacing facing = RISE_FACINGS[i];
               Vec3 normal = new Vec3(facing.func_82601_c(), facing.func_96559_d(), facing.func_82599_e());
               Vec3 toPlayer = new Vec3(
                  player.field_72450_a - (anchor.func_177958_n() + 0.5),
                  player.field_72448_b - (anchor.func_177956_o() + 0.5),
                  player.field_72449_c - (anchor.func_177952_p() + 0.5)
               );
               double length = toPlayer.func_72433_c();
               double score = length < 1.0E-6 ? 0.0 : normal.func_72430_b(toPlayer) / length;
               if (score > bestScore) {
                  bestScore = score;
                  best = new Scaffold2Rise.PlaceData(anchor, facing);
               }
            }
         }

         if (best != null) {
            return best;
         }

         for (int i = 0; i < RISE_OFFSETS.length; i++) {
            BlockPos near = target.func_177971_a(RISE_OFFSETS[i]);

            for (int j = 0; j < RISE_OFFSETS.length; j++) {
               BlockPos anchor = near.func_177971_a(RISE_OFFSETS[j]);
               if (isSolid(anchor)) {
                  return new Scaffold2Rise.PlaceData(anchor, RISE_FACINGS[j]);
               }
            }
         }

         return Scaffold2Rise.PlaceData.INVALID;
      } else {
         return Scaffold2Rise.PlaceData.INVALID;
      }
   }

   private static boolean isSolid(BlockPos pos) {
      Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
      return block.func_149688_o().func_76220_a()
         && block != Blocks.field_150350_a
         && !block.func_149688_o().func_76222_j()
         && !BlockUtils.isInteractable(block);
   }

   private void updateRotation() {
      if (this.data.getValid()) {
         float[] face = RotationUtils.toBlock(this.data.blockPos, this.data.facing);
         float yaw;
         float pitch;
         if (!PlayerUtils.isMoving()) {
            yaw = face[0];
            pitch = face[1];
         } else if (this.modeIndex() == 1) {
            yaw = Math.round((PlayerUtils.movementAngle() + 180.0F) / 45.0F) * 45.0F;
            pitch = (float)MathUtils.randomBetween(74.0, 82.0);
         } else if (this.modeIndex() == 4) {
            yaw = PlayerUtils.movementAngle() + 180.0F + this.randomYawOffset;
            if (this.offGroundTicks <= 1) {
               pitch = 90.0F;
            } else if (mc.field_71439_g.field_70181_x > 0.0) {
               pitch = (float)MathUtils.randomBetween(82.0, 88.0);
            } else {
               pitch = (float)MathUtils.randomBetween(72.0, 80.0);
            }
         } else {
            yaw = PlayerUtils.movementAngle() + 180.0F + this.yawOffsetDegrees() + this.randomYawOffset;
            pitch = 90.0F;
         }

         if (this.upSideDown.isToggled()) {
            pitch = -pitch;
         }

         if (!this.hitsFace(yaw, pitch)) {
            float searched = this.findPitch(yaw);
            if (!Float.isNaN(searched)) {
               pitch = searched;
            } else {
               yaw = face[0];
               pitch = face[1];
            }
         }

         this.targetYaw = yaw;
         this.targetPitch = pitch;
         float speed = (float)MathUtils.randomBetween(this.rotationSpeedMin.getInput(), this.rotationSpeedMax.getInput()) * 9.0F;
         this.currentYaw = approach(this.currentYaw, this.targetYaw, speed);
         this.currentPitch = approach(this.currentPitch, this.targetPitch, speed);
         this.currentPitch = MathHelper.func_76131_a(this.currentPitch, -90.0F, 90.0F);
      }
   }

   private float findPitch(float yaw) {
      for (float pitch = 90.0F; pitch >= 40.0F; pitch -= 2.5F) {
         if (this.hitsFace(yaw, pitch)) {
            return pitch;
         }
      }

      return Float.NaN;
   }

   private boolean hitsFace(float yaw, float pitch) {
      return this.data.getValid()
         && PlayerUtils.rayTraceBlock(this.data.blockPos, this.data.facing, mc.field_71442_b.func_78757_d() + this.expandReach(), yaw, pitch) != null;
   }

   private double expandReach() {
      return this.advanced.isToggled() ? this.expand.getInput() * 0.25 : 0.0;
   }

   private static float approach(float from, float to, float speed) {
      float diff = MathHelper.func_76142_g(to - from);
      return Math.abs(diff) <= speed ? to : from + Math.signum(diff) * speed;
   }

   public float[] serverRotation() {
      return this.active && this.data.getValid() && this.canPlace ? new float[]{this.currentYaw, this.currentPitch} : null;
   }

   private void place() {
      if (this.canPlace && this.data.getValid() && this.placeCooldown <= 0 && mc.field_71442_b != null) {
         int ray = this.rayIndex();
         boolean falling = !mc.field_71439_g.field_70122_E && mc.field_71439_g.field_70181_x < -0.1;
         boolean strict = ray == 2 && (!this.bypassRaycastWhenFalling.isToggled() || !falling);
         double reach = mc.field_71442_b.func_78757_d() + this.expandReach();
         MovingObjectPosition hit = null;
         if (strict || ray == 1) {
            hit = PlayerUtils.rayTraceBlock(this.data.blockPos, this.data.facing, reach, this.currentYaw, this.currentPitch);
            if (hit == null) {
               hit = PlayerUtils.rayTraceBlock(this.data.blockPos, this.data.facing, reach, this.targetYaw, this.targetPitch);
            }

            if (hit == null) {
               return;
            }
         }

         Vec3 facePoint = this.facePoint(this.data);
         MovingObjectPosition placement = hit != null ? hit : new MovingObjectPosition(MovingObjectType.BLOCK, facePoint, this.data.facing, this.data.blockPos);
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(this.blockSlot);
         if (stack != null && stack.field_77994_a > 0) {
            if (this.rotationModeIndex() == 1) {
               PacketUtils.sendNoEvent(new C05PacketPlayerLook(this.currentYaw, this.currentPitch, mc.field_71439_g.field_70122_E));
               if (mc.field_71442_b.func_178890_a(mc.field_71439_g, mc.field_71441_e, stack, this.data.blockPos, this.data.facing, facePoint)) {
                  PlayerUtils.swing(true, true);
               }

               PacketUtils.sendNoEvent(
                  new C05PacketPlayerLook(
                     mc.field_71439_g.field_70177_z + (float)(Math.random() * 0.03),
                     MathHelper.func_76131_a(mc.field_71439_g.field_70125_A - (float)Math.random(), -90.0F, 90.0F),
                     mc.field_71439_g.field_70122_E
                  )
               );
            } else {
               PlayerUtils.place(placement, stack);
               PlayerUtils.swing(false, true);
            }

            this.blocksPlaced++;
            this.placeCooldown = MathUtils.randomInt((int)this.placeDelayMin.getInput(), (int)this.placeDelayMax.getInput());
            if (this.towering() && mc.field_71439_g.field_70122_E) {
               PlayerUtils.jump();
            }
         }
      }
   }

   private int rotationModeIndex() {
      return (int)this.rotationMode.getInput();
   }

   private Vec3 facePoint(Scaffold2Rise.PlaceData placeData) {
      BlockPos pos = placeData.blockPos;
      return new Vec3(
         pos.func_177958_n() + 0.5 + placeData.facing.func_82601_c() * 0.5,
         pos.func_177956_o() + 0.5 + placeData.facing.func_96559_d() * 0.5,
         pos.func_177952_p() + 0.5 + placeData.facing.func_82599_e() * 0.5
      );
   }

   private void applySneak() {
      if (this.sneak.isToggled()) {
         if (this.sneakTicks >= 0) {
            if (this.sneakTicks >= (int)this.stopSneaking.getInput()) {
               mc.field_71439_g.field_71158_b.field_78899_d = false;
               this.sneakTicks = -1;
            } else {
               this.sneakTicks++;
            }
         } else if (this.blocksPlaced >= this.blocksUntilSneak + (int)this.sneakEvery.getInput()) {
            int delay = -(this.sneakTicks + 1);
            if (delay < (int)this.startSneaking.getInput()) {
               this.sneakTicks = -(delay + 1);
            } else {
               this.blocksUntilSneak = this.blocksPlaced;
               this.sneakTicks = 0;
               mc.field_71439_g.field_71158_b.field_78899_d = true;
            }
         }

         if (mc.field_71439_g.field_71158_b.field_78899_d && PlayerUtils.isMoving()) {
            mc.field_71439_g.field_71158_b.field_78900_b = mc.field_71439_g.field_71158_b.field_78900_b * (float)this.sneakingSpeed.getInput();
            mc.field_71439_g.field_71158_b.field_78902_a = mc.field_71439_g.field_71158_b.field_78902_a * (float)this.sneakingSpeed.getInput();
         }
      }

      if (this.safeWalk.isToggled() && mc.field_71439_g.field_70122_E && PlayerUtils.nearEdge(0.25) && !mc.field_71474_y.field_74311_E.func_151470_d()) {
         mc.field_71439_g.field_71158_b.field_78899_d = true;
      }
   }

   public void postInput() {
      if (this.active) {
         if (this.towerIndex() == 2 && this.towering() && !mc.field_71439_g.func_70644_a(Potion.field_76430_j)) {
            mc.field_71439_g.field_70181_x = 0.42;
         }
      }
   }

   public void render3d() {
      if (this.active && this.render.isToggled() && this.data.getValid()) {
         Render3D.block(this.data.blockPos, RenderUtils.withAlpha(Theme.scheme().primary, 120), true, true);
      }
   }

   private int findBlockSlot() {
      if (mc.field_71439_g == null) {
         return -1;
      }

      ItemStack held = mc.field_71439_g.field_71071_by.func_70301_a(mc.field_71439_g.field_71071_by.field_70461_c);
      if (ItemUtils.isScaffoldBlock(held)) {
         return mc.field_71439_g.field_71071_by.field_70461_c;
      }

      for (int slot = 0; slot <= 8; slot++) {
         if (ItemUtils.isScaffoldBlock(mc.field_71439_g.field_71071_by.func_70301_a(slot))) {
            return slot;
         }
      }

      return -1;
   }

   public String debugState() {
      return mc.field_71439_g == null
         ? "no-player"
         : "active="
            + this.active
            + " slot="
            + this.blockSlot
            + " can="
            + this.canPlace
            + " data="
            + (this.data != null && this.data.getValid() ? this.data.blockPos + "/" + this.data.facing : "null")
            + " rot="
            + (int)this.currentYaw
            + "/"
            + (int)this.currentPitch
            + " yaw="
            + (int)mc.field_71439_g.field_70177_z
            + " srv="
            + (int)RotationManager.serverYaw
            + " rotating="
            + RotationManager.rotating
            + " noFix="
            + RotationManager.scaffold2NoMovementFix
            + " moveAngle="
            + (int)PlayerUtils.movementAngle()
            + " placed="
            + this.blocksPlaced
            + " startY="
            + this.startY
            + " y="
            + mc.field_71439_g.field_70163_u
            + " z="
            + mc.field_71439_g.field_70161_v
            + " fwd="
            + mc.field_71439_g.field_71158_b.field_78900_b
            + " jump="
            + mc.field_71439_g.field_71158_b.field_78901_c
            + " sneak="
            + mc.field_71439_g.field_71158_b.field_78899_d;
   }

   private static final class PlaceData {
      static final Scaffold2Rise.PlaceData INVALID = new Scaffold2Rise.PlaceData(null, null);
      final BlockPos blockPos;
      final EnumFacing facing;

      PlaceData(BlockPos blockPos, EnumFacing facing) {
         this.blockPos = blockPos;
         this.facing = facing;
      }

      boolean getValid() {
         return this.blockPos != null && this.facing != null;
      }
   }
}
