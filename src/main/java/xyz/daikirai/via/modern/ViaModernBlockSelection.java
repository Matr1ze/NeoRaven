package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import net.minecraft.util.*;
import net.minecraft.world.World;

/** Original block outline geometry, independent of the downgraded proxy's bounds. */
public final class ViaModernBlockSelection {
    private static final AxisAlignedBB[] EMPTY=new AxisAlignedBB[0];
    private static volatile Catalog catalog;
    private static final ThreadLocal<Ray> RAYS=new ThreadLocal<Ray>();
    private ViaModernBlockSelection() { }
    private static final class Ray {
        final World world;final Vec3 from,to;final Ray previous;BlockPos position;
        Ray(World world,Vec3 from,Vec3 to,Ray previous){this.world=world;this.from=from;this.to=to;this.previous=previous;}
    }
    public static void beginRay(World world,Vec3 from,Vec3 to){RAYS.set(new Ray(world,from,to,RAYS.get()));}
    public static void endRay(){Ray ray=RAYS.get();if(ray==null||ray.previous==null)RAYS.remove();else RAYS.set(ray.previous);}
    public static void rayPosition(BlockPos pos){Ray ray=RAYS.get();if(ray!=null)ray.position=pos;}
    public static BlockPos rayPosition(){Ray ray=RAYS.get();return ray==null?null:ray.position;}
    public static MovingObjectPosition clipRay(World world,AxisAlignedBB[] boxes,BlockPos pos,Vec3 from,Vec3 to){
        Ray ray=RAYS.get();return ray!=null&&ray.world==world?clip(boxes,pos,ray.from,ray.to):clip(boxes,pos,from,to);
    }
    private static final class Catalog {
        int[] states=new int[0];
        AxisAlignedBB[][] shapes=new AxisAlignedBB[0][];
        double[][] offsets=new double[0][];
        boolean[] fluids=new boolean[0];
    }
    private static Catalog catalog(){
        Catalog loaded=catalog;if(loaded!=null)return loaded;
        synchronized(ViaModernBlockSelection.class){
            if(catalog!=null)return catalog;
            loaded=new Catalog();
            try(InputStream in=ViaModernBlockSelection.class.getResourceAsStream("/assets/boop/via/collision-shapes-26.3.json");
                InputStream names=ViaModernBlockSelection.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")){
                JsonObject data=new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonObject();
                JsonArray ids=data.getAsJsonArray("outlineStates"),shapes=data.getAsJsonArray("outlineShapes"),offsets=data.getAsJsonArray("outlineOffsets");
                loaded.states=new int[ids.size()];loaded.shapes=new AxisAlignedBB[shapes.size()][];loaded.offsets=new double[ids.size()][2];loaded.fluids=new boolean[ids.size()];
                for(int id=0;id<ids.size();id++){
                    loaded.states[id]=ids.get(id).getAsInt();
                    if(offsets!=null){JsonArray o=offsets.get(id).getAsJsonArray();loaded.offsets[id][0]=o.get(0).getAsDouble();loaded.offsets[id][1]=o.get(1).getAsDouble();}
                }
                for(int i=0;i<shapes.size();i++){
                    JsonArray boxes=shapes.get(i).getAsJsonArray();AxisAlignedBB[] bounds=new AxisAlignedBB[boxes.size()];
                    for(int j=0;j<boxes.size();j++){JsonArray b=boxes.get(j).getAsJsonArray();bounds[j]=new AxisAlignedBB(b.get(0).getAsDouble(),b.get(1).getAsDouble(),b.get(2).getAsDouble(),b.get(3).getAsDouble(),b.get(4).getAsDouble(),b.get(5).getAsDouble());}
                    loaded.shapes[i]=bounds;
                }
                JsonArray registry=new JsonParser().parse(new InputStreamReader(names,"UTF-8")).getAsJsonArray();
                for(int i=0;i<registry.size()&&i<loaded.fluids.length;i++)if(!registry.get(i).isJsonNull()){
                    String name=registry.get(i).getAsJsonArray().get(0).getAsString();loaded.fluids[i]=name.equals("water")||name.equals("lava");
                }
            }catch(Exception failure){ViaClient.LOGGER.error("Modern outline catalog unavailable",failure);loaded=new Catalog();}
            catalog=loaded;return loaded;
        }
    }
    /** null preserves native handling, including the separate liquid-hit policy. */
    public static AxisAlignedBB[] boxes(World world,BlockPos pos){
        if(world==null||!world.isRemote||pos==null)return null;
        return boxes(ViaModernStairConnections.state(pos),pos);
    }
    static AxisAlignedBB[] boxes(int id,BlockPos pos){
        Catalog data=catalog();
        if(id<0||id>=data.states.length||data.fluids[id])return null;
        int shape=data.states[id];if(shape<0||shape>=data.shapes.length)return null;
        AxisAlignedBB[] local=data.shapes[shape];if(local.length==0)return EMPTY;
        double[] offset=ViaModernWorldCollision.offset(pos.getX(),pos.getZ(),(float)data.offsets[id][0],(float)data.offsets[id][1]);
        AxisAlignedBB[] result=new AxisAlignedBB[local.length];
        for(int i=0;i<result.length;i++)result[i]=local[i].offset(pos.getX()+offset[0],pos.getY()+offset[1],pos.getZ()+offset[2]);
        return result;
    }
    public static AxisAlignedBB bounds(AxisAlignedBB[] boxes){
        AxisAlignedBB result=null;for(AxisAlignedBB box:boxes)result=result==null?box:result.union(box);return result;
    }
    public static MovingObjectPosition clip(AxisAlignedBB[] boxes,BlockPos pos,Vec3 from,Vec3 to){
        double dx=to.xCoord-from.xCoord,dy=to.yCoord-from.yCoord,dz=to.zCoord-from.zCoord;
        if(dx*dx+dy*dy+dz*dz<1.0E-7D)return null;
        Vec3 biased=from.addVector(dx*.001D,dy*.001D,dz*.001D);
        for(AxisAlignedBB box:boxes)if(biased.xCoord>=box.minX&&biased.xCoord<box.maxX&&biased.yCoord>=box.minY&&biased.yCoord<box.maxY&&biased.zCoord>=box.minZ&&biased.zCoord<box.maxZ)
            return new MovingObjectPosition(biased,EnumFacing.getFacingFromVector((float)dx,(float)dy,(float)dz).getOpposite(),pos);
        double[] best={1D};EnumFacing face=null;
        for(AxisAlignedBB box:boxes){
            if(dx>1.0E-7D)face=plane(best,face,dx,dy,dz,box.minX,box.minY,box.maxY,box.minZ,box.maxZ,EnumFacing.WEST,from.xCoord,from.yCoord,from.zCoord);
            else if(dx< -1.0E-7D)face=plane(best,face,dx,dy,dz,box.maxX,box.minY,box.maxY,box.minZ,box.maxZ,EnumFacing.EAST,from.xCoord,from.yCoord,from.zCoord);
            if(dy>1.0E-7D)face=plane(best,face,dy,dz,dx,box.minY,box.minZ,box.maxZ,box.minX,box.maxX,EnumFacing.DOWN,from.yCoord,from.zCoord,from.xCoord);
            else if(dy< -1.0E-7D)face=plane(best,face,dy,dz,dx,box.maxY,box.minZ,box.maxZ,box.minX,box.maxX,EnumFacing.UP,from.yCoord,from.zCoord,from.xCoord);
            if(dz>1.0E-7D)face=plane(best,face,dz,dx,dy,box.minZ,box.minX,box.maxX,box.minY,box.maxY,EnumFacing.NORTH,from.zCoord,from.xCoord,from.yCoord);
            else if(dz< -1.0E-7D)face=plane(best,face,dz,dx,dy,box.maxZ,box.minX,box.maxX,box.minY,box.maxY,EnumFacing.SOUTH,from.zCoord,from.xCoord,from.yCoord);
        }
        return face==null?null:new MovingObjectPosition(from.addVector(best[0]*dx,best[0]*dy,best[0]*dz),face,pos);
    }
    private static EnumFacing plane(double[] best,EnumFacing old,double delta,double deltaA,double deltaB,double edge,double minA,double maxA,double minB,double maxB,EnumFacing face,double start,double startA,double startB){
        double t=(edge-start)/delta,a=startA+t*deltaA,b=startB+t*deltaB;
        if(t>0D&&t<best[0]&&a>minA-1.0E-7D&&a<maxA+1.0E-7D&&b>minB-1.0E-7D&&b<maxB+1.0E-7D){best[0]=t;return face;}return old;
    }
}
