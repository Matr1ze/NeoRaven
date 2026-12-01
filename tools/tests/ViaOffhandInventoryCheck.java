package xyz.daikirai.via.modern;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.*;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_8;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.*;
import io.netty.channel.embedded.EmbeddedChannel;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Actual native container click/hover paths and actual 47->26.3 container-click codec. */
public final class ViaOffhandInventoryCheck {
    private static int assertions;
    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager(){
            public void checkPermission(Permission p) { }
            public void checkConnect(String h,int p){throw new SecurityException("No sockets");}
            public void checkListen(int p){throw new SecurityException("No listeners");}
            public void checkAccept(String h,int p){throw new SecurityException("No accept");}
        });
        int exit=0;
        try {
            Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);
            net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
            nativeContainer();
            assetsAndHooks(Paths.get(args[0]),args[1]);
            ViaClient.load(new File(args[2]),"offhand-inventory-check");
            require(ViaClient.ready(),"Via bootstrap ready");
            wire();
            System.out.println("PASS ViaOffhandInventoryCheck ("+assertions+" assertions; native slots/clicks/hover, official UI assets, full modern click codec; no sockets opened)");
        }catch(Throwable t){t.printStackTrace();exit=1;}
        System.exit(exit);
    }
    private static void nativeContainer() throws Exception {
        Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);Unsafe unsafe=(Unsafe)f.get(null);
        EntityPlayer player=(EntityPlayer)unsafe.allocateInstance(ViaOffhandCheck.Player.class);
        player.inventory=new InventoryPlayer(player);player.capabilities=new PlayerCapabilities();
        ContainerPlayer container=nativeContainerFixture(player);
        player.inventoryContainer=container;player.openContainer=container;
        List<Slot> before=new ArrayList<Slot>(container.inventorySlots);
        ViaOffhandInventory.attach(player);ViaOffhandInventory.attach(player);
        require(container.inventorySlots.size()==46&&container.inventoryItemStacks.size()==46,"Attach once and preserve parallel native lists");
        for(int i=0;i<45;i++)require(container.getSlot(i)==before.get(i),"Native slot identity/index preserved: "+i);
        Slot off=container.getSlot(45);
        require(off.slotNumber==45&&off.xDisplayPosition==80&&off.yDisplayPosition==62,"Native slot45 moves one slot left, beside the lower player preview");
        for(Slot slot:before)require(!overlaps(off,slot),"Offhand click region does not overlap native slot "+slot.slotNumber);
        require(off.getClass()==Slot.class,"Uses actual native Slot for all container interaction");
        require(ViaOffhandInventory.ownerInventory(off)==player.inventory,"Offhand retains player inventory ownership for native number-key swaps");
        ViaOffhandState.set(player,new ItemStack(Blocks.stone,12));
        ItemStack returned=container.slotClick(45,0,0,player);
        require(returned.stackSize==12&&off.getStack()==null&&player.inventory.getItemStack().stackSize==12,"Native left-click picks up offhand");
        container.slotClick(45,1,0,player);
        require(off.getStack().stackSize==1&&player.inventory.getItemStack().stackSize==11,"Native right-click places one");
        container.slotClick(45,0,0,player);
        require(off.getStack().stackSize==12&&player.inventory.getItemStack()==null,"Native left-click merges cursor");
        container.slotClick(45,0,1,player);
        require(off.getStack()==null&&player.inventory.mainInventory[9].stackSize==12,"Native Shift-click transfers offhand into inventory");
        ViaOffhandState.set(player,new ItemStack(Blocks.stone,5));
        container.slotClick(45,1,0,player);
        require(off.getStack().stackSize==2&&player.inventory.getItemStack().stackSize==3,"Native right-click splits stack");
        player.inventory.setItemStack(null);
        player.inventory.mainInventory[0]=new ItemStack(Items.diamond,2);
        container.slotClick(45,0,2,player);
        require(off.getStack().getItem()==Items.diamond&&player.inventory.mainInventory[0].getItem()==net.minecraft.item.Item.getItemFromBlock(Blocks.stone),"Native number-key swaps hotbar and offhand");
        ItemStack corrected=new ItemStack(Items.apple,4);container.putStackInSlot(45,corrected);
        require(ViaOffhandState.get(player)==corrected,"Native server correction shares render/use state");
        GuiInventory gui=(GuiInventory)unsafe.allocateInstance(GuiInventory.class);gui.inventorySlots=container;
        Field left=GuiContainer.class.getDeclaredField("guiLeft"),top=GuiContainer.class.getDeclaredField("guiTop");
        left.setAccessible(true);top.setAccessible(true);left.setInt(gui,100);top.setInt(gui,80);
        Method hover=GuiContainer.class.getDeclaredMethod("getSlotAtPosition",int.class,int.class);hover.setAccessible(true);
        require(hover.invoke(gui,183,145)==off,"Native GUI hover resolves the relocated offhand slot for item tooltip/clicks");
        require(hover.invoke(gui,201,145)!=off,"Previous offhand location no longer captures clicks or tooltips");
        require(hover.invoke(gui,183,120)!=off,"Offhand hit region is confined to native 16x16 slot");
        ViaOffhandInventory.detach(player);
        require(!ViaOffhandInventory.attached(player)&&container.inventorySlots.size()==45&&container.inventoryItemStacks.size()==45,"Disconnect restores exact legacy container size");
        for(int i=0;i<45;i++)require(container.getSlot(i)==before.get(i),"Detach preserves original slot: "+i);
        // Drag splitting does not read Slot.inventory; exercise the unmodified native method.
        ContainerPlayer drag=new ContainerPlayer(player.inventory,true,player);
        player.inventoryContainer=drag;player.openContainer=drag;ViaOffhandInventory.attach(player);
        Arrays.fill(player.inventory.mainInventory,null);ViaOffhandState.set(player,null);
        player.inventory.setItemStack(new ItemStack(Blocks.stone,8));
        drag.slotClick(-999,0,5,player);drag.slotClick(45,1,5,player);drag.slotClick(9,1,5,player);drag.slotClick(-999,2,5,player);
        require(drag.getSlot(45).getStack().stackSize==4&&drag.getSlot(9).getStack().stackSize==4&&player.inventory.getItemStack()==null,"Unmodified native drag splitting distributes items into offhand and ordinary slot");
        ViaOffhandInventory.detach(player);
        ViaOffhandState.clear();
    }
    private static ContainerPlayer nativeContainerFixture(EntityPlayer player)throws Exception {
        // Replay the exact native slotClick bytecode with the production field redirect applied.
        // A subclass keeps ordinary native slots, transfers, hotbar and cursor implementations.
        String name="xyz/daikirai/via/modern/OffhandNativeContainerReplay";
        ClassNode original=read("net/minecraft/inventory/Container"),target=new ClassNode();
        target.version=Opcodes.V1_8;target.access=Opcodes.ACC_PUBLIC;target.name=name;target.superName="net/minecraft/inventory/ContainerPlayer";
        Set<String> privateFields=new HashSet<String>();
        for(Object o:original.fields){FieldNode f=(FieldNode)o;if((f.access&Opcodes.ACC_PRIVATE)!=0&&(f.access&Opcodes.ACC_STATIC)==0){privateFields.add(f.name);target.fields.add(new FieldNode(Opcodes.ACC_PUBLIC,f.name,f.desc,f.signature,null));}}
        MethodNode ctor=new MethodNode(Opcodes.ACC_PUBLIC,"<init>","(Lnet/minecraft/entity/player/InventoryPlayer;ZLnet/minecraft/entity/player/EntityPlayer;)V",null,null);
        ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD,0));ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD,1));ctor.instructions.add(new VarInsnNode(Opcodes.ILOAD,2));ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD,3));
        ctor.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL,target.superName,"<init>",ctor.desc,false));ctor.instructions.add(new InsnNode(Opcodes.RETURN));target.methods.add(ctor);
        int redirects=0;
        for(Object o:original.methods){MethodNode m=(MethodNode)o;if(!m.name.equals("slotClick"))continue;
            for(AbstractInsnNode i:m.instructions.toArray()){
                if(i instanceof FrameNode){m.instructions.remove(i);continue;}
                if(i instanceof FieldInsnNode){FieldInsnNode f=(FieldInsnNode)i;
                    if(f.owner.equals(original.name)&&privateFields.contains(f.name))f.owner=name;
                    if(f.getOpcode()==Opcodes.GETFIELD&&f.owner.equals("net/minecraft/inventory/Slot")&&f.name.equals("inventory")){
                        m.instructions.set(f,new MethodInsnNode(Opcodes.INVOKESTATIC,"xyz/daikirai/via/modern/ViaOffhandInventory","ownerInventory","(Lnet/minecraft/inventory/Slot;)Lnet/minecraft/inventory/IInventory;",false));redirects++;
                    }
                }
            }
            target.methods.add(m);
        }
        require(redirects==2,"Exactly two native player ownership reads are redirected");
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);target.accept(writer);
        Class<?> type=new ClassLoader(ViaOffhandInventoryCheck.class.getClassLoader()){Class<?> define(byte[] b){return defineClass(null,b,0,b.length);}}.define(writer.toByteArray());
        ContainerPlayer result=(ContainerPlayer)type.getConstructor(InventoryPlayer.class,boolean.class,EntityPlayer.class).newInstance(player.inventory,true,player);
        for(String field:privateFields){Field parent=Container.class.getDeclaredField(field);parent.setAccessible(true);type.getField(field).set(result,parent.get(result));}
        return result;
    }
    private static void assetsAndHooks(Path root,String officialJar)throws Exception {
        String[] assets={"assets/minecraft/textures/gui/sprites/hud/hotbar_offhand_left.png","assets/minecraft/textures/gui/sprites/container/slot/shield.png"};
        try(ZipFile vanilla=new ZipFile(officialJar)){
            for(String asset:assets){require(Arrays.equals(Files.readAllBytes(root.resolve("src/main/resources/"+asset)),bytes(vanilla.getInputStream(vanilla.getEntry(asset)))),"UI texture is byte-for-byte actual Minecraft: "+asset);}
        }
        ClassNode hud=read("xyz/daikirai/mixin/via/client/MixinGuiIngameOffhandVia");
        int textured=0,rectangles=0,position=0,sprite=-1,lighting=-1;
        for(Object o:hud.methods)for(AbstractInsnNode i:((MethodNode)o).instructions.toArray()){position++;if(i instanceof MethodInsnNode){String name=((MethodInsnNode)i).name;if(name.equals("drawRect"))rectangles++;if(name.equals("drawModalRectWithCustomSizedTexture")){textured++;sprite=position;}if(name.equals("enableGUIStandardItemLighting"))lighting=position;}}
        require(rectangles==0&&textured==2,"HUD joins both native hotbar ends without hand-painted rectangles");
        boolean widgets=false,modernOffhand=false;
        for(Object o:hud.methods)for(AbstractInsnNode i:((MethodNode)o).instructions.toArray())if(i instanceof LdcInsnNode){Object value=((LdcInsnNode)i).cst;widgets|="minecraft:textures/gui/widgets.png".equals(value);modernOffhand|="minecraft:textures/gui/sprites/hud/hotbar_offhand_left.png".equals(value);}
        require(widgets&&!modernOffhand,"HUD follows the selected legacy hotbar resource instead of the modern fallback sprite");
        require(sprite>=0&&lighting>sprite,"HUD background is drawn before native item lighting, matching Minecraft GUI order");
        ClassNode inventory=read("xyz/daikirai/mixin/via/gui/MixinGuiInventoryOffhandVia");
        require(inventory.superName.equals("net/minecraft/client/gui/inventory/GuiContainer"),"Inventory hook inherits native GUI structure");
        int background=0,itemDraws=0;
        for(Object o:inventory.methods)for(AbstractInsnNode i:((MethodNode)o).instructions.toArray())if(i instanceof MethodInsnNode){String name=((MethodInsnNode)i).name;if(name.equals("drawTexturedModalRect"))background++;if(name.startsWith("renderItem"))itemDraws++;}
        require(background==1&&itemDraws==0,"Inventory uses resource-pack native slot background; GuiContainer owns item, overlay and tooltip rendering");
        String config=new String(Files.readAllBytes(root.resolve("src/main/resources/clickgui.mixins.json")),"UTF-8");
        require(config.contains("gui.MixinGuiInventoryOffhandVia"),"Inventory hook is enabled");
    }
    private static void wire()throws Exception {
        Class<?> fixture=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> ctor=fixture.getDeclaredConstructor();ctor.setAccessible(true);Object replay=ctor.newInstance();
        Field uf=fixture.getDeclaredField("user"),cf=fixture.getDeclaredField("channel");uf.setAccessible(true);cf.setAccessible(true);
        Method close=fixture.getDeclaredMethod("close");close.setAccessible(true);
        try{
            UserConnection user=(UserConnection)uf.get(replay);EmbeddedChannel channel=(EmbeddedChannel)cf.get(replay);
            for(int mode:new int[]{0,1,2,4}){
                ByteBuf buffer=Unpooled.buffer();new PacketBuffer(buffer).writeVarIntToBuffer(ServerboundPackets1_8.CONTAINER_CLICK.getId());
                new C0EPacketClickWindow(0,45,0,mode,null,(short)(mode+1)).writePacketData(new PacketBuffer(buffer));
                try { channel.writeOutbound(buffer); } catch (Exception consumed) {
                    // ViaBackwards sends a replacement Shift-click, then consumes its original.
                    boolean cancelled=false;for(Throwable t=consumed;t!=null;t=t.getCause())if(t instanceof com.viaversion.viaversion.exception.CancelCodecException)cancelled=true;
                    if(!cancelled)throw consumed;
                    require(mode==1,"Only native Shift-click is consumed after real Via replacement");
                }
                channel.runPendingTasks();Object next=channel.readOutbound();
                require(next instanceof ByteBuf,"Native slot45 click reaches full real Via chain for mode "+mode);
                ByteBuf wire=(ByteBuf)next;
                try{
                    require(Types.VAR_INT.readPrimitive(wire)==ServerboundPackets26_3.CONTAINER_CLICK.getId(),"Actual modern click packet id");
                    require(Types.VAR_INT.readPrimitive(wire)==0,"Player inventory window retained");
                    Types.VAR_INT.readPrimitive(wire); // modern state id owned by Via
                    require(wire.readShort()==45,"Offhand slot45 survives all protocol stages");
                    require(wire.readByte()==0,"Native mouse button retained");
                    require(Types.VAR_INT.readPrimitive(wire)==mode,"Native click mode retained");
                }finally{wire.release();}
                require(channel.readOutbound()==null,"No extra synthetic use/swap packets for a native inventory click");
            }
        }finally{close.invoke(replay);}
    }
    private static ClassNode read(String name)throws Exception{try(InputStream in=ViaOffhandInventoryCheck.class.getClassLoader().getResourceAsStream(name+".class")){ClassNode c=new ClassNode();new ClassReader(in).accept(c,0);return c;}}
    private static byte[] bytes(InputStream in)throws IOException{try(InputStream input=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];for(int n;(n=input.read(b))>=0;)out.write(b,0,n);return out.toByteArray();}}
    private static boolean overlaps(Slot a,Slot b){return a.xDisplayPosition<b.xDisplayPosition+16&&a.xDisplayPosition+16>b.xDisplayPosition&&a.yDisplayPosition<b.yDisplayPosition+16&&a.yDisplayPosition+16>b.yDisplayPosition;}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
