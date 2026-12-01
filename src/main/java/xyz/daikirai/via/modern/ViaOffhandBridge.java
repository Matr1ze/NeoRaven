package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.MinecraftRightClickDelayAccessor;
import xyz.daikirai.mixin.via.client.PlayerControllerMPOffhandAccessor;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/** Native interaction entry points; all generated packets traverse the remaining real Via chain. */
public final class ViaOffhandBridge {
    private static Object lastConnection, lastWorld;
    private static EntityPlayerSP lastPlayer;
    private static final Map<Integer, byte[]> REMOTE_ITEMS = new HashMap<Integer, byte[]>();
    private static final Map<Integer, Integer> REMOTE_FLAGS = new HashMap<Integer, Integer>();
    private ViaOffhandBridge() { }

    public static boolean active() { return connection() != null; }
    public static Object sessionIdentity() { return connection(); }

    static UserConnection connection() {
        if (!ViaClient.ready() || !ViaOffhandProtocol.installed()) return null;
        ViaSession session = ViaClient.currentSession();
        return session != null && session.user.getChannel()!=null && session.user.getChannel().isOpen()
                && ViaNativePlayerState.usesModernCollisionShapes(session.user) ? session.user : null;
    }

    /** Called on the Minecraft thread before keyboard actions and entity ticks. */
    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        UserConnection user = connection();
        if (user != lastConnection || mc.theWorld != lastWorld || mc.thePlayer != lastPlayer) {
            if (lastPlayer != null) { ViaOffhandState.stop(lastPlayer); ViaOffhandInventory.detach(lastPlayer); }
            ViaOffhandState.clear();
            REMOTE_ITEMS.clear(); REMOTE_FLAGS.clear();
            lastConnection=user; lastWorld=mc.theWorld; lastPlayer=mc.thePlayer;
        }
        if (user == null || mc.theWorld == null || mc.thePlayer == null) return;
        ViaOffhandInventory.attach(mc.thePlayer);
        ViaOffhandStorage.Update update;
        while ((update = ViaOffhandProtocol.storage(user).poll()) != null) {
            if (update.kind == ViaOffhandStorage.RESET) {
                ViaOffhandState.stop(mc.thePlayer); ViaOffhandState.clear();
                ViaElytraState.clear();
                ViaSwimmingVisuals.clear();
                REMOTE_ITEMS.clear(); REMOTE_FLAGS.clear();
            } else if (update.kind == ViaOffhandStorage.LOCAL_ITEM) {
                ViaOffhandState.set(mc.thePlayer, decode(update.item));
            } else if (update.kind == ViaOffhandStorage.REMOTE_ITEM) {
                REMOTE_ITEMS.put(update.entityId, update.item);
                Entity entity = mc.theWorld.getEntityByID(update.entityId);
                if (entity instanceof EntityPlayer && entity != mc.thePlayer) ViaOffhandState.setRemote((EntityPlayer)entity, decode(update.item));
            } else if (update.kind == ViaOffhandStorage.ELYTRA_FLAGS) {
                ViaElytraState.flags(mc.thePlayer, update.entityId, update.value);
                ViaSwimmingVisuals.flags(update.entityId, update.value);
            } else if (update.kind == ViaOffhandStorage.USE_FLAGS) {
                if(update.entityId==mc.thePlayer.getEntityId()) {
                    if((update.value&3)!=3) ViaOffhandState.stop(mc.thePlayer);
                    else if(!ViaOffhandState.using(mc.thePlayer) && ViaOffhandState.get(mc.thePlayer)!=null) beginLocalUse(mc.thePlayer,ViaOffhandState.get(mc.thePlayer));
                } else REMOTE_FLAGS.put(update.entityId, update.value);
            } else if(update.kind==ViaOffhandStorage.COOLDOWN) {
                ViaOffhandState.shieldCooldown(mc.thePlayer,update.value);
                if(update.value>0 && ViaModernItemUsePhysics.isShield(ViaOffhandState.useStack(mc.thePlayer))) ViaOffhandState.stop(mc.thePlayer);
            } else {
                Entity entity = mc.theWorld.getEntityByID(update.entityId);
                if (update.kind == ViaOffhandStorage.REMOVE) {
                    ViaElytraState.remove(update.entityId);
                    ViaSwimmingVisuals.remove(update.entityId);
                    REMOTE_ITEMS.remove(update.entityId); REMOTE_FLAGS.remove(update.entityId);
                    if (entity instanceof EntityPlayer) ViaOffhandState.remove((EntityPlayer)entity);
                } else if (entity instanceof EntityPlayer) {
                    if (update.kind == ViaOffhandStorage.SWING) ViaOffhandState.swing((EntityPlayer)entity);
                    else if (update.kind == ViaOffhandStorage.FINISH) ViaOffhandState.stop((EntityPlayer)entity);
                }
            }
        }
        // Equipment may precede its entity's native spawn task. Keep the latest confirmed item
        // by id until the actual player exists, rather than replacing it with an invented stack.
        for (Object value : mc.theWorld.playerEntities) {
            EntityPlayer player = (EntityPlayer)value;
            if (player == mc.thePlayer) continue;
            byte[] pending = REMOTE_ITEMS.remove(player.getEntityId());
            if (pending != null) ViaOffhandState.setRemote(player, decode(pending));
            Integer flags = REMOTE_FLAGS.get(player.getEntityId());
            if (flags != null) ViaOffhandState.remoteUse(player, (flags & 3) == 3);
        }
        ViaOffhandState.tick(mc.thePlayer);
        if (ViaOffhandState.using(mc.thePlayer) && (mc.thePlayer.isDead || mc.thePlayer.isSpectator())) stopUse(mc.thePlayer);
    }

    private static ItemStack decode(byte[] encoded) {
        if (encoded == null) return null;
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        try { return new PacketBuffer(buffer).readItemStackFromBuffer(); }
        catch (java.io.IOException failure) { ViaClient.LOGGER.error("Could not read confirmed offhand item", failure); return null; }
        finally { buffer.release(); }
    }

    public static boolean swap(EntityPlayerSP player) {
        UserConnection user = connection();
        if (user == null || player == null || player.isSpectator()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (player.isUsingItem()) mc.playerController.onStoppedUsingItem(player);
        ViaOffhandState.stop(player);
        sync(mc);
        return dispatch(user, () -> ViaOffhandPackets.swap(user));
    }

    /** Returns true only when this call owns the native right-click. */
    public static boolean rightClick(Minecraft mc) {
        EntityPlayerSP player = mc.thePlayer;
        if (!active() || player == null || mc.theWorld == null || mc.playerController == null
                || mc.playerController.getIsHittingBlock() || player.isUsingItem()
                || player.isSpectator() || ViaOffhandState.get(player) == null) return false;
        // Leave the complete ordinary main-hand interaction path in control. A passive totem
        // neither claims the click nor sends use/placement packets for its horse-armor proxy.
        if (ViaModernItemUsePhysics.isPassiveTotem(ViaOffhandState.get(player))) return false;
        ItemStack main = player.getHeldItem();
        if (mainHasPriority(player,main)) return false;
        ((MinecraftRightClickDelayAccessor)mc).boop$setRightClickDelayTimer(4);
        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            // Preserve normal main-hand block activation (chests/buttons/doors) before trying the other hand.
            if (mc.playerController.onPlayerRightClick(player, mc.theWorld, main, pos, hit.sideHit, hit.hitVec)) {
                if (ViaNativePlayerState.usesModernInteractionPackets(connection())) {
                    Object previous = ViaNativeInteractionSwing.enter(player);
                    try { player.swingItem(); }
                    finally { ViaNativeInteractionSwing.restore(previous); }
                } else player.swingItem();
                return true;
            }
            if(tryMainAirUse(mc,player,main)) return true;
            return useOnBlock(player, pos, hit.sideHit, hit.hitVec);
        }
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && hit.entityHit != null) {
            if (mc.playerController.isPlayerRightClickingOnEntity(player, hit.entityHit, hit)) return true;
            if (ViaNativePlayerState.usesModernInteractionPackets(connection())) {
                // The new INTERACT already includes hit location and invokes the server's generic
                // fallback. Only run the local generic prediction; a second old packet duplicates it.
                if (player.interactWith(hit.entityHit)) return true;
            } else if (mc.playerController.interactWithEntitySendPacket(player,hit.entityHit)) return true;
            if(tryMainAirUse(mc,player,main)) return true;
            if(!interact(player,hit.entityHit,hit.hitVec)) return false;
            ItemStack offhand=ViaOffhandState.get(player);
            EnumAction action=offhand.getItemUseAction();
            if(ViaModernItemUsePhysics.isShield(offhand) || ViaModernItemUsePhysics.isSpear(offhand) || ViaModernItemUsePhysics.isCrossbow(offhand)
                    || ViaModernItemUsePhysics.isSpyglass(offhand)
                    || action==EnumAction.DRINK || action==EnumAction.BOW
                    || action==EnumAction.EAT && (hit.entityHit instanceof EntityPlayer || hit.entityHit instanceof net.minecraft.entity.monster.EntityMob)) use(player);
            return true;
        }
        if(tryMainAirUse(mc,player,main)) return true;
        return use(player);
    }

    private static boolean tryMainAirUse(Minecraft mc,EntityPlayerSP player,ItemStack main) {
        // Real main-hand PASS packets matter to server-defined items. The native sword's
        // BLOCK callback is deliberately excluded so it cannot arm a cosmetic use first.
        if (main == null || main.getItem() instanceof ItemSword) return false;
        // Legacy creative projectiles return an unchanged stack after a real modern throw.
        boolean projectileUse = ViaPearlCooldown.ready(player, main);
        return mc.playerController.sendUseItem(player, mc.theWorld, main) || projectileUse;
    }

    static boolean mainHasPriority(EntityPlayer player,ItemStack main) {
        if (main == null) return false;
        if (ViaPearlCooldown.coolingDown(player, main)) return false;
        if (ViaModernItemUsePhysics.isSpyglass(main)) return true;
        if (main.getItem() == net.minecraft.init.Items.fireworks && ViaElytraState.flying(player)) return true;
        if (ViaModernItemUsePhysics.isSpear(main)) return true;
        if (ViaModernItemUsePhysics.isShield(main)) return true;
        if (ViaModernItemUsePhysics.isCrossbow(main)) return ViaModernItemUsePhysics.isChargedCrossbow(main) || hasProjectile(player,true,true);
        if (main.getItem() instanceof ItemSword) return false;
        if (main.getItemUseAction()==EnumAction.EAT) return player.canEat(false) || main.getItem()==net.minecraft.init.Items.golden_apple;
        if (main.getItem() instanceof ItemBow) {
            return hasProjectile(player,false,true);
        }
        return main.getItem() instanceof ItemBucket || main.getItemUseAction() != EnumAction.NONE;
    }

    public static boolean use(EntityPlayerSP player) {
        final UserConnection user = connection();
        final ItemStack stack = ViaOffhandState.get(player);
        if (user == null || stack == null || ViaModernItemUsePhysics.isPassiveTotem(stack)) return false;
        if(ViaModernItemUsePhysics.isShield(stack) && ViaOffhandState.shieldCoolingDown(player)) return true;
        sync(Minecraft.getMinecraft());
        final float yaw=player.rotationYaw, pitch=player.rotationPitch;
        if (!dispatch(user, () -> ViaOffhandPackets.use(user,yaw,pitch))) return false;
        if (ViaPearlCooldown.coolingDown(player, stack)) return true;
        ViaPearlCooldown.predict(player, stack);
        beginLocalUse(player, stack);
        return true;
    }

    public static boolean useOnBlock(EntityPlayerSP player, BlockPos pos, EnumFacing face, Vec3 hit) {
        final UserConnection user = connection();
        final ItemStack stack = ViaOffhandState.get(player);
        if (user == null || stack == null || ViaModernItemUsePhysics.isPassiveTotem(stack)
                || pos == null || face == null || hit == null) return false;
        sync(Minecraft.getMinecraft());
        final BlockPosition position = new BlockPosition(pos.getX(), pos.getY(), pos.getZ());
        final float x=(float)(hit.xCoord-pos.getX()), y=(float)(hit.yCoord-pos.getY()), z=(float)(hit.zCoord-pos.getZ());
        final int direction=face.getIndex();
        if (!dispatch(user, () -> ViaOffhandPackets.useOnBlock(user,position,direction,x,y,z))) return false;
        ViaOffhandState.swing(player);
        if (!ViaNativePlayerState.usesModernInteractionPackets(user)) swing(user);
        // Food/shields aimed at an inert block need the same air-use fallback as main hand.
        // ItemBlocks only send use-on: an extra air-use would duplicate their placement action.
        if (ViaModernItemUsePhysics.isShield(stack) || ViaModernItemUsePhysics.isSpear(stack)
                || ViaModernItemUsePhysics.isSpyglass(stack)
                || ViaPearlCooldown.projectile(stack)
                || stack.getItem() instanceof ItemBucket || stack.getItemUseAction() != EnumAction.NONE) use(player);
        return true;
    }

    private static boolean interact(EntityPlayerSP player, Entity target, Vec3 hit) {
        final UserConnection user = connection();
        if (user == null || ViaModernItemUsePhysics.isPassiveTotem(ViaOffhandState.get(player))) return false;
        final int id = target.getEntityId();
        final float x=(float)(hit.xCoord-target.posX), y=(float)(hit.yCoord-target.posY), z=(float)(hit.zCoord-target.posZ);
        sync(Minecraft.getMinecraft());
        return dispatch(user, () -> ViaOffhandPackets.interact(user,id,x,y,z));
    }

    private static void beginLocalUse(EntityPlayerSP player, ItemStack stack) {
        if (ViaModernItemUsePhysics.isPassiveTotem(stack)) return;
        if (ViaModernItemUsePhysics.isSpyglass(stack)) {
            ViaOffhandState.begin(player, ViaModernItemUsePhysics.continuousUseDuration(stack));
        } else if (ViaModernItemUsePhysics.isSpear(stack)) {
            ViaOffhandState.begin(player, 72000);
        } else if (ViaModernItemUsePhysics.isShield(stack)) {
            if(!ViaOffhandState.shieldCoolingDown(player)) ViaOffhandState.begin(player,72000);
        }
        else if (ViaModernItemUsePhysics.isCrossbow(stack)) {
            if (!ViaModernItemUsePhysics.isChargedCrossbow(stack) && hasProjectile(player,true,false)) ViaOffhandState.begin(player,72000);
        } else {
            EnumAction action=stack.getItemUseAction();
            if (action==EnumAction.EAT && !player.canEat(false) && stack.getItem()!=net.minecraft.init.Items.golden_apple) return;
            if (action==EnumAction.BOW && !hasProjectile(player,false,false)) return;
            if (!(stack.getItem() instanceof ItemSword) && (action==EnumAction.EAT || action==EnumAction.DRINK || action==EnumAction.BOW || action==EnumAction.BLOCK)) {
                ViaOffhandState.begin(player,Math.max(1,stack.getMaxItemUseDuration()));
            }
        }
    }

    private static boolean hasProjectile(EntityPlayer player,boolean crossbow,boolean mainHand) {
        return player.capabilities.isCreativeMode || player.inventory.hasItem(net.minecraft.init.Items.arrow)
                || ViaModernItemUsePhysics.isHeldProjectile(mainHand ? ViaOffhandState.get(player) : player.getHeldItem(),crossbow);
    }

    public static void stopUse(EntityPlayerSP player) {
        if (!ViaOffhandState.using(player)) return;
        Minecraft.getMinecraft().playerController.onStoppedUsingItem(player);
        ViaOffhandState.stop(player);
    }

    private static void swing(UserConnection user) {
        dispatch(user, () -> ViaOffhandPackets.swing(user));
    }
    private static void sync(Minecraft mc) { ((PlayerControllerMPOffhandAccessor)mc.playerController).boop$syncOffhandMainSlot(); }
    private static boolean dispatch(UserConnection user, Runnable action) {
        if (user.getChannel()==null || !user.getChannel().isOpen()) return false;
        Runnable guarded=() -> {
            if (!ViaNativePlayerState.usesModernCollisionShapes(user)) return;
            try { action.run(); }
            catch (Exception failure) { ViaClient.LOGGER.error("Modern offhand action failed",failure); }
        };
        if(user.getChannel().eventLoop().inEventLoop()) guarded.run(); else user.getChannel().eventLoop().execute(guarded);
        return true;
    }
}
