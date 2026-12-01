package xyz.daikirai.via.modern;
import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import net.minecraft.util.*;
/** Execute production screen-obstruction decisions against the official predicate export. */
public final class ViaModernOverlayCheck {
    private static int assertions;
    public static void main(String[] args)throws Exception{
        Path assets=Paths.get(args[0],"src/main/resources/assets/boop/via");
        JsonObject data=read(assets.resolve("view-blocking-26.3.json")).getAsJsonObject();
        JsonArray modes=data.getAsJsonArray("modes"),ids=read(assets.resolve("blockstates-26.3.json")).getAsJsonArray();
        require(modes.size()==35723&&ids.size()==modes.size(),"Every official source state has a predicate mode");
        BlockPos origin=new BlockPos(-17,64,31);AxisAlignedBB outside=new AxisAlignedBB(0,0,0,1,1,1),cover=new AxisAlignedBB(-18,63,30,-15,66,33);
        int honey=-1,stone=-1,air=-1,slab=-1,water=-1;
        for(int i=0;i<modes.size();i++){
            int mode=modes.get(i).getAsInt();require(mode>=0&&mode<=2,"Valid official predicate mode "+i);
            String name=ids.get(i).getAsJsonArray().get(0).getAsString();
            require(ViaModernBlockRenderCatalog.blocksView(i,origin,outside,mode!=1)==(mode==1),"Official outside-box predicate "+i);
            require(ViaModernBlockRenderCatalog.blocksView(i,origin,cover,mode==0)==(mode!=0),"Official covering-box predicate "+i);
            if(name.equals("honey_block"))honey=i;if(name.equals("stone"))stone=i;if(name.equals("air"))air=i;if(name.equals("water"))water=i;
            if(name.equals("oak_slab")&&ids.get(i).getAsJsonArray().get(1).getAsJsonObject().get("type").getAsString().equals("bottom"))slab=i;
        }
        require(honey>=0&&!ViaModernBlockRenderCatalog.blocksView(honey,origin,cover,true),"Honey cannot inherit a legacy solid-proxy blackout");
        require(stone>=0&&ViaModernBlockRenderCatalog.blocksView(stone,origin,outside,false),"Real full solid retains obstruction overlay");
        require(air>=0&&ViaModernBlockRenderCatalog.invisible(air),"Source air suppresses old proxy geometry");
        require(water>=0&&!ViaModernBlockRenderCatalog.invisible(water),"Source liquid keeps native liquid renderer despite INVISIBLE ordinary render shape");
        require(ViaModernBlockRenderCatalog.blocksView(-1,origin,cover,true)&&!ViaModernBlockRenderCatalog.blocksView(-1,origin,cover,false),"Untracked/legacy state keeps native predicate");
        require(slab>=0&&!ViaModernBlockRenderCatalog.blocksView(slab,origin,new AxisAlignedBB(-16.8,64.7,31.2,-16.2,64.9,31.8),true),"Camera above bottom slab has no blackout");
        require(ViaModernBlockRenderCatalog.blocksView(slab,origin,new AxisAlignedBB(-16.8,64.2,31.2,-16.2,64.3,31.8),false),"Camera intersecting slab union has overlay");
        System.out.println("PASS ViaModernOverlayCheck ("+assertions+" assertions; all 35,723 official predicates, honey/air/liquid/slab controls; production decisions without OpenGL)");
    }
    private static JsonElement read(Path p)throws Exception{try(Reader in=Files.newBufferedReader(p)){return new JsonParser().parse(in);}}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
