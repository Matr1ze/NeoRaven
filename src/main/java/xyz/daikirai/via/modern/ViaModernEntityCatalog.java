package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/** Shared geometry/texture catalog for both living and non-living modern entities. */
final class ViaModernEntityCatalog {
    private static JsonObject catalog;

    private ViaModernEntityCatalog() { }

    static JsonObject definition(String kind) throws IOException {
        if(catalog==null)catalog=json("modern-entities.json").getAsJsonObject("entities");
        return catalog.getAsJsonObject(kind);
    }

    /**
     * Entity renderers bind resources directly, so their location must include the
     * {@code textures/} directory present in the packaged assets. The catalog keeps
     * texture names relative to that directory for consistency with the exported data.
     */
    static ResourceLocation texture(String value) {
        ResourceLocation location=new ResourceLocation(value);
        String path=location.getResourcePath();
        if("boop".equals(location.getResourceDomain()) && path.startsWith("modern/entity/"))
            return new ResourceLocation(location.getResourceDomain(),"textures/"+path);
        return location;
    }

    private static JsonObject json(String path) throws IOException {
        try(InputStream in=ViaModernEntityCatalog.class.getResourceAsStream("/assets/boop/via/"+path)) {
            if(in==null)throw new IOException("Missing modern geometry "+path);
            return new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonObject();
        }
    }

    static final class Geometry extends ModelBase {
        final Part adult,baby;

        Geometry(JsonObject definition) throws IOException {
            adult=new Part("root",json("entity_models/"+definition.get("model").getAsString()));
            baby=definition.has("babyModel")?new Part("root",json("entity_models/"+definition.get("babyModel").getAsString())):null;
        }

        @Override public void render(Entity entity,float limb,float amount,float age,float yaw,float pitch,float scale) {
            GlStateManager.pushMatrix();
            try {
                if(isChild&&baby==null){GlStateManager.scale(.5F,.5F,.5F);GlStateManager.translate(0,24F*scale,0);}
                (isChild&&baby!=null?baby:adult).render(limb,amount,age,yaw,pitch,scale);
            } finally { GlStateManager.popMatrix(); }
        }
    }

    private static final class Part {
        final String name;
        final float[] pose=new float[9];
        final float[][] quads;
        final List<Part> children=new ArrayList<Part>();

        Part(String name,JsonObject data) {
            this.name=name;
            JsonArray p=data.getAsJsonArray("pose");for(int i=0;i<pose.length;i++)pose[i]=p.get(i).getAsFloat();
            JsonArray q=data.getAsJsonArray("quads");quads=new float[q.size()][];
            for(int i=0;i<quads.length;i++){JsonArray face=q.get(i).getAsJsonArray();quads[i]=new float[face.size()];for(int j=0;j<face.size();j++)quads[i][j]=face.get(j).getAsFloat();}
            for(Map.Entry<String,JsonElement> e:data.getAsJsonObject("children").entrySet())children.add(new Part(e.getKey(),e.getValue().getAsJsonObject()));
        }

        void render(float limb,float amount,float age,float yaw,float pitch,float scale) {
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(pose[0]*scale,pose[1]*scale,pose[2]*scale);
                float x=pose[3],y=pose[4],z=pose[5];
                if(name.equals("head")){x+=pitch*((float)Math.PI/180F);y+=yaw*((float)Math.PI/180F);}
                if(name.contains("leg")||name.equals("left_arm")||name.equals("right_arm")){
                    boolean opposite=name.contains("left_front")||name.contains("right_hind")||name.equals("right_leg")||name.equals("left_arm");
                    x+=(float)Math.cos(limb*.6662F+(opposite?(float)Math.PI:0F))*1.4F*amount;
                }
                GlStateManager.rotate(z*180F/(float)Math.PI,0,0,1);GlStateManager.rotate(y*180F/(float)Math.PI,0,1,0);GlStateManager.rotate(x*180F/(float)Math.PI,1,0,0);
                GlStateManager.scale(pose[6],pose[7],pose[8]);
                if(quads.length>0){
                    WorldRenderer buffer=Tessellator.getInstance().getWorldRenderer();buffer.begin(7,DefaultVertexFormats.POSITION_TEX_NORMAL);
                    for(float[] face:quads)for(int v=0;v<4;v++){int i=3+v*5;buffer.pos(face[i]*scale,face[i+1]*scale,face[i+2]*scale).tex(face[i+3],face[i+4]).normal(face[0],face[1],face[2]).endVertex();}
                    Tessellator.getInstance().draw();
                }
                for(Part child:children)child.render(limb,amount,age,yaw,pitch,scale);
            } finally { GlStateManager.popMatrix(); }
        }
    }
}
