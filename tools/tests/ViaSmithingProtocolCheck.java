package xyz.daikirai.via.modern;

import com.viaversion.nbt.tag.StringTag;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.Mappings;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.server.S2DPacketOpenWindow;
import sun.misc.Unsafe;

/** Offline replay through the actual shipped 26.3<->1.8 chain, with native slots and click code. */
public final class ViaSmithingProtocolCheck {
    private static int assertions;
    public static void main(String[] args) {
        int status = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                public void checkPermission(Permission p) { }
                public void checkConnect(String host,int port) { throw new SecurityException("No sockets"); }
                public void checkListen(int port) { throw new SecurityException("No listeners"); }
                public void checkAccept(String host,int port) { throw new SecurityException("No accept"); }
            });
            Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered"); boot.setAccessible(true); boot.setBoolean(null,true);
            net.minecraft.block.Block.registerBlocks(); net.minecraft.item.Item.registerItems();
            ViaClient.load(new File(args[0]), "smithing-protocol-check");
            require(ViaClient.ready(), "Offline Via initialized: "+ViaClient.problem());
            ViaSmithingProtocol.install(); ViaSmithingProtocol.install();
            replay(); nativeContainer();
            String config=new String(Files.readAllBytes(Paths.get(args[1],"src/main/resources/clickgui.mixins.json")),"UTF-8");
            require(config.contains("client.MixinNetHandlerSmithingVia"),"Native open-window hook is enabled");
            System.out.println("PASS ViaSmithingProtocolCheck ("+assertions+" assertions; actual full-chain OPEN/CONTENT/SET_SLOT/CLICK/CLOSE and native four-slot GUI/container; no sockets)");
        } catch(Throwable failure) { failure.printStackTrace(); status=1; }
        System.exit(status);
    }
    private static void replay() throws Exception {
        Class<?> type=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> constructor=type.getDeclaredConstructor(); constructor.setAccessible(true);
        Object fixture=constructor.newInstance();
        Field uf=type.getDeclaredField("user"),cf=type.getDeclaredField("channel");uf.setAccessible(true);cf.setAccessible(true);
        Method close=type.getDeclaredMethod("close");close.setAccessible(true);
        UserConnection user=(UserConnection)uf.get(fixture);EmbeddedChannel channel=(EmbeddedChannel)cf.get(fixture);
        try {
            int menu=21;boolean origin=false;
            for(ProtocolPathEntry entry:Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v26_3)) {
                Protocol protocol=entry.protocol();
                if(origin) {
                    Mappings mappings=protocol.getMappingData()==null?null:protocol.getMappingData().getMenuMappings();
                    if(mappings!=null) { int inverse=-1;for(int i=0;i<mappings.size();i++)if(mappings.getNewId(i)==menu){inverse=i;break;}require(inverse>=0,"Exact inverse menu mapping "+protocol.getClass().getSimpleName());menu=inverse; }
                }
                if(protocol.getClass().getSimpleName().equals("Protocol1_19_4To1_19_3"))origin=true;
            }
            require(origin,"Full chain includes the loss-producing 1.19.4 stage");
            open(channel,menu,7);
            require(ViaSmithingProtocol.storage(user).window==7,"Smithing source window remembered");
            ByteBuf content=packet(ClientboundPackets26_3.CONTAINER_SET_CONTENT.getId());
            Types.VAR_INT.writePrimitive(content,7);Types.VAR_INT.writePrimitive(content,42);
            Item[] items=new Item[40];for(int i=0;i<items.length;i++)items[i]=new StructuredItem(1,i+1);
            VersionedTypes.V26_3.itemArray.write(content,items);VersionedTypes.V26_3.item.write(content,StructuredItem.empty());
            channel.writeInbound(content);
            ByteBuf wire=next(channel,false,0x30);
            require(wire.readUnsignedByte()==7,"Native content keeps window id");
            Item[] decoded=Types.ITEM1_8_SHORT_ARRAY.read(wire);
            require(decoded.length==40,"Four smithing plus 36 player slots reach 1.8 without padding");
            for(int i=0;i<40;i++)require(decoded[i].amount()==i+1,"Exact slot content index "+i);
            require(!wire.isReadable(),"Native window content has exact payload length");wire.release();
            java.util.List<ProtocolPathEntry> chain=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v26_3);
            com.viaversion.viaversion.api.data.FullMappings names=chain.get(chain.size()-1).protocol().getMappingData().getFullItemMappings();
            String[] gear={"netherite_upgrade_smithing_template","diamond_chestplate","netherite_ingot","netherite_chestplate"};
            content=packet(ClientboundPackets26_3.CONTAINER_SET_CONTENT.getId());Types.VAR_INT.writePrimitive(content,7);Types.VAR_INT.writePrimitive(content,43);
            items=StructuredItem.emptyArray(40);
            for(int i=0;i<4;i++){int source=names.id("minecraft:"+gear[i]);require(source>=0,"Official source identity "+gear[i]);items[i]=new StructuredItem(source,1);}
            VersionedTypes.V26_3.itemArray.write(content,items);VersionedTypes.V26_3.item.write(content,StructuredItem.empty());channel.writeInbound(content);
            wire=next(channel,false,0x30);require(wire.readUnsignedByte()==7,"Real upgrade ingredients retain window");decoded=Types.ITEM1_8_SHORT_ARRAY.read(wire);wire.release();
            for(int i=0;i<4;i++){
                ByteBuf nativeItem=Unpooled.buffer();Types.ITEM1_8.write(nativeItem,decoded[i]);ItemStack stack=new PacketBuffer(nativeItem).readItemStackFromBuffer();nativeItem.release();
                require(stack!=null,"Real upgrade ingredient/result reaches native stack "+gear[i]);
                if(i<3)require(ViaSmithingContainer.inputSlot(stack)==i,"Shift-click source identity selects correct smithing role "+gear[i]);
            }
            for(int slot:new int[]{0,1,2,3,4,30,31,39}) {
                ByteBuf update=packet(ClientboundPackets26_3.CONTAINER_SET_SLOT.getId());
                Types.VAR_INT.writePrimitive(update,7);Types.VAR_INT.writePrimitive(update,43);update.writeShort(slot);
                VersionedTypes.V26_3.item.write(update,new StructuredItem(1,slot+1));channel.writeInbound(update);
                wire=next(channel,false,0x2F);require(wire.readByte()==7&&wire.readShort()==slot,"SET_SLOT index unchanged "+slot);
                require(Types.ITEM1_8.read(wire).amount()==slot+1&&!wire.isReadable(),"SET_SLOT item intact "+slot);wire.release();
            }
            for(int slot:new int[]{0,1,2,3,4,30,31,39})for(int mode:new int[]{0,1,2,4}) {
                ByteBuf click=packet(0x0E);new C0EPacketClickWindow(7,slot,0,mode,null,(short)1).writePacketData(new PacketBuffer(click));
                try { channel.writeOutbound(click); }catch(Exception consumed){if(!cancelled(consumed))throw consumed;require(mode==1,"Only Via shift-click replacement consumes its original");}
                channel.runPendingTasks();wire=next(channel,true,ServerboundPackets26_3.CONTAINER_CLICK.getId());
                require(Types.VAR_INT.readPrimitive(wire)==7,"Modern click retains server window");Types.VAR_INT.readPrimitive(wire);
                require(wire.readShort()==slot,"Modern click retains exact slot "+slot);require(wire.readByte()==0&&Types.VAR_INT.readPrimitive(wire)==mode,"Mouse button/mode survive "+mode);
                int changed=Types.VAR_INT.readPrimitive(wire);for(int i=0;i<changed;i++){int changedSlot=wire.readShort();require(changedSlot>=0&&changedSlot<40,"Changed-slot map keeps exact native/server slot range");Types.HASHED_ITEM.read(wire);}Types.HASHED_ITEM.read(wire);require(!wire.isReadable(),"Modern click retains complete hashed-item format without trailing bytes");
                wire.release();discard(channel,false);
            }
            ByteBuf end=packet(0x0D);new C0DPacketCloseWindow(7).writePacketData(new PacketBuffer(end));channel.writeOutbound(end);channel.runPendingTasks();
            wire=next(channel,true,ServerboundPackets26_3.CONTAINER_CLOSE.getId());require(Types.VAR_INT.readPrimitive(wire)==7&&!wire.isReadable(),"Native close reaches modern server unchanged");wire.release();
            require(ViaSmithingProtocol.storage(user).window==-1,"Client close clears source menu state");
            open(channel,menu,8);ByteBuf serverClose=packet(ClientboundPackets26_3.CONTAINER_CLOSE.getId());Types.VAR_INT.writePrimitive(serverClose,8);channel.writeInbound(serverClose);
            wire=next(channel,false,0x2E);require(wire.readUnsignedByte()==8&&!wire.isReadable(),"Modern server close reaches native window");wire.release();
            require(ViaSmithingProtocol.storage(user).window==-1,"Server close clears source menu state");
            open(channel,menu,9);
            ByteBuf ordinary=packet(ClientboundPackets26_3.OPEN_SCREEN.getId());Types.VAR_INT.writePrimitive(ordinary,9);Types.VAR_INT.writePrimitive(ordinary,0);Types.TEXT_COMPONENT_TAG.write(ordinary,new StringTag("Ordinary chest"));channel.writeInbound(ordinary);
            wire=next(channel,false,0x2D);S2DPacketOpenWindow opened=new S2DPacketOpenWindow();opened.readPacketData(new PacketBuffer(wire));wire.release();
            require(!ViaSmithingProtocol.GUI_ID.equals(opened.getGuiId())&&opened.getSlotCount()==9,"Reused id for ordinary menu follows original handler");
            require(ViaSmithingProtocol.storage(user).window==-1,"New ordinary window clears smithing identity");
        } finally {close.invoke(fixture);}
    }
    private static void open(EmbeddedChannel channel,int menu,int window)throws Exception{
        ByteBuf packet=packet(ClientboundPackets26_3.OPEN_SCREEN.getId());Types.VAR_INT.writePrimitive(packet,window);Types.VAR_INT.writePrimitive(packet,menu);Types.TEXT_COMPONENT_TAG.write(packet,new StringTag("Smithing table"));channel.writeInbound(packet);
        ByteBuf wire=next(channel,false,0x2D);S2DPacketOpenWindow nativePacket=new S2DPacketOpenWindow();nativePacket.readPacketData(new PacketBuffer(wire));
        require(nativePacket.getWindowId()==window&&ViaSmithingProtocol.GUI_ID.equals(nativePacket.getGuiId())&&nativePacket.getSlotCount()==4,"Actual 26.3 smithing open reaches exact four-slot native window");require(!wire.isReadable(),"Native OPEN has no trailing bytes");wire.release();
    }
    private static void nativeContainer()throws Exception{
        Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);Unsafe unsafe=(Unsafe)field.get(null);
        EntityPlayer player=(EntityPlayer)unsafe.allocateInstance(Player.class);player.inventory=new InventoryPlayer(player);player.capabilities=new PlayerCapabilities();
        ViaSmithingContainer container=new ViaSmithingContainer(player.inventory);player.openContainer=container;
        require(container.inventorySlots.size()==40&&container.inventoryItemStacks.size()==40,"Native container has parallel exact40-slot lists");
        for(int i=0;i<40;i++)require(container.getSlot(i).slotNumber==i,"Native slot number "+i);
        require(!container.getSlot(3).isItemValid(new ItemStack(Items.diamond)),"Output rejects item insertion");
        container.putStackInSlot(1,new ItemStack(Items.diamond_chestplate));container.slotClick(1,0,0,player);
        require(player.inventory.getItemStack().getItem()==Items.diamond_chestplate&&!container.getSlot(1).getHasStack(),"Native left-click picks up equipment");container.slotClick(1,0,0,player);
        container.putStackInSlot(2,new ItemStack(Items.diamond,8));container.slotClick(2,1,0,player);
        require(player.inventory.getItemStack().stackSize==4&&container.getSlot(2).getStack().stackSize==4,"Native right-click splits material");player.inventory.setItemStack(null);
        container.putStackInSlot(3,new ItemStack(Items.diamond_chestplate));container.slotClick(3,0,1,player);
        require(!container.getSlot(3).getHasStack()&&player.inventory.mainInventory[8]!=null,"Native shift-click takes server result into inventory");
        player.inventory.mainInventory[9]=new ItemStack(Items.diamond_boots);container.slotClick(4,0,1,player);
        require(container.getSlot(1).getStack().getItem()==Items.diamond_chestplate,"Shift-click cannot replace occupied equipment input");
        ViaSmithingScreen gui=(ViaSmithingScreen)unsafe.allocateInstance(ViaSmithingScreen.class);gui.inventorySlots=container;
        Field left=GuiContainer.class.getDeclaredField("guiLeft"),top=GuiContainer.class.getDeclaredField("guiTop");left.setAccessible(true);top.setAccessible(true);left.setInt(gui,100);top.setInt(gui,80);
        Method hover=GuiContainer.class.getDeclaredMethod("getSlotAtPosition",int.class,int.class);hover.setAccessible(true);
        for(int i=0;i<40;i++){Slot slot=container.getSlot(i);require(hover.invoke(gui,101+slot.xDisplayPosition,81+slot.yDisplayPosition)==slot,"Native GUI hover/click resolves exact slot "+i);}
    }
    private static ByteBuf packet(int id)throws Exception{ByteBuf packet=Unpooled.buffer();Types.VAR_INT.writePrimitive(packet,id);return packet;}
    private static ByteBuf next(EmbeddedChannel channel,boolean outbound,int id)throws Exception{
        for(;;){Object value=outbound?channel.readOutbound():channel.readInbound();require(value instanceof ByteBuf,"Real codec emits "+(outbound?"outbound":"inbound")+" packet "+id);ByteBuf wire=(ByteBuf)value;int actual=Types.VAR_INT.readPrimitive(wire);
            if(!outbound&&id==0x30&&actual==0x2F){require(wire.readByte()==-1&&wire.readShort()==-1,"Bulk content emits separate native cursor synchronization");Types.ITEM1_8.read(wire);require(!wire.isReadable(),"Cursor synchronization has exact payload length");wire.release();continue;}
            require(actual==id,"Real codec packet id "+actual+" = "+id);return wire;}
    }
    private static boolean cancelled(Throwable failure){for(Throwable t=failure;t!=null;t=t.getCause())if(t instanceof com.viaversion.viaversion.exception.CancelCodecException)return true;return false;}
    public static final class Player extends EntityPlayer {
        public Player(){super(null,new com.mojang.authlib.GameProfile(new java.util.UUID(0L,1L),"offlineSmithingTest"));}
        @Override public boolean isSpectator(){return false;}
    }
    private static void discard(EmbeddedChannel channel,boolean outbound){Object value;while((value=outbound?channel.readOutbound():channel.readInbound())!=null)io.netty.util.ReferenceCountUtil.release(value);}
    private static void require(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
}
