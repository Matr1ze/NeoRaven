package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.*;

/** Real official-state admission data and exported mesh baking without GL or a server. */
public final class ViaModernRenderCatalogCheck {
    private static int assertions;
    public static void main(String[] args)throws Exception {
        Path resources=Paths.get(args[0],"src/main/resources/assets/boop/via");
        JsonArray identities=read(resources.resolve("blockstates-26.3.json")).getAsJsonArray();
        JsonObject catalog=read(resources.resolve("block-render-26.3.json")).getAsJsonObject();
        JsonArray rows=catalog.getAsJsonArray("states"),columns=catalog.getAsJsonArray("columns");
        Map<String,Integer> fields=new HashMap<String,Integer>();for(int i=0;i<columns.size();i++)fields.put(columns.get(i).getAsString(),i);
        require(rows.size()==identities.size()&&rows.size()==35723,"Exact current registry width");
        JsonObject layers=catalog.getAsJsonObject("layers");
        Map<String,Integer> first=new HashMap<String,Integer>();
        for(int id=0;id<rows.size();id++) {
            JsonArray identity=identities.get(id).getAsJsonArray(),row=rows.get(id).getAsJsonArray();String kind=identity.get(0).getAsString();
            if(!first.containsKey(kind))first.put(kind,id);
            boolean solid=row.get(fields.get("solidRender")).getAsBoolean();
            require(ViaModernBlockRenderCatalog.opaque(id,!solid)==solid,"Official opacity for source "+id);
            if(layers.has(kind)) {
                String value=layers.get(kind).getAsString();EnumWorldBlockLayer expected=value.equals("solid")?EnumWorldBlockLayer.SOLID:value.equals("translucent")?EnumWorldBlockLayer.TRANSLUCENT:EnumWorldBlockLayer.CUTOUT_MIPPED;
                require(ViaModernBlockRenderCatalog.renderLayer(id,null)==expected,"Official texture transparency class "+id);
            }
        }
        for(String kind:new String[]{"copper_block","waxed_copper_block","netherite_block","cherry_planks","copper_grate","white_wool_slab"})require(first.containsKey(kind),"Requested family exists "+kind);
        require(ViaModernBlockRenderCatalog.opaque(-1,true)&&!ViaModernBlockRenderCatalog.opaque(-1,false),"Absent source keeps native admission");
        int air=first.get("air"),stone=first.get("stone"),slab=first.get("oak_slab");
        for(EnumFacing face:EnumFacing.values()) {
            require(!ViaModernBlockRenderCatalog.visibleFace(stone,stone,face,true),"Solid neighbour fully covers boundary "+face);
            require(ViaModernBlockRenderCatalog.visibleFace(stone,air,face,false),"Source air cannot inherit a legacy opaque proxy "+face);
            require(!ViaModernBlockRenderCatalog.visibleFace(slab,stone,face,true),"Slab face is hidden by solid neighbour "+face);
        }
        require(!ViaModernBlockRenderCatalog.uncovered(new double[]{0,0,1,1},Arrays.asList(new double[]{0,0,.5,1},new double[]{.5,0,1,1})),"Two half rectangles exactly cover whole source face");
        require(ViaModernBlockRenderCatalog.uncovered(new double[]{0,0,1,1},Collections.singletonList(new double[]{0,0,.5,1})),"Partial neighbour must retain visible source area");
        if(args.length>1) {
            JsonArray fixtures=read(Paths.get(args[1])).getAsJsonArray();
            for(JsonElement value:fixtures) {
                JsonArray row=value.getAsJsonArray();int own=row.get(0).getAsInt(),other=row.get(1).getAsInt();EnumFacing side=EnumFacing.values()[row.get(2).getAsInt()];
                require(ViaModernBlockRenderCatalog.visibleFace(own,other,side,!row.get(3).getAsBoolean())==row.get(3).getAsBoolean(),"Official face oracle "+row);
            }
        }
        special(identities.size(),resources);
        System.out.println("PASS ViaModernRenderCatalogCheck ("+assertions+" assertions; official state opacity, material layers, occlusion and actual native special mesh baking; no GL or sockets)");
    }

    private static void special(int states,Path resources)throws Exception {
        JsonObject data=read(resources.resolve("modern-special-blocks.json")).getAsJsonObject();
        ViaModernTextureResolverCheck.Atlas atlas=new ViaModernTextureResolverCheck.Atlas();
        ViaModernSpecialBlockVisuals.stitch(atlas);
        IBakedModel[] models=new IBakedModel[states];int bound=ViaModernSpecialBlockVisuals.bake(atlas,models),expected=0;
        Set<IBakedModel> unique=Collections.newSetFromMap(new IdentityHashMap<IBakedModel,Boolean>());
        JsonArray bindings=data.getAsJsonArray("states");
        for(int id=0;id<states;id++) {
            boolean has=bindings.get(id).getAsInt()>=0;if(has)expected++;
            require((models[id]!=null)==has,"Special binding geometry exists "+id);
            require(ViaModernSpecialBlockVisuals.replacesNativeRenderer(id)==has,"Only exported meshes suppress native tile renderer "+id);
            if(has)unique.add(models[id]);
        }
        require(bound==expected&&bound>=648,"All exported special source states baked");
        for(IBakedModel model:unique) {
            require(!model.isBuiltInRenderer()&&!model.getGeneralQuads().isEmpty(),"Special mesh uses actual native baked geometry");
            for(BakedQuad quad:model.getGeneralQuads()) {
                int[] vertices=quad.getVertexData();require(vertices.length==28,"Native BLOCK vertex format");
                for(int vertex=0;vertex<4;vertex++) {
                    for(int axis=0;axis<3;axis++){float value=Float.intBitsToFloat(vertices[vertex*7+axis]);require(Float.isFinite(value)&&Math.abs(value)<5.0F,"Finite official local block geometry");}
                    for(int axis=4;axis<6;axis++){float value=Float.intBitsToFloat(vertices[vertex*7+axis]);require(Float.isFinite(value)&&value>=-.001F&&value<=1.001F,"Atlas-interpolated official UV");}
                }
            }
        }
    }
    private static JsonElement read(Path file)throws Exception{try(Reader in=Files.newBufferedReader(file,StandardCharsets.UTF_8)){return new JsonParser().parse(in);}}
    private static void require(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
}
