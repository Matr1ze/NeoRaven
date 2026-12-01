package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_14to1_13_2.Protocol1_14To1_13_2;
import com.viaversion.viabackwards.api.data.BackwardsMappingData;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.MovementInput;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.*;

/** Offline actual-rewriter metadata and compiled native controller/input replay. */
public final class ViaModernItemUseCheck {
    private static int assertions;
    private static boolean enabled = true;
    private static boolean offhandEnabled;
    private static Object session = new Object();
    private static final String SELECTOR = "xyz/daikirai/via/modern/ViaModernItemUseCheck$Selector";
    private static final String CONTROLLER = "net/minecraft/client/multiplayer/PlayerControllerMP";
    private static final String CONTROLLER_MIXIN = "xyz/daikirai/mixin/via/client/MixinPlayerControllerMPItemUseVia";
    private static final String PLAYER_MIXIN = "xyz/daikirai/mixin/via/client/MixinEntityPlayerSPItemUseVia";
    private static ItemStack shield, crossbow;
    private static final List<ItemStack> spears = new ArrayList<ItemStack>();
    private static final List<ItemStack> spyglasses = new ArrayList<ItemStack>();

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission p) { }
                @Override public void checkConnect(String h, int p) { throw new SecurityException("no sockets"); }
                @Override public void checkListen(int p) { throw new SecurityException("no sockets"); }
                @Override public void checkAccept(String h, int p) { throw new SecurityException("no sockets"); }
            });
            Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered"); registered.setAccessible(true); registered.setBoolean(null,true);
            net.minecraft.block.Block.registerBlocks(); net.minecraft.item.Item.registerItems();
            ViaClient.load(new File(args[0]), "item-use-replay");
            require(ViaClient.ready(), "Actual dependency bootstrap: " + ViaClient.problem());
            metadata(); spearMetadata(); spyglassMetadata(); nativeTargets(); controller(); movement(); spearMovement(); spyglassOffhand(); useTransitions(); completion();
            System.out.println("PASS ViaModernItemUseCheck ("+assertions+" assertions; no sockets opened)");
        } catch(Throwable failure) { failure.printStackTrace(); exit=1; }
        System.exit(exit);
    }

    private static void metadata() throws Exception {
        Protocol1_9To1_8 rewind=Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        Item actual=rewind.getItemRewriter().handleItemToClient(null,new DataItem(442,(byte)1,(short)0,null));
        shield=nativeItem(actual);
        require(net.minecraft.item.Item.getIdFromItem(shield.getItem())==425,"Actual shield substitute is a banner, not a sword");
        require(ViaModernItemUsePhysics.isShield(shield),"Actual Rewind metadata identifies shield");
        require(ViaModernItemUsePhysics.hasTranslatedIdentity(shield),"Translated shield cannot enter cosmetic sword path");
        Item roundTrip=rewind.getItemRewriter().handleItemToServer(null,actual.copy());
        require(roundTrip.identifier()==442,"Metadata is genuinely reversible by installed Rewind");
        Protocol1_14To1_13_2 p=Via.getManager().getProtocolManager().getProtocol(Protocol1_14To1_13_2.class);
        Item modern=p.getItemRewriter().handleItemToClient(null,new DataItem(856,(byte)1,(short)0,null));
        require(p.getMappingData().getMappedItem(856).jsonName().toLowerCase(Locale.ROOT).contains("crossbow"),"856 comes from actual installed 1.14 Crossbow mapping");
        // Execute the actual registered 1.14 -> native 1.8 item-rewriter path, newest first.
        modern=new DataItem(856,(byte)1,(short)0,null);
        List<ProtocolPathEntry> itemPath=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v1_14);
        for(int index=itemPath.size()-1;index>=0;index--)if(itemPath.get(index).protocol().getItemRewriter()!=null)modern=itemPath.get(index).protocol().getItemRewriter().handleItemToClient(null,modern);
        crossbow=nativeItem(modern);
        require(net.minecraft.item.Item.getIdFromItem(crossbow.getItem())==261,"Actual full 1.14->1.8 rewriter chain yields native bow substitute");
        Item nativeSword=new DataItem(267,(byte)1,(short)5,null);
        for(ProtocolPathEntry entry:itemPath)if(entry.protocol().getItemRewriter()!=null)nativeSword=entry.protocol().getItemRewriter().handleItemToServer(null,nativeSword);
        for(int index=itemPath.size()-1;index>=0;index--)if(itemPath.get(index).protocol().getItemRewriter()!=null)nativeSword=itemPath.get(index).protocol().getItemRewriter().handleItemToClient(null,nativeSword);
        ItemStack ordinarySword=nativeItem(nativeSword);
        require(net.minecraft.item.Item.getIdFromItem(ordinarySword.getItem())==267,"Actual chain preserves ordinary iron sword");
        require(!ViaModernItemUsePhysics.hasTranslatedIdentity(ordinarySword),"An actual translated vanilla sword still qualifies for its requested local cosmetic walk");
        require(ViaModernItemUsePhysics.isCrossbow(crossbow),"Actual VB original id identifies a crossbow independently of its legacy item");
        require(ViaModernItemUsePhysics.hasTranslatedIdentity(crossbow),"Translated crossbow never cosmetic");
        ItemStack sword=new ItemStack(new ItemSword(net.minecraft.item.Item.ToolMaterial.IRON));
        require(!ViaModernItemUsePhysics.hasTranslatedIdentity(sword),"Ordinary native sword retains local cosmetic eligibility");
        NBTTagCompound tag=new NBTTagCompound(); tag.setInteger("VB|ProtocolUnknown|id",123456); sword.setTagCompound(tag);
        require(ViaModernItemUsePhysics.hasTranslatedIdentity(sword),"Unknown modern item mapped onto a sword is excluded");
        require(!ViaModernItemUsePhysics.isShield(sword) && !ViaModernItemUsePhysics.isCrossbow(sword),"Unknown identity does not become shield/crossbow");
        require(!ViaModernItemUsePhysics.isShield(null),"Null item safe");
        require(ViaModernItemUsePhysics.sameSourceItem(shield,shield.copy()),"New stack instance retains original shield identity");
        ItemStack changed=shield.copy();changed.getTagCompound().setInteger("VR|Protocol1_9To1_8|id",443);
        require(!ViaModernItemUsePhysics.sameSourceItem(shield,changed),"Same legacy replacement with a different original modern item is not the same source item");
        ItemStack missing=shield.copy();missing.setTagCompound(null);
        require(!ViaModernItemUsePhysics.sameSourceItem(shield,missing),"Lost original marker cannot silently become the same modern item");
        changed=shield.copy();changed.stackSize=0;require(!ViaModernItemUsePhysics.sameSourceItem(shield,changed),"Empty inventory replacement ends use");
        tag.setString("VR|Protocol1_9To1_8|id","442");
        require(!ViaModernItemUsePhysics.isShield(sword),"Wrong NBT type cannot synthesize shield");
        NBTTagCompound effects=new NBTTagCompound(); effects.setFloat("speed_multiplier",.35F); effects.setBoolean("can_sprint",true);
        NBTTagCompound backup=new NBTTagCompound(); backup.setTag("use_effects",effects); tag.setTag("VB|Protocol1_21_11To1_21_9|backup",backup);
        equal(ViaModernItemUsePhysics.speedMultiplier(sword),.35F,"Reversible modern use_effects speed");
        require(ViaModernItemUsePhysics.canSprint(sword),"Reversible modern use_effects sprint");
        for(float bad:new float[]{Float.NaN,Float.POSITIVE_INFINITY,-1F,2F}) {effects.setFloat("speed_multiplier",bad);equal(ViaModernItemUsePhysics.speedMultiplier(sword),.2F,"Invalid component safely defaults");}
        for(boolean crossbow:new boolean[]{false,true}) {
            require(ViaModernItemUsePhysics.isHeldProjectile(new ItemStack(net.minecraft.init.Items.arrow),crossbow),"Either ranged weapon accepts confirmed opposite-hand arrows");
            require(ViaModernItemUsePhysics.isHeldProjectile(new ItemStack(net.minecraft.init.Items.fireworks),crossbow)==crossbow,"Only a crossbow accepts opposite-hand fireworks");
            require(!ViaModernItemUsePhysics.isHeldProjectile(null,crossbow),"Empty opposite hand is not ammunition");
            require(!ViaModernItemUsePhysics.isHeldProjectile(new ItemStack(net.minecraft.init.Items.arrow,0),crossbow),"Zero-count arrow does not start a draw");
            require(!ViaModernItemUsePhysics.isHeldProjectile(new ItemStack(net.minecraft.init.Items.apple),crossbow),"Non-projectile opposite hand is not ammunition");
        }
    }

    private static ItemStack nativeItem(Item item) throws Exception {
        ByteBuf data=Unpooled.buffer();
        try { Types.ITEM1_8.write(data,item); return new PacketBuffer(data).readItemStackFromBuffer(); }
        finally {data.release();}
    }

    private static void spearMetadata() throws Exception {
        List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v26_3);
        List<Protocol> protocols=new ArrayList<Protocol>();
        for(ProtocolPathEntry entry:path){Via.getManager().getProtocolManager().completeMappingDataLoading(entry.protocol().getClass());protocols.add(entry.protocol());}
        EmbeddedChannel channel=new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl user=new UserConnectionImpl(channel,true);ProtocolPipelineImpl pipeline=new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        user.getProtocolInfo().setClientState(State.PLAY);user.getProtocolInfo().setServerState(State.PLAY);pipeline.add(protocols);
        for(EntityTracker tracker:user.getEntityTrackers())tracker.setInstaBuild(true);
        try {
            for(String name:new String[]{"wooden","stone","copper","iron","golden","diamond","netherite"}) {
                int id=path.get(path.size()-1).protocol().getMappingData().getFullItemMappings().id("minecraft:"+name+"_spear");
                require(id>=0,"Actual 26.3 spear registry id "+name);
                Item item=new StructuredItem(id,1);
                for(int i=path.size()-1;i>=0;i--)if(path.get(i).protocol().getItemRewriter()!=null)item=path.get(i).protocol().getItemRewriter().handleItemToClient(user,item);
                ItemStack spear=nativeItem(item);spears.add(spear);
                require(ViaModernItemUsePhysics.isSpear(spear),"Real full-chain native sword proxy identified as spear "+name);
                require(ViaModernItemUsePhysics.hasTranslatedIdentity(spear),"Spear never enters cosmetic sword path");
                equal(ViaModernItemUsePhysics.speedMultiplier(spear),1F,"Default component absent from Via patch still gives official spear speed");
                require(ViaModernItemUsePhysics.canSprint(spear),"Official default spear component permits sprint");
                require(ViaModernItemUsePhysics.continuousUseDuration(spear)==72000,"Official kinetic charge duration");
                ItemStack damaged=spear.copy();damaged.setItemDamage(11);require(ViaModernItemUsePhysics.isSpear(damaged),"Damaged spear keeps correct source identity");
                ItemStack nativeSword=spear.copy();nativeSword.setTagCompound(null);
                require(!ViaModernItemUsePhysics.isSpear(nativeSword),"Ordinary sword never becomes a spear");
                equal(ViaModernItemUsePhysics.speedMultiplier(nativeSword),.2F,"Ordinary sword retains native block slowdown");
                require(!ViaModernItemUsePhysics.canSprint(nativeSword),"Ordinary blocking does not permit sprint");
                ItemStack empty=spear.copy();empty.stackSize=0;require(!ViaModernItemUsePhysics.isSpear(empty),"Empty spear not active");
                ItemStack wrong=new ItemStack(net.minecraft.init.Items.apple);wrong.setTagCompound((NBTTagCompound)spear.getTagCompound().copy());require(!ViaModernItemUsePhysics.isSpear(wrong),"Marker on wrong carrier fails closed");
                ItemStack override=spear.copy();NBTTagCompound effect=new NBTTagCompound(),backup=new NBTTagCompound();
                effect.setFloat("speed_multiplier",.4F);effect.setBoolean("can_sprint",false);backup.setTag("use_effects",effect);override.getTagCompound().setTag("VB|Protocol1_21_11To1_21_9|backup",backup);
                equal(ViaModernItemUsePhysics.speedMultiplier(override),.4F,"Explicit server use effects override spear prototype");
                require(!ViaModernItemUsePhysics.canSprint(override),"Explicit server sprint prohibition overrides spear prototype");
                backup.setTag("use_effects",new NBTTagCompound());
                equal(ViaModernItemUsePhysics.speedMultiplier(override),.2F,"Explicit empty component follows codec speed default");
                require(!ViaModernItemUsePhysics.canSprint(override),"Explicit empty component follows codec sprint default");
            }
        } finally {channel.finish();}
    }

    private static void spyglassMetadata() throws Exception {
        for (ProtocolVersion version : new ProtocolVersion[]{ProtocolVersion.v1_17, ProtocolVersion.v26_3}) {
            List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,version);
            List<Protocol> protocols=new ArrayList<Protocol>();
            for(ProtocolPathEntry entry:path){Via.getManager().getProtocolManager().completeMappingDataLoading(entry.protocol().getClass());protocols.add(entry.protocol());}
            EmbeddedChannel channel=new EmbeddedChannel(new ChannelDuplexHandler());
            UserConnectionImpl user=new UserConnectionImpl(channel,true);ProtocolPipelineImpl pipeline=new ProtocolPipelineImpl(user);
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);user.getProtocolInfo().setServerProtocolVersion(version);
            user.getProtocolInfo().setClientState(State.PLAY);user.getProtocolInfo().setServerState(State.PLAY);pipeline.add(protocols);
            for(EntityTracker tracker:user.getEntityTrackers())tracker.setInstaBuild(true);
            try {
                Protocol source=path.get(path.size()-1).protocol();
                int id=version==ProtocolVersion.v1_17?799:source.getMappingData().getFullItemMappings().id("minecraft:spyglass");
                require(id>=0,"Actual server registry includes spyglass: "+version);
                if(version==ProtocolVersion.v1_17)require(((BackwardsMappingData)source.getMappingData()).getMappedItem(id).jsonName().toLowerCase(Locale.ROOT).contains("spyglass"),"799 is the installed 1.17 spyglass mapping");
                Item item=version==ProtocolVersion.v1_17?new DataItem(id,(byte)1,(short)0,null):new StructuredItem(id,1);
                for(int i=path.size()-1;i>=0;i--)if(path.get(i).protocol().getItemRewriter()!=null)item=path.get(i).protocol().getItemRewriter().handleItemToClient(user,item);
                ItemStack spyglass=nativeItem(item);spyglasses.add(spyglass);
                require(spyglass.getItem()==net.minecraft.init.Items.stick,"Actual complete "+version+" chain uses the verified stick carrier");
                require(ViaModernItemUsePhysics.isSpyglass(spyglass),"Actual complete "+version+" chain identifies spyglass");
                require(ViaModernItemUsePhysics.hasTranslatedIdentity(spyglass),"Spyglass retains reversible modern identity");
                require(ViaModernItemUsePhysics.continuousUseDuration(spyglass)==1200,"Spyglass uses the official 1200-tick duration");
                require(ViaModernItemUsePhysics.sameSourceItem(spyglass,spyglass.copy()),"Equivalent authoritative spyglass stack keeps the same source");
                ItemStack replacement=spyglass.copy();replacement.setStackDisplayName("Renamed spyglass");
                require(ViaModernItemUsePhysics.sameSourceItem(spyglass,replacement),"Confirmed display-name changes do not end spyglass use");
                ItemStack wrong=spyglass.copy();wrong.getTagCompound().setInteger("VB|Protocol1_17To1_16_4|id",796);
                require(!ViaModernItemUsePhysics.isSpyglass(wrong),"Bundle marker sharing a stick carrier is not spyglass");
                require(!ViaModernItemUsePhysics.sameSourceItem(spyglass,wrong),"Different modern item on the same carrier cannot continue spyglass use");
                for(int count:new int[]{0,-1}){wrong=spyglass.copy();wrong.stackSize=count;require(!ViaModernItemUsePhysics.isSpyglass(wrong),"Non-positive spyglass stack is inactive");}
                wrong=spyglass.copy();wrong.getTagCompound().setString("VB|Protocol1_17To1_16_4|id","799");
                require(!ViaModernItemUsePhysics.isSpyglass(wrong),"String original-id tag cannot synthesize spyglass");
                wrong=spyglass.copy();wrong.getTagCompound().setShort("VB|Protocol1_17To1_16_4|id",(short)799);
                require(!ViaModernItemUsePhysics.isSpyglass(wrong),"Non-int numeric original-id tag cannot synthesize spyglass");
                wrong=new ItemStack(net.minecraft.init.Items.apple);wrong.setTagCompound((NBTTagCompound)spyglass.getTagCompound().copy());
                require(!ViaModernItemUsePhysics.isSpyglass(wrong),"Correct spyglass marker on an unrelated carrier fails closed");
                wrong=spyglass.copy();wrong.setTagCompound(null);
                require(!ViaModernItemUsePhysics.isSpyglass(wrong),"An unmarked native stick is not spyglass");
                require(!ViaModernItemUsePhysics.sameSourceItem(spyglass,wrong),"Lost spyglass source marker cannot continue use");
                wrong.setStackDisplayName("1.17 Spyglass");
                require(!ViaModernItemUsePhysics.isSpyglass(wrong),"Native stick display name never supplies spyglass identity");
                require(!ViaModernItemUsePhysics.isSpyglass(null),"Null item cannot scope");
                equal(ViaModernItemUsePhysics.speedMultiplier(spyglass),.2F,"Spyglass retains modern use slowdown");
                require(!ViaModernItemUsePhysics.canSprint(spyglass),"Default spyglass use cannot start sprinting");
                Item roundTrip=item.copy();
                for(ProtocolPathEntry entry:path)if(entry.protocol().getItemRewriter()!=null)roundTrip=entry.protocol().getItemRewriter().handleItemToServer(user,roundTrip);
                require(roundTrip.identifier()==id,"Actual "+version+" spyglass rewriter round-trip restores the original registry item");
            } finally {channel.finish();}
        }
    }

    private static void nativeTargets() throws Exception {
        MethodNode use=method(read(CONTROLLER),"sendUseItem");
        require(calls(use,"useItemRightClick")==1,"Exactly one native use-state call site");
        require(calls(use,"addToSendQueue")==1,"Native air-use packet remains present");
        require(calls(method(read(CONTROLLER),"onPlayerRightClick"),"onItemUse")==2,"Creative/survival block-use targets are exactly the two verified native calls");
        MethodNode update=method(read("net/minecraft/entity/player/EntityPlayer"),"onUpdate");
        require(calls(update,"onItemUseFinish")==2,"Separate early-timer and server finish call sites");
        MethodNode status=method(read("net/minecraft/entity/player/EntityPlayer"),"handleStatusUpdate");
        require(calls(status,"onItemUseFinish")==1,"Authoritative status-nine completion is independent");
        MethodNode finish=method(read("xyz/daikirai/mixin/via/client/MixinEntityPlayerItemUseVia"),"boop$awaitServerUseCompletion");
        require(flatten(finish.visibleAnnotations).contains("ordinal, 0"),"Only the native early-timer fallback is redirected");
        MethodNode living=method(read("net/minecraft/client/entity/EntityPlayerSP"),"onLivingUpdate");
        require(calls(living,"isUsingItem")==3,"Native item cut and both sprint gates remain separately addressable");
        require(calls(living,"getFoodStats")==1,"Pre-sprint movement correction has one native anchor");
        require(flatten(method(read(PLAYER_MIXIN),"boop$doubleTapUsePreventsSprint").visibleAnnotations).contains("ordinal, 1"),"Double-tap redirect excludes original use/slowdown gate");
        require(flatten(method(read(PLAYER_MIXIN),"boop$sprintKeyUsePreventsSprint").visibleAnnotations).contains("ordinal, 2"),"Sprint-key redirect excludes original use/slowdown gate");
    }

    private static void controller() throws Exception {
        String name="xyz/daikirai/via/modern/ModernUseControllerReplay";
        ClassNode node=fresh(name,"java/lang/Object"); merge(node,read(CONTROLLER_MIXIN),CONTROLLER_MIXIN,name);
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC,"currentGameType","Lnet/minecraft/world/WorldSettings$GameType;",null,null));
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC,"netClientHandler","Lnet/minecraft/client/network/NetHandlerPlayClient;",null,null));
        MethodNode use=copy(method(read(CONTROLLER),"sendUseItem")); remap(use,CONTROLLER,name);
        for(AbstractInsnNode i:use.instructions.toArray()) if(i instanceof MethodInsnNode && ((MethodInsnNode)i).name.equals("useItemRightClick")) {
            InsnList x=new InsnList();x.add(new VarInsnNode(Opcodes.ASTORE,32));x.add(new VarInsnNode(Opcodes.ASTORE,31));x.add(new VarInsnNode(Opcodes.ASTORE,30));x.add(new VarInsnNode(Opcodes.ALOAD,0));x.add(new VarInsnNode(Opcodes.ALOAD,30));x.add(new VarInsnNode(Opcodes.ALOAD,31));x.add(new VarInsnNode(Opcodes.ALOAD,32));x.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,name,"boop$modernUseState","(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;",false));use.instructions.insertBefore(i,x);use.instructions.remove(i);
        }
        node.methods.add(use);MethodNode sync=new MethodNode(Opcodes.ACC_PUBLIC,"syncCurrentPlayItem","()V",null,null);sync.instructions.add(new InsnNode(Opcodes.RETURN));node.methods.add(sync);
        Class<?> type=define(node); Object controller=unsafe().allocateInstance(type);
        Handler handler=(Handler)unsafe().allocateInstance(Handler.class);handler.packets=new ArrayList<Packet<?>>();set(type,controller,"netClientHandler",handler);set(type,controller,"currentGameType",WorldSettings.GameType.SURVIVAL);
        Player player=(Player)unsafe().allocateInstance(Player.class);player.inventory=new InventoryPlayer(player);player.capabilities=new PlayerCapabilities();player.capabilities.isCreativeMode=true;
        Method start=type.getMethod("sendUseItem",EntityPlayer.class,World.class,ItemStack.class);
        for(boolean gate:new boolean[]{false,true}) {
            enabled=gate;player.inventory.mainInventory[0]=shield;player.use=null;handler.packets.clear();start.invoke(controller,player,null,shield);
            require(handler.packets.size()==1,"Shield air-use packet preserved exactly once");require((player.use==shield)==gate,"Modern shield starts real native use only on selected connection");if(gate)require(player.ticks==72000,"Shield native lifetime is modern 72000");
        }
        for(ItemStack spear:spears)for(boolean gate:new boolean[]{false,true}) {
            enabled=gate;player.inventory.mainInventory[0]=spear;player.use=null;handler.packets.clear();start.invoke(controller,player,null,spear);
            require(handler.packets.size()==1,"Spear use sends exactly one real main-hand packet");
            require(player.use==spear&&player.ticks==72000,"Modern spear begins real kinetic charge with native lifetime");
        }
        for(ItemStack spyglass:spyglasses)for(boolean gate:new boolean[]{false,true}) {
            enabled=gate;player.inventory.mainInventory[0]=spyglass;player.use=null;handler.packets.clear();start.invoke(controller,player,null,spyglass);
            require(handler.packets.size()==1,"Spyglass use preserves exactly one native main-hand packet");
            require((player.use==spyglass)==gate,"Spyglass begins real main-hand use only on the selected modern connection");
            if(gate)require(player.ticks==1200,"Main-hand spyglass receives its official lifetime rather than a sword/bow duration");
        }
        for(boolean gate:new boolean[]{false,true}) {
            enabled=gate;ItemStack stick=new ItemStack(net.minecraft.init.Items.stick);stick.setStackDisplayName("Spyglass");
            player.inventory.mainInventory[0]=stick;player.use=null;handler.packets.clear();start.invoke(controller,player,null,stick);
            require(player.use==null,"Named ordinary stick keeps native no-use behavior on every connection");
            require(handler.packets.size()==1,"Ordinary stick keeps its native air-use packet count");
        }
        enabled=true;
        for(boolean charged:new boolean[]{false,true}) {
            crossbow.getTagCompound().setBoolean("Charged",charged);player.inventory.mainInventory[0]=crossbow;player.use=null;handler.packets.clear();start.invoke(controller,player,null,crossbow);
            require(handler.packets.size()==1,"Crossbow use packet preserved exactly once");require((player.use==crossbow)!=charged,"Crossbow charges when empty, loaded crossbow fires without bow draw");
        }
        player.capabilities.isCreativeMode=false;
        crossbow.getTagCompound().setBoolean("Charged",false);
        for(boolean crossbowWeapon:new boolean[]{false,true})for(ItemStack ammunition:new ItemStack[]{
                new ItemStack(net.minecraft.init.Items.arrow),new ItemStack(net.minecraft.init.Items.fireworks),
                new ItemStack(net.minecraft.init.Items.arrow,0),new ItemStack(net.minecraft.init.Items.apple),null}) {
            ItemStack weapon=crossbowWeapon?crossbow:new ItemStack(new ItemBow());
            ViaOffhandState.set(player,ammunition);
            player.inventory.mainInventory[0]=weapon;player.use=null;handler.packets.clear();
            start.invoke(controller,player,null,weapon);
            boolean canDraw=ViaModernItemUsePhysics.isHeldProjectile(ammunition,crossbowWeapon);
            require((player.use==weapon)==canDraw,"Compiled native controller starts main-hand draw from valid server-confirmed offhand projectile only");
            require(handler.packets.size()==1,"Using opposite-hand ammunition preserves one real main-hand use packet");
            require(player.inventory.mainInventory[1]==null,"Offhand ammunition is never faked in native main inventory");
        }
        ViaOffhandState.clear();
        Method block=type.getMethod("boop$shieldIsNotBannerPlacement",ItemStack.class,EntityPlayer.class,World.class,BlockPos.class,EnumFacing.class,float.class,float.class,float.class);
        World clientWorld=(World)unsafe().allocateInstance(net.minecraft.client.multiplayer.WorldClient.class);Field remote=World.class.getDeclaredField("isRemote");remote.setAccessible(true);remote.setBoolean(clientWorld,true);
        for(boolean gate:new boolean[]{false,true})for(boolean modern:new boolean[]{false,true}) {
            enabled=gate;CountingItem item=new CountingItem();ItemStack stack=new ItemStack(item);if(modern)stack.setTagCompound((NBTTagCompound)shield.getTagCompound().copy());boolean result=(Boolean)block.invoke(controller,stack,player,clientWorld,BlockPos.ORIGIN,EnumFacing.UP,.5F,.5F,.5F);require(!result,"Shield or ordinary native PASS remains PASS");require(item.placements==(gate&&modern?0:1),"Native block item behavior preserved for all other items and versions");
        }
        System.out.println("Executed native sendUseItem with compiled production item-state redirect; only session selection and slot-sync use headless fixtures.");
    }

    private static void movement() throws Exception {
        String name="xyz/daikirai/via/modern/ModernUseMovementReplay";ClassNode node=fresh(name,"xyz/daikirai/via/modern/ViaModernItemUseCheck$MovingPlayer");merge(node,read(PLAYER_MIXIN),PLAYER_MIXIN,name);Class<?> type=define(node);
        MovingPlayer player=(MovingPlayer)unsafe().allocateInstance(type);player.movementInput=new MovementInput();
        Method reset=type.getMethod("boop$resetRealUse",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class),capture=type.getMethod("boop$captureRealUse",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class),restore=type.getMethod("boop$realUseBeforeTravel",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        for(ItemStack stack:new ItemStack[]{shield,crossbow,new ItemStack(new ItemFood(4,.3F,false)),new ItemStack(new ItemBow())})for(boolean gate:new boolean[]{false,true})for(boolean swim:new boolean[]{false,true})for(float strafe:new float[]{-1F,0F,1F})for(float forward:new float[]{-1F,0F,1F})for(float module:new float[]{1F,5F}) {
            enabled=gate;player.use=stack;player.sprinting=true;player.swimming=swim;player.movementInput.moveStrafe=strafe;player.movementInput.moveForward=forward;reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});player.movementInput.moveStrafe*=.2F*module;player.movementInput.moveForward*=.2F*module;restore.invoke(player,new Object[]{null});equal(player.movementInput.moveStrafe,strafe*.2F*(gate?1F:module),"Real-use strafe remains modern slow despite input listener changes");equal(player.movementInput.moveForward,forward*.2F*(gate?1F:module),"Real-use forward remains modern slow");require(player.sprinting==(!gate||swim),"Real use preserves existing modern swim sprint; ordinary and disabled branches keep their prior behavior");
        }
        enabled=true;player.swimming=true;player.sprinting=false;player.use=shield;player.movementInput.moveForward=1F;reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});restore.invoke(player,new Object[]{null});require(!player.sprinting,"Item-use correction never starts a new swim sprint");equal(player.movementInput.moveForward,.2F,"Retaining swim sprint never bypasses actual item-use slowdown");
        enabled=true;player.cosmetic=true;player.movementInput.moveForward=1F;reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});restore.invoke(player,new Object[]{null});equal(player.movementInput.moveForward,1F,"Cosmetic sword walk is untouched by real-use correction");
        player.cosmetic=false;reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});Object old=session;session=new Object();player.movementInput.moveForward=.7F;restore.invoke(player,new Object[]{null});equal(player.movementInput.moveForward,.7F,"Session change cannot restore stale real-use snapshot");session=old;
        for(boolean completes:new boolean[]{false,true})for(float strafe:new float[]{-1F,-.3F,0F,.3F,1F})for(float forward:new float[]{-1F,-.3F,0F,.3F,1F}) {
            player.swimming=false;player.cosmetic=false;player.use=new ItemStack(new ItemFood(4,.3F,false));
            player.movementInput.moveStrafe=strafe;player.movementInput.moveForward=forward;
            reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});
            player.movementInput.moveStrafe*=.2F;player.movementInput.moveForward*=.2F;
            if(completes)player.use=null;
            restore.invoke(player,new Object[]{null});
            equal(player.movementInput.moveStrafe,strafe*(completes?1F:.2F),"Completion during the input event removes the earlier consumable strafe cut exactly once");
            equal(player.movementInput.moveForward,forward*(completes?1F:.2F),"Completion during the input event removes the earlier consumable forward cut exactly once");
            if(completes) {
                reset.invoke(player,new Object[]{null});
                player.movementInput.moveStrafe=strafe;player.movementInput.moveForward=forward;
                capture.invoke(player,new Object[]{null});restore.invoke(player,new Object[]{null});
                equal(player.movementInput.moveStrafe,strafe,"Completed food never carries a prior-use strafe grace tick");
                equal(player.movementInput.moveForward,forward,"Completed food never carries a prior-use forward grace tick");
            }
        }
        enabled=false;offhandEnabled=true;
        for(boolean completes:new boolean[]{false,true}) {
            ViaOffhandState.set(player,new ItemStack(new ItemFood(4,.3F,false)));ViaOffhandState.begin(player,32);
            player.movementInput.moveStrafe=-1F;player.movementInput.moveForward=1F;
            reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});
            player.movementInput.moveStrafe*=.2F;player.movementInput.moveForward*=.2F;
            if(completes)ViaOffhandState.stop(player);
            restore.invoke(player,new Object[]{null});
            equal(player.movementInput.moveStrafe,completes?-1F:-.2F,"Actual pre-26.3 offhand strafe uses current completion state and stable connection identity");
            equal(player.movementInput.moveForward,completes?1F:.2F,"Actual pre-26.3 offhand forward uses current completion state and stable connection identity");
            ViaOffhandState.stop(player);ViaOffhandState.clear();
        }
        enabled=true;offhandEnabled=false;
    }

    private static void spearMovement() throws Exception {
        String name="xyz/daikirai/via/modern/SpearUseMovementReplay";ClassNode node=fresh(name,"xyz/daikirai/via/modern/ViaModernItemUseCheck$MovingPlayer");merge(node,read(PLAYER_MIXIN),PLAYER_MIXIN,name);Class<?> type=define(node);
        MovingPlayer player=(MovingPlayer)unsafe().allocateInstance(type);player.movementInput=new MovementInput();
        Method reset=type.getMethod("boop$resetRealUse",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class),capture=type.getMethod("boop$captureRealUse",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class),beforeSprint=type.getMethod("boop$realUseBeforeSprint",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class),restore=type.getMethod("boop$realUseBeforeTravel",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method doubleTap=type.getMethod("boop$doubleTapUsePreventsSprint",EntityPlayerSP.class),sprintKey=type.getMethod("boop$sprintKeyUsePreventsSprint",EntityPlayerSP.class);
        Method begin=ViaOffhandBridge.class.getDeclaredMethod("beginLocalUse",EntityPlayerSP.class,ItemStack.class);begin.setAccessible(true);
        for(ItemStack spear:spears) {
            require(ViaOffhandBridge.mainHasPriority(null,spear),"Spear main-hand kinetic use has priority over offhand");
            ViaOffhandState.set(player,spear);begin.invoke(null,player,spear);
            require(ViaOffhandState.using(player)&&player.use==spear,"Confirmed offhand spear begins real native item use");
            require(player.ticks==72000,"Offhand spear receives official charge lifetime");
            ViaOffhandState.stop(player);ViaOffhandState.clear();
            for(int mode=0;mode<3;mode++)for(float strafe:new float[]{-1F,-.3F,0F,.3F,1F})for(float forward:new float[]{-1F,-.3F,0F,.3F,1F})for(boolean sprinting:new boolean[]{false,true}) {
                enabled=mode==1;offhandEnabled=mode==2;
                if(mode==2){ViaOffhandState.set(player,spear);ViaOffhandState.begin(player,72000);}else player.use=spear;
                player.sprinting=sprinting;player.swimming=false;player.cosmetic=false;
                player.movementInput.moveStrafe=strafe;player.movementInput.moveForward=forward;
                set(type,player,"sprintToggleTimer",5);reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});
                player.movementInput.moveStrafe*=.2F;player.movementInput.moveForward*=.2F;set(type,player,"sprintToggleTimer",0);
                beforeSprint.invoke(player,new Object[]{null});
                float multiplier=mode==0?.2F:1F;
                equal(player.movementInput.moveStrafe,strafe*multiplier,"Spear restores official input before native sprint thresholds");
                equal(player.movementInput.moveForward,forward*multiplier,"Spear forward input reaches sprint conditions at the official scale");
                require(((Integer)type.getField("sprintToggleTimer").get(player))==(mode==0?0:5),"Spear preserves native double-tap timer while ordinary sword keeps native reset");
                require((Boolean)doubleTap.invoke(player,player)==(mode==0),"Both-hand spear allows native double-tap sprint, without changing other eligibility checks");
                require((Boolean)sprintKey.invoke(player,player)==(mode==0),"Both-hand spear allows native sprint-key check");
                if(mode!=0){player.movementInput.moveStrafe*=5F;player.movementInput.moveForward*=5F;}
                restore.invoke(player,new Object[]{null});
                equal(player.movementInput.moveStrafe,strafe*multiplier,"Spear input equals authoritative multiplier after later listeners");
                equal(player.movementInput.moveForward,forward*multiplier,"Spear forward input corrected exactly once after listeners");
                require(player.sprinting==sprinting,"Item-use correction preserves native sprint result for spear");
                ViaOffhandState.stop(player);ViaOffhandState.clear();
            }
        }
        enabled=true;offhandEnabled=false;
    }

    private static void spyglassOffhand() throws Exception {
        MovingPlayer player=(MovingPlayer)unsafe().allocateInstance(MovingPlayer.class);
        player.inventory=new InventoryPlayer(player);player.capabilities=new PlayerCapabilities();
        Method begin=ViaOffhandBridge.class.getDeclaredMethod("beginLocalUse",EntityPlayerSP.class,ItemStack.class);begin.setAccessible(true);
        for(ItemStack spyglass:spyglasses) {
            require(ViaOffhandBridge.mainHasPriority(player,spyglass),"Main-hand spyglass use has priority over the opposite hand");
            ViaOffhandState.set(player,spyglass);begin.invoke(null,player,spyglass);
            require(ViaOffhandState.using(player)&&player.use==spyglass,"Confirmed offhand spyglass begins actual native use");
            require(player.ticks==1200,"Offhand spyglass receives its official 1200-tick lifetime");
            ViaOffhandState.stop(player);ViaOffhandState.clear();
            require(player.use==null&&!ViaOffhandState.using(player),"Offhand release clears active spyglass use");
        }
        ItemStack stick=new ItemStack(net.minecraft.init.Items.stick);stick.setStackDisplayName("Spyglass");
        ViaOffhandState.set(player,stick);begin.invoke(null,player,stick);
        require(!ViaOffhandState.using(player)&&player.use==null,"Ordinary named offhand stick cannot begin spyglass use");
        ViaOffhandState.clear();
    }

    /** Replay the input/event boundary when a landing tick starts, releases or rebinds use. */
    private static void useTransitions() throws Exception {
        String name="xyz/daikirai/via/modern/UseTransitionMovementReplay";
        ClassNode node=fresh(name,"xyz/daikirai/via/modern/ViaModernItemUseCheck$MovingPlayer");
        merge(node,read(PLAYER_MIXIN),PLAYER_MIXIN,name); Class<?> type=define(node);
        MovingPlayer player=(MovingPlayer)unsafe().allocateInstance(type);player.movementInput=new MovementInput();
        Method reset=type.getMethod("boop$resetRealUse",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method capture=type.getMethod("boop$captureRealUse",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method restore=type.getMethod("boop$realUseBeforeTravel",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        List<ItemStack> stacks=new ArrayList<ItemStack>(Arrays.asList(new ItemStack(new ItemFood(4,.3F,false)),shield,crossbow));
        stacks.add(spears.get(0));
        stacks.addAll(spyglasses);
        enabled=true;offhandEnabled=false;
        for(ItemStack stack:stacks)for(boolean landing:new boolean[]{false,true})for(float strafe:new float[]{-1F,0F,1F})for(float forward:new float[]{-1F,0F,1F}) {
            // Native input was sampled with no use. The same update's event starts use
            // after sprint checks, including the first walking tick following a glide.
            player.onGround=landing;player.height=landing?.6F:1.8F;player.use=null;player.cosmetic=false;player.swimming=false;
            player.sprinting=true;player.movementInput.moveStrafe=strafe;player.movementInput.moveForward=forward;
            reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});
            player.height=1.8F;player.use=stack;
            restore.invoke(player,new Object[]{null});
            float multiplier=ViaModernItemUsePhysics.speedMultiplier(stack);
            equal(player.movementInput.moveStrafe,strafe*multiplier,"Late use start applies current strafe cut on the landing tick");
            equal(player.movementInput.moveForward,forward*multiplier,"Late use start applies current forward cut on the landing tick");
            require(player.sprinting==ViaModernItemUsePhysics.canSprint(stack),"Late real use obeys the current item's sprint rule");

            // Native already scaled using the old object. A confirmed inventory update
            // binds an equivalent stack before travel; references need not be identical.
            player.use=stack;player.movementInput.moveStrafe=strafe;player.movementInput.moveForward=forward;
            reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});
            player.movementInput.moveStrafe*=.2F*5F;player.movementInput.moveForward*=.2F*5F;
            player.use=stack.copy();restore.invoke(player,new Object[]{null});
            equal(player.movementInput.moveStrafe,strafe*multiplier,"Confirmed same-source stack replacement retains actual strafe slowdown");
            equal(player.movementInput.moveForward,forward*multiplier,"Confirmed same-source stack replacement retains actual forward slowdown");

            // Release of food, crossbow or spear after the native multiplication must
            // remove that obsolete cut immediately; no one-tick stale use window.
            player.use=stack;player.movementInput.moveStrafe=strafe;player.movementInput.moveForward=forward;
            reset.invoke(player,new Object[]{null});capture.invoke(player,new Object[]{null});
            player.movementInput.moveStrafe*=.2F;player.movementInput.moveForward*=.2F;
            player.use=null;restore.invoke(player,new Object[]{null});
            equal(player.movementInput.moveStrafe,strafe,"Late weapon/food release removes the old strafe cut");
            equal(player.movementInput.moveForward,forward,"Late weapon/food release removes the old forward cut");
        }
        enabled=true;offhandEnabled=false;
    }

    private static void completion() throws Exception {
        String source="xyz/daikirai/mixin/via/client/MixinEntityPlayerItemUseVia",name="xyz/daikirai/via/modern/ModernUseCompletionReplay";ClassNode node=fresh(name,"xyz/daikirai/via/modern/ViaModernItemUseCheck$Player");ClassNode original=read(source);for(Object v:original.methods){MethodNode m=(MethodNode)v;if(m.name.startsWith("boop$")){m.access=(m.access&Opcodes.ACC_STATIC)|Opcodes.ACC_PUBLIC;m.visibleAnnotations=m.invisibleAnnotations=null;for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof FieldInsnNode&&((FieldInsnNode)i).owner.equals(source)&&((FieldInsnNode)i).name.equals("itemInUse")){((FieldInsnNode)i).owner="xyz/daikirai/via/modern/ViaModernItemUseCheck$Player";((FieldInsnNode)i).name="use";}remap(m,source,name);node.methods.add(m);}}
        Class<?> type=define(node);Player player=(Player)unsafe().allocateInstance(type);Method tick=type.getMethod("boop$awaitServerUseCompletion",EntityPlayer.class);
        for(boolean gate:new boolean[]{false,true})for(ItemStack stack:new ItemStack[]{new ItemStack(new ItemFood(4,.3F,false)),new ItemStack(new ItemBow()),shield,null}) {
            enabled=gate;player.use=stack;player.finishes=0;tick.invoke(player,player);boolean wait=gate&&ViaModernItemUsePhysics.awaitsServerCompletion(stack);require(player.finishes==(wait?0:1),"Only selected real consumables await authoritative completion");
        }
        enabled=true;player.use=new ItemStack(new ItemFood(4,.3F,false));player.finishes=0;player.finishFromServer();require(player.finishes==1,"Actual onItemUseFinish remains callable by authoritative status path");
        Method bind=type.getMethod("boop$keepModernUseOnSlotUpdate",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);player.inventory=new InventoryPlayer(player);
        List<ItemStack> reboundItems=new ArrayList<ItemStack>(spyglasses);reboundItems.add(shield);
        for(ItemStack active:reboundItems)for(boolean gate:new boolean[]{false,true}) {
            enabled=gate;player.use=active;player.ticks=27;ItemStack replacement=active.copy();player.inventory.mainInventory[0]=replacement;bind.invoke(player,new Object[]{null});require((player.use==replacement)==gate,"Actual compiled rebind keeps modern shield/spyglass use across same-item authoritative slot replacement only");require(player.ticks==27,"Rebinding never restarts item use duration");
        }
        enabled=true;player.use=shield;ItemStack other=shield.copy();other.getTagCompound().setInteger("VR|Protocol1_9To1_8|id",443);player.inventory.mainInventory[0]=other;bind.invoke(player,new Object[]{null});require(player.use==shield,"A different original item sharing the substitute is not rebound");
        ViaOffhandState.set(player,shield);ViaOffhandState.begin(player,27);
        ItemStack offhandReplacement=shield.copy();ViaOffhandState.set(player,offhandReplacement);
        player.inventory.mainInventory[0]=new ItemStack(new ItemFood(4,.3F,false));
        bind.invoke(player,new Object[]{null});
        require(player.use==offhandReplacement,"Same-source authoritative offhand replacement rebinds the active offhand rather than the main-hand food");
        require(player.ticks==27,"Offhand replacement preserves remaining use duration");
        ViaOffhandState.stop(player);ViaOffhandState.clear();
        enabled=false;offhandEnabled=true;
        ViaOffhandState.set(player,new ItemStack(new ItemFood(4,.3F,false)));ViaOffhandState.begin(player,0);
        player.finishes=0;tick.invoke(player,player);
        require(player.finishes==0,"Supported pre-26.3 offhand consumable also waits for server completion at native timer zero");
        offhandEnabled=false;tick.invoke(player,player);
        require(player.finishes==1,"Inactive offhand protocol cannot suppress the native timer fallback");
        ViaOffhandState.stop(player);ViaOffhandState.clear();enabled=true;
        Method release=type.getMethod("boop$modernCrossbowRelease",ItemStack.class,World.class,EntityPlayer.class,int.class);
        for(boolean gate:new boolean[]{false,true})for(boolean modern:new boolean[]{false,true}) {
            enabled=gate;CountingBow item=new CountingBow();ItemStack stack=new ItemStack(item);if(modern)stack.setTagCompound((NBTTagCompound)crossbow.getTagCompound().copy());release.invoke(player,stack,null,player,71975);require(item.releases==(gate&&modern?0:1),"Only actual modern crossbow omits substitute bow release side effects");
        }
        for(boolean gate:new boolean[]{false,true}) {
            enabled=gate;CountingBow item=new CountingBow();ItemStack stack=new ItemStack(item);
            player.inventory.mainInventory[0]=stack;ViaOffhandState.set(player,new ItemStack(net.minecraft.init.Items.arrow));
            release.invoke(player,stack,null,player,71975);
            require(item.releases==(gate?0:1),"Only selected main-hand bow with confirmed offhand arrows omits native inventory ammo consumption");
        }
        ViaOffhandState.clear();
        enabled=false;
        for(boolean activeOffhand:new boolean[]{false,true})for(net.minecraft.item.Item item:new net.minecraft.item.Item[]{new CountingBow(),new CountingReleaseItem()}) {
            offhandEnabled=activeOffhand;ItemStack stack=new ItemStack(item);
            ViaOffhandState.set(player,stack);ViaOffhandState.begin(player,72000);
            release.invoke(player,stack,null,player,71975);
            int releases=item instanceof CountingBow?((CountingBow)item).releases:((CountingReleaseItem)item).releases;
            require(releases==(activeOffhand?0:1),"Actual offhand release skips every legacy item callback only on an active supported connection");
            require(player.use==stack,"Release redirect leaves the following native clear in control instead of consuming confirmed offhand inventory");
            ViaOffhandState.stop(player);ViaOffhandState.clear();
        }
        enabled=true;offhandEnabled=false;
    }

    public static final class Selector {public static Object nativeInteractionSessionIdentity(EntityPlayer p){return enabled?session:null;} public static boolean nativeCosmeticSwordBlock(EntityPlayer p,ItemStack s){return enabled&&s!=null&&s.getItem() instanceof ItemSword&&!ViaModernItemUsePhysics.hasTranslatedIdentity(s);} public static boolean cosmeticUse(EntityPlayerSP p){return ((MovingPlayer)p).cosmetic;}public static boolean swimming(EntityPlayer p){return ((MovingPlayer)p).swimming;}public static boolean active(){return offhandEnabled;}public static Object sessionIdentity(){return offhandEnabled?session:null;}}
    public static class Player extends ViaCosmeticSwordCheck.Player {public ItemStack use;int ticks,finishes;@Override public ItemStack getItemInUse(){return use;}@Override public void setItemInUse(ItemStack s,int t){use=s;ticks=t;}@Override public void clearItemInUse(){use=null;}@Override protected void onItemUseFinish(){finishes++;}public void finishFromServer(){onItemUseFinish();}}
    public static class MovingPlayer extends EntityPlayerSP {ItemStack use;int ticks;boolean sprinting,cosmetic,swimming;public MovingPlayer(){super(null,null,null,null);}@Override public ItemStack getItemInUse(){return use;}@Override public void setItemInUse(ItemStack s,int duration){use=s;ticks=duration;}@Override public void clearItemInUse(){use=null;}@Override public boolean isUsingItem(){return use!=null;}@Override public boolean isRiding(){return false;}@Override public void setSprinting(boolean b){sprinting=b;}}
    public static class Handler extends NetHandlerPlayClient {List<Packet<?>> packets;public Handler(){super(null,null,null,null);}@Override public void addToSendQueue(Packet p){packets.add(p);}}
    public static class CountingBow extends ItemBow {int releases;@Override public void onPlayerStoppedUsing(ItemStack s,World w,EntityPlayer p,int ticks){releases++;}}
    public static class CountingReleaseItem extends net.minecraft.item.Item {int releases;@Override public void onPlayerStoppedUsing(ItemStack s,World w,EntityPlayer p,int ticks){releases++;}}
    public static class CountingItem extends net.minecraft.item.Item {int placements;@Override public boolean onItemUse(ItemStack s,EntityPlayer p,World w,BlockPos pos,EnumFacing f,float x,float y,float z){placements++;return false;}}
    private static void merge(ClassNode target,ClassNode source,String old,String name){for(Object v:source.fields){FieldNode f=(FieldNode)v;f.access=Opcodes.ACC_PUBLIC;f.visibleAnnotations=f.invisibleAnnotations=null;target.fields.add(f);}for(Object v:source.methods){MethodNode m=(MethodNode)v;if(m.name.equals("<init>"))continue;m.access=(m.access&Opcodes.ACC_STATIC)|Opcodes.ACC_PUBLIC;m.visibleAnnotations=m.invisibleAnnotations=null;if(m.name.equals("boop$cosmeticUse")){m.instructions.clear();m.instructions.add(new VarInsnNode(Opcodes.ALOAD,0));m.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,SELECTOR,"cosmeticUse","(Lnet/minecraft/client/entity/EntityPlayerSP;)Z",false));m.instructions.add(new InsnNode(Opcodes.IRETURN));m.tryCatchBlocks.clear();m.localVariables=null;}else remap(m,old,name);target.methods.add(m);}}
    private static void remap(MethodNode m,String old,String name){for(AbstractInsnNode i:m.instructions.toArray()){if(i instanceof FrameNode||i instanceof LineNumberNode){m.instructions.remove(i);continue;}if(i instanceof FieldInsnNode&&((FieldInsnNode)i).owner.equals(old))((FieldInsnNode)i).owner=name;if(i instanceof MethodInsnNode){MethodInsnNode c=(MethodInsnNode)i;if(c.owner.equals(old))c.owner=name;if(c.owner.equals("xyz/daikirai/via/modern/ViaHooks")||c.owner.equals("xyz/daikirai/via/modern/ViaModernSwimmingState")&&c.name.equals("swimming")||c.owner.equals("xyz/daikirai/via/modern/ViaOffhandBridge")&&(c.name.equals("active")||c.name.equals("sessionIdentity")))c.owner=SELECTOR;}}}
    private static ClassNode fresh(String n,String parent){ClassNode c=new ClassNode();c.version=Opcodes.V1_8;c.access=Opcodes.ACC_PUBLIC|Opcodes.ACC_SUPER;c.name=n;c.superName=parent;return c;}
    private static Class<?> define(ClassNode n){ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);n.accept(w);return new ClassLoader(ViaModernItemUseCheck.class.getClassLoader()){Class<?> make(byte[] b){return defineClass(null,b,0,b.length);}}.make(w.toByteArray());}
    private static void set(Class<?> t,Object o,String n,Object v)throws Exception{Field f=t.getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static ClassNode read(String n)throws Exception{InputStream in=ViaModernItemUseCheck.class.getClassLoader().getResourceAsStream(n+".class");if(in==null)throw new AssertionError("Missing "+n);try{ClassNode c=new ClassNode();new ClassReader(in).accept(c,0);return c;}finally{in.close();}}
    private static MethodNode method(ClassNode c,String n){for(Object v:c.methods){MethodNode m=(MethodNode)v;if(m.name.equals(n))return m;}throw new AssertionError(n);}
    private static MethodNode copy(MethodNode s){MethodNode m=new MethodNode(s.access,s.name,s.desc,s.signature,null);s.accept(m);return m;}
    private static int calls(MethodNode m,String n){int c=0;for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof MethodInsnNode&&((MethodInsnNode)i).name.equals(n))c++;return c;}
    private static String flatten(Object v){if(v==null)return "";if(v instanceof AnnotationNode)return flatten(((AnnotationNode)v).values);if(v instanceof List){StringBuilder s=new StringBuilder();for(Object i:(List<?>)v)s.append(flatten(i)).append(", ");return s.toString();}return String.valueOf(v);}
    private static void equal(float a,float b,String s){require(a==b,s+": "+a+" != "+b);}
    private static void require(boolean ok,String s){assertions++;if(!ok)throw new AssertionError(s);}
}
