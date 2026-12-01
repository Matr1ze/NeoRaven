package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

/** Exact 26.3 state shapes and material factors; unknown block-entity shapes retain native handling. */
public final class ViaModernWorldCollision {
    private ViaModernWorldCollision() { }

    private static final class Data {
        int[] shape=new int[0];
        float[][] factors=new float[0][];
        String[] names=new String[0];
        JsonArray[] dynamic=new JsonArray[0];
        double[][][] shapes=new double[0][][];
        double[][] scaffoldStable,scaffoldBottom,powderFalling;
    }
    private static final class Holder { static final Data DATA=load(); }
    private static Data load() {
        Data data=new Data();
        try(InputStream in=ViaModernWorldCollision.class.getResourceAsStream("/assets/boop/via/collision-shapes-26.3.json")) {
            if(in==null)throw new IOException("Missing official modern collision catalog");
            JsonObject root=new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonObject();
            JsonArray states=root.getAsJsonArray("states"),shapes=root.getAsJsonArray("shapes");
            data.shape=new int[states.size()];data.factors=new float[states.size()][];data.names=new String[states.size()];data.dynamic=new JsonArray[states.size()];
            Arrays.fill(data.shape,-1);data.shapes=new double[shapes.size()][][];
            for(int i=0;i<shapes.size();i++)data.shapes[i]=boxes(shapes.get(i).getAsJsonArray());
            for(int i=0;i<states.size();i++)if(!states.get(i).isJsonNull()){
                JsonArray row=states.get(i).getAsJsonArray();data.shape[i]=row.get(0).getAsInt();
                data.factors[i]=new float[]{row.get(1).getAsFloat(),row.get(2).getAsFloat(),row.get(3).getAsFloat(),row.get(4).getAsFloat(),row.get(6).getAsFloat(),row.get(7).getAsFloat()};
                data.names[i]=row.get(5).getAsString().intern();
            }
            for(Map.Entry<String,JsonElement> e:root.getAsJsonObject("dynamic").entrySet())data.dynamic[Integer.parseInt(e.getKey())]=e.getValue().getAsJsonArray();
            JsonObject context=root.getAsJsonObject("contextShapes");
            data.scaffoldStable=boxes(context.getAsJsonArray("SHAPE_STABLE"));data.scaffoldBottom=boxes(context.getAsJsonArray("SHAPE_UNSTABLE_BOTTOM"));data.powderFalling=boxes(context.getAsJsonArray("POWDER_FALLING"));
        }catch(Exception failure){ViaClient.LOGGER.error("Official modern collision catalog failed to load; retaining native shapes",failure);return new Data();}
        return data;
    }
    private static double[][] boxes(JsonArray rows){double[][] out=new double[rows.size()][6];for(int i=0;i<out.length;i++)for(int j=0;j<6;j++)out[i][j]=rows.get(i).getAsJsonArray().get(j).getAsDouble();return out;}

    public static boolean active(World world) {
        if(world==null||!world.isRemote)return false;Minecraft client=Minecraft.getMinecraft();
        return client!=null&&client.theWorld==world&&ViaClient.usesModernTerrainPhysics();
    }
    public static String stateName(int source){Data d=Holder.DATA;return source>=0&&source<d.names.length?d.names[source]:null;}
    public static float factor(int source,int parameter,float fallback){Data d=Holder.DATA;return source>=0&&source<d.factors.length&&d.factors[source]!=null?d.factors[source][parameter]:fallback;}
    public static float factor(World world,BlockPos pos,int parameter,float fallback){return active(world)?factor(ViaModernWorldProtocol.state(pos),parameter,fallback):fallback;}

    /** Entity.restituteMovementAfterCollisions uses the source block's float restitution. */
    public static double landingVelocity(int source,double velocityY,double resolvedY,boolean onGround,boolean suppressBounce){
        if(!onGround||suppressBounce)return 0.0D;
        return ViaModernTerrainPhysics.slimeBounce(velocityY,resolvedY)*(double)factor(source,4,0.0F);
    }

