package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockPos;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.IBlockAccess;

/** Render properties exported from the same official build as the source-state cache. */
public final class ViaModernBlockRenderCatalog {
    private static final State[] STATES;
    private static final byte[] VIEW_BLOCKING;
    private static final double[][][] SHAPES;
    private static final Map<Long,Integer> SKIPS;
    private static final Set<Integer> LEAVES;
    private static final ConcurrentHashMap<Long,Boolean> VISIBILITY=new ConcurrentHashMap<Long,Boolean>();
    private static final double EPSILON=1.0E-7D;

    static {
        State[] states=new State[0];
        byte[] viewBlocking=new byte[0];
        double[][][] shapes=new double[0][][];
        Map<Long,Integer> skips=new HashMap<Long,Integer>();Set<Integer> leaves=new HashSet<Integer>();
        try(InputStream in=ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/block-render-26.3.json")) {
            if(in==null)throw new IOException("Missing official block render catalog");
            JsonObject root=new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonObject();
            JsonArray columns=root.getAsJsonArray("columns"),rows=root.getAsJsonArray("states");
            JsonObject layers=root.has("layers")?root.getAsJsonObject("layers"):new JsonObject();
            JsonArray identities;
            try(InputStream source=ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
                if(source==null)throw new IOException("Missing source-state identities");
                identities=new JsonParser().parse(new InputStreamReader(source,"UTF-8")).getAsJsonArray();
            }
            try(InputStream source=ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/view-blocking-26.3.json")){
                if(source==null)throw new IOException("Missing official view-blocking predicates");
                JsonArray modes=new JsonParser().parse(new InputStreamReader(source,"UTF-8")).getAsJsonObject().getAsJsonArray("modes");
                viewBlocking=new byte[modes.size()];for(int i=0;i<modes.size();i++)viewBlocking[i]=modes.get(i).getAsByte();
            }
            Map<String,Integer> fields=new HashMap<String,Integer>();
            for(int i=0;i<columns.size();i++)fields.put(columns.get(i).getAsString(),i);
            states=new State[rows.size()];
            for(int i=0;i<rows.size();i++) {
                if(rows.get(i).isJsonNull())continue;
                JsonArray row=rows.get(i).getAsJsonArray();
                String name=i<identities.size()&&!identities.get(i).isJsonNull()?identities.get(i).getAsJsonArray().get(0).getAsString():"";
                EnumWorldBlockLayer pass=fields.containsKey("layer")?layer(row.get(fields.get("layer")).getAsString()):layers.has(name)?layer(layers.get(name).getAsString()):null;
                states[i]=new State("INVISIBLE".equals(row.get(fields.get("renderShape")).getAsString())&&!name.equals("water")&&!name.equals("lava")&&!name.equals("bubble_column"),row.get(fields.get("solidRender")).getAsBoolean(),
                        row.get(fields.get("canOcclude")).getAsBoolean(),
                        row.get(fields.get("occlusionShape")).getAsInt(),
                        pass,fields.containsKey("faceFullMask")?row.get(fields.get("faceFullMask")).getAsInt():row.get(fields.get("solidRender")).getAsBoolean()?63:0);
            }
            JsonArray unions=root.getAsJsonArray("occlusionShapes");
            shapes=new double[unions.size()][][];
            for(int i=0;i<unions.size();i++) {
                JsonArray boxes=unions.get(i).getAsJsonArray();
                shapes[i]=new double[boxes.size()][6];
                for(int j=0;j<boxes.size();j++)for(int k=0;k<6;k++)shapes[i][j][k]=boxes.get(j).getAsJsonArray().get(k).getAsDouble();
            }
            try(InputStream source=ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/block-face-skips-26.3.json")) {
                if(source==null)throw new IOException("Missing official face skip predicates");
                JsonObject predicates=new JsonParser().parse(new InputStreamReader(source,"UTF-8")).getAsJsonObject();
                for(JsonElement value:predicates.getAsJsonArray("pairs")) {
                    JsonArray pair=value.getAsJsonArray();skips.put(pairKey(pair.get(0).getAsInt(),pair.get(1).getAsInt()),pair.get(2).getAsInt());
                }
                for(JsonElement value:predicates.getAsJsonArray("leaves"))leaves.add(value.getAsInt());
            }
        } catch(Exception failure) {
            ViaClient.LOGGER.error("Modern block render metadata unavailable; keeping native admission",failure);
        }
        STATES=states;VIEW_BLOCKING=viewBlocking;SHAPES=shapes;SKIPS=Collections.unmodifiableMap(skips);LEAVES=Collections.unmodifiableSet(leaves);
    }

