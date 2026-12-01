package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.entitydata.types.EntityDataTypes1_9;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import sun.misc.Unsafe;

/** Actual Rewind data capture, 47->26.3 codec packet writers and native-stack hand-state checks. */
public final class ViaOffhandCheck {
    private static int assertions;
    private ViaOffhandCheck() { }

    public static void main(String[] args) {
        int exit=0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission p) { }
                @Override public void checkConnect(String h,int p) { throw new SecurityException("no sockets"); }
                @Override public void checkListen(int p) { throw new SecurityException("no sockets"); }
                @Override public void checkAccept(String h,int p) { throw new SecurityException("no sockets"); }
            });
            Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered"); registered.setAccessible(true); registered.setBoolean(null,true);
            net.minecraft.block.Block.registerBlocks(); net.minecraft.item.Item.registerItems();
            ViaClient.load(new File(args[0]),"offhand-replay");
            require(ViaClient.ready(),"Via bootstrap succeeds");
            require(ViaOffhandProtocol.installed(),"Real offhand capture hooks installed, not a stub");
            Class<?> fixture=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> constructor=fixture.getDeclaredConstructor(); constructor.setAccessible(true);
            Object replay=constructor.newInstance();
            Field userField=fixture.getDeclaredField("user"); userField.setAccessible(true);
            Field channelField=fixture.getDeclaredField("channel"); channelField.setAccessible(true);
            Method close=fixture.getDeclaredMethod("close"); close.setAccessible(true);
            try {
                UserConnection user=(UserConnection)userField.get(replay);
                EmbeddedChannel channel=(EmbeddedChannel)channelField.get(replay);
                require(ViaNativePlayerState.usesModernCollisionShapes(user),"Fixture is active native47 modern PLAY");
                outgoing(user,channel);
                incoming(user);
            } finally { close.invoke(replay); }
            state(); queueBounds();
            System.out.println("PASS ViaOffhandCheck ("+assertions+" assertions; no sockets opened)");
        } catch(Throwable failure) { failure.printStackTrace(); exit=1; }
        System.exit(exit);
    }

    private static void outgoing(UserConnection user,EmbeddedChannel channel) throws Exception {
        ViaOffhandPackets.use(user,137.25F,-32.5F);
        ByteBuf wire=take(channel,ServerboundPackets26_3.USE_ITEM);
        try {
            require(Types.VAR_INT.readPrimitive(wire)==1,"USE_ITEM reaches26.3 with real offhand=1");
            require(Types.VAR_INT.readPrimitive(wire)>=0,"Via owns modern use sequence");
            equal(wire.readFloat(),137.25F,"Fresh yaw preserved"); equal(wire.readFloat(),-32.5F,"Fresh pitch preserved");
            require(!wire.isReadable(),"No legacy payload follows modern USE_ITEM");
        } finally { wire.release(); }
        ViaOffhandPackets.swap(user);
        wire=take(channel,ServerboundPackets26_3.PLAYER_ACTION);
        try {
            require(Types.VAR_INT.readPrimitive(wire)==7,"F swap is remapped from1.9 action6 to actual26.3 SWAP_ITEM_WITH_OFFHAND ordinal7");
            BlockPosition pos=Types.BLOCK_POSITION1_14.read(wire);
            require(pos.x()==0 && pos.y()==0 && pos.z()==0,"Swap uses mandatory unused origin");
            require(wire.readUnsignedByte()==0,"Swap unused face preserved");
            require(Types.VAR_INT.readPrimitive(wire)>=0 && !wire.isReadable(),"Swap passes modern sequence insertion exactly once");
        } finally { wire.release(); }
        ViaOffhandPackets.useOnBlock(user,new BlockPosition(12,70,-8),5,.5F,.25F,.75F);
        wire=take(channel,ServerboundPackets26_3.USE_ITEM_ON);
        try {
            require(Types.VAR_INT.readPrimitive(wire)==1,"USE_ITEM_ON retains true offhand");
            BlockPosition pos=Types.BLOCK_POSITION1_14.read(wire);
            require(pos.x()==12 && pos.y()==70 && pos.z()==-8,"Clicked block survives all protocol stages");
            require(Types.VAR_INT.readPrimitive(wire)==5,"Clicked face survives all stages");
            equal(wire.readFloat(),.5F,"CursorX rewritten by real Via"); equal(wire.readFloat(),.25F,"CursorY rewritten by real Via"); equal(wire.readFloat(),.75F,"CursorZ rewritten by real Via");
            require(!wire.readBoolean(),"Outside collision shape flag defaults false");
            require(!wire.readBoolean(),"World-border hit defaults false");
            require(Types.VAR_INT.readPrimitive(wire)>=0 && !wire.isReadable(),"Block-use modern sequence retained without trailing legacy data");
        } finally { wire.release(); }
        require(channel.readOutbound()==null,"Use-on never invents a PUNCH/SWING packet");
        ViaOffhandPackets.interact(user,12345,.125F,1.25F,-.25F);
        wire=take(channel,ServerboundPackets26_3.INTERACT);
        try {
            require(Types.VAR_INT.readPrimitive(wire)==12345 && Types.VAR_INT.readPrimitive(wire)==1,"Actual26.3 entity interaction has entity and offhand, no obsolete action field");
            com.viaversion.viaversion.api.minecraft.Vector3d location=Types.LOW_PRECISION_VECTOR.read(wire);
            require(Math.abs(location.x()-.125D)<.001D && Math.abs(location.y()-1.25D)<.001D && Math.abs(location.z()+.25D)<.001D,"Entity hit location survives official26.3 low-precision vector conversion");
            require(!wire.readBoolean() && !wire.isReadable(),"Modern interact sneaking flag and payload correct");
        } finally { wire.release(); }
        require(channel.readOutbound()==null,"Single26.3 interaction has no duplicate generic fallback, movement, tick or swing packet");
    }

    private static ByteBuf take(EmbeddedChannel channel,ServerboundPackets26_3 expected) throws Exception {
        channel.runPendingTasks();
        Object value=channel.readOutbound(); require(value instanceof ByteBuf,"Expected actual outbound "+expected);
        ByteBuf wire=(ByteBuf)value;
        int id=Types.VAR_INT.readPrimitive(wire);
        require(id==expected.getId(),"Actual26.3 packet id "+id+" equals "+expected);
        return wire;
    }

    private static void incoming(UserConnection user) throws Exception {
        Protocol1_9To1_8 protocol=Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        ViaOffhandStorage storage=ViaOffhandProtocol.storage(user);
        while(storage.poll()!=null) { }
        PacketWrapper slot=PacketWrapper.create(ClientboundPackets1_9.CONTAINER_SET_SLOT,user);
        slot.write(Types.BYTE,(byte)0); slot.write(Types.SHORT,(short)45); slot.write(Types.ITEM1_8,new DataItem(442,(byte)1,(short)0,null));
        transform(protocol,slot);
        ViaOffhandStorage.Update update=storage.poll();
        require(update!=null && update.kind==ViaOffhandStorage.LOCAL_ITEM,"Authoritative slot45 captured before Rewind cancellation");
        ItemStack shield=nativeItem(update.item);
        require(ViaModernItemUsePhysics.isShield(shield),"Full shield identity/NBT survives real item rewrite");
        require(net.minecraft.item.Item.getIdFromItem(shield.getItem())==425,"Server shield has actual native renderable banner substitute");
        require(storage.poll()==null,"Single slot update produces one confirmed item event");
        Item[] items=new Item[46]; items[0]=new DataItem(1,(byte)5,(short)0,null); items[45]=new DataItem(442,(byte)1,(short)0,null);
        PacketWrapper content=PacketWrapper.create(ClientboundPackets1_9.CONTAINER_SET_CONTENT,user);
        content.write(Types.UNSIGNED_BYTE,(short)0); content.write(Types.ITEM1_8_SHORT_ARRAY,items);
        transform(protocol,content);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.LOCAL_ITEM,"Window content captures slot45");
        require(ViaModernItemUsePhysics.isShield(nativeItem(update.item)),"Bulk inventory offhand retains translated original identity");
        Item[] nativeItems=content.get(Types.ITEM1_8_SHORT_ARRAY,0);
        require(nativeItems.length==45 && nativeItems[0].identifier()==1 && nativeItems[0].amount()==5,"Original Rewind content rewrite remains intact after observer rewinds prefix");
        PacketWrapper remote=PacketWrapper.create(ClientboundPackets1_9.SET_EQUIPPED_ITEM,user);
        remote.write(Types.VAR_INT,12345); remote.write(Types.VAR_INT,1); remote.write(Types.ITEM1_8,new DataItem(442,(byte)1,(short)0,null));
        transform(protocol,remote);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.REMOTE_ITEM && update.entityId==12345,"Remote offhand equipment captured before loss");
        require(ViaModernItemUsePhysics.isShield(nativeItem(update.item)),"Remote player shield retains reversible original identity");
        PacketWrapper empty=PacketWrapper.create(ClientboundPackets1_9.CONTAINER_SET_SLOT,user);
        empty.write(Types.BYTE,(byte)0); empty.write(Types.SHORT,(short)45); empty.write(Types.ITEM1_8,null);
        transform(protocol,empty);
        update=storage.poll(); require(update!=null && nativeItem(update.item)==null,"Server empty offhand explicitly clears prior item");
        PacketWrapper unrelated=PacketWrapper.create(ClientboundPackets1_9.CONTAINER_SET_SLOT,user);
        unrelated.write(Types.BYTE,(byte)0); unrelated.write(Types.SHORT,(short)36); unrelated.write(Types.ITEM1_8,new DataItem(1,(byte)3,(short)0,null));
        transform(protocol,unrelated);
        require(storage.poll()==null && unrelated.get(Types.ITEM1_8,0).amount()==3,"Ordinary inventory updates pass original handler without fabricated offhand data");
        PacketWrapper metadata=PacketWrapper.create(ClientboundPackets1_9.SET_ENTITY_DATA,user);
        metadata.write(Types.VAR_INT,1);
        metadata.write(Types.ENTITY_DATA_LIST1_9,new java.util.ArrayList<EntityData>(java.util.Arrays.asList(new EntityData(5,EntityDataTypes1_9.BYTE,(byte)3))));
        transform(protocol,metadata);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.USE_FLAGS && update.entityId==1 && update.value==3,"Modern living using/offhand metadata captured before legacy index removal");
        PacketWrapper health=PacketWrapper.create(ClientboundPackets1_9.SET_ENTITY_DATA,user);
        health.write(Types.VAR_INT,1);
        health.write(Types.ENTITY_DATA_LIST1_9,new java.util.ArrayList<EntityData>(java.util.Arrays.asList(new EntityData(6,EntityDataTypes1_9.FLOAT,20.0F))));
        transform(protocol,health);
        require(storage.poll()==null,"Living health at index6 never changes remote hand state");
        PacketWrapper animation=PacketWrapper.create(ClientboundPackets1_9.ANIMATE,user);
        animation.write(Types.VAR_INT,1); animation.write(Types.UNSIGNED_BYTE,(short)3);
        transform(protocol,animation);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.SWING,"Remote offhand animation observed even when original mapping has no handler");
        PacketWrapper finish=PacketWrapper.create(ClientboundPackets1_9.ENTITY_EVENT,user);
        finish.write(Types.INT,1); finish.write(Types.BYTE,(byte)9);
        transform(protocol,finish);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.FINISH,"Authoritative entity completion event preserved");
        PacketWrapper removed=PacketWrapper.create(ClientboundPackets1_9.REMOVE_ENTITIES,user);
        removed.write(Types.VAR_INT_ARRAY_PRIMITIVE,new int[]{12345,12346});
        transform(protocol,removed);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.REMOVE && update.entityId==12345,"Removed player clears correct cached offhand");
        update=storage.poll(); require(update!=null && update.entityId==12346 && storage.poll()==null,"Batched removal retains exact server order");
        PacketWrapper cooldown=PacketWrapper.create(ClientboundPackets1_9.COOLDOWN,user);
        cooldown.write(Types.VAR_INT,442); cooldown.write(Types.VAR_INT,40);
        transform(protocol,cooldown);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.COOLDOWN && update.value==40,"Actual shield cooldown duration captured before legacy cancellation");
        PacketWrapper disabled=PacketWrapper.create(ClientboundPackets1_9.ENTITY_EVENT,user);
        disabled.write(Types.INT,1); disabled.write(Types.BYTE,(byte)30); transform(protocol,disabled);
        update=storage.poll(); require(update!=null && update.kind==ViaOffhandStorage.FINISH,"Shield disable event30 stops active offhand use");
        PacketWrapper blocked=PacketWrapper.create(ClientboundPackets1_9.ENTITY_EVENT,user);
        blocked.write(Types.INT,1); blocked.write(Types.BYTE,(byte)29); transform(protocol,blocked);
        require(storage.poll()==null,"Ordinary shield block event29 never cancels active use");
    }

    private static void transform(Protocol1_9To1_8 protocol,PacketWrapper packet) throws Exception {
        packet.resetReader();
        try { protocol.transform(Direction.CLIENTBOUND,State.PLAY,packet); }
        catch(CancelException expected) { require(packet.isCancelled(),"Original Rewind cancellation remains authoritative"); }
    }
    private static ItemStack nativeItem(byte[] bytes) throws Exception { ByteBuf buf=Unpooled.wrappedBuffer(bytes); try { return new PacketBuffer(buf).readItemStackFromBuffer(); } finally { buf.release(); } }

    private static void state() throws Exception {
        Field field=Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        Player player=(Player)((Unsafe)field.get(null)).allocateInstance(Player.class);
        player.inventory=new net.minecraft.entity.player.InventoryPlayer(player);
        player.capabilities=new net.minecraft.entity.player.PlayerCapabilities();
        ItemStack food=new ItemStack(new ItemFood(4,.3F,false),3);
        require(ViaOffhandState.get(player)==null && !ViaOffhandState.using(player),"No fabricated initial offhand");
        ViaOffhandState.set(player,food); ViaOffhandState.begin(player,32);
        require(ViaOffhandState.using(player) && player.use==food && ViaOffhandState.useTicks(player)==32,"Offhand uses real native item state and remaining duration");
        player.ticks=17; ItemStack refreshed=food.copy(); ViaOffhandState.set(player,refreshed);
        require(ViaOffhandState.using(player) && ViaOffhandState.get(player)==refreshed && player.ticks==17,"Same-source stack refresh preserves selected hand and elapsed use");
        ItemStack consumed=refreshed.copy(); consumed.stackSize=2; ViaOffhandState.set(player,consumed);
        require(!ViaOffhandState.using(player) && player.use==null,"Authoritative consumed-count update ends offhand food slowdown");
        ViaOffhandState.begin(player,32); ViaOffhandState.stop(player);
        require(!ViaOffhandState.using(player) && player.use==null && ViaOffhandState.get(player).stackSize==2,"Release clears use without consuming/mutating confirmed inventory");
        ViaOffhandState.swing(player); ViaOffhandState.tick(player);
        require(ViaOffhandState.swingProgress(player,1F)>0F,"Separate left-hand swing advances");
        for(int i=0;i<6;i++) ViaOffhandState.tick(player);
        equal(ViaOffhandState.swingProgress(player,1F),0F,"Offhand swing returns to rest");
        ViaOffhandState.set(player,null); require(ViaOffhandState.get(player)==null,"Server empty slot clears render state"); ViaOffhandState.clear();
        require(!ViaOffhandBridge.mainHasPriority(player,null),"Empty main hand lets offhand act");
        require(!ViaOffhandBridge.mainHasPriority(player,new ItemStack(net.minecraft.init.Items.iron_sword)),"Modern sword server PASS lets real offhand act before cosmetic block");
        player.hungry=false; require(!ViaOffhandBridge.mainHasPriority(player,food),"Full-hunger ordinary main food passes to offhand shield");
        require(ViaOffhandBridge.mainHasPriority(player,new ItemStack(net.minecraft.init.Items.golden_apple)),"Always-edible golden apple keeps main priority");
        player.hungry=true; require(ViaOffhandBridge.mainHasPriority(player,food),"Usable main food owns right click");
        ItemStack bow=new ItemStack(net.minecraft.init.Items.bow);
        require(!ViaOffhandBridge.mainHasPriority(player,bow),"Bow without ammo passes to usable offhand");
        ViaOffhandState.set(player,new ItemStack(net.minecraft.init.Items.arrow));
        require(ViaOffhandBridge.mainHasPriority(player,bow),"Real offhand arrow enables main bow without moving the stack");
        ViaOffhandState.set(player,null); player.inventory.mainInventory[2]=new ItemStack(net.minecraft.init.Items.arrow);
        require(ViaOffhandBridge.mainHasPriority(player,bow),"Inventory arrows also retain normal main bow priority");
        player.inventory.mainInventory[2]=null; player.capabilities.isCreativeMode=true;
        require(ViaOffhandBridge.mainHasPriority(player,bow),"Creative main bow remains usable without ammo");
        ViaOffhandState.shieldCooldown(player,3); require(ViaOffhandState.shieldCoolingDown(player),"Server-confirmed cooldown gates local shield state");
        ViaOffhandState.tick(player); ViaOffhandState.tick(player); require(ViaOffhandState.shieldCoolingDown(player),"Cooldown lasts server-specified ticks");
        ViaOffhandState.tick(player); require(!ViaOffhandState.shieldCoolingDown(player),"Cooldown expires without invented global timer");
        ViaOffhandState.clear();
    }

    private static void queueBounds() {
        ViaOffhandStorage storage=new ViaOffhandStorage();
        for(int i=0;i<5000;i++) storage.offer(ViaOffhandStorage.USE_FLAGS,i,null,i);
        int count=0,last=-1; ViaOffhandStorage.Update update;
        while((update=storage.poll())!=null){require(update.value>last,"Queue retains event-loop ordering");last=update.value;count++;}
        require(count==4096 && last==4999,"Stalled client queue remains bounded and retains newest confirmed state");
    }
    public static class Player extends ViaCosmeticSwordCheck.Player {
        ItemStack use; int ticks; boolean hungry;
        @Override public ItemStack getItemInUse(){return use;}
        @Override public void setItemInUse(ItemStack stack,int count){use=stack;ticks=count;}
        @Override public boolean isUsingItem(){return use!=null;}
        @Override public int getItemInUseCount(){return ticks;}
        @Override public void clearItemInUse(){use=null;ticks=0;}
        @Override public boolean canEat(boolean ignoreHunger){return ignoreHunger||hungry;}
    }
    private static void equal(float actual,float expected,String message){require(Float.floatToIntBits(actual)==Float.floatToIntBits(expected)||actual==expected,message+": "+actual+" != "+expected);}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
