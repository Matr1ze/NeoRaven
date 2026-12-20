package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.mixin.via.client.MinecraftRightClickDelayAccessor;
import xyz.daikirai.mixin.via.client.PlayerControllerMPOffhandAccessor;

public final class ViaOffhandBridge {
   private static Object lastConnection;
   private static Object lastWorld;
   private static EntityPlayerSP lastPlayer;
   private static final Map<Integer, byte[]> REMOTE_ITEMS = new HashMap<>();
   private static final Map<Integer, Integer> REMOTE_FLAGS = new HashMap<>();

   private ViaOffhandBridge() {
   }

   public static boolean active() {
      return connection() != null;
   }

   public static Object sessionIdentity() {
      return connection();
   }

   static UserConnection connection() {
      if (ViaClient.ready() && ViaOffhandProtocol.installed()) {
         ViaSession session = ViaClient.currentSession();
         return session != null
               && session.user.getChannel() != null
               && session.user.getChannel().isOpen()
               && ViaNativePlayerState.usesModernCollisionShapes(session.user)
            ? session.user
            : null;
      } else {
         return null;
      }
   }

   public static void tick() {
      Minecraft mc = Minecraft.func_71410_x();
      UserConnection user = connection();
      if (user != lastConnection || mc.field_71441_e != lastWorld || mc.field_71439_g != lastPlayer) {
         if (lastPlayer != null) {
            ViaOffhandState.stop(lastPlayer);
            ViaOffhandInventory.detach(lastPlayer);
         }

         ViaOffhandState.clear();
         REMOTE_ITEMS.clear();
         REMOTE_FLAGS.clear();
         lastConnection = user;
         lastWorld = mc.field_71441_e;
         lastPlayer = mc.field_71439_g;
      }

      if (user != null && mc.field_71441_e != null && mc.field_71439_g != null) {
         ViaOffhandInventory.attach(mc.field_71439_g);

         ViaOffhandStorage.Update update;
         while ((update = ViaOffhandProtocol.storage(user).poll()) != null) {
            if (update.kind == 5) {
               ViaOffhandState.stop(mc.field_71439_g);
               ViaOffhandState.clear();
               ViaElytraState.clear();
               ViaSwimmingVisuals.clear();
               REMOTE_ITEMS.clear();
               REMOTE_FLAGS.clear();
            } else if (update.kind == 0) {
               ViaOffhandState.set(mc.field_71439_g, decode(update.item));
            } else if (update.kind == 1) {
               REMOTE_ITEMS.put(update.entityId, update.item);
               Entity entity = mc.field_71441_e.func_73045_a(update.entityId);
               if (entity instanceof EntityPlayer && entity != mc.field_71439_g) {
                  ViaOffhandState.setRemote((EntityPlayer)entity, decode(update.item));
               }
            } else if (update.kind == 8) {
               ViaElytraState.flags(mc.field_71439_g, update.entityId, update.value);
               ViaSwimmingVisuals.flags(update.entityId, update.value);
            } else if (update.kind == 2) {
               if (update.entityId == mc.field_71439_g.func_145782_y()) {
                  if ((update.value & 3) != 3) {
                     ViaOffhandState.stop(mc.field_71439_g);
                  } else if (!ViaOffhandState.using(mc.field_71439_g) && ViaOffhandState.get(mc.field_71439_g) != null) {
                     beginLocalUse(mc.field_71439_g, ViaOffhandState.get(mc.field_71439_g));
                  }
               } else {
                  REMOTE_FLAGS.put(update.entityId, update.value);
               }
            } else if (update.kind == 7) {
               ViaOffhandState.shieldCooldown(mc.field_71439_g, update.value);
               if (update.value > 0 && ViaModernItemUsePhysics.isShield(ViaOffhandState.useStack(mc.field_71439_g))) {
                  ViaOffhandState.stop(mc.field_71439_g);
               }
            } else {
               Entity entity = mc.field_71441_e.func_73045_a(update.entityId);
               if (update.kind == 6) {
                  ViaElytraState.remove(update.entityId);
                  ViaSwimmingVisuals.remove(update.entityId);
                  REMOTE_ITEMS.remove(update.entityId);
                  REMOTE_FLAGS.remove(update.entityId);
                  if (entity instanceof EntityPlayer) {
                     ViaOffhandState.remove((EntityPlayer)entity);
                  }
               } else if (entity instanceof EntityPlayer) {
                  if (update.kind == 3) {
                     ViaOffhandState.swing((EntityPlayer)entity);
                  } else if (update.kind == 4) {
                     ViaOffhandState.stop((EntityPlayer)entity);
                  }
               }
            }
         }

         for (Object value : mc.field_71441_e.field_73010_i) {
            EntityPlayer player = (EntityPlayer)value;
            if (player != mc.field_71439_g) {
               byte[] pending = REMOTE_ITEMS.remove(player.func_145782_y());
               if (pending != null) {
                  ViaOffhandState.setRemote(player, decode(pending));
               }

               Integer flags = REMOTE_FLAGS.get(player.func_145782_y());
               if (flags != null) {
                  ViaOffhandState.remoteUse(player, (flags & 3) == 3);
               }
            }
         }

         ViaOffhandState.tick(mc.field_71439_g);
         if (ViaOffhandState.using(mc.field_71439_g) && (mc.field_71439_g.field_70128_L || mc.field_71439_g.func_175149_v())) {
            stopUse(mc.field_71439_g);
         }
      }
   }

