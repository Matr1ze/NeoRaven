package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.hud.ScaffoldBlockHud;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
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

public final class Scaffold2Module extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final int MODE_TELLY = 0;
   private static final int MODE_SNAP = 1;
   private static final int MODE_NORMAL = 2;
   private static final int JUMP_PARKOUR = 0;
   private static final int JUMP_NORMAL = 1;
   private static final int JUMP_NONE = 2;
   private static final int SLOT_FARTHEST = 0;
   private static final int SLOT_MOST = 1;
   private static final int STYLE_RETRO = 0;
   private static final int STYLE_OLD = 1;
   private static final int HUD_CLASSIC = 1;
   private static final int HUD_SOFT_BURST = 2;
   public static Scaffold2Module instance;
   private final List<Setting> ssngSettings = new ArrayList<>();
   private final SliderSetting modeSetting = this.mode("Mode", 0, "Telly", "Snap", "Normal");
   private final ButtonSetting alwaysUpdateRot = this.flag("Always update rotation", false);
   private final SliderSetting placeTick = this.slider("Place tick", 1.0, 1.0, 5.0, 1.0, "");
   private final SliderSetting rotTick = this.slider("Rotation tick", 1.0, 1.0, 5.0, 1.0, "");
   private final ButtonSetting noSwing = this.flag("No swing", false);
   private final ButtonSetting eagle = this.flag("Eagle", false);
   private final ButtonSetting snap = this.flag("Snap", false);
   private final ButtonSetting noUptelly = this.flag("No uptelly", true);
   private final ButtonSetting smoothed = this.flag("Heypixel uptelly", true);
   private final ButtonSetting safeMode = this.flag("Safe mode", false);
   private final ButtonSetting testOnGround = this.flag("Test on ground", false);
   private final ButtonSetting fixRotation = this.flag("Fix rotation", true);
   private final ButtonSetting slowUpTelly = this.flag("Slow uptelly", false);
   private final SliderSetting jumpMode = this.mode("Jump mode", 1, "Parkour", "Normal", "None");
   private final SliderSetting blockSlotMode = this.mode("Block slot mode", 0, "Farthest", "Most blocks");
   private final SliderSetting safeDistance = this.slider("Clutch safe distance", 4.5, 1.0, 5.0, 0.25, "");
   private final ButtonSetting debug = this.flag("Debug", false);
   private final ButtonSetting mark = this.flag("Mark", true);
   private final ColorSetting markSide = this.color("Mark side color", -8630785, 0.0F);
   private final ColorSetting markLine = this.color("Mark line color", -8630785, 0.0F);
   private final ButtonSetting blockCount = this.flag("Block count", true);
   private final SliderSetting blockCountStyle = this.mode("Block count style", 0, "Retro", "Old");
   private final SliderSetting blockCountOffset = this.slider("Block count Y offset", 0.0, 0.0, 200.0, 1.0, "");
   private final ButtonSetting showBlockCount = new ButtonSetting("Show block count", true);
   private final SliderSetting blockHudStyle = new SliderSetting(
      "Block HUD style", "", "", 0.0, 0.0, 2.0, 1.0, new String[]{"Client default", "Classic", "SoftBurst"}, null
   );
   private final SliderSetting blockHudScale = new SliderSetting("Block HUD scale", "", "x", 1.0, 0.5, 2.0, 0.05, null, null);
   private final ColorSetting blockHudColor = new ColorSetting("Block HUD color", -1);
   private final SliderSetting blockHudX = new SliderSetting("Position X", "", "%", 50.0, 0.0, 100.0, 0.1, null, null);
   private final SliderSetting blockHudY = new SliderSetting(
      "Position Y", "", "%", -1.0, -1.0, 100.0, 0.1, null, new HashMap<>(Collections.singletonMap(-1.0, "Auto"))
   );
   private final List<Setting> blockHudSettings = Arrays.asList(
      this.showBlockCount, this.blockHudStyle, this.blockHudScale, this.blockHudColor, this.blockHudX, this.blockHudY
   );
   private final ScaffoldBlockHud blockHud = new ScaffoldBlockHud();
   private int blockSlot = -1;
   private int oldSlot = -1;
   private boolean active;
   private int onGroundTicks;
   private int offGroundTicks;
   private int posY;
   private Scaffold2Module.BlockData blockData;
   private Scaffold2Module.BlockData lastBlockData;
   private float[] lastRotation;
   private float[] pendingRot;
   private int rotateCount;
   private int placedCount;
   private int ups;
   private float lastPlaceYaw = Float.NaN;
   private float lastPlacePitch = Float.NaN;
   private BlockPos lastPlacedPos;
   private int count;
   private int startHotbarCount = 1;
   private String countText;
   private BlockPos cachedPos;
   private EnumFacing cachedFacing;
   private float[] cachedFaceRot;
   private boolean sneakForced;
   private boolean pendingForceRotation;
   private boolean canPlace;
   private final SliderSetting clientSetting = new SliderSetting("Client", "", "", 0.0, 0.0, 2.0, 1.0, new String[]{"Rise", "SSNG", "Moonlight"}, null);
   private Scaffold2Moonlight moon;
   private Scaffold2Rise rise;
   private int activeClient = -1;
   private static final int CLIENT_RISE = 0;
   private static final int CLIENT_SSNG = 1;
   private static final int CLIENT_MOONLIGHT = 2;
   private final HudTransition countTransition = new HudTransition();

   public Scaffold2Module(int key) {
      super("Scaffold2", Category.player, key);
      instance = this;
      this.moon = new Scaffold2Moonlight(this);
      this.rise = new Scaffold2Rise(this);
      this.blockHudStyle.nestInOnyx(this.showBlockCount, "Style");
      this.blockHudScale.nestInOnyx(this.showBlockCount, "HUD scale");
      this.blockHudColor.nestInOnyx(this.showBlockCount, "Color");
      this.blockHudX.nestInOnyx(this.showBlockCount, "Position X");
      this.blockHudY.nestInOnyx(this.showBlockCount, "Position Y");
      this.rebuildSettings();
      this.activeClient = 0;
   }

   @Override
   public ArrayList<Setting> getSettings() {
      this.syncClient();
      return super.getSettings();
   }

   private void rebuildSettings() {
      this.settings.clear();
      this.settings.add(this.clientSetting);
      this.settings.addAll(this.blockHudSettings);
      if (this.clientIndex() == 0) {
         this.settings.addAll(this.rise.settings());
      } else if (this.clientIndex() == 2) {
         this.settings.addAll(this.moon.settings());
      } else {
         this.settings.addAll(this.ssngSettings);
      }
   }

   private void syncClient() {
      int wanted = this.clientIndex();
      if (wanted != this.activeClient) {
         this.stopClient(this.activeClient);
         this.activeClient = wanted;
         this.rebuildSettings();
         if (this.isEnabled()) {
            this.startClient(wanted);
         }
      }
   }

   private void stopClient(int client) {
      if (client == 2) {
         this.moon.onDisableState();
      } else if (client == 0) {
         this.rise.onDisable();
      } else {
         this.stop();
         this.resetSneak();
      }
   }

   private void startClient(int client) {
      if (client == 2) {
         this.moon.onEnable();
      } else if (client == 0) {
         this.rise.onEnable();
      }
   }

   private int clientIndex() {
      return (int)this.clientSetting.getInput();
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.ssngSettings.add(setting);
      return setting;
   }

   private SliderSetting mode(String name, int value, String... options) {
      SliderSetting setting = new SliderSetting(name, "", "", value, 0.0, options.length - 1, 1.0, options, null);
      this.ssngSettings.add(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.ssngSettings.add(setting);
      return setting;
   }

   private ColorSetting color(String name, int value, float hueShift) {
      ColorSetting setting = new ColorSetting(name, value, hueShift);
      this.ssngSettings.add(setting);
      return setting;
   }

   private int modeIndex() {
      return (int)this.modeSetting.getInput();
   }

   private int jumpIndex() {
      return (int)this.jumpMode.getInput();
   }

   private int slotIndex() {
      return (int)this.blockSlotMode.getInput();
   }

   private int styleIndex() {
      return (int)this.blockCountStyle.getInput();
   }

   @Override
   public void onEnable() {
      this.syncClient();
      this.blockHud.start(mc.field_71439_g, this.countHotbarBlocks());
      if (this.clientIndex() == 2) {
         this.moon.onEnable();
      } else if (this.clientIndex() == 0) {
         this.rise.onEnable();
      } else {
         this.active = false;
         this.blockSlot = -1;
         this.oldSlot = mc.field_71439_g == null ? -1 : mc.field_71439_g.field_71071_by.field_70461_c;
         this.blockData = null;
         this.lastBlockData = null;
         this.lastRotation = null;
         this.pendingRot = null;
         this.cachedPos = null;
         this.cachedFacing = null;
         this.cachedFaceRot = null;
         this.rotateCount = 0;
         this.placedCount = 0;
         this.ups = 0;
         this.lastPlaceYaw = Float.NaN;
         this.lastPlacePitch = Float.NaN;
         this.onGroundTicks = mc.field_71439_g != null && mc.field_71439_g.field_70122_E ? 1 : 0;
         this.offGroundTicks = 0;
         this.posY = mc.field_71439_g == null ? 0 : MathHelper.func_76128_c(mc.field_71439_g.field_70163_u - 1.0);
         this.startHotbarCount = 1;
         this.count = 0;
         this.countText = null;
      }
   }

   @Override
   public void onDisable() {
      this.moon.onDisableState();
      this.rise.onDisable();
      this.stop();
      this.resetSneak();
      if (mc.field_71439_g != null && mc.field_71439_g.field_70122_E) {
         mc.field_71439_g.field_70159_w *= 0.75;
         mc.field_71439_g.field_70179_y *= 0.75;
      }

      RotationManager.scaffold2NoMovementFix = false;
   }

   @Override
   public boolean isScaffolding() {
      if (this.clientIndex() == 2) {
         return this.moon.isActive();
      } else {
         return this.clientIndex() == 0 ? this.rise.isActive() : this.active;
      }
   }

   @Override
   public String getInfo() {
      if (this.clientIndex() == 2) {
         int m = (int)this.moon.clientMode().getInput();
         return "ML " + (m == 0 ? "Normal" : (m == 1 ? "Telly" : "Snap"));
      } else if (this.clientIndex() == 0) {
         int m = this.rise.modeIndex();
         String[] names = new String[]{"Normal", "Godbridge", "Breesily", "Snap", "Telly", "Eagle"};
         return "Rise " + names[Math.max(0, Math.min(names.length - 1, m))];
      } else if (this.modeIndex() == 1) {
         return "SSNG Snap";
      } else {
         return this.modeIndex() == 2 ? "SSNG Normal" : "SSNG Telly";
      }
   }

   @Override
   public void onPreUpdate() {
      this.syncClient();
      if (this.clientIndex() != 2) {
         if (this.clientIndex() == 0) {
            RotationManager.scaffold2NoMovementFix = this.rise.movementFixDisabled();
            this.rise.tick();
         } else {
            RotationManager.scaffold2NoMovementFix = false;
            if (mc.field_71439_g == null || mc.field_71441_e == null) {
               this.reset();
            } else if (!PacketUtils.sentCloseWindow && !Overlay.screenOpen() && !PlayerUtils.isAdventure()) {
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
                  this.blockSlot = slot;
                  if (!this.active) {
                     this.begin();
                  }

                  if (mc.field_71439_g.field_71071_by.field_70461_c != this.blockSlot) {
                     PlayerUtils.setSlot(this.blockSlot, true);
                  }

                  this.updateCount();
                  if (this.modeIndex() == 0) {
                     this.jumpTick();
                  }

                  this.gather();
                  this.pendingRot = this.computeRotation(this.pendingForceRotation);
                  if (PacketUtils.noUseOrDig()) {
                     this.place();
                  }
               }
            } else {
               this.stop();
            }
         }
      } else {
         RotationManager.scaffold2NoMovementFix = this.moon.isActive() && this.moon.movementFixDisabled();
         this.moon.tick();
      }
   }

   @Override
   public void onPostPlayerInput() {
      if (this.clientIndex() == 2) {
         this.moon.postInput();
      } else if (this.clientIndex() == 0) {
         this.rise.postInput();
      } else if (this.active && this.eagle.isToggled() && this.modeIndex() == 0) {
         boolean want = mc.field_71474_y.field_74311_E.func_151470_d() || this.placedCount % 4 == 0;
         if (want) {
            mc.field_71439_g.field_71158_b.field_78899_d = true;
            this.sneakForced = true;
         } else if (this.sneakForced) {
            mc.field_71439_g.field_71158_b.field_78899_d = false;
            this.sneakForced = false;
         }
      } else {
         if (this.sneakForced) {
            mc.field_71439_g.field_71158_b.field_78899_d = false;
            this.sneakForced = false;
         }
      }
   }

   private void begin() {
      this.active = true;
      this.oldSlot = mc.field_71439_g.field_71071_by.field_70461_c;
      this.posY = MathHelper.func_76128_c(mc.field_71439_g.field_70163_u - 1.0);
      this.startHotbarCount = Math.max(1, this.countHotbarBlocks());
      this.sneakForced = false;
   }

   private void stop() {
      if (this.active) {
         this.active = false;
         this.resetSneak();
         if (mc.field_71439_g != null && this.oldSlot != -1 && mc.field_71439_g.field_71071_by.field_70461_c != this.oldSlot) {
            PlayerUtils.setSlot(this.oldSlot, true);
         }
      }

      this.blockSlot = -1;
      this.blockData = null;
      this.lastBlockData = null;
      this.pendingRot = null;
      this.lastRotation = null;
      this.rotateCount = 0;
      this.posY = mc.field_71439_g == null ? 0 : MathHelper.func_76128_c(mc.field_71439_g.field_70163_u - 1.0);
   }

   private void reset() {
      this.active = false;
      this.blockSlot = -1;
      this.blockData = null;
      this.lastBlockData = null;
      this.pendingRot = null;
      this.lastRotation = null;
      this.resetSneak();
   }

   private void resetSneak() {
      if (this.sneakForced && mc.field_71439_g != null) {
         mc.field_71439_g.field_71158_b.field_78899_d = false;
      }

      this.sneakForced = false;
   }

   private void jumpTick() {
      if (mc.field_71439_g.field_70122_E && !mc.field_71474_y.field_74314_A.func_151470_d() && PlayerUtils.isMoving()) {
         int need = this.smoothed.isToggled() && this.safeMode.isToggled() && !this.testOnGround.isToggled() ? 2 : 1;
         if (this.onGroundTicks >= need) {
            if (this.jumpIndex() != 2) {
               if (this.jumpIndex() != 0) {
                  PlayerUtils.jump();
               } else {
                  double yaw = Math.toRadians(mc.field_71439_g.field_70177_z);
                  double fx = -Math.sin(yaw);
                  double fz = Math.cos(yaw);
                  BlockPos first = new BlockPos(
                     MathHelper.func_76128_c(mc.field_71439_g.field_70165_t + fx),
                     MathHelper.func_76128_c(mc.field_71439_g.field_70163_u - 0.1),
                     MathHelper.func_76128_c(mc.field_71439_g.field_70161_v + fz)
                  );
                  BlockPos second = new BlockPos(
                     MathHelper.func_76128_c(mc.field_71439_g.field_70165_t + fx * 2.0),
                     MathHelper.func_76128_c(mc.field_71439_g.field_70163_u - 0.1),
                     MathHelper.func_76128_c(mc.field_71439_g.field_70161_v + fz * 2.0)
                  );
                  if (isIgnored(first) || isIgnored(second)) {
                     PlayerUtils.jump();
                  }
               }
            }
         }
      }
   }

   private void gather() {
      int px = MathHelper.func_76128_c(mc.field_71439_g.field_70165_t);
      int py = MathHelper.func_76128_c(mc.field_71439_g.field_70163_u);
      int pz = MathHelper.func_76128_c(mc.field_71439_g.field_70161_v);
      if (mc.field_71439_g.field_70122_E) {
         this.posY = py - 1;
      }

      if (PlayerUtils.jumpKeyDown()) {
         this.posY = py - 1;
      }

      BlockPos feet = new BlockPos(px, py, pz);
      Scaffold2Module.BlockData possible = isIgnored(feet) ? this.getBlockData(new BlockPos(px, this.posY, pz)) : null;
      if (possible != null) {
         this.blockData = possible;
      }

      this.lastBlockData = possible;
      if (this.modeIndex() == 2) {
         this.canPlace = true;
      } else if (this.modeIndex() == 1) {
         this.canPlace = isIgnored(new BlockPos(px, py - 1, pz));
      } else {
         this.canPlace = this.offGroundTicks >= (int)this.placeTick.getInput();
         if (this.safeMode.isToggled() && this.testOnGround.isToggled() && !this.canPlace && PlayerUtils.jumpKeyDown()) {
            this.canPlace = this.onGroundTicks == 1;
         }
      }

      this.pendingForceRotation = this.safeMode.isToggled() && this.testOnGround.isToggled() && this.onGroundTicks == 1 && PlayerUtils.jumpKeyDown();
      Scaffold2Module.Fall fall = new Scaffold2Module.Fall();
      fall.advance();
      Vec3 nextEye = fall.eye();
      fall.advance();
      Scaffold2Module.BlockData rescue = this.getBlockData(new BlockPos(px, py - 1, pz));
      boolean reachable = true;
      if (rescue != null) {
         Vec3 center = new Vec3(rescue.pos.func_177958_n() + 0.5, rescue.pos.func_177956_o() + 0.5, rescue.pos.func_177952_p() + 0.5);
         double distance = nextEye.func_72438_d(center);
         if (distance >= this.safeDistance.getInput() || rescue.pos.func_177956_o() > fall.y) {
            this.canPlace = true;
            reachable = false;
            this.blockData = this.lastBlockData = rescue;
         }
      }

      if (this.blockData != null) {
         AxisAlignedBB box = new AxisAlignedBB(
            this.blockData.pos.func_177958_n(),
            this.blockData.pos.func_177956_o() - 1,
            this.blockData.pos.func_177952_p(),
            this.blockData.pos.func_177958_n() + 1,
            this.blockData.pos.func_177956_o() + 1,
            this.blockData.pos.func_177952_p() + 1
         );
         Vec3 playerPos = new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v);
         if (this.blockData.pos.func_177956_o() > fall.y && !box.func_72318_a(playerPos)) {
            this.canPlace = true;
            reachable = false;
            this.posY = py - 1;
            this.blockData = this.lastBlockData = this.getBlockData(new BlockPos(px, this.posY, pz));
         }
      }

      if (!reachable && this.rotateCount < 8) {
         this.rotateCount++;
         mc.field_71439_g.field_70159_w = 0.0;
         mc.field_71439_g.field_70179_y = 0.0;
         if (this.debug.isToggled() && this.rotateCount == 1) {
            Chat.print("§7[Scaffold2] §fclutch");
         }
      } else if (reachable) {
         this.rotateCount = 0;
      }
   }

   private Scaffold2Module.BlockData getBlockData(BlockPos target) {
      if (target == null) {
         return null;
      }

      Scaffold2Module.BlockData direct = this.getPos(target);
      if (direct != null) {
         return isIgnored(target) ? direct : null;
      }

      BlockPos solid = this.nearestSolidBelow();
      if (solid == null) {
         return null;
      }

      EnumFacing facing = this.getPlaceSide(solid);
      if (facing == null) {
         return null;
      }

      BlockPos placedPos = solid.func_177972_a(facing);
      return isIgnored(placedPos) && !placedPos.equals(this.playerFeet()) ? new Scaffold2Module.BlockData(solid, facing) : null;
   }

   private Scaffold2Module.BlockData getPos(BlockPos pos) {
      if (isSolid(pos.func_177976_e())) {
         return new Scaffold2Module.BlockData(pos.func_177976_e(), EnumFacing.EAST);
      } else if (isSolid(pos.func_177974_f())) {
         return new Scaffold2Module.BlockData(pos.func_177974_f(), EnumFacing.WEST);
      } else if (isSolid(pos.func_177968_d())) {
         return new Scaffold2Module.BlockData(pos.func_177968_d(), EnumFacing.NORTH);
      } else if (isSolid(pos.func_177978_c())) {
         return new Scaffold2Module.BlockData(pos.func_177978_c(), EnumFacing.SOUTH);
      } else {
         return isSolid(pos.func_177977_b()) ? new Scaffold2Module.BlockData(pos.func_177977_b(), EnumFacing.UP) : null;
      }
   }

   private BlockPos nearestSolidBelow() {
      int px = MathHelper.func_76128_c(mc.field_71439_g.field_70165_t);
      int py = MathHelper.func_76128_c(mc.field_71439_g.field_70163_u);
      int pz = MathHelper.func_76128_c(mc.field_71439_g.field_70161_v);
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -5; dx < 5; dx++) {
         for (int dy = -5; dy < 5; dy++) {
            for (int dz = -5; dz < 5; dz++) {
               BlockPos pos = new BlockPos(px + dx, py + dy, pz + dz);
               if (pos.func_177956_o() < py && isSolid(pos)) {
                  double distance = mc.field_71439_g.func_70092_e(pos.func_177958_n() + 0.5, pos.func_177956_o() + 0.5, pos.func_177952_p() + 0.5);
                  if (distance < bestDistance) {
                     bestDistance = distance;
                     best = pos;
                  }
               }
            }
         }
      }

      return best;
   }

   private EnumFacing getPlaceSide(BlockPos solid) {
      EnumFacing[] sides = new EnumFacing[]{EnumFacing.EAST, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST};
      BlockPos feet = this.playerFeet();
      EnumFacing best = null;
      double bestDistance = Double.MAX_VALUE;

      for (EnumFacing side : sides) {
         BlockPos candidate = solid.func_177972_a(side);
         if (isIgnored(candidate) && !candidate.equals(feet)) {
            double distance = mc.field_71439_g.func_70092_e(candidate.func_177958_n() + 0.5, candidate.func_177956_o() + 0.5, candidate.func_177952_p() + 0.5);
            if (distance < bestDistance) {
               bestDistance = distance;
               best = side;
            }
         }
      }

      return best;
   }

   private BlockPos playerFeet() {
      return new BlockPos(
         MathHelper.func_76128_c(mc.field_71439_g.field_70165_t),
         MathHelper.func_76128_c(mc.field_71439_g.field_70163_u),
         MathHelper.func_76128_c(mc.field_71439_g.field_70161_v)
      );
   }

   private static boolean isIgnored(BlockPos pos) {
      if (mc.field_71441_e == null) {
         return true;
      }

      Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
      return block == Blocks.field_150350_a || block == Blocks.field_150480_ab || block.func_149688_o().func_76222_j() || block instanceof BlockLiquid;
   }

   private static boolean isSolid(BlockPos pos) {
      if (mc.field_71441_e == null) {
         return false;
      }

      Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
      return block.func_149688_o().func_76220_a() && !isIgnored(pos) && !BlockUtils.isInteractable(block);
   }

   private float[] computeRotation(boolean forceRotation) {
      if (this.blockData == null) {
         return null;
      }

      float serverYaw = lastServerYaw();
      float serverPitch = lastServerPitch();
      float[] face = this.faceRotation(serverYaw);
      if (face == null) {
         return null;
      }

      float yaw = face[0];
      float pitch = face[1];
      boolean jumping = PlayerUtils.jumpKeyDown();
      if (this.modeIndex() == 0) {
         if (jumping && this.noUptelly.isToggled()) {
            return this.finishRotation(yaw, pitch);
         }

         if (jumping && this.slowUpTelly.isToggled() && ++this.ups % 2 == 0) {
            return this.finishRotation(yaw, pitch);
         }

         double diff = MathHelper.func_76142_g(yaw - serverYaw);
         if (this.smoothed.isToggled() && (this.offGroundTicks < (int)this.rotTick.getInput() || this.safeMode.isToggled())) {
            if (this.onGroundTicks > 0) {
               if (this.safeMode.isToggled() && (!this.testOnGround.isToggled() || jumping)) {
                  if (this.onGroundTicks == 1) {
                     if (!forceRotation) {
                        yaw = serverYaw + smooth((float)diff, (float)(diff / 2.0));
                        pitch = 75.5F;
                     } else {
                        pitch = serverPitch;
                     }
                  } else if (this.onGroundTicks == 2) {
                     yaw = mc.field_71439_g.field_70177_z;
                     pitch = 75.5F;
                  }
               } else {
                  yaw = mc.field_71439_g.field_70177_z;
                  pitch = 75.5F;
               }
            } else {
               float limit = this.offGroundTicks == 1 ? 80.0F : 50.0F;
               limit -= (float)MathUtils.randomBetween(0.001, 0.005);
               yaw = serverYaw + smooth((float)diff, limit);
            }
         } else if (this.offGroundTicks < (int)this.rotTick.getInput()) {
            yaw = mc.field_71439_g.field_70177_z;
            pitch = 85.0F + (float)Math.random();
         } else if (this.snap.isToggled() && jumping && (this.lastBlockData == null || this.offGroundTicks < (int)this.rotTick.getInput())) {
            yaw = mc.field_71439_g.field_70177_z;
            pitch = 85.0F + (float)Math.random();
         }
      }

      if (this.lastRotation != null && this.lastBlockData != null && this.hits(this.lastRotation[0], this.lastRotation[1])) {
         return this.lastRotation;
      } else if (!this.alwaysUpdateRot.isToggled()
         && this.offGroundTicks >= (int)this.rotTick.getInput()
         && !this.hits(yaw, pitch)
         && this.lastRotation != null) {
         this.lastRotation[0] = this.lastRotation[0] + (float)Math.random();
         return this.lastRotation;
      } else {
         this.lastRotation = new float[]{yaw, pitch};
         return this.finishRotation(yaw, pitch);
      }
   }

   private float[] finishRotation(float yaw, float pitch) {
      pitch -= (float)MathUtils.randomBetween(0.001, 0.003);
      yaw -= (float)MathUtils.randomBetween(1.0E-4, 3.0E-4);
      pitch = MathHelper.func_76131_a(pitch, -90.0F, 90.0F);
      return this.fixRotation.isToggled() ? RotationUtils.fixSensitivity(yaw, pitch, lastServerYaw(), lastServerPitch()) : new float[]{yaw, pitch};
   }

   private float[] faceRotation(float serverYaw) {
      if (this.blockData == null) {
         return null;
      }

      if (!this.blockData.pos.equals(this.cachedPos) || this.blockData.facing != this.cachedFacing) {
         this.cachedPos = this.blockData.pos;
         this.cachedFacing = this.blockData.facing;
         this.cachedFaceRot = null;
      }

      if (this.cachedFaceRot == null) {
         float[] base = RotationUtils.toBlock(this.blockData.pos, this.blockData.facing);
         if (base == null) {
            return null;
         }

         if (!this.hits(base[0], base[1])) {
            float[] searched = RotationUtils.searchBlockRotation(
               this.blockData.pos, this.blockData.facing, -170.0F, RotationUtils.Precision.High, serverYaw, false
            );
            if (searched != null) {
               base = searched;
            }
         }

         this.cachedFaceRot = base;
      }

      return new float[]{this.cachedFaceRot[0], this.cachedFaceRot[1]};
   }

   private static float lastServerYaw() {
      float yaw = RotationManager.lastYaw;
      return yaw == 0.0F && RotationManager.lastPitch == 0.0F ? mc.field_71439_g.field_70177_z : yaw;
   }

   private static float lastServerPitch() {
      float pitch = RotationManager.lastPitch;
      return pitch == 0.0F && RotationManager.lastYaw == 0.0F ? mc.field_71439_g.field_70125_A : pitch;
   }

   private static float smooth(float diff, float limit) {
      return MathHelper.func_76131_a(diff, -limit, limit);
   }

   private boolean hits(float yaw, float pitch) {
      return this.blockData != null && PlayerUtils.rayTraceBlock(this.blockData.pos, this.blockData.facing, reach(), yaw, pitch) != null;
   }

   private static double reach() {
      return mc.field_71442_b.func_78757_d();
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      if (!this.isEnabled()) {
         return null;
      } else if (this.clientIndex() == 2) {
         return this.moon.serverRotation();
      } else if (this.clientIndex() == 0) {
         return this.rise.serverRotation();
      } else {
         return this.active && this.pendingRot != null ? new float[]{this.pendingRot[0], this.pendingRot[1]} : null;
      }
   }

   private void place() {
      if (this.blockData != null && this.pendingRot != null && this.canPlace && mc.field_71442_b != null) {
         if (this.hits(this.pendingRot[0], this.pendingRot[1])) {
            if (Float.isNaN(this.lastPlacePitch)
               || !(Math.abs(this.pendingRot[1] - this.lastPlacePitch) < 1.0E-4)
               || !(Math.abs(this.pendingRot[0] - this.lastPlaceYaw) < 1.0E-4)) {
               MovingObjectPosition hit = PlayerUtils.rayTraceBlock(this.blockData.pos, this.blockData.facing, reach(), this.pendingRot[0], this.pendingRot[1]);
               if (hit != null) {
                  BlockPos target = BlockUtils.placedPos(hit);
                  if (BlockUtils.isReplaceable(target)) {
                     ItemStack stack = mc.field_71439_g.func_70694_bm();
                     if (stack != null && ItemUtils.isScaffoldBlock(stack)) {
                        if (mc.field_71439_g.field_71071_by.field_70461_c != this.blockSlot) {
                           PlayerUtils.setSlot(this.blockSlot, true);
                        }

                        PlayerUtils.place(hit, stack);
                        PlayerUtils.swing(this.noSwing.isToggled(), true);
                        this.lastPlaceYaw = this.pendingRot[0];
                        this.lastPlacePitch = this.pendingRot[1];
                        this.lastPlacedPos = target;
                        this.placedCount++;
                        this.rotateCount = 0;
                        this.blockData = null;
                        this.lastBlockData = null;
                        this.cachedPos = null;
                        this.cachedFacing = null;
                        this.cachedFaceRot = null;
                     }
                  }
               }
            }
         }
      }
   }

   private int findBlockSlot() {
      if (mc.field_71439_g == null) {
         return -1;
      }

      ItemStack held = mc.field_71439_g.field_71071_by.func_70301_a(mc.field_71439_g.field_71071_by.field_70461_c);
      if (this.slotIndex() == 0 && ItemUtils.isScaffoldBlock(held)) {
         return mc.field_71439_g.field_71071_by.field_70461_c;
      }

      int found = -1;
      int bestCount = -1;

      for (int slot = 0; slot <= 8; slot++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
         if (ItemUtils.isScaffoldBlock(stack)) {
            if (this.slotIndex() == 1) {
               if (stack.field_77994_a > bestCount) {
                  bestCount = stack.field_77994_a;
                  found = slot;
               }
            } else {
               found = slot;
            }
         }
      }

      return found;
   }

   private int countHotbarBlocks() {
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

   private ItemStack displayStack() {
      ItemStack held = mc.field_71439_g == null ? null : mc.field_71439_g.func_70694_bm();
      return ItemUtils.isScaffoldBlock(held) ? held : null;
   }

   private void updateCount() {
      int blocks = this.countHotbarBlocks();
      if (blocks > this.startHotbarCount) {
         this.startHotbarCount = blocks;
      }

      this.count = blocks;
      if (this.blockCount.isToggled()) {
         String color = null;
         if (blocks < 16) {
            color = "§c";
         } else if (blocks < 32) {
            color = "§e";
         }

         this.countText = color == null ? blocks + " Blocks" : color + blocks + "§f Blocks";
      } else {
         this.countText = null;
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent event) {
      if (this.clientIndex() == 2) {
         this.moon.render3d();
      } else if (this.clientIndex() == 0) {
         this.rise.render3d();
      } else if (this.isActiveWithMark() && this.lastPlacedPos != null) {
         Render3D.block(this.lastPlacedPos, RenderUtils.withAlpha(this.markSide.color(), 70), false, true);
         Render3D.block(this.lastPlacedPos, RenderUtils.withAlpha(this.markLine.color(), 150), true, false);
      }
   }

   private boolean isActiveWithMark() {
      return this.mark.isToggled() && Chat.inWorld();
   }

   public static int blockCount() {
      Scaffold2Module m = instance;
      return m == null ? 0 : m.countHotbarBlocks();
   }

   public static boolean islandOwnsCount() {
      WatermarkModule watermark = WatermarkModule.instance;
      return watermark != null && watermark.isEnabled() && watermark.scaffoldGauge();
   }

   public boolean usesStandaloneCount() {
      return this.showBlockCount.isToggled() && this.blockHudStyle.getInput() > 0.0;
   }

   public void resetBlockHudSettings() {
      this.showBlockCount.set(true);
      this.blockHudStyle.setValue(this.blockHudStyle.defaultValue);
      this.blockHudScale.setValue(this.blockHudScale.defaultValue);
      this.blockHudX.setValue(this.blockHudX.defaultValue);
      this.blockHudY.setValue(this.blockHudY.defaultValue);
      this.blockHudColor.setAppearance(-1, true);
   }

   public static void renderCount() {
      Scaffold2Module m = instance;
      if (m != null && mc.field_71439_g != null) {
         int style = (int)m.blockHudStyle.getInput();
         boolean supported = m.clientIndex() == 2 ? m.moon.countVisible() : m.clientIndex() != 0 && m.blockCount.isToggled() && m.countText != null;
         boolean show = m.isEnabled() && m.showBlockCount.isToggled() && (style != 0 || supported && !islandOwnsCount());
         m.countTransition.render(show, () -> m.drawCount(style, show));
      }
   }

   private void drawCount(int style, boolean visible) {
      if (style == 2) {
         this.blockHud
            .render(
               mc,
               this.countHotbarBlocks(),
               (float)this.blockHudScale.getInput(),
               this.countTransition.reveal(),
               this.blockHudColor,
               this.blockHudX,
               this.blockHudY,
               visible
            );
      } else if (style == 1) {
         ScaffoldBlockHud.drawClassic(mc, ScaffoldBlockHud.classicLabel(this.countHotbarBlocks()), 240);
      } else {
         drawClientCount(this);
      }
   }

   private static void drawClientCount(Scaffold2Module m) {
      if (m.clientIndex() == 2) {
         m.moon.renderCount(true);
      } else if (m.clientIndex() != 0) {
         if (m.countText != null) {
            float centerX = RenderUtils.scaledWidth / 2.0F;
            float centerY = RenderUtils.scaledHeight / 2.0F;
            float y = centerY + 15.0F + (float)m.blockCountOffset.getInput();
            int color = m.count < 16 ? -44976 : (m.count < 32 ? -9136 : -1);
            if (m.styleIndex() == 1) {
               String text = m.count + " Blocks";
               float x = centerX - mc.field_71466_p.func_78256_a(text) / 2.0F;
               mc.field_71466_p.func_175065_a(text, x, y, color, true);
            } else {
               ItemStack stack = m.displayStack();
               String label = "Blocks";
               String value = String.valueOf(m.count);
               float labelWidth = mc.field_71466_p.func_78256_a(label);
               float valueWidth = mc.field_71466_p.func_78256_a(value);
               float pad = 5.0F;
               float itemSize = 18.0F;
               float itemOffset = 4.0F;
               float gap = 3.0F;
               float width = itemOffset + itemSize + pad + labelWidth + gap + valueWidth + pad;
               float height = 26.0F;
               float x = centerX - width / 2.0F;
               float rate = m.startHotbarCount <= 0 ? 0.0F : Math.min(1.0F, (float)m.count / m.startHotbarCount);
               RenderUtils.roundedRect(x, y, x + width, y + height, 6.0F, -1778384896);
               if (rate > 0.0F) {
                  RenderUtils.roundedRect(x, y, x + width * rate, y + height, 6.0F, 1526726655);
               }

               if (stack != null) {
                  RenderUtils.drawItem(stack, x + itemOffset, y + (height - 16.0F) / 2.0F);
               }

               float textY = y + height / 2.0F - 3.0F;
               float textX = x + itemOffset + itemSize + pad;
               mc.field_71466_p.func_175065_a(label, textX, textY, -2302756, true);
               mc.field_71466_p.func_175065_a(value, textX + labelWidth + gap, textY, color, true);
            }
         }
      }
   }

   public String debugState() {
      return mc.field_71439_g == null
         ? "no-player"
         : "active="
            + this.active
            + " slot="
            + this.blockSlot
            + " cur="
            + mc.field_71439_g.field_71071_by.field_70461_c
            + " posY="
            + this.posY
            + " data="
            + (this.blockData == null ? "null" : this.blockData.pos + "/" + this.blockData.facing)
            + " canPlace="
            + this.canPlace
            + " rot="
            + (this.pendingRot == null ? "null" : (int)this.pendingRot[0] + "," + (int)this.pendingRot[1])
            + " placed="
            + this.placedCount
            + " last="
            + this.lastPlacedPos
            + " held="
            + mc.field_71439_g.func_70694_bm()
            + " sneaking="
            + this.sneakForced;
   }

   private static final class BlockData {
      final BlockPos pos;
      final EnumFacing facing;

      BlockData(BlockPos pos, EnumFacing facing) {
         this.pos = pos;
         this.facing = facing;
      }
   }

   private static final class Fall {
      double x = Scaffold2Module.mc.field_71439_g.field_70165_t;
      double y = Scaffold2Module.mc.field_71439_g.field_70163_u;
      double z = Scaffold2Module.mc.field_71439_g.field_70161_v;
      double motionX = Scaffold2Module.mc.field_71439_g.field_70159_w;
      double motionY = Scaffold2Module.mc.field_71439_g.field_70181_x;
      double motionZ = Scaffold2Module.mc.field_71439_g.field_70179_y;
      final float yaw = Scaffold2Module.lastServerYaw();
      final float strafe = Scaffold2Module.mc.field_71439_g.field_71158_b.field_78902_a;
      final float forward = Scaffold2Module.mc.field_71439_g.field_71158_b.field_78900_b;
      final float factor = Scaffold2Module.mc.field_71439_g.func_70051_ag() ? 0.026F : 0.02F;
      final float eyeHeight = Scaffold2Module.mc.field_71439_g.func_70047_e();

      Fall() {
      }

      void advance() {
         double lengthSq = (double)this.strafe * this.strafe + (double)this.forward * this.forward;
         if (lengthSq >= 1.0E-7) {
            double scale = lengthSq > 1.0 ? 1.0 / Math.sqrt(lengthSq) : 1.0;
            double sx = this.strafe * scale * this.factor;
            double sz = this.forward * scale * this.factor;
            float sin = MathHelper.func_76126_a(this.yaw * (float) Math.PI / 180.0F);
            float cos = MathHelper.func_76134_b(this.yaw * (float) Math.PI / 180.0F);
            this.motionX += sx * cos - sz * sin;
            this.motionZ += sz * cos + sx * sin;
         }

         this.x = this.x + this.motionX;
         this.y = this.y + this.motionY;
         this.z = this.z + this.motionZ;
         this.motionY -= 0.08;
         this.motionX *= 0.91;
         this.motionY *= 0.98;
         this.motionZ *= 0.91;
      }

      Vec3 eye() {
         return new Vec3(this.x, this.y + this.eyeHeight, this.z);
      }
   }
}
