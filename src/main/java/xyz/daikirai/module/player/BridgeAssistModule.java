package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.mixin.IMinecraft;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationSource;
import xyz.daikirai.util.WorldUtils;

public class BridgeAssistModule extends Module {
   private static final EnumFacing[] SIDES = new EnumFacing[]{EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST};
   public static BridgeAssistModule instance;
   private SliderSetting edgeOffset;
   private SliderSetting unsneakDelay;
   private SliderSetting sneakOnJump;
   private ButtonSetting sneakKeyPressed;
   private ButtonSetting holdingBlocks;
   private ButtonSetting lookingDown;
   private ButtonSetting notMovingForward;
   private ButtonSetting prePlace;
   private boolean sneakingFromModule;
   private boolean placed;
   private boolean forceRelease;
   private int sneakJumpDelayTicks = -1;
   private int sneakJumpStartTick = -1;
   private int unsneakDelayTicks = -1;
   private int unsneakStartTick = -1;
   private int lastGroundTick = -1;
   private float aimYaw;
   private float aimPitch;
   private boolean aimValid;
   private int aimTick = -1;
   public String aimDebug = "init";

   public BridgeAssistModule(int key) {
      super("Bridge Assist", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      this.prePlace = this.button("Pre place");
      this.edgeOffset = this.slider("Edge offset");
      this.unsneakDelay = this.slider("Unsneak delay");
      this.sneakOnJump = this.slider("Sneak on jump");
      this.sneakKeyPressed = this.button("Sneak key pressed");
      this.holdingBlocks = this.button("Holding blocks");
      this.lookingDown = this.button("Looking down");
      this.notMovingForward = this.button("Not moving forward");
   }

   private SliderSetting slider(String name) {
      return (SliderSetting)ModuleManager.setting(this, name);
   }

   private ButtonSetting button(String name) {
      return (ButtonSetting)ModuleManager.setting(this, name);
   }

   @Override
   public String getInfo() {
      double offset = this.edgeOffset.getInput();
      return offset == Math.rint(offset) ? Integer.toString((int)offset) : Double.toString(Math.round(offset * 100.0) / 100.0);
   }

   @Override
   public void onEnable() {
      this.sneakingFromModule = false;
      this.placed = false;
      this.forceRelease = false;
      this.aimValid = false;
      this.resetUnsneak();
   }

   @Override
   public void onDisable() {
      this.sneakingFromModule = false;
      this.forceRelease = false;
      this.aimValid = false;
      this.resetUnsneak();
   }

   @Override
   public void onPostPlayerInput() {
      if (mc.field_71439_g != null && mc.field_71441_e != null && mc.field_71462_r == null && !mc.field_71439_g.field_71075_bZ.field_75100_b) {
         if (this.prePlace.isToggled() && mc.field_71439_g.field_70173_aa != this.aimTick) {
            this.aimTick = mc.field_71439_g.field_70173_aa;
            this.updateAim();
         }

         boolean manualSneak = mc.field_71439_g.field_71158_b.field_78899_d;
         boolean requireSneak = this.sneakKeyPressed.isToggled();
         if (manualSneak && !requireSneak) {
            this.resetUnsneak();
         } else {
            float forward = mc.field_71439_g.field_71158_b.field_78900_b;
            float strafe = mc.field_71439_g.field_71158_b.field_78902_a;
            if (!requireSneak || manualSneak && (forward != 0.0F || strafe != 0.0F)) {
               if (this.notMovingForward.isToggled() && forward > 0.0F) {
                  this.clearSneak();
               } else if (this.lookingDown.isToggled() && mc.field_71439_g.field_70125_A < 70.0F) {
                  this.clearSneak();
               } else if (this.holdingBlocks.isToggled() && !this.holdingBlock()) {
                  this.clearSneak();
               } else {
                  if (mc.field_71439_g.field_70122_E) {
                     this.lastGroundTick = mc.field_71439_g.field_70173_aa;
                  }

                  boolean ground = mc.field_71439_g.field_70122_E
                     || mc.field_71439_g.field_70181_x > 0.0 && this.lastGroundTick >= 0 && mc.field_71439_g.field_70173_aa - this.lastGroundTick <= 1;
                  boolean jump = mc.field_71439_g.field_71158_b.field_78901_c;
                  if (!jump || !ground || forward == 0.0F && strafe == 0.0F || !(this.sneakOnJump.getInput() > 0.0) || requireSneak && !this.forceRelease) {
                     double offset = this.computeEdgeOffset(this.predictedBox());
                     if (!Double.isNaN(offset)) {
                        if (offset > this.edgeOffset.getInput()) {
                           this.pressSneak(true);
                        } else if (this.sneakingFromModule) {
                           this.tryReleaseSneak(true);
                        }
                     } else {
                        if (jump && (this.sneakOnJump.getInput() <= 0.0 || forward == 0.0F && strafe == 0.0F)) {
                           if (this.sneakingFromModule) {
                              this.tryReleaseSneak(true);
                           }
                        } else if (ground) {
                           this.pressSneak(true);
                        } else if (this.sneakingFromModule) {
                           this.tryReleaseSneak(true);
                        }
                     }
                  } else {
                     this.sneakJumpStartTick = mc.field_71439_g.field_70173_aa;
                     this.sneakJumpDelayTicks = randomTicks(this.sneakOnJump.getInput(), 0.0);
                     this.pressSneak(true);
                  }
               }
            } else {
               if (!manualSneak) {
                  this.resetUnsneak();
               }

               this.repressSneak();
            }
         }
      } else {
         this.aimValid = false;
      }
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      if (this.aimValid && this.prePlaceActive()) {
         float dYaw = MathHelper.func_76142_g(this.aimYaw - yaw);
         float dPitch = this.aimPitch - pitch;
         float stepYaw = MathHelper.func_76131_a(dYaw * 0.2F, -20.0F, 20.0F);
         float stepPitch = MathHelper.func_76131_a(dPitch * 0.2F, -20.0F, 20.0F);
         return new float[]{yaw + stepYaw, pitch + stepPitch};
      } else {
         return null;
      }
   }

   @Override
   public boolean overrideMouseOver() {
      if (this.aimValid && this.prePlaceActive()) {
         float yaw;
         float pitch;
         if (RotationManager.rotating && RotationManager.source == RotationSource.BRIDGEASSIST) {
            yaw = RotationManager.serverYaw;
            pitch = RotationManager.serverPitch;
         } else {
            yaw = mc.field_71439_g.field_70177_z;
            pitch = mc.field_71439_g.field_70125_A;
         }

         MovingObjectPosition hit = WorldUtils.rayTraceBlocks(mc.field_71442_b.func_78757_d(), yaw, pitch);
         if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK) {
            mc.field_71476_x = hit;
            mc.field_147125_j = null;
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean prePlaceActive() {
      return instance != null
         && instance.isEnabled()
         && this.prePlace.isToggled()
         && mc.field_71439_g != null
         && mc.field_71441_e != null
         && mc.field_71462_r == null
         && !mc.field_71439_g.field_71075_bZ.field_75100_b
         && this.holdingBlock()
         && (!this.lookingDown.isToggled() || mc.field_71439_g.field_70125_A >= 70.0F)
         && (!this.notMovingForward.isToggled() || mc.field_71439_g.field_71158_b.field_78900_b <= 0.0F);
   }

   private void updateAim() {
      this.aimValid = false;
      if (!this.prePlaceActive()) {
         this.aimDebug = "inactive";
      } else {
         BridgeAssistModule.FaceTarget target = this.findTarget();
         if (target != null) {
            this.aimYaw = target.yaw;
            this.aimPitch = target.pitch;
            this.aimValid = true;
         }
      }
   }

   private BridgeAssistModule.FaceTarget findTarget() {
      AxisAlignedBB box = mc.field_71439_g.func_174813_aQ();
      double reach = mc.field_71442_b.func_78757_d();
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      int standY = MathHelper.func_76128_c(box.field_72338_b) - 1;
      int minX = MathHelper.func_76128_c(box.field_72340_a);
      int maxX = MathHelper.func_76128_c(box.field_72336_d);
      int minZ = MathHelper.func_76128_c(box.field_72339_c);
      int maxZ = MathHelper.func_76128_c(box.field_72334_f);
      List<BridgeAssistModule.FaceTarget> targets = new ArrayList<>();

      for (int x = minX; x <= maxX; x++) {
         for (int z = minZ; z <= maxZ; z++) {
            BlockPos support = new BlockPos(x, standY, z);
            if (!BlockUtils.isReplaceable(support)) {
               for (EnumFacing face : SIDES) {
                  BlockPos placeAt = support.func_177972_a(face);
                  if (BlockUtils.isReplaceable(placeAt)) {
                     targets.add(new BridgeAssistModule.FaceTarget(support, face, faceCenter(support, face), placeAt));
                  }
               }
            }
         }
      }

      if (targets.isEmpty()) {
         this.aimDebug = "no targets";
         return null;
      }

      BridgeAssistModule.FaceTarget best = null;
      float bestScore = Float.MAX_VALUE;

      for (BridgeAssistModule.FaceTarget target : targets) {
         double dx = target.point.field_72450_a - eyes.field_72450_a;
         double dy = target.point.field_72448_b - eyes.field_72448_b;
         double dz = target.point.field_72449_c - eyes.field_72449_c;
         double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (!(distance > reach) && !(distance < 1.0E-4)) {
            target.yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            target.pitch = MathHelper.func_76131_a((float)(-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))), -90.0F, 90.0F);
            target.hit = new MovingObjectPosition(target.point, target.face, target.block);
            double behind = 0.0;
            double motion = mc.field_71439_g.field_70159_w * mc.field_71439_g.field_70159_w + mc.field_71439_g.field_70179_y * mc.field_71439_g.field_70179_y;
            if (motion > 1.0E-4) {
               behind = -(target.face.func_82601_c() * -mc.field_71439_g.field_70159_w + target.face.func_82599_e() * -mc.field_71439_g.field_70179_y);
            }

            float score = Math.abs(target.pitch - mc.field_71439_g.field_70125_A) + (float)(behind * 20.0);
            if (score < bestScore) {
               bestScore = score;
               best = target;
            }
         }
      }

      this.aimDebug = best == null ? "no reachable face" : "ok";
      return best;
   }

   public boolean placeOnce() {
      BridgeAssistModule.FaceTarget target = this.findTarget();
      if (target != null && target.hit != null) {
         this.aimYaw = target.yaw;
         this.aimPitch = target.pitch;
         this.aimValid = true;
         this.aimTick = mc.field_71439_g.field_70173_aa;
         ItemStack stack = mc.field_71439_g.func_70694_bm();
         if (stack == null) {
            return false;
         }

         PlayerUtils.place(target.hit, stack);
         ((IMinecraft)mc).setRightClickDelayTimer(4);
         this.placed = true;
         return true;
      } else {
         return false;
      }
   }

   private static Vec3 faceCenter(BlockPos pos, EnumFacing face) {
      double x = pos.func_177958_n() + 0.5 + face.func_82601_c() * 0.5;
      double y = pos.func_177956_o() + 0.5 + face.func_96559_d() * 0.5;
      double z = pos.func_177952_p() + 0.5 + face.func_82599_e() * 0.5;
      return new Vec3(x - face.func_82601_c() * 0.02, y - face.func_96559_d() * 0.02, z - face.func_82599_e() * 0.02);
   }

   private void pressSneak(boolean resetDelay) {
      PlayerUtils.setSneak(true);
      this.sneakingFromModule = true;
      if (resetDelay) {
         this.unsneakStartTick = -1;
      }

      this.repressSneak();
   }

   private void tryReleaseSneak(boolean resetDelay) {
      int existed = mc.field_71439_g.field_70173_aa;
      if (this.unsneakStartTick == -1 && this.sneakJumpStartTick == -1) {
         this.unsneakStartTick = existed;
         this.unsneakDelayTicks = randomTicks(this.unsneakDelay.getInput(), 50.0);
      }

      if (this.sneakJumpStartTick != -1 && existed - this.sneakJumpStartTick < this.sneakJumpDelayTicks) {
         this.pressSneak(false);
      } else if (this.unsneakStartTick != -1 && existed - this.unsneakStartTick < this.unsneakDelayTicks) {
         this.pressSneak(false);
      } else {
         this.releaseSneak(resetDelay);
      }
   }

   private void releaseSneak(boolean resetDelay) {
      if (!this.sneakKeyPressed.isToggled()) {
         PlayerUtils.setSneak(false);
      } else if (!this.sneakingFromModule || !this.isManualSneak() || !this.placed && mc.field_71439_g.field_70122_E) {
         if (this.forceRelease) {
            PlayerUtils.setSneak(false);
         }
      } else {
         KeyBinding.func_74510_a(mc.field_71474_y.field_74311_E.func_151463_i(), false);
         PlayerUtils.setSneak(false);
         this.forceRelease = true;
      }

      this.sneakingFromModule = false;
      this.placed = false;
      if (resetDelay) {
         this.resetUnsneak();
      }
   }

   private void repressSneak() {
      if (this.forceRelease && this.isManualSneak()) {
         KeyBinding.func_74510_a(mc.field_71474_y.field_74311_E.func_151463_i(), true);
         PlayerUtils.setSneak(true);
      }

      this.forceRelease = false;
   }

   private void clearSneak() {
      this.sneakingFromModule = false;
      this.resetUnsneak();
      if (this.sneakKeyPressed.isToggled()) {
         this.repressSneak();
      }
   }

   private void resetUnsneak() {
      this.unsneakStartTick = -1;
      this.sneakJumpStartTick = -1;
      this.sneakJumpDelayTicks = -1;
      this.unsneakDelayTicks = -1;
   }

   private static int randomTicks(double millis, double floor) {
      double raw = (millis - floor) / 50.0;
      if (raw <= 0.0) {
         return 0;
      }

      int base = (int)raw;
      return base + (Math.random() < raw - base ? 1 : 0);
   }

   private boolean isManualSneak() {
      return KeyUtils.isDown(mc.field_71474_y.field_74311_E);
   }

   private boolean holdingBlock() {
      ItemStack held = mc.field_71439_g.func_70694_bm();
      return held != null && held.func_77973_b() instanceof ItemBlock;
   }

   private double computeEdgeOffset(AxisAlignedBB box) {
      AxisAlignedBB groundCheck = new AxisAlignedBB(
         box.field_72340_a, box.field_72338_b - 0.01, box.field_72339_c, box.field_72336_d, box.field_72338_b, box.field_72334_f
      );
      List<AxisAlignedBB> groundBoxes = mc.field_71441_e.func_72945_a(mc.field_71439_g, groundCheck);
      if (groundBoxes.isEmpty()) {
         return Double.NaN;
      }

      double feetX = (box.field_72340_a + box.field_72336_d) / 2.0;
      double feetZ = (box.field_72339_c + box.field_72334_f) / 2.0;
      double minDistance = Double.MAX_VALUE;

      for (AxisAlignedBB ground : groundBoxes) {
         double closestX = Math.max(ground.field_72340_a, Math.min(feetX, ground.field_72336_d));
         double closestZ = Math.max(ground.field_72339_c, Math.min(feetZ, ground.field_72334_f));
         double distance = Math.max(Math.abs(feetX - closestX), Math.abs(feetZ - closestZ));
         minDistance = Math.min(minDistance, distance);
      }

      return minDistance;
   }

   private AxisAlignedBB predictedBox() {
      return mc.field_71439_g.func_174813_aQ().func_72317_d(mc.field_71439_g.field_70159_w, 0.0, mc.field_71439_g.field_70179_y);
   }

   @Override
   public void onPreUpdate() {
      if (this.prePlace.isToggled() && this.isEnabled() && mc.field_71439_g != null && mc.field_71441_e != null) {
         if (mc.field_71462_r == null && !mc.field_71439_g.field_71075_bZ.field_75100_b) {
            if (KeyUtils.isDown(mc.field_71474_y.field_74313_G) && PlayerUtils.canRightClick()) {
               if (this.holdingBlock()) {
                  this.placeOnce();
               }
            }
         }
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (packet instanceof C08PacketPlayerBlockPlacement) {
         C08PacketPlayerBlockPlacement place = (C08PacketPlayerBlockPlacement)packet;
         if (place.func_149568_f() != 255 && this.sneakingFromModule && this.sneakKeyPressed.isToggled()) {
            this.placed = true;
         }
      }

      return true;
   }

   private static final class FaceTarget {
      final BlockPos block;
      final EnumFacing face;
      final Vec3 point;
      final BlockPos placeAt;
      float yaw;
      float pitch;
      MovingObjectPosition hit;

      FaceTarget(BlockPos block, EnumFacing face, Vec3 point, BlockPos placeAt) {
         this.block = block;
         this.face = face;
         this.point = point;
         this.placeAt = placeAt;
      }
   }
}
