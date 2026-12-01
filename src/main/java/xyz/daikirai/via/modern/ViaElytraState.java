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

/** Main-thread fall-flying state. Metadata is captured before Rewind discards modern state. */
public final class ViaElytraState {
    private static final Map<Integer,Boolean> FLYING=new HashMap<Integer,Boolean>();
    private static final Map<Integer,Integer> PENDING=new HashMap<Integer,Integer>();
    private static final Map<Integer,ViaElytraAnimation> ANIMATIONS=new HashMap<Integer,ViaElytraAnimation>();
    private static Object world,session;
    private ViaElytraState() { }
    public static boolean isElytra(ItemStack stack) {
        if (stack==null || stack.stackSize<=0 || stack.getItem()!=Items.leather_chestplate) return false;
        NBTTagCompound tag=stack.getTagCompound();
        return tag!=null && tag.hasKey("VR|Protocol1_9To1_8|id",3)
                && tag.getInteger("VR|Protocol1_9To1_8|id")==443;
    }
    public static boolean usable(ItemStack stack) {
        if (!isElytra(stack)) return false;
        NBTTagCompound tag=stack.getTagCompound();
        int damage=tag.hasKey("VR|Protocol1_9To1_8|data",99)
                ? tag.getShort("VR|Protocol1_9To1_8|data")&65535 : stack.getItemDamage();
        return damage<431;
    }
    private static boolean prepare() {
        Minecraft mc=Minecraft.getMinecraft();
        Object current=ViaOffhandBridge.sessionIdentity();
        if (world!=mc.theWorld || session!=current) { clear();world=mc.theWorld;session=current; }
        return current!=null && mc.theWorld!=null;
    }
    public static void clear() { FLYING.clear();PENDING.clear();ANIMATIONS.clear();world=null;session=null; }
    public static void remove(int entity) { FLYING.remove(entity);PENDING.remove(entity);ANIMATIONS.remove(entity); }
    public static ViaElytraAnimation animation(EntityPlayer player) {
        if (player==null || !prepare() || player.worldObj!=world) return null;
        ViaElytraAnimation animation=ANIMATIONS.get(player.getEntityId());
        if (animation==null) { animation=new ViaElytraAnimation();ANIMATIONS.put(player.getEntityId(),animation); }
        return animation;
    }
    public static void animationTick(EntityLivingBase entity) {
        if (!(entity instanceof EntityPlayer)) return;
        EntityPlayer player=(EntityPlayer)entity;
        ViaElytraAnimation animation=animation(player);
        if (animation!=null) {
            boolean gliding=flying(player);
            animation.tick(gliding,!gliding && player.isSneaking(),player.motionX,player.motionY,player.motionZ);
        }
    }
    /** A predicted vanilla start lasts until server flags change, not an invented one-second timeout. */
    public static void tick() {
        prepare();
    }
    public static void flags(EntityPlayerSP local,int entity,int flags) {
        if (!prepare()) return;
        boolean active=(flags&128)!=0;
        // Every received flags packet is authoritative, including a rejected start or landing.
        PENDING.remove(entity);
        FLYING.put(entity,active);
    }
    public static boolean flying(EntityPlayer player) {
        return player!=null && !FLYING.isEmpty() && prepare() && player.worldObj==world
                && Boolean.TRUE.equals(FLYING.get(player.getEntityId()));
    }
    public static boolean canStart(EntityPlayerSP player) {
        return !player.onGround && !player.isRiding() && !player.isDead && !player.capabilities.isFlying
                && !player.isInWater() && !player.isInLava() && !player.isOnLadder()
                && !flightEffect(player,1) && usable(player.getCurrentArmor(2));
    }
    public static void input(EntityPlayerSP player,boolean previousJump) {
        if (!prepare()) return;
        if (previousJump || !player.movementInput.jump || flying(player) || !canStart(player)) return;
        final UserConnection connection=ViaOffhandBridge.connection();
        if (connection==null) return;
        final int entity=player.getEntityId();
        // Vanilla predicts the start on the jump edge; the next server metadata remains authoritative.
        FLYING.put(entity,true);
        PENDING.put(entity,player.ticksExisted);
        connection.getChannel().eventLoop().execute(() -> startPacket(connection,entity));
    }
    static void startPacket(UserConnection user,int entity) {
        if (!ViaNativePlayerState.usesModernCollisionShapes(user)) return;
        PacketWrapper packet=PacketWrapper.create(ServerboundPackets1_9.PLAYER_COMMAND,user);
        packet.write(Types.VAR_INT,entity);packet.write(Types.VAR_INT,8);packet.write(Types.VAR_INT,0);
        packet.sendToServer(Protocol1_9To1_8.class);
    }
    private static boolean flightEffect(EntityPlayerSP player,int mask) {
        UserConnection user=ViaOffhandBridge.connection();
        return user!=null && ViaModernEntityProtocol.hasFlightEffect(user,player.getEntityId(),mask,player.worldObj);
    }
    public static boolean travel(EntityLivingBase entity) {
        if (!(entity instanceof EntityPlayerSP) || !flying((EntityPlayer)entity)) return false;
        EntityPlayerSP player=(EntityPlayerSP)entity;
        // 26.3 clears the shared flight flag on the SERVER in updateFallFlying. Clearing it
        // here on touchdown switched to walking drag/standing height before the metadata ack.
        if (player.isOnLadder()) { FLYING.put(player.getEntityId(),false);PENDING.remove(player.getEntityId());return false; }
        if (player.isInWater() || player.isInLava() || player.capabilities.isFlying || player.isDead) return false;
        ViaElytraPhysics.Vector motion=ViaElytraPhysics.movement(
                new ViaElytraPhysics.Vector(player.motionX,player.motionY,player.motionZ),
                ViaElytraPhysics.look(player.rotationPitch,player.rotationYaw),player.rotationPitch,
                player.motionY<=0D && flightEffect(player,2) ? .01D : .08D);
        player.motionX=motion.x;player.motionY=motion.y;player.motionZ=motion.z;
        if (player.motionY>-.5D) player.fallDistance=1F;
        player.moveEntity(player.motionX,player.motionY,player.motionZ);
        player.prevLimbSwingAmount=player.limbSwingAmount;
        player.limbSwingAmount+=(0F-player.limbSwingAmount)*.4F;
        player.limbSwing+=player.limbSwingAmount;
        return true;
    }
}