    private ViaModernBlockRenderCatalog() { }

    public static boolean invisible(int source){State state=state(source);return state!=null&&state.invisible;}

    /** The official default predicates plus the near-plane/occlusion-union branch for slabs and stairs. */
    public static boolean blocksView(int source,BlockPos pos,AxisAlignedBB nearPlane,boolean nativeValue){
        source=ViaModernStairConnections.resolve(source,pos);
        if(source<0||source>=VIEW_BLOCKING.length)return nativeValue;
        int mode=VIEW_BLOCKING[source];if(mode!=2)return mode==1;
        State state=state(source);if(state==null||state.shape<0||state.shape>=SHAPES.length||nearPlane==null)return nativeValue;
        for(double[] box:SHAPES[state.shape])if(new AxisAlignedBB(box[0]+pos.getX(),box[1]+pos.getY(),box[2]+pos.getZ(),box[3]+pos.getX(),box[4]+pos.getY(),box[5]+pos.getZ()).intersectsWith(nearPlane))return true;
        return false;
    }

    public static boolean opaque(int source,boolean nativeValue) {
        State state=state(source);return state==null?nativeValue:state.solid;
    }

    public static EnumWorldBlockLayer renderLayer(int source,EnumWorldBlockLayer nativeValue) {
        if(ViaModernSpecialBlockVisuals.replacesNativeRenderer(source))return EnumWorldBlockLayer.CUTOUT_MIPPED;
        State state=state(source);return state==null||state.layer==null?nativeValue:state.layer;
    }

