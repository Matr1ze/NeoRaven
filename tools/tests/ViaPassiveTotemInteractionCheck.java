package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.PlayerControllerMPOffhandAccessor;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import sun.misc.Unsafe;

/** Real metadata, production right-click/use entry points and actual 47 -> 26.3 wire output. */
public final class ViaPassiveTotemInteractionCheck {
    private static int assertions;
    private static final Vec3 HIT=new Vec3(.5,64.5,.5);
    public static void main(String[] args) {
        int exit=0;
        try { run(args); } catch(Throwable failure) { failure.printStackTrace();exit=1; }
        System.exit(exit);
    }
    private static void run(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host,int port) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int port) { throw new SecurityException("No sockets"); }
        });
        Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered");registered.setAccessible(true);registered.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        ViaClient.load(new File(args[0]),"passive-totem-replay");
        require(ViaClient.ready(),"Actual Via bootstrap completes");
        Class<?> fixtureType=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> constructor=fixtureType.getDeclaredConstructor();constructor.setAccessible(true);
        Object fixture=constructor.newInstance();
        Method close=fixtureType.getDeclaredMethod("close");close.setAccessible(true);
        EmbeddedChannel channel=(EmbeddedChannel)get(fixtureType,fixture,"channel");
        UserConnection user=(UserConnection)get(fixtureType,fixture,"user");
        Minecraft mc=(Minecraft)unsafe().allocateInstance(Minecraft.class);
        Player player=(Player)unsafe().allocateInstance(Player.class);
        player.inventory=new InventoryPlayer(player);player.capabilities=new PlayerCapabilities();
        Controller controller=(Controller)unsafe().allocateInstance(Controller.class);
        Handler handler=(Handler)unsafe().allocateInstance(Handler.class);
        Manager manager=(Manager)unsafe().allocateInstance(Manager.class);manager.current=channel;handler.manager=manager;
        set(EntityPlayerSP.class,player,"sendQueue",handler);
        mc.thePlayer=player;mc.theWorld=(WorldClient)unsafe().allocateInstance(WorldClient.class);mc.playerController=controller;
        Field singleton=Minecraft.class.getDeclaredField("theMinecraft");singleton.setAccessible(true);
        Object previous=singleton.get(null);singleton.set(null,mc);
        try {
            require(ViaOffhandBridge.active(),"Production connection lookup uses the real active translated session");
            ItemStack early=rewrite(user,ProtocolVersion.v1_11,new DataItem(449,(byte)1,(short)0,null));
            List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v26_3);
            int id=path.get(path.size()-1).protocol().getMappingData().getFullItemMappings().id("minecraft:totem_of_undying");
            require(id>=0,"Totem ID resolves from installed official modern registry mapping");
            for(EntityTracker tracker:user.getEntityTrackers())tracker.setInstaBuild(true);
            ItemStack newest=rewrite(user,ProtocolVersion.v26_3,new StructuredItem(id,1));
            for(ItemStack totem:new ItemStack[]{early,newest}) {
                require(totem.getItem()==Items.golden_horse_armor,"Real Via chain produces native proxy418; actual="+net.minecraft.item.Item.getIdFromItem(totem.getItem())+" nbt="+totem.getTagCompound());
                require(ViaModernItemUsePhysics.isPassiveTotem(totem),"Exact reversible marker identifies passive totem");
                ViaOffhandState.set(player,totem);
                for(ItemStack main:new ItemStack[]{null,new ItemStack(Items.iron_sword),new ItemStack(Items.apple),
                        new ItemStack(net.minecraft.init.Blocks.stone),new ItemStack(Items.bucket)}) {
                    player.inventory.mainInventory[0]=main;
                    for(int target=0;target<3;target++) {
                        mc.objectMouseOver=target==0?null:target==1?new MovingObjectPosition(HIT,EnumFacing.UP,new BlockPos(0,64,0)):new MovingObjectPosition(player,HIT);
                        require(!ViaOffhandBridge.rightClick(mc),"Passive totem passes click ownership to ordinary main-hand path for air/block/entity");
                        require(player.getHeldItem()==main&&ViaOffhandState.get(player)==totem,"Main hand and confirmed offhand are preserved");
                    }
                }
                require(!ViaOffhandBridge.use(player),"Direct passive offhand air-use is PASS");
                require(!ViaOffhandBridge.useOnBlock(player,new BlockPos(0,64,0),EnumFacing.UP,HIT),"Direct passive offhand block-use is PASS");
                Method interact=ViaOffhandBridge.class.getDeclaredMethod("interact",EntityPlayerSP.class,Entity.class,Vec3.class);interact.setAccessible(true);
                require(!(Boolean)interact.invoke(null,player,player,HIT),"Passive offhand entity action is PASS");
                Method begin=ViaOffhandBridge.class.getDeclaredMethod("beginLocalUse",EntityPlayerSP.class,ItemStack.class);begin.setAccessible(true);begin.invoke(null,player,totem);
                require(!ViaOffhandState.using(player)&&!player.isUsingItem(),"Passive item never starts local use or slowdown");
                require(controller.syncs==0&&controller.mainBlocks==0&&controller.mainUses==0,"Totem interception never runs placement, main-hand callbacks or slot sync");
                channel.runPendingTasks();require(channel.readOutbound()==null,"Passive totem emits no USE_ITEM, USE_ITEM_ON, INTERACT or swing packet");
            }
            ItemStack ordinary=new ItemStack(Items.golden_horse_armor);
            require(!ViaModernItemUsePhysics.isPassiveTotem(ordinary),"Unmarked native golden horse armor is unchanged");
            ItemStack wrong=new ItemStack(Items.apple);wrong.setTagCompound(early.getTagCompound());
            require(!ViaModernItemUsePhysics.isPassiveTotem(wrong),"Wrong carrier with matching marker is unchanged");
            wrong=early.copy();wrong.getTagCompound().setInteger("VB|Protocol1_11To1_10|id",450);
            require(!ViaModernItemUsePhysics.isPassiveTotem(wrong),"Other modern item sharing a carrier is unchanged");
            wrong=early.copy();wrong.getTagCompound().setString("VB|Protocol1_11To1_10|id","449");
            require(!ViaModernItemUsePhysics.isPassiveTotem(wrong),"Wrong marker type cannot synthesize a passive totem");
            ItemStack shield=rewrite(user,ProtocolVersion.v1_9,new DataItem(442,(byte)1,(short)0,null));
            for(ItemStack usable:new ItemStack[]{new ItemStack(net.minecraft.init.Blocks.stone),shield,new ItemStack(Items.apple),ordinary}) {
                ViaOffhandState.set(player,usable);
                require(ViaOffhandBridge.useOnBlock(player,new BlockPos(0,64,0),EnumFacing.UP,HIT),"Real block/shield/food/native proxy retains offhand use-on");
                take(channel,ServerboundPackets26_3.USE_ITEM_ON);
                if(usable==shield||usable.getItem()==Items.apple)take(channel,ServerboundPackets26_3.USE_ITEM);
                require(channel.readOutbound()==null,"Active item emits only expected use packets");
                require(ViaOffhandState.using(player)==(usable==shield||usable.getItem()==Items.apple),"Only shield/food begins native continuous offhand use");
                ViaOffhandState.stop(player);
            }
            ViaOffhandState.set(player,shield);require(ViaOffhandBridge.use(player),"Usable shield retains direct air-use");take(channel,ServerboundPackets26_3.USE_ITEM);ViaOffhandState.stop(player);
            ViaOffhandState.set(player,new ItemStack(Items.apple));require(ViaOffhandBridge.use(player),"Food retains direct air-use");take(channel,ServerboundPackets26_3.USE_ITEM);ViaOffhandState.stop(player);
            System.out.println("PASS ViaPassiveTotemInteractionCheck ("+assertions+" assertions; real 1.11/26.3 item rewrites, production input entry points, actual wire packets; no GL or sockets)");
        } finally { ViaOffhandState.clear();singleton.set(null,previous);close.invoke(fixture); }
    }
    private static ItemStack rewrite(UserConnection user,ProtocolVersion target,Item item) throws Exception {
        List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,target);
        for(int i=path.size()-1;i>=0;i--)if(path.get(i).protocol().getItemRewriter()!=null)item=path.get(i).protocol().getItemRewriter().handleItemToClient(user,item);
        ByteBuf buffer=Unpooled.buffer();try { Types.ITEM1_8.write(buffer,item);return new PacketBuffer(buffer).readItemStackFromBuffer(); } finally { buffer.release(); }
    }
    private static void take(EmbeddedChannel channel,ServerboundPackets26_3 type) throws Exception {
        channel.runPendingTasks();Object output=channel.readOutbound();require(output instanceof ByteBuf,"Expected actual wire packet "+type);
        ByteBuf buffer=(ByteBuf)output;try {require(Types.VAR_INT.readPrimitive(buffer)==type.getId(),"Correct modern packet ID "+type);require(Types.VAR_INT.readPrimitive(buffer)==1,"Generated action belongs to actual offhand");}finally{buffer.release();}
    }
    public static final class Player extends EntityPlayerSP {
        ItemStack use;int remaining;
        public Player(){super(null,null,null,null);}
        @Override public boolean isSpectator(){return false;}
        @Override public boolean isUsingItem(){return use!=null;}
        @Override public ItemStack getItemInUse(){return use;}
        @Override public int getItemInUseCount(){return remaining;}
        @Override public void setItemInUse(ItemStack stack,int duration){use=stack;remaining=duration;}
        @Override public void clearItemInUse(){use=null;remaining=0;}
        @Override public boolean canEat(boolean ignoreHunger){return true;}
    }
    public static final class Controller extends PlayerControllerMP implements PlayerControllerMPOffhandAccessor {
        int syncs,mainBlocks,mainUses;
        public Controller(){super(null,null);}
        @Override public boolean getIsHittingBlock(){return false;}
        @Override public void boop$syncOffhandMainSlot(){syncs++;}
        @Override public boolean onPlayerRightClick(EntityPlayerSP player,WorldClient world,ItemStack stack,BlockPos pos,EnumFacing face,Vec3 hit){mainBlocks++;return false;}
        @Override public boolean sendUseItem(EntityPlayer player,net.minecraft.world.World world,ItemStack stack){mainUses++;return false;}
    }
    public static final class Handler extends NetHandlerPlayClient {
        Manager manager;public Handler(){super(null,null,null,null);}
        @Override public NetworkManager getNetworkManager(){return manager;}
    }
    public static final class Manager extends NetworkManager {
        Channel current;public Manager(){super(EnumPacketDirection.CLIENTBOUND);}
        @Override public Channel channel(){return current;}
    }
    private static Object get(Class<?> type,Object target,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void set(Class<?> type,Object target,String name,Object value)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