    /** Called at native block-query callsites, leaving entity collision and world-border handling intact. */
    public static boolean append(World world,BlockPos pos,IBlockState nativeState,AxisAlignedBB query,List<AxisAlignedBB> result,Entity entity) {
        if(!active(world)||!world.getWorldBorder().contains(pos))return false;
        return append(ViaModernStairConnections.state(pos),pos,query,result,entity);
    }
    static boolean append(int source,BlockPos pos,AxisAlignedBB query,List<AxisAlignedBB> result,Entity entity) {
        Data d=Holder.DATA;if(source<0||source>=d.shape.length)return false;
        double[][] local=null;double[] shift={0,0,0};
        if(d.shape[source]>=0){local=d.shapes[d.shape[source]];float max=d.factors[source][3];if(max>0)shift=offset(pos.getX(),pos.getZ(),max,0);}
        else if(d.dynamic[source]!=null){
            JsonArray descriptor=d.dynamic[source];String name=descriptor.get(0).getAsString();
            if(name.equals("scaffolding")){
                JsonObject props=descriptor.get(1).getAsJsonObject();
                if(entity==null||above(entity,pos,1)&&!entity.isSneaking())local=d.scaffoldStable;
                else if(props.get("distance").getAsInt()!=0&&props.get("bottom").getAsBoolean()&&above(entity,pos,0))local=d.scaffoldBottom;
                else local=EMPTY;
            }else if(name.equals("powder_snow")){
                if(entity!=null&&entity.fallDistance>2.5F)local=d.powderFalling;
                else if(entity instanceof EntityFallingBlock||walksOnPowder(entity)&&above(entity,pos,1)&&!entity.isSneaking())local=CUBE;
                else local=EMPTY;
            }
        }
        if(local==null)return false;
        append(local,pos,shift,query,result);return true;
    }
    static void append(double[][] local,BlockPos pos,double[] shift,AxisAlignedBB query,List<AxisAlignedBB> result){
        for(double[] b:local){AxisAlignedBB box=new AxisAlignedBB(pos.getX()+b[0]+shift[0],pos.getY()+b[1]+shift[1],pos.getZ()+b[2]+shift[2],pos.getX()+b[3]+shift[0],pos.getY()+b[4]+shift[1],pos.getZ()+b[5]+shift[2]);if(box.intersectsWith(query))result.add(box);}
    }
    private static boolean above(Entity entity,BlockPos pos,double height){return entity.getEntityBoundingBox().minY>pos.getY()+height-1.0E-5D;}
    private static boolean walksOnPowder(Entity entity){if(!(entity instanceof EntityLivingBase))return false;ItemStack boots=((EntityLivingBase)entity).getEquipmentInSlot(1);return boots!=null&&boots.getItem()==Items.leather_boots;}
    private static final double[][] EMPTY=new double[0][],CUBE={{0,0,0,1,1,1}};

    /** Exact float-division and signed-overflow ordering in 26.3 BlockBehaviour.Properties/Mth.getSeed. */
    public static double[] offset(int x,int z,float maxHorizontal,float maxVertical){
        long seed=(long)(x*3129871)^(long)z*116129781L;seed=seed*seed*42317861L+seed*11L;seed>>=16;
        double dx=((double)((float)(seed&15L)/15.0F)-.5D)*.5D;
        double dz=((double)((float)((seed>>8)&15L)/15.0F)-.5D)*.5D;
        double dy=maxVertical==0?0:((double)((float)((seed>>4)&15L)/15.0F)-1.0D)*(double)maxVertical;
        return new double[]{Math.max(-(double)maxHorizontal,Math.min((double)maxHorizontal,dx)),dy,Math.max(-(double)maxHorizontal,Math.min((double)maxHorizontal,dz))};
    }
}