    public static boolean shouldRenderFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        int source=ViaModernStairConnections.state(neighbour.offset(direction.getOpposite()));
        boolean nativeValue=block.shouldSideBeRendered(world,neighbour,direction);
        if(!ViaModernBlockVisuals.hasModel(source))return nativeValue;
        Minecraft client=Minecraft.getMinecraft();
        boolean fancyLeaves=client!=null&&client.gameSettings!=null&&client.gameSettings.fancyGraphics;
        return visibleFace(source,ViaModernStairConnections.state(neighbour),direction,nativeValue,fancyLeaves);
    }

    /** True when part of this boundary face is not covered by the neighbouring union. */
    static boolean visibleFace(int source,int neighbour,EnumFacing direction,boolean nativeValue) {
        return visibleFace(source,neighbour,direction,nativeValue,false);
    }

    private static boolean visibleFace(int source,int neighbour,EnumFacing direction,boolean nativeValue,boolean fancyLeaves) {
        State own=state(source),other=state(neighbour);
        if(own==null||other==null)return nativeValue;
        // The official fast path tests the canonical full-shape instance, not union area.
        // A partial shelf can have a geometrically full back face without that identity.
        if((other.fullFaces&(1<<direction.getOpposite().ordinal()))!=0)return false;
        Integer skip=SKIPS.get(pairKey(source,neighbour));
        if(skip!=null&&(skip&(1<<direction.ordinal()))!=0&&!(fancyLeaves&&LEAVES.contains(source)&&LEAVES.contains(neighbour)))return false;
        if(own.shape<0||own.shape>=SHAPES.length||other.shape<0||other.shape>=SHAPES.length)return nativeValue;
        long key=((long)own.shape<<35)|((long)other.shape<<3)|direction.ordinal();
        Boolean cached=VISIBILITY.get(key);if(cached!=null)return cached;
        boolean visible=visibleShapeFace(own.shape,other.shape,direction);
        // Limit an adversarially diverse chunk stream without tying the cache to world state.
        if(VISIBILITY.size()<65536)VISIBILITY.putIfAbsent(key,visible);
        return visible;
    }

    private static long pairKey(int source,int neighbour){return ((long)source<<32)|(neighbour&0xFFFFFFFFL);}

    private static boolean visibleShapeFace(int own,int other,EnumFacing direction) {
        List<double[]> second=face(SHAPES[other],direction.getOpposite());
        if(second.isEmpty())return true;
        List<double[]> first=face(SHAPES[own],direction);
        if(first.isEmpty())return true;
        for(double[] rectangle:first)if(uncovered(rectangle,second))return true;
        return false;
    }

    private static State state(int id){return id<0||id>=STATES.length?null:STATES[id];}

    private static EnumWorldBlockLayer layer(String value) {
        if("translucent".equalsIgnoreCase(value))return EnumWorldBlockLayer.TRANSLUCENT;
        // 26.3 has one cutout material class; 1.8's mipmapped pass is the compatible atlas path.
        if("cutout".equalsIgnoreCase(value)||"cutout_mipped".equalsIgnoreCase(value))return EnumWorldBlockLayer.CUTOUT_MIPPED;
        if("solid".equalsIgnoreCase(value))return EnumWorldBlockLayer.SOLID;
        return null;
    }

    private static List<double[]> face(double[][] boxes,EnumFacing direction) {
        int axis=direction.getAxis()==EnumFacing.Axis.X?0:direction.getAxis()==EnumFacing.Axis.Y?1:2;
        int a=(axis+1)%3,b=(axis+2)%3;
        boolean positive=direction.getAxisDirection()==EnumFacing.AxisDirection.POSITIVE;
        List<double[]> result=new ArrayList<double[]>();
        for(double[] box:boxes) {
            if(positive?box[axis+3]<1.0D-EPSILON||box[axis]>1.0D-EPSILON:box[axis]>EPSILON||box[axis+3]<EPSILON)continue;
            result.add(new double[]{Math.max(0.0D,box[a]),Math.max(0.0D,box[b]),Math.min(1.0D,box[a+3]),Math.min(1.0D,box[b+3])});
        }
        return result;
    }

    /** Subtract rectangles exactly, retaining pieces until the entire face has been covered. */
    static boolean uncovered(double[] rectangle,List<double[]> cover) {
        List<double[]> remaining=new ArrayList<double[]>();remaining.add(rectangle);
        for(double[] mask:cover) {
            List<double[]> next=new ArrayList<double[]>();
            for(double[] r:remaining) {
                double x0=Math.max(r[0],mask[0]),y0=Math.max(r[1],mask[1]);
                double x1=Math.min(r[2],mask[2]),y1=Math.min(r[3],mask[3]);
                if(x0>=x1-EPSILON||y0>=y1-EPSILON){next.add(r);continue;}
                add(next,r[0],r[1],x0,r[3]);add(next,x1,r[1],r[2],r[3]);
                add(next,x0,r[1],x1,y0);add(next,x0,y1,x1,r[3]);
            }
            if(next.isEmpty())return false;
            remaining=next;
        }
        return !remaining.isEmpty();
    }

    private static void add(List<double[]> target,double x0,double y0,double x1,double y1) {
        if(x1>x0+EPSILON&&y1>y0+EPSILON)target.add(new double[]{x0,y0,x1,y1});
    }

    private static final class State {
        final boolean invisible,solid,occludes;final int shape,fullFaces;final EnumWorldBlockLayer layer;
        State(boolean invisible,boolean solid,boolean occludes,int shape,EnumWorldBlockLayer layer,int fullFaces){this.invisible=invisible;this.solid=solid;this.occludes=occludes;this.shape=shape;this.layer=layer;this.fullFaces=fullFaces;}
    }
}