   private static ItemStack decode(byte[] encoded) {
      if (encoded == null) {
         return null;
      }

      ByteBuf buffer = Unpooled.wrappedBuffer(encoded);

      try {
         return new PacketBuffer(buffer).func_150791_c();
      } catch (IOException failure) {
         ViaClient.LOGGER.error("Could not read confirmed offhand item", failure);
         return null;
      } finally {
         buffer.release();
      }
   }

   public static boolean swap(EntityPlayerSP player) {
      UserConnection user = connection();
      if (user != null && player != null && !player.func_175149_v()) {
         Minecraft mc = Minecraft.func_71410_x();
         if (player.func_71039_bw()) {
            mc.field_71442_b.func_78766_c(player);
         }

         ViaOffhandState.stop(player);
         sync(mc);
         return dispatch(user, () -> ViaOffhandPackets.swap(user));
      } else {
         return false;
      }
   }

   public static boolean rightClick(Minecraft mc) {
      EntityPlayerSP player = mc.field_71439_g;
      if (!active()
         || player == null
         || mc.field_71441_e == null
         || mc.field_71442_b == null
         || mc.field_71442_b.func_181040_m()
         || player.func_71039_bw()
         || player.func_175149_v()
         || ViaOffhandState.get(player) == null) {
         return false;
      }

      if (ViaModernItemUsePhysics.isPassiveTotem(ViaOffhandState.get(player))) {
         return false;
      }

      ItemStack main = player.func_70694_bm();
      if (mainHasPriority(player, main)) {
         return false;
      }

      ((MinecraftRightClickDelayAccessor)mc).boop$setRightClickDelayTimer(4);
      MovingObjectPosition hit = mc.field_71476_x;
      if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK) {
         BlockPos pos = hit.func_178782_a();
         if (mc.field_71442_b.func_178890_a(player, mc.field_71441_e, main, pos, hit.field_178784_b, hit.field_72307_f)) {
            if (ViaNativePlayerState.usesModernInteractionPackets(connection())) {
               Object previous = ViaNativeInteractionSwing.enter(player);

               try {
                  player.func_71038_i();
               } finally {
                  ViaNativeInteractionSwing.restore(previous);
               }
            } else {
               player.func_71038_i();
            }

            return true;
         } else {
            return tryMainAirUse(mc, player, main) ? true : useOnBlock(player, pos, hit.field_178784_b, hit.field_72307_f);
         }
      } else if (hit != null && hit.field_72313_a == MovingObjectType.ENTITY && hit.field_72308_g != null) {
         if (mc.field_71442_b.func_178894_a(player, hit.field_72308_g, hit)) {
            return true;
         }

         if (ViaNativePlayerState.usesModernInteractionPackets(connection())) {
            if (player.func_70998_m(hit.field_72308_g)) {
               return true;
            }
         } else if (mc.field_71442_b.func_78768_b(player, hit.field_72308_g)) {
            return true;
         }

         if (tryMainAirUse(mc, player, main)) {
            return true;
         }

         if (!interact(player, hit.field_72308_g, hit.field_72307_f)) {
            return false;
         }

         ItemStack offhand = ViaOffhandState.get(player);
         EnumAction action = offhand.func_77975_n();
         if (ViaModernItemUsePhysics.isShield(offhand)
            || ViaModernItemUsePhysics.isSpear(offhand)
            || ViaModernItemUsePhysics.isCrossbow(offhand)
            || ViaModernItemUsePhysics.isSpyglass(offhand)
            || action == EnumAction.DRINK
            || action == EnumAction.BOW
            || action == EnumAction.EAT && (hit.field_72308_g instanceof EntityPlayer || hit.field_72308_g instanceof EntityMob)) {
            use(player);
         }

         return true;
      } else {
         return tryMainAirUse(mc, player, main) ? true : use(player);
      }
   }

   private static boolean tryMainAirUse(Minecraft mc, EntityPlayerSP player, ItemStack main) {
      if (main != null && !(main.func_77973_b() instanceof ItemSword)) {
         boolean projectileUse = ViaPearlCooldown.ready(player, main);
         return mc.field_71442_b.func_78769_a(player, mc.field_71441_e, main) || projectileUse;
      } else {
         return false;
      }
   }

   static boolean mainHasPriority(EntityPlayer player, ItemStack main) {
      if (main == null) {
         return false;
      } else if (ViaPearlCooldown.coolingDown(player, main)) {
         return false;
      } else if (ViaModernItemUsePhysics.isSpyglass(main)) {
         return true;
      } else if (main.func_77973_b() == Items.field_151152_bP && ViaElytraState.flying(player)) {
         return true;
      } else if (ViaModernItemUsePhysics.isSpear(main)) {
         return true;
      } else if (ViaModernItemUsePhysics.isShield(main)) {
         return true;
      } else if (ViaModernItemUsePhysics.isCrossbow(main)) {
         return ViaModernItemUsePhysics.isChargedCrossbow(main) || hasProjectile(player, true, true);
      } else if (main.func_77973_b() instanceof ItemSword) {
         return false;
      } else if (main.func_77975_n() == EnumAction.EAT) {
         return player.func_71043_e(false) || main.func_77973_b() == Items.field_151153_ao;
      } else {
         return main.func_77973_b() instanceof ItemBow
            ? hasProjectile(player, false, true)
            : main.func_77973_b() instanceof ItemBucket || main.func_77975_n() != EnumAction.NONE;
      }
   }

   public static boolean use(EntityPlayerSP player) {
      UserConnection user = connection();
      ItemStack stack = ViaOffhandState.get(player);
      if (user == null || stack == null || ViaModernItemUsePhysics.isPassiveTotem(stack)) {
         return false;
      }

      if (ViaModernItemUsePhysics.isShield(stack) && ViaOffhandState.shieldCoolingDown(player)) {
         return true;
      }

      sync(Minecraft.func_71410_x());
      float yaw = player.field_70177_z;
      float pitch = player.field_70125_A;
      if (!dispatch(user, () -> ViaOffhandPackets.use(user, yaw, pitch))) {
         return false;
      }

      if (ViaPearlCooldown.coolingDown(player, stack)) {
         return true;
      }

      ViaPearlCooldown.predict(player, stack);
      beginLocalUse(player, stack);
      return true;
   }

   public static boolean useOnBlock(EntityPlayerSP player, BlockPos pos, EnumFacing face, Vec3 hit) {
      UserConnection user = connection();
      ItemStack stack = ViaOffhandState.get(player);
      if (user != null && stack != null && !ViaModernItemUsePhysics.isPassiveTotem(stack) && pos != null && face != null && hit != null) {
         sync(Minecraft.func_71410_x());
         BlockPosition position = new BlockPosition(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
         float x = (float)(hit.field_72450_a - pos.func_177958_n());
         float y = (float)(hit.field_72448_b - pos.func_177956_o());
         float z = (float)(hit.field_72449_c - pos.func_177952_p());
         int direction = face.func_176745_a();
         if (!dispatch(user, () -> ViaOffhandPackets.useOnBlock(user, position, direction, x, y, z))) {
            return false;
         }

         ViaOffhandState.swing(player);
         if (!ViaNativePlayerState.usesModernInteractionPackets(user)) {
            swing(user);
         }

         if (ViaModernItemUsePhysics.isShield(stack)
            || ViaModernItemUsePhysics.isSpear(stack)
            || ViaModernItemUsePhysics.isSpyglass(stack)
            || ViaPearlCooldown.projectile(stack)
            || stack.func_77973_b() instanceof ItemBucket
            || stack.func_77975_n() != EnumAction.NONE) {
            use(player);
         }

         return true;
      } else {
         return false;
      }
   }

   private static boolean interact(EntityPlayerSP player, Entity target, Vec3 hit) {
      UserConnection user = connection();
      if (user != null && !ViaModernItemUsePhysics.isPassiveTotem(ViaOffhandState.get(player))) {
         int id = target.func_145782_y();
         float x = (float)(hit.field_72450_a - target.field_70165_t);
         float y = (float)(hit.field_72448_b - target.field_70163_u);
         float z = (float)(hit.field_72449_c - target.field_70161_v);
         sync(Minecraft.func_71410_x());
         return dispatch(user, () -> ViaOffhandPackets.interact(user, id, x, y, z));
      } else {
         return false;
      }
   }

   private static void beginLocalUse(EntityPlayerSP player, ItemStack stack) {
      if (!ViaModernItemUsePhysics.isPassiveTotem(stack)) {
         if (ViaModernItemUsePhysics.isSpyglass(stack)) {
            ViaOffhandState.begin(player, ViaModernItemUsePhysics.continuousUseDuration(stack));
         } else if (ViaModernItemUsePhysics.isSpear(stack)) {
            ViaOffhandState.begin(player, 72000);
         } else if (ViaModernItemUsePhysics.isShield(stack)) {
            if (!ViaOffhandState.shieldCoolingDown(player)) {
               ViaOffhandState.begin(player, 72000);
            }
         } else if (ViaModernItemUsePhysics.isCrossbow(stack)) {
            if (!ViaModernItemUsePhysics.isChargedCrossbow(stack) && hasProjectile(player, true, false)) {
               ViaOffhandState.begin(player, 72000);
            }
         } else {
            EnumAction action = stack.func_77975_n();
            if (action == EnumAction.EAT && !player.func_71043_e(false) && stack.func_77973_b() != Items.field_151153_ao) {
               return;
            }

            if (action == EnumAction.BOW && !hasProjectile(player, false, false)) {
               return;
            }

            if (!(stack.func_77973_b() instanceof ItemSword)
               && (action == EnumAction.EAT || action == EnumAction.DRINK || action == EnumAction.BOW || action == EnumAction.BLOCK)) {
               ViaOffhandState.begin(player, Math.max(1, stack.func_77988_m()));
            }
         }
      }
   }

   private static boolean hasProjectile(EntityPlayer player, boolean crossbow, boolean mainHand) {
      return player.field_71075_bZ.field_75098_d
         || player.field_71071_by.func_146028_b(Items.field_151032_g)
         || ViaModernItemUsePhysics.isHeldProjectile(mainHand ? ViaOffhandState.get(player) : player.func_70694_bm(), crossbow);
   }

   public static void stopUse(EntityPlayerSP player) {
      if (ViaOffhandState.using(player)) {
         Minecraft.func_71410_x().field_71442_b.func_78766_c(player);
         ViaOffhandState.stop(player);
      }
   }

   private static void swing(UserConnection user) {
      dispatch(user, () -> ViaOffhandPackets.swing(user));
   }

   private static void sync(Minecraft mc) {
      ((PlayerControllerMPOffhandAccessor)mc.field_71442_b).boop$syncOffhandMainSlot();
   }

   private static boolean dispatch(UserConnection user, Runnable action) {
      if (user.getChannel() != null && user.getChannel().isOpen()) {
         Runnable guarded = () -> {
            if (ViaNativePlayerState.usesModernCollisionShapes(user)) {
               try {
                  action.run();
               } catch (Exception failure) {
                  ViaClient.LOGGER.error("Modern offhand action failed", failure);
               }
            }
         };
         if (user.getChannel().eventLoop().inEventLoop()) {
            guarded.run();
         } else {
            user.getChannel().eventLoop().execute(guarded);
         }

         return true;
      } else {
         return false;
      }
   }
}
