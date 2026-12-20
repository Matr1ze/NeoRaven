package xyz.daikirai.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Sounds;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.Console;
import xyz.daikirai.gui.HudEditor;
import xyz.daikirai.mixin.IEntityPlayerSP;
import xyz.daikirai.mixin.IMinecraft;
import xyz.daikirai.mixin.IPlayerControllerMP;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.DamageTagsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.via.modern.ViaHooks;

public final class PlayerUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static boolean attacking;
   public static boolean sendingSlot;
   public static long lastPearl;
   public static long lastFireball;
   public static long lastFireballOnBlock;
   public static long groundTicks;
   public static long airTicks;
   public static int bhopJumpTick;
   public static final double FALL_MOTION = -0.0784000015258789;
   public static final double EPSILON = 1.0E-13;
   public static final double SMALL = 0.001;

   private PlayerUtils() {
   }

   public static void onPlayerUpdate() {
      RenderUtils.updateResolution();
      Module killAura = ModuleManager.get("KillAura");
      if (killAura != null && killAura.consumeSlotResync()) {
         sendSlot(mc.field_71439_g.field_71071_by.field_70461_c);
      }

      if (!ModuleManager.afterDisableQueue.isEmpty()) {
         for (Module m : ModuleManager.afterDisableQueue) {
            m.afterDisable();
         }

         ModuleManager.afterDisableQueue.clear();
      }
   }

   public static void onPreMotion(MotionEvent e) {
      if (mc.field_71439_g.field_70122_E) {
         groundTicks++;
         airTicks = 0L;
      } else {
         groundTicks = 0L;
         airTicks++;
      }

      if (bhopJumpTick > 0) {
         if (mc.field_71439_g.field_70181_x == 0.21932400394947962) {
            mc.field_71439_g.field_70181_x -= 0.13;
            bhopJumpTick = 0;
         } else if (Math.abs(mc.field_71439_g.field_70173_aa - bhopJumpTick) > 2) {
            bhopJumpTick = 0;
         }
      }
   }

   public static void onPlace(C08PacketPlayerBlockPlacement p) {
      if (p.func_149574_g() != null) {
         Item item = p.func_149574_g().func_77973_b();
         if (p.func_149568_f() == 255 && item == Items.field_151079_bi) {
            Module skyWars = ModuleManager.enabled("Sky Wars");
            if (skyWars != null) {
               skyWars.onPearlThrown(p.func_149574_g());
            }

            lastPearl = System.currentTimeMillis();
         }

         if (item == Items.field_151059_bz) {
            lastFireball = System.currentTimeMillis();
            if (p.func_149568_f() != 255) {
               lastFireballOnBlock = lastFireball;
            }
         }
      }
   }

   public static boolean isAirBelow(double x, double y, double z) {
      BlockPos pos = new BlockPos(x, y - (y % 1.0 == 0.0 ? 1 : 0), z);
      return mc.field_71441_e.func_175623_d(pos);
   }

   public static boolean isAirBelow(Entity entity) {
      return isAirBelow(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
   }

   public static boolean isAirBelow() {
      return isAirBelow(mc.field_71439_g);
   }

   public static boolean nearEdge(double margin) {
      int x = MathHelper.func_76128_c(mc.field_71439_g.field_70165_t);
      int y = MathHelper.func_76128_c(mc.field_71439_g.field_70163_u - 0.01);
      int z = MathHelper.func_76128_c(mc.field_71439_g.field_70161_v);
      BlockPos pos = new BlockPos(x, y, z);
      if (mc.field_71441_e.func_175623_d(pos)) {
         return true;
      }

      double fx = mc.field_71439_g.field_70165_t - x;
      double fz = mc.field_71439_g.field_70161_v - z;
      return fx < margin && mc.field_71441_e.func_175623_d(new BlockPos(x - 1, y, z))
         || fx > 1.0 - margin && mc.field_71441_e.func_175623_d(new BlockPos(x + 1, y, z))
         || fz < margin && mc.field_71441_e.func_175623_d(new BlockPos(x, y, z - 1))
         || fz > 1.0 - margin && mc.field_71441_e.func_175623_d(new BlockPos(x, y, z + 1));
   }

   public static double heightAboveGround(double x, double y, double z) {
      MovingObjectPosition hit = rayTraceFrom(100.0, x, y, z, 0.0F, 90.0F);
      if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK) {
         Block block = BlockUtils.getBlock(hit.func_178782_a());
         if (block.func_149688_o().func_76220_a() || block == Blocks.field_150404_cg || block == Blocks.field_150392_bi) {
            y -= block.func_149669_A();
         }

         return Math.max(y - hit.func_178782_a().func_177956_o(), 0.0);
      } else {
         return -1.0;
      }
   }

   public static double heightAboveGround(Entity entity) {
      return heightAboveGround(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
   }

   public static double heightAboveGround() {
      return heightAboveGround(mc.field_71439_g);
   }

   public static boolean groundWithin(double d) {
      double h = heightAboveGround();
      return h != -1.0 && h < d;
   }

   public static boolean landsWithin(int ticks) {
      if (mc.field_71439_g.field_70122_E) {
         return false;
      }

      double h = heightAboveGround();
      if (h < 0.0) {
         return false;
      }

      double fallen = 0.0;
      double motionY = mc.field_71439_g.field_70181_x;

      for (int i = 0; i < ticks; i++) {
         if (motionY < 0.0 && (fallen -= motionY) >= h) {
            return true;
         }

         motionY = (motionY - 0.08) * 0.98;
      }

      return false;
   }

   public static boolean inLiquid() {
      return mc.field_71439_g.func_70090_H() || mc.field_71439_g.func_180799_ab();
   }

   public static double horizontalDistanceSq(double x, double z) {
      double dx = mc.field_71439_g.field_70165_t - x;
      double dz = mc.field_71439_g.field_70161_v - z;
      return dx * dx + dz * dz;
   }

   public static BlockPos closer(BlockPos a, BlockPos b) {
      return mc.field_71439_g.func_174818_b(BlockUtils.center(a)) > mc.field_71439_g.func_174818_b(BlockUtils.center(b)) ? b : a;
   }

   public static Vec3 eyes(double x, double y, double z) {
      return new Vec3(x, y + mc.field_71439_g.func_70047_e(), z);
   }

   public static int idOffset() {
      int id = Math.abs(mc.field_71439_g.func_145782_y());
      return id > 999 ? id + 213 : id * 99;
   }

   public static int decimals(double d) {
      return (int)Math.round(d % 1.0 * 10000.0);
   }

   public static int posYDecimals() {
      return decimals(mc.field_71439_g.field_70163_u);
   }

   public static int motionYDecimals() {
      return (int)Math.round(mc.field_71439_g.field_70181_x % 10.0 * 10000.0);
   }

   public static float forwardInput() {
      float f = 0.0F;
      if (mc.field_71474_y.field_74351_w.func_151470_d()) {
         f++;
      }

      if (mc.field_71474_y.field_74368_y.func_151470_d()) {
         f--;
      }

      return f;
   }

   public static float strafeInput() {
      float f = 0.0F;
      if (mc.field_71474_y.field_74370_x.func_151470_d()) {
         f++;
      }

      if (mc.field_71474_y.field_74366_z.func_151470_d()) {
         f--;
      }

      return f;
   }

   public static boolean isMoving() {
      return mc.field_71439_g.field_71158_b.field_78900_b != 0.0F || mc.field_71439_g.field_71158_b.field_78902_a != 0.0F;
   }

   public static boolean jumpKeyDown() {
      return KeyUtils.isDown(mc.field_71474_y.field_74314_A);
   }

   public static void setJump(boolean jump) {
      mc.field_71439_g.field_71158_b.field_78901_c = jump;
   }

   public static void setSneak(boolean sneak) {
      boolean was = mc.field_71439_g.field_71158_b.field_78899_d;
      mc.field_71439_g.field_71158_b.field_78899_d = sneak;
      if (!was && sneak) {
         setForward((float)(getForward() * 0.3));
         setStrafe((float)(getStrafe() * 0.3));
      }
   }

   public static float getForward() {
      return mc.field_71439_g.field_71158_b.field_78900_b;
   }

   public static float getStrafe() {
      return mc.field_71439_g.field_71158_b.field_78902_a;
   }

   public static void setForward(float f) {
      mc.field_71439_g.field_71158_b.field_78900_b = f;
   }

   public static void setStrafe(float f) {
      mc.field_71439_g.field_71158_b.field_78902_a = f;
   }

   public static MoveDirection direction(double forward, double strafe) {
      MoveDirection d = null;
      if (forward == 0.0) {
         if (strafe == 0.0) {
            d = MoveDirection.NONE;
         } else if (strafe > 0.0) {
            d = MoveDirection.LEFT;
         } else if (strafe < 0.0) {
            d = MoveDirection.RIGHT;
         }
      } else if (forward > 0.0) {
         if (strafe == 0.0) {
            d = MoveDirection.FORWARD;
         } else if (strafe > 0.0) {
            d = MoveDirection.FORWARD_LEFT;
         } else if (strafe < 0.0) {
            d = MoveDirection.FORWARD_RIGHT;
         }
      } else if (forward < 0.0) {
         if (strafe == 0.0) {
            d = MoveDirection.BACK;
         } else if (strafe > 0.0) {
            d = MoveDirection.BACK_LEFT;
         } else if (strafe < 0.0) {
            d = MoveDirection.BACK_RIGHT;
         }
      }

      return d;
   }

   public static MoveDirection direction() {
      return direction(forwardInput(), strafeInput());
   }

   public static MoveDirection direction(float yaw) {
      float moveYaw = RotationManager.movementYaw();
      if (yaw == moveYaw) {
         return direction();
      }

      double rad = Math.toRadians(yaw - moveYaw);
      double cos = Math.cos(rad);
      double sin = Math.sin(rad);
      double forward = mc.field_71439_g.field_71158_b.field_78900_b;
      double strafe = mc.field_71439_g.field_71158_b.field_78902_a;
      double f = Math.round(forward * cos - strafe * sin);
      double s = Math.round(forward * sin + strafe * cos);
      return direction(f, s);
   }

   public static MoveDirection direction(MotionEvent e) {
      return direction(e.yaw);
   }

   public static boolean diagonalYaw() {
      float f = Math.abs(mc.field_71439_g.field_70177_z % 90.0F);
      return f > 10.0F && f < 80.0F;
   }

   public static boolean isDiagonal() {
      return diagonalYaw() || direction().diagonal;
   }

   public static float movementAngle() {
      return mc.field_71439_g.field_70177_z + (float)RotationUtils.inputAngle();
   }

   public static void jump() {
      mc.field_71439_g.func_70664_aZ();
   }

   public static void jump(double speed) {
      MoveUtils.strafe(speed);
      jump();
   }

   public static void multiplyMotion(double d) {
      mc.field_71439_g.field_70159_w *= d;
      mc.field_71439_g.field_70179_y *= d;
   }

   public static double[] motionTowards(EntityLivingBase entity) {
      double mx = mc.field_71439_g.field_70159_w;
      double mz = mc.field_71439_g.field_70179_y;
      double dx = entity.field_70165_t - mc.field_71439_g.field_70165_t;
      double dz = entity.field_70161_v - mc.field_71439_g.field_70161_v;
      double m2 = mx * mx + mz * mz;
      double d2 = dx * dx + dz * dz;
      double speed = Math.sqrt(m2);
      double dot = 0.0;
      if (m2 >= 1.0E-8 && d2 >= 1.0E-8) {
         double im = 1.0 / Math.sqrt(m2);
         double id = 1.0 / Math.sqrt(d2);
         dot = mx * im * (dx * id) + mz * im * (dz * id);
      }

      return new double[]{speed, dot};
   }

   public static void resetSprintToggleTimer() {
      ((IEntityPlayerSP)mc.field_71439_g).setSprintToggleTimer(0);
   }

   public static int potionLevel(Potion potion) {
      PotionEffect effect = mc.field_71439_g.func_70660_b(potion);
      return effect == null ? 0 : effect.func_76458_c() + 1;
   }

   public static int speedLevel() {
      return potionLevel(Potion.field_76424_c);
   }

   public static int miningFatigueLevel() {
      return potionLevel(Potion.field_76419_f);
   }

   public static double perSpeedLevel(double d) {
      return speedLevel() * d;
   }

   public static int currentSlot() {
      return mc.field_71439_g.field_71071_by.field_70461_c;
   }

   public static void setSlot(int slot, boolean sync) {
      mc.field_71439_g.field_71071_by.field_70461_c = slot;
      if (sync) {
         syncCurrentPlayItem();
      }
   }

   public static void sendSlot(int slot) {
      sendingSlot = true;
      PacketUtils.send(new C09PacketHeldItemChange(slot));
      sendingSlot = false;
   }

   public static void syncCurrentPlayItem() {
      ((IPlayerControllerMP)mc.field_71442_b).invokeSyncCurrentPlayItem();
   }

   public static boolean holding(Item item) {
      ItemStack itemStack = mc.field_71439_g.func_70694_bm();
      return itemStack != null && itemStack.func_77973_b() == item;
   }

   public static boolean holdingSword() {
      return ItemUtils.isSword(mc.field_71439_g.func_70694_bm());
   }

   public static boolean holdingWeapon(EntityLivingBase entity) {
      return ItemUtils.isWeapon(entity.func_70694_bm());
   }

   public static boolean holdingWeapon() {
      return holdingWeapon(mc.field_71439_g);
   }

   public static boolean holdingScaffoldBlock() {
      return ItemUtils.isScaffoldBlock(mc.field_71439_g.func_70694_bm());
   }

   public static boolean holdingBlock(Block block) {
      return ItemUtils.isBlock(mc.field_71439_g.func_70694_bm(), block);
   }

   public static boolean holdingBlock() {
      return ItemUtils.isBlock(mc.field_71439_g.func_70694_bm());
   }

   public static boolean holdingThrowable() {
      return ItemUtils.isThrowable(mc.field_71439_g.func_70694_bm());
   }

   public static boolean holdingTool() {
      return ItemUtils.isTool(mc.field_71439_g.func_70694_bm());
   }

   public static boolean holdingSharpness() {
      ItemStack itemStack = mc.field_71439_g.func_70694_bm();
      return itemStack != null && EnchantmentHelper.func_77506_a(Enchantment.field_180314_l.field_77352_x, itemStack) > 0;
   }

   public static boolean isEating(EntityPlayer player) {
      if (!mc.field_71439_g.func_71039_bw()) {
         return false;
      }

      EnumAction action = player.func_71011_bu().func_77973_b().func_77661_b(player.func_71011_bu());
      return action == EnumAction.EAT || action == EnumAction.DRINK;
   }

   public static boolean isBlocking() {
      Module killAura = ModuleManager.get("KillAura");
      return killAura != null && killAura.isFakeBlocking() && holdingSword()
         ? true
         : mc.field_71439_g.func_71039_bw()
            && mc.field_71439_g.func_71011_bu().func_77973_b().func_77661_b(mc.field_71439_g.func_71011_bu()) == EnumAction.BLOCK;
   }

   public static void clearEmptyStacks() {
      for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
         ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(i);
         if (itemStack != null && itemStack.field_77994_a <= 0) {
            mc.field_71439_g.field_71071_by.func_70299_a(i, null);
         }
      }
   }

   public static void swing(boolean packetOnly, boolean resetEquip) {
      if (packetOnly) {
         PacketUtils.send(new C0APacketAnimation());
      } else {
         mc.field_71439_g.func_71038_i();
      }

      if (resetEquip) {
         mc.func_175597_ag().func_78444_b();
      }
   }

   public static void attack(Entity entity, boolean packetSwing) {
      attacking = true;
      swing(packetSwing, false);
      mc.field_71442_b.func_78764_a(mc.field_71439_g, entity);
      ViaHooks.onNativeAttack(mc.field_71439_g);
      attacking = false;
      ClickUtils.onAttackClick();
   }

   public static void clickMouse() {
      ((IMinecraft)mc).invokeClickMouse();
   }

   public static void rightClickMouse() {
      ((IMinecraft)mc).invokeRightClickMouse();
   }

   public static void restartSwing() {
      EntityPlayerSP p = mc.field_71439_g;
      int n = p.func_70644_a(Potion.field_76422_e)
         ? 6 - (1 + p.func_70660_b(Potion.field_76422_e).func_76458_c())
         : (p.func_70644_a(Potion.field_76419_f) ? 6 + (1 + p.func_70660_b(Potion.field_76419_f).func_76458_c()) * 2 : 6);
      if (!p.field_82175_bq || p.field_110158_av >= n / 2 || p.field_110158_av < 0) {
         p.field_110158_av = -1;
         p.field_82175_bq = true;
      }
   }

   public static void sendChatMessage(String s) {
      mc.field_71439_g.func_71165_d(s);
   }

   public static void sendPlace(MovingObjectPosition hit, ItemStack itemStack) {
      float fx = (float)(hit.field_72307_f.field_72450_a - hit.func_178782_a().func_177958_n());
      float fy = (float)(hit.field_72307_f.field_72448_b - hit.func_178782_a().func_177956_o());
      float fz = (float)(hit.field_72307_f.field_72449_c - hit.func_178782_a().func_177952_p());
      PacketUtils.send(new C08PacketPlayerBlockPlacement(hit.func_178782_a(), hit.field_178784_b.func_176745_a(), itemStack, fx, fy, fz));
   }

   public static void place(MovingObjectPosition hit, ItemStack itemStack) {
      float fx = (float)(hit.field_72307_f.field_72450_a - hit.func_178782_a().func_177958_n());
      float fy = (float)(hit.field_72307_f.field_72448_b - hit.func_178782_a().func_177956_o());
      float fz = (float)(hit.field_72307_f.field_72449_c - hit.func_178782_a().func_177952_p());
      PacketUtils.send(new C08PacketPlayerBlockPlacement(hit.func_178782_a(), hit.field_178784_b.func_176745_a(), itemStack, fx, fy, fz));
      if (!isCreative()) {
         itemStack.func_179546_a(mc.field_71439_g, mc.field_71441_e, hit.func_178782_a(), hit.field_178784_b, fx, fy, fz);
         if (itemStack.field_77994_a <= 0) {
            ForgeEventFactory.onPlayerDestroyItem(mc.field_71439_g, itemStack);
         }
      }
   }

   public static boolean canRightClick() {
      return ((IMinecraft)mc).getRightClickDelayTimer() <= 0;
   }

   public static double blockReach() {
      return mc.field_71442_b.func_78757_d();
   }

   public static double vanillaReach() {
      return mc.field_71442_b.func_78749_i() ? 6.0 : 3.0;
   }

   public static double attackReach() {
      if (mc.field_71442_b.func_78749_i()) {
         return 6.0;
      }

      Module reach = ModuleManager.enabled("Reach");
      return reach != null
         ? MathUtils.randomBetween((SliderSetting)ModuleManager.setting(reach, "Min"), (SliderSetting)ModuleManager.setting(reach, "Max"))
         : 3.0;
   }

   public static boolean isCreative() {
      return mc.field_71439_g.field_71075_bZ.field_75098_d;
   }

   public static boolean isAdventure() {
      return !mc.field_71439_g.field_71075_bZ.field_75099_e;
   }

   public static EnumFacing facing() {
      return mc.field_71439_g.func_174811_aO();
   }

   public static MovingObjectPosition rayTraceFrom(double range, double x, double y, double z, float yaw, float pitch) {
      Vec3 from = eyes(x, y, z);
      Vec3 dir = RotationUtils.getVectorForRotation(yaw, pitch);
      Vec3 to = from.func_72441_c(dir.field_72450_a * range, dir.field_72448_b * range, dir.field_72449_c * range);
      return mc.field_71441_e.func_147447_a(from, to, false, false, false);
   }

   public static MovingObjectPosition rayTraceBlocks(double range, float yaw, float pitch) {
      return rayTraceFrom(range, mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v, yaw, pitch);
   }

   public static MovingObjectPosition rayTraceBlock(BlockPos pos, EnumFacing facing, double range, float yaw, float pitch) {
      MovingObjectPosition hit = rayTraceBlocks(range, yaw, pitch);
      if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK) {
         return BlockUtils.samePos(hit.func_178782_a(), pos) && (facing == null || hit.field_178784_b == facing) ? hit : null;
      } else {
         return null;
      }
   }

   public static boolean canReach(BlockPos pos, double range) {
      float[] r = RotationUtils.toBlock(pos);
      Vec3 from = mc.field_71439_g.func_174824_e(1.0F);
      Vec3 dir = RotationUtils.getVectorForRotation(r[0], r[1]);
      Vec3 to = from.func_72441_c(dir.field_72450_a * range, dir.field_72448_b * range, dir.field_72449_c * range);
      AxisAlignedBB box = BlockUtils.getBlock(pos).func_180646_a(mc.field_71441_e, pos);
      return box != null && box.func_72327_a(from, to) != null;
   }

   public static boolean rayHits(Entity entity, AxisAlignedBB box, float yaw, float pitch, double range) {
      if (entity != null && entity.func_70067_L()) {
         Vec3 from = mc.field_71439_g.func_174824_e(1.0F);
         Vec3 dir = RotationUtils.getVectorForRotation(yaw, pitch);
         Vec3 to = from.func_72441_c(dir.field_72450_a * range, dir.field_72448_b * range, dir.field_72449_c * range);
         float f = entity.func_70111_Y();
         box = box.func_72314_b(f, f, f);
         return box.func_72327_a(from, to) != null;
      } else {
         return false;
      }
   }

   public static boolean rayHits(Entity entity, float yaw, float pitch, double range) {
      return entity == null ? false : rayHits(entity, entity.func_174813_aQ(), yaw, pitch, range);
   }

   public static boolean rayHits(Entity entity, double range) {
      float[] r = RotationUtils.toEntityBox(entity);
      return rayHits(entity, r[0], r[1], range);
   }

   public static double rayDistanceSq(Entity entity, AxisAlignedBB box, float yaw, float pitch, double range) {
      if (entity != null && entity.func_70067_L()) {
         Vec3 from = mc.field_71439_g.func_174824_e(1.0F);
         Vec3 dir = RotationUtils.getVectorForRotation(yaw, pitch);
         Vec3 to = from.func_72441_c(dir.field_72450_a * range, dir.field_72448_b * range, dir.field_72449_c * range);
         float f = entity.func_70111_Y();
         box = box.func_72314_b(f, f, f);
         MovingObjectPosition hit = box.func_72327_a(from, to);
         return hit == null ? -1.0 : from.func_72436_e(hit.field_72307_f);
      } else {
         return -1.0;
      }
   }

   public static double rayDistanceSq(Entity entity, float yaw, float pitch, double range) {
      return entity == null ? -1.0 : rayDistanceSq(entity, entity.func_174813_aQ(), yaw, pitch, range);
   }

   public static double rayDistanceSq(Entity entity, double range) {
      float[] r = RotationUtils.toEntityBox(entity);
      return rayDistanceSq(entity, r[0], r[1], range);
   }

   public static double rayDistanceSq(Entity entity, double range, boolean toEntity) {
      float yaw;
      float pitch;
      if (toEntity) {
         float[] r = RotationUtils.toEntityBox(entity);
         yaw = r[0];
         pitch = r[1];
      } else {
         yaw = mc.field_71439_g.field_70177_z;
         pitch = mc.field_71439_g.field_70125_A;
      }

      Vec3 from = mc.field_71439_g.func_174824_e(1.0F);
      Vec3 dir = RotationUtils.getVectorForRotation(yaw, pitch);
      double dx = dir.field_72450_a * range;
      double dy = dir.field_72448_b * range;
      double dz = dir.field_72449_c * range;
      Vec3 to = from.func_72441_c(dx, dy, dz);

      for (Entity e : mc.field_71441_e
         .func_72839_b(mc.func_175606_aa(), mc.func_175606_aa().func_174813_aQ().func_72321_a(dx, dy, dz).func_72314_b(1.0, 1.0, 1.0))) {
         if (e == entity && e.func_70067_L()) {
            float f = e.func_70111_Y();
            AxisAlignedBB box = e.func_174813_aQ().func_72314_b(f, f, f);
            MovingObjectPosition hit = box.func_72327_a(from, to);
            if (hit != null) {
               return from.func_72436_e(hit.field_72307_f);
            }
         }
      }

      return -1.0;
   }

   public static boolean lookingAtInteractable() {
      if (mc.field_71476_x != null && mc.field_71476_x.field_72313_a == MovingObjectType.BLOCK) {
         BlockPos pos = mc.field_71476_x.func_178782_a();
         return pos != null && BlockUtils.isInteractable(BlockUtils.getBlock(pos));
      } else {
         return false;
      }
   }

   public static boolean lookingAtBot() {
      return mc.field_71476_x != null && mc.field_71476_x.field_72313_a == MovingObjectType.ENTITY
         ? BotCheck.isBot(mc.field_71476_x.field_72308_g, false)
         : false;
   }

   public static boolean facingPlayer(EntityLivingBase entity, float fov) {
      float f2 = RotationUtils.yawBetween(entity.field_70165_t, entity.field_70161_v, mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70161_v);
      double d = MathHelper.func_76138_g(f2 - entity.field_70177_z);
      return Math.abs(d) <= fov;
   }

   public static boolean awayFromPlayer(EntityLivingBase entity) {
      double d = mc.field_71439_g.func_70068_e(entity);
      return d > 1.0 && !facingPlayer(entity, 90.0F);
   }

   public static boolean inFov(float fov, double x, double z) {
      fov = (float)(fov * 0.5);
      double d = MathHelper.func_76138_g((mc.field_71439_g.field_70177_z - RotationUtils.yawTo(x, z)) % 360.0F);
      return d > 0.0 ? d < fov : d > -fov;
   }

   public static boolean inFov(float fov, Entity entity) {
      if (fov >= 360.0F) {
         return true;
      }

      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      float f = entity.func_70111_Y();
      AxisAlignedBB box = entity.func_174813_aQ().func_72314_b(f, f, f);
      return box.func_72318_a(eyes) ? true : inFov(fov, entity.field_70165_t, entity.field_70161_v);
   }

   public static boolean inFov(float fov, BlockPos pos) {
      return fov >= 360.0F ? true : inFov(fov, pos.func_177958_n(), pos.func_177952_p());
   }

   public static boolean isClicking() {
      Module autoClicker = ModuleManager.enabled("AutoClicker");
      Module killAura = ModuleManager.get("KillAura");
      return (autoClicker == null || !((ButtonSetting)ModuleManager.setting(autoClicker, "Left click")).isToggled())
            && (killAura == null || killAura.getTarget() == null || !((ButtonSetting)ModuleManager.setting(killAura, "Require mouse down")).isToggled())
         ? System.currentTimeMillis() - ClickUtils.lastLeftClick < 220L
         : Mouse.isButtonDown(0);
   }

   public static boolean matches(Entity entity, int type) {
      if (entity != null) {
         switch (type) {
            case 0:
               return entity instanceof EntityPlayer;
            case 1:
               return entity instanceof EntityPlayer || DamageTagsModule.isMob(entity);
            case 2:
               return true;
         }
      }

      return false;
   }

   public static boolean targetMatches(int type) {
      Module killAura = ModuleManager.get("KillAura");
      Module aimAssist = ModuleManager.get("AimAssist");
      Entity a = killAura != null ? killAura.getTarget() : null;
      Entity b = aimAssist != null && ((ButtonSetting)ModuleManager.setting(aimAssist, "Silent aim")).isToggled() ? aimAssist.getTarget() : null;
      Entity c = mc.field_71476_x != null ? mc.field_71476_x.field_72308_g : null;
      return matches(a, type) || matches(b, type) || matches(c, type);
   }

   public static boolean isInvisibleUnarmoured(EntityLivingBase entity) {
      if (!entity.func_82150_aj()) {
         return false;
      }

      for (int i = 0; i <= 4; i++) {
         if (entity.func_71124_b(i) != null) {
            return false;
         }
      }

      return true;
   }

   public static boolean isFriend(EntityPlayer player) {
      return Friends.isFriend(player.func_70005_c_());
   }

   public static boolean isEnemy(EntityPlayer player) {
      return Friends.isEnemy(player.func_70005_c_());
   }

   public static String username() {
      return Console.nick.isEmpty() ? mc.field_71439_g.func_70005_c_() : Console.nick;
   }

   public static String blockHitResult(double damage) {
      int n = (int)Math.round(damage * 1000.0);
      switch (n) {
         case 1088:
         case 1152:
         case 1216:
         case 1280:
         case 1344:
            return "&aBLOCKED";
         case 1564:
         case 1656:
         case 1748:
         case 1840:
         case 1932:
            return "&aBLOCKED CRIT";
         case 1904:
         case 2016:
         case 2128:
         case 2240:
         case 2352:
            return "&cUNBLOCKED";
         case 2856:
         case 3024:
         case 3192:
         case 3360:
         case 3528:
            return "&cUNBLOCKED CRIT";
         default:
            return "UNKNOWN";
      }
   }

   public static void ping(float volume, float pitch) {
      Sounds.queue("note.pling", volume, pitch);
   }

   public static void ping() {
      ping(1.0F, 1.0F);
   }

   public static String screenName(GuiScreen screen) {
      if (screen == null) {
         return "";
      } else if (screen instanceof ClickGui) {
         return "GuiRaven";
      } else {
         return screen instanceof HudEditor ? "GuiRavenEdit" : screen.getClass().getSimpleName();
      }
   }

   public static Slot chestSlotUnderMouse(GuiChest chest, int rows) {
      int n2 = rows / 9;
      int ySize = 114 + n2 * 18;
      int left = (chest.field_146294_l - 176) / 2;
      int top = (chest.field_146295_m - ySize) / 2;
      int mx = Mouse.getEventX() * chest.field_146294_l / mc.field_71443_c;
      int my = chest.field_146295_m - Mouse.getEventY() * chest.field_146295_m / mc.field_71440_d - 1;

      for (Slot slot : mc.field_71439_g.field_71070_bA.field_75151_b) {
         int x = mx - left;
         int y = my - top;
         if (x >= slot.field_75223_e - 1 && x < slot.field_75223_e + 16 + 1 && y >= slot.field_75221_f - 1 && y < slot.field_75221_f + 16 + 1) {
            return slot;
         }
      }

      return null;
   }

   public static List<String> bookPages() {
      if (mc.field_71462_r instanceof GuiScreenBook) {
         NBTTagList pages = (NBTTagList)ReflectionHelper.getPrivateValue(
            GuiScreenBook.class, (GuiScreenBook)mc.field_71462_r, new String[]{"bookPages", "field_146483_y"}
         );
         if (pages != null) {
            ArrayList<String> list = new ArrayList<>();

            for (int i = 0; i < pages.func_74745_c(); i++) {
               list.add(pages.func_150307_f(i));
            }

            return list;
         }
      }

      return null;
   }
}
