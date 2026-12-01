package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Permission;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;

/**
 * Exercises only the shipped item catalog, through actual installed Via item rewriters and native
 * 1.8 PacketBuffer stacks. The reverse structured-item fixture explicitly models creative item
 * submission: survival 1.21.5+ uses hashed inventory tracking rather than naked Item echoes.
 * No client, sockets, server, name/Lore identity heuristics, or production protocol changes.
 */
public final class ViaModernItemCatalogProtocolCheck {
    private static int assertions;
    private static int originalRoundTrips;
    private static int latestRoundTrips;
    private static int damagedTools;

    private ViaModernItemCatalogProtocolCheck() { }

    public static void main(String[] args) {
        int status=0;
        try { run(args); } catch(Throwable failure) { failure.printStackTrace();status=1; }
        System.exit(status);
    }

    private static void run(String[] args)throws Exception {
        if(args.length!=1)throw new IllegalArgumentException("Expected repository root");
        Path root=Paths.get(args[0]);
        System.setSecurityManager(new SecurityManager(){
            public void checkPermission(Permission p){ }
            public void checkConnect(String host,int port){throw new SecurityException("No sockets");}
            public void checkListen(int port){throw new SecurityException("No listeners");}
            public void checkAccept(String host,int port){throw new SecurityException("No accept");}
        });
        Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered");registered.setAccessible(true);registered.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        JsonArray catalog;
        try(InputStream stream=ViaModernItemCatalogProtocolCheck.class.getClassLoader().getResourceAsStream("assets/boop/via/modern-items.json")){
            require(stream!=null,"Shipped catalog resource exists");
            JsonObject document=new JsonParser().parse(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            require(document.get("schema").getAsInt()==1,"Shipped catalog schema");catalog=document.getAsJsonArray("items");
        }
        require(catalog!=null&&catalog.size()>0,"Nonempty shipped catalog");
        ViaClient.load(root.resolve("scratch/modern-catalog-protocol").toFile(),"modern-catalog-protocol-replay");
        require(ViaClient.ready(),"Actual Via initializes offline: "+ViaClient.problem());
        List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v26_3);
        require(path!=null&&!path.isEmpty(),"Actual complete 26.3 to 1.8 path");
        List<Protocol> protocols=new ArrayList<Protocol>();
        for(ProtocolPathEntry entry:path){Via.getManager().getProtocolManager().completeMappingDataLoading(entry.protocol().getClass());protocols.add(entry.protocol());}
        EmbeddedChannel channel=new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl user=new UserConnectionImpl(channel,true);ProtocolPipelineImpl pipeline=new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        user.getProtocolInfo().setClientState(State.PLAY);user.getProtocolInfo().setServerState(State.PLAY);pipeline.add(protocols);
        for(EntityTracker tracker:user.getEntityTrackers())tracker.setInstaBuild(true);
        FullMappings newest=path.get(path.size()-1).protocol().getMappingData().getFullItemMappings();
        Set<String> identities=new HashSet<String>(), sourceKeys=new HashSet<String>();
        try {
            for(JsonElement value:catalog){
                JsonObject row=value.getAsJsonObject();String name=row.get("name").getAsString(),key=row.get("sourceKey").getAsString();int id=row.get("sourceId").getAsInt();
                require(identities.add(key+":"+id),"Unique shipped identity "+name);sourceKeys.add(key);
                int origin=-1;for(int i=0;i<path.size();i++)if(path.get(i).protocol().getItemRewriter()!=null&&key.equals(path.get(i).protocol().getItemRewriter().nbtTagName("id"))){origin=i;break;}
                require(origin>=0,"Actual installed source protocol for "+name);
                Protocol source=path.get(origin).protocol();
                Item item=source.getServerVersion().newerThanOrEqualTo(ProtocolVersion.v1_20_5)?new StructuredItem(id,1):new DataItem(id,(byte)1,(short)0,null);
                ItemStack original=down(item,path,origin,user);verify(original,row,"Original protocol "+name);
                Item round=up(original,path,origin,user);require(round.identifier()==id,"Native 1.8 wire roundtrip restores original identity "+name);originalRoundTrips++;
                int latestId=newest.id("minecraft:"+name);
                // A later registry rename can remove the historical resource name. Such a row
                // remains covered by its original protocol; no guessed newest ID is permitted.
                if(latestId>=0){
                    ItemStack latest=down(new StructuredItem(latestId,1),path,path.size()-1,user);verify(latest,row,"26.3 full chain "+name);
                    round=up(latest,path,path.size()-1,user);require(round.identifier()==latestId,"Native 1.8 wire roundtrip restores 26.3 identity "+name);latestRoundTrips++;
                    if(latest.getItem().isDamageable()&&!row.get("matchData").getAsBoolean()){
                        latest.setItemDamage(Math.min(17,latest.getMaxDamage()));verify(latest,row,"Damaged real proxy "+name);
                        round=up(latest,path,path.size()-1,user);require(round.identifier()==latestId,"Damaged real proxy preserves original server identity "+name);damagedTools++;
                    }
                }
            }
            require(originalRoundTrips==catalog.size(),"Every shipped item completed original-protocol native-wire roundtrip");
            require(latestRoundTrips>=catalog.size()-6,"Latest registry covers shipped current-name subset");
            require(damagedTools>0,"Actual damaged modern tools exercised");
            require(sourceKeys.contains("VR|Protocol1_9To1_8|id"),"Real ViaRewind markers exercised");
            require(sourceKeys.contains("VB|Protocol1_20_5To1_20_3|id"),"Real structured-component marker exercised");
            require(sourceKeys.contains("VB|Protocol1_13To1_12_2|id"),"Real flattening marker exercised");
            System.out.println("PROTOCOL catalog="+catalog.size()+" originalWireRoundTrips="+originalRoundTrips+" full26_3WireRoundTrips="+latestRoundTrips+" damagedTools="+damagedTools+" markerFamilies="+sourceKeys.size()+"; reverse structured fixture=creative; survival hash inventory not modeled");
            System.out.println("PASS ViaModernItemCatalogProtocolCheck ("+assertions+" assertions; no sockets opened)");
        }finally{channel.finish();}
    }

