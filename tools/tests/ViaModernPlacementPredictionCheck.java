package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.util.*;
import sun.misc.Unsafe;

/** Actual native ItemBlock use plus immutable-cache prediction and numeric wire identity checks. */
public final class ViaModernPlacementPredictionCheck {
    private static int assertions, supported;
    private static final Map<String,JsonObject> ITEMS=new HashMap<String,JsonObject>();
    private static final Map<String,Integer> STATES=new HashMap<String,Integer>();
    public static void main(String[] args)throws Exception{
        Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);
        Block.registerBlocks();Item.registerItems();
        for(JsonElement value:read("modern-block-items.json").getAsJsonArray("items")){
            JsonObject item=value.getAsJsonObject();ITEMS.put(item.get("name").getAsString(),item);
        }
        for(JsonElement value:read("modern-placement-states.json").getAsJsonArray("items")){
            JsonObject row=value.getAsJsonObject();String name=row.get("item").getAsString();int id=row.get("stateId").getAsInt();
            STATES.put(name,id);ItemStack stack=stack(name);NBTTagCompound original=(NBTTagCompound)stack.getTagCompound().copy();
            if(!(stack.getItem() instanceof ItemBlock)){
                require(ViaModernItemModels.placementState(stack)==-1,"A non-ItemBlock proxy cannot invent local placement: "+name);continue;
            }
            require(ViaModernItemModels.placementState(stack)==id,"Complete numeric wire identity resolves the exact modern source state: "+name);
            stack.getTagCompound().getCompoundTag("display").setString("Name","renamed");
            require(ViaModernItemModels.placementState(stack)==id,"Renaming cannot alter placement identity: "+name);
            stack.setTagCompound(original);
            for(String marker:new ArrayList<String>(stack.getTagCompound().getKeySet()))
                if((marker.startsWith("VB|")||marker.startsWith("VR|"))&&(marker.endsWith("|id")||marker.endsWith("|data")))stack.getTagCompound().removeTag(marker);
            require(ViaModernItemModels.placementState(stack)==-1,"Missing numeric source identity cannot inherit a proxy placement state: "+name);
            supported++;
        }
        require(STATES.size()==156&&supported==155,"The first placement batch contains exactly 155 single-state solid identities with native ItemBlock placement; quartz-item proxy is excluded");
        ItemStack copper=stack("copper_block"),netherite=stack("netherite_block");
        require(copper.getItem()==netherite.getItem()&&copper.getItemDamage()==netherite.getItemDamage(),"Copper and netherite use the exact same native iron-block proxy");
        require(!STATES.get("copper_block").equals(STATES.get("netherite_block")),"Shared legacy proxy still has distinct modern state identities");
        place("copper_block");place("netherite_block");place("cherry_planks");place("mangrove_planks");
        for(String name:new String[]{"respawn_anchor","cherry_stairs","cherry_slab","cherry_log"})
            require(ViaModernItemModels.placementState(stack(name))==-1,"Contextual or multi-state placement retains the native fallback: "+name);
        require(ViaModernItemModels.placementState(new ItemStack(Blocks.iron_block))==-1,"An unmarked native proxy does not become a modern block");
        ItemStack wrongProxy=new ItemStack(Blocks.gold_block);wrongProxy.setTagCompound((NBTTagCompound)copper.getTagCompound().copy());
        require(ViaModernItemModels.placementState(wrongProxy)==-1,"Correct numeric markers on a different native proxy cannot select modern placement");
        checkTokens();
        System.out.println("PASS ViaModernPlacementPredictionCheck ("+assertions+" assertions; "+supported+" actual numeric wire identities; real native ItemBlock.onItemUse; shared proxy/different modern blocks; snapshots and authoritative corrections; no OpenGL or server)");
    }
    private static void place(String name)throws Exception{
        ViaModernLocalPredictionCheck.Grid world=world();ViaModernWorldProtocol.Storage source=world.source;
        BlockPos target=new BlockPos(0,64,0);source.set(0,64,0,0);
        ItemStack stack=stack(name);NBTTagCompound nbt=(NBTTagCompound)stack.getTagCompound().copy();
        ViaModernWorldProtocol.Snapshot previous=source.snapshot(target);
        ViaModernWorldProtocol.Prediction prediction=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        require(stack.getItem().onItemUse(stack,player(),world,target,EnumFacing.UP,.5F,.5F,.5F),"Actual native placement accepts "+name);
        require(world.getBlockState(target).getBlock()==((ItemBlock)stack.getItem()).getBlock(),"Native placement installs its real legacy block: "+name);
        require(stack.stackSize==0,"Native placement consumes the last item before prediction is published: "+name);
        prediction.apply();
        require(source.get(0,64,0)==STATES.get(name),"First predicted render state is already modern: "+name);
        require(nbt.equals(stack.getTagCompound()),"Prediction preserves protocol backup NBT: "+name);
        require(previous.get(target)==0,"A worker already rebuilding keeps its original source snapshot: "+name);
        require(world.dirty.size()==1,"Modern placement dirties its previously empty render range: "+name);
        source.set(0,64,0,0);
        require(source.get(0,64,0)==0,"A server denial restores authoritative air: "+name);
    }
    private static void checkTokens()throws Exception{
        ViaModernLocalPredictionCheck.Grid world=world();ViaModernWorldProtocol.Storage source=world.source;
        BlockPos target=new BlockPos(0,64,0),other=target.east();ItemStack stack=stack("copper_block");int state=STATES.get("copper_block");
        source.set(0,64,0,0);source.set(1,64,0,0);
        ViaModernWorldProtocol.Prediction batch=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        world.blocks.put(target,Blocks.iron_block.getDefaultState());world.blocks.put(other,Blocks.iron_block.getDefaultState());batch.apply();
        require(source.get(0,64,0)==state&&source.get(1,64,0)==state,"A multi-cell batch publishes every exact placement in the same section");
        world.blocks.clear();source.set(0,64,0,0);
        ViaModernWorldProtocol.Prediction stale=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        world.blocks.put(target,Blocks.iron_block.getDefaultState());source.set(0,64,0,0);stale.apply();
        require(source.get(0,64,0)==0,"Same-value authoritative confirmation supersedes the captured token");
        world.blocks.clear();source.set(0,64,0,0);
        ViaModernWorldProtocol.Prediction cleared=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        world.blocks.put(target,Blocks.iron_block.getDefaultState());source.clear();source.set(0,64,0,0);cleared.apply();
        require(source.get(0,64,0)==0,"A world clear rejects predictions from the old epoch");
        world.blocks.clear();source.set(0,64,0,0);
        ViaModernWorldProtocol.Prediction unloaded=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        world.blocks.put(target,Blocks.iron_block.getDefaultState());source.unload(0,0);unloaded.apply();
        require(source.get(0,64,0)==-1,"A local prediction cannot recreate an unloaded source chunk");
        world.blocks.clear();source.set(1,64,0,0);
        require(source.get(0,64,0)==-1,"A partial source section starts with an unknown target cell");
        ViaModernWorldProtocol.Prediction unknown=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        world.blocks.put(target,Blocks.iron_block.getDefaultState());unknown.apply();
        require(source.get(0,64,0)==state,"An exact modern placement can fill an unknown cell protected by a captured section token");
        world.blocks.clear();source.clear();
        ViaModernWorldProtocol.Prediction absent=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        world.blocks.put(target,Blocks.iron_block.getDefaultState());absent.apply();
        require(source.get(0,64,0)==-1,"A wholly absent source section retains the native fallback");
        world.blocks.clear();source.set(0,64,0,0);
        ViaModernWorldProtocol.Prediction wrongProxy=new ViaModernWorldProtocol.Prediction(world,target,source,stack);
        world.blocks.put(target,Blocks.stone.getDefaultState());wrongProxy.apply();
        require(source.get(0,64,0)==-1,"An unrelated native result cannot inherit the held item's modern state");
        source.set(0,64,0,state);
        ViaModernWorldProtocol.Prediction broken=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.remove(target);broken.apply();
        require(source.get(0,64,0)==0,"Breaking publishes modern air immediately");
        // Consecutive successful placements acquire the newly published section token each time.
        world.blocks.clear();source.set(0,64,0,0);source.set(1,64,0,0);
        for(BlockPos pos:new BlockPos[]{target,other}){
            ItemStack next=stack("copper_block");ViaModernWorldProtocol.Prediction prediction=new ViaModernWorldProtocol.Prediction(world,pos,source,next);
            require(next.getItem().onItemUse(next,player(),world,pos,EnumFacing.UP,.5F,.5F,.5F),"Consecutive native placements succeed");prediction.apply();
        }
        require(source.get(0,64,0)==state&&source.get(1,64,0)==state,"Consecutive placements retain both modern source states");
    }
    private static ItemStack stack(String name)throws Exception{
        JsonObject row=ITEMS.get(name);if(row==null)throw new AssertionError("Missing item fixture "+name);
        ItemStack stack=new ItemStack(Item.getItemById(row.get("proxyId").getAsInt()),1,row.get("proxyData").getAsInt());
        stack.setTagCompound(JsonToNBT.getTagFromJson(row.get("wireNbt").getAsString()));return stack;
    }
    private static ViaModernLocalPredictionCheck.Grid world()throws Exception{
        ViaModernLocalPredictionCheck.Grid world=(ViaModernLocalPredictionCheck.Grid)unsafe().allocateInstance(ViaModernLocalPredictionCheck.Grid.class);
        world.blocks=new HashMap<BlockPos,IBlockState>();world.dirty=new ArrayList<BlockPos>();world.source=new ViaModernWorldProtocol.Storage();return world;
    }
    private static EntityPlayer player()throws Exception{return (EntityPlayer)unsafe().allocateInstance(Player.class);}
    public static final class Player extends EntityPlayer {
        private Player(){super(null,null);}
        public boolean isSpectator(){return false;}
        public boolean canPlayerEdit(BlockPos pos,EnumFacing face,ItemStack stack){return true;}
    }
    private static JsonObject read(String resource)throws Exception{try(Reader in=new InputStreamReader(ViaModernPlacementPredictionCheck.class.getResourceAsStream("/assets/boop/via/"+resource),"UTF-8")){return new JsonParser().parse(in).getAsJsonObject();}}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
