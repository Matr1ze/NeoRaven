package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_9;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public final class ViaElytraState {
   private static final Map<Integer, Boolean> FLYING = new HashMap<>();
   private static final Map<Integer, Integer> PENDING = new HashMap<>();
   private static final Map<Integer, ViaElytraAnimation> ANIMATIONS = new HashMap<>();
   private static Object world;
   private static Object session;

   private ViaElytraState() {
   }

   public static boolean isElytra(ItemStack stack) {
      if (stack != null && stack.field_77994_a > 0 && stack.func_77973_b() == Items.field_151027_R) {
         NBTTagCompound tag = stack.func_77978_p();
         return tag != null && tag.func_150297_b("VR|Protocol1_9To1_8|id", 3) && tag.func_74762_e("VR|Protocol1_9To1_8|id") == 443;
      } else {
         return false;
      }
   }

   public static boolean usable(ItemStack stack) {
      if (!isElytra(stack)) {
         return false;
      }

      NBTTagCompound tag = stack.func_77978_p();
      int damage = tag.func_150297_b("VR|Protocol1_9To1_8|data", 99) ? tag.func_74765_d("VR|Protocol1_9To1_8|data") & 65535 : stack.func_77952_i();
      return damage < 431;
   }

   private static boolean prepare() {
      Minecraft mc = Minecraft.func_71410_x();
      Object current = ViaOffhandBridge.sessionIdentity();
      if (world != mc.field_71441_e || session != current) {
         clear();
         world = mc.field_71441_e;
         session = current;
      }

      return current != null && mc.field_71441_e != null;
   }

   public static void clear() {
      FLYING.clear();
      PENDING.clear();
      ANIMATIONS.clear();
      world = null;
      session = null;
   }

   public static void remove(int entity) {
      FLYING.remove(entity);
      PENDING.remove(entity);
      ANIMATIONS.remove(entity);
   }

   public static ViaElytraAnimation animation(EntityPlayer player) {
      if (player != null && prepare() && player.field_70170_p == world) {
         ViaElytraAnimation animation = ANIMATIONS.get(player.func_145782_y());
         if (animation == null) {
            animation = new ViaElytraAnimation();
            ANIMATIONS.put(player.func_145782_y(), animation);
         }

         return animation;
      } else {
         return null;
      }
   }

   public static void animationTick(EntityLivingBase entity) {
      if (entity instanceof EntityPlayer) {
         EntityPlayer player = (EntityPlayer)entity;
         ViaElytraAnimation animation = animation(player);
         if (animation != null) {
            boolean gliding = flying(player);
            animation.tick(gliding, !gliding && player.func_70093_af(), player.field_70159_w, player.field_70181_x, player.field_70179_y);
         }
      }
   }

   public static void tick() {
      prepare();
   }

   public static void flags(EntityPlayerSP local, int entity, int flags) {
      if (prepare()) {
         boolean active = (flags & 128) != 0;
         PENDING.remove(entity);
         FLYING.put(entity, active);
      }
   }

   public static boolean flying(EntityPlayer player) {
      return player != null && !FLYING.isEmpty() && prepare() && player.field_70170_p == world && Boolean.TRUE.equals(FLYING.get(player.func_145782_y()));
   }

   public static boolean canStart(EntityPlayerSP player) {
      return !player.field_70122_E
         && !player.func_70115_ae()
         && !player.field_70128_L
         && !player.field_71075_bZ.field_75100_b
         && !player.func_70090_H()
         && !player.func_180799_ab()
         && !player.func_70617_f_()
         && !flightEffect(player, 1)
         && usable(player.func_82169_q(2));
   }

   public static void input(EntityPlayerSP player, boolean previousJump) {
      if (prepare()) {
         if (!previousJump && player.field_71158_b.field_78901_c && !flying(player) && canStart(player)) {
            UserConnection connection = ViaOffhandBridge.connection();
            if (connection != null) {
               int entity = player.func_145782_y();
               FLYING.put(entity, true);
               PENDING.put(entity, player.field_70173_aa);
               connection.getChannel().eventLoop().execute(() -> startPacket(connection, entity));
            }
         }
      }
   }

   static void startPacket(UserConnection user, int entity) {
      if (ViaNativePlayerState.usesModernCollisionShapes(user)) {
         PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_9.PLAYER_COMMAND, user);
         packet.write(Types.VAR_INT, entity);
         packet.write(Types.VAR_INT, 8);
         packet.write(Types.VAR_INT, 0);
         packet.sendToServer(Protocol1_9To1_8.class);
      }
   }

   private static boolean flightEffect(EntityPlayerSP player, int mask) {
      UserConnection user = ViaOffhandBridge.connection();
      return user != null && ViaModernEntityProtocol.hasFlightEffect(user, player.func_145782_y(), mask, player.field_70170_p);
   }

   public static boolean travel(EntityLivingBase entity) {
      if (entity instanceof EntityPlayerSP && flying((EntityPlayer)entity)) {
         EntityPlayerSP player = (EntityPlayerSP)entity;
         if (player.func_70617_f_()) {
            FLYING.put(player.func_145782_y(), false);
            PENDING.remove(player.func_145782_y());
            return false;
         }

         if (!player.func_70090_H() && !player.func_180799_ab() && !player.field_71075_bZ.field_75100_b && !player.field_70128_L) {
            ViaElytraPhysics.Vector motion = ViaElytraPhysics.movement(
               new ViaElytraPhysics.Vector(player.field_70159_w, player.field_70181_x, player.field_70179_y),
               ViaElytraPhysics.look(player.field_70125_A, player.field_70177_z),
               player.field_70125_A,
               player.field_70181_x <= 0.0 && flightEffect(player, 2) ? 0.01 : 0.08
            );
            player.field_70159_w = motion.x;
            player.field_70181_x = motion.y;
            player.field_70179_y = motion.z;
            if (player.field_70181_x > -0.5) {
               player.field_70143_R = 1.0F;
            }

            player.func_70091_d(player.field_70159_w, player.field_70181_x, player.field_70179_y);
            player.field_70722_aY = player.field_70721_aZ;
            player.field_70721_aZ = player.field_70721_aZ + (0.0F - player.field_70721_aZ) * 0.4F;
            player.field_70754_ba = player.field_70754_ba + player.field_70721_aZ;
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