    private static void verify(ItemStack stack,JsonObject row,String context){
        require(stack!=null&&stack.getItem()!=null,context+" yields native item");String key=row.get("sourceKey").getAsString();
        NBTTagCompound tag=stack.getTagCompound();require(tag!=null&&tag.hasKey(key,3)&&tag.getInteger(key)==row.get("sourceId").getAsInt(),context+" carries exact integer source marker");
        require(net.minecraft.item.Item.getIdFromItem(stack.getItem())==row.get("proxyId").getAsInt(),context+" yields verified proxy");
        require(!row.get("matchData").getAsBoolean()||stack.getItemDamage()==row.get("proxyData").getAsInt(),context+" yields verified subtype");
        NBTTagCompound before=(NBTTagCompound)tag.copy();ModelResourceLocation model=ViaModernItemModels.modelLocation(stack);
        require(model!=null&&model.toString().equals(row.get("model").getAsString()+"#inventory"),context+" selects shipped model, got "+model);
        require(before.equals(stack.getTagCompound()),context+" selector preserves real wire NBT");
        ItemStack unmarked=stack.copy();unmarked.setTagCompound(null);require(ViaModernItemModels.modelLocation(unmarked)==null,context+" unmarked native proxy stays native");
    }

    private static ItemStack down(Item item,List<ProtocolPathEntry> path,int origin,UserConnection user)throws Exception{
        for(int i=origin;i>=0;i--)if(path.get(i).protocol().getItemRewriter()!=null)item=path.get(i).protocol().getItemRewriter().handleItemToClient(user,item);
        ByteBuf buffer=Unpooled.buffer();try{Types.ITEM1_8.write(buffer,item);ItemStack stack=new PacketBuffer(buffer).readItemStackFromBuffer();require(!buffer.isReadable(),"Native 1.8 ItemStack consumes complete wire");return stack;}finally{buffer.release();}
    }
    private static Item up(ItemStack stack,List<ProtocolPathEntry> path,int destination,UserConnection user)throws Exception{
        ByteBuf buffer=Unpooled.buffer();Item item;
        try{new PacketBuffer(buffer).writeItemStackToBuffer(stack);item=Types.ITEM1_8.read(buffer);require(!buffer.isReadable(),"Via consumes native-encoded complete 1.8 wire");}finally{buffer.release();}
        for(int i=0;i<=destination;i++)if(path.get(i).protocol().getItemRewriter()!=null)item=path.get(i).protocol().getItemRewriter().handleItemToServer(user,item);
        return item;
    }
    private static void require(boolean ok,String context){assertions++;if(!ok)throw new AssertionError(context);}
}
