package xyz.daikirai.via.modern;

import com.google.gson.*;
import com.google.common.collect.ImmutableList;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.*;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.model.*;
import net.minecraft.util.*;
import net.minecraftforge.client.model.*;
import org.apache.commons.lang3.tuple.Pair;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Actual Forge-generated weapon meshes vs vanilla 26.3 display poses, with no GL context. */
public final class ViaModernWeaponPoseCheck {
    private static int assertions,models,negative;
    public static void main(String[] args)throws Exception {
        Path repository=Paths.get(args[0]);
        Resources resources=new Resources(repository.resolve("src/main/resources"));
        Method display=replay().getDeclaredMethod("applyDisplay",ItemTransformVec3f.class,boolean.class,boolean.class,boolean.class);
        display.setAccessible(true);
        List<String> names=new ArrayList<String>();
        for(String suffix:new String[]{"","_standby","_pulling_0","_pulling_1","_pulling_2","_arrow","_firework"})names.add("crossbow"+suffix);
        for(String material:new String[]{"wooden","stone","copper","iron","golden","diamond","netherite"})names.add(material+"_spear_in_hand");
        try(ZipFile modern=new ZipFile(args[1])) {
            for(String name:names) {
                ModelResourceLocation location=new ModelResourceLocation("boop:modern/"+name,"inventory");
                ModelBlock parsed;
                try(Reader reader=new InputStreamReader(resources.getResource(new ResourceLocation("boop","models/item/modern/"+name+".json")).getInputStream(),StandardCharsets.UTF_8)) {
                    parsed=ModelBlock.deserialize(reader);
                }
                // This is Forge's real generated-item baker, not a fake model exposing raw display data.
                IModel layer=new ItemLayerModel(parsed);
                IBakedModel generated=layer.bake(new SimpleModelState(IPerspectiveAwareModel.MapWrapper.getTransforms(parsed.getAllTransforms())),DefaultVertexFormats.ITEM,texture->new Sprite());
                require(generated instanceof IPerspectiveAwareModel,"Forge generated bake exposes perspective: "+name);
                require(generated.getItemCameraTransforms()==ItemCameraTransforms.DEFAULT,"Reproduced generated DEFAULT display: "+name);
                IBakedModel wrapped=ViaModernWeaponModel.wrap(location,generated,resources);
                require(wrapped!=generated,"Generated weapon retains raw JSON display after bake: "+name);
                IBakedModel untinted=ViaUntintedItemModel.wrap(wrapped);
                require(untinted.getItemCameraTransforms()==wrapped.getItemCameraTransforms(),"Untinting preserves raw display: "+name);
                for(ItemCameraTransforms.TransformType type:ItemCameraTransforms.TransformType.values()) {
                    Pair<? extends IFlexibleBakedModel,Matrix4f> old=((IPerspectiveAwareModel)generated).handlePerspective(type);
                    Pair<? extends IFlexibleBakedModel,Matrix4f> actual=((IPerspectiveAwareModel)untinted).handlePerspective(type);
                    require(equal(old.getRight(),actual.getRight()),"Native GUI/ground perspective matrix preserved: "+name+"/"+type);
                    require(actual.getLeft().getGeneralQuads().size()==old.getLeft().getGeneralQuads().size(),"Native alternate mesh preserved: "+name+"/"+type);
                }
                boolean crossbow=name.startsWith("crossbow");
                JsonObject original=official(modern,crossbow?"crossbow":name);
                for(boolean third:new boolean[]{false,true})for(boolean left:new boolean[]{false,true}) {
                    ItemCameraTransforms.TransformType type=third?ItemCameraTransforms.TransformType.THIRD_PERSON:ItemCameraTransforms.TransformType.FIRST_PERSON;
                    ItemTransformVec3f raw=untinted.getItemCameraTransforms().getTransform(type);
                    MatrixProbe.matrix.identity();display.invoke(null,raw,left,crossbow,third);
                    // Compensated RenderItem.scale(.5) leaves the centered full-size modern mesh.
                    MatrixProbe.matrix.translate(-.5F,-.5F,-.5F);
                    org.joml.Matrix4f expected=officialMatrix(original,third,left);
                    float[] actual=MatrixProbe.matrix.get(new float[16]),want=expected.get(new float[16]);
                    for(int i=0;i<16;i++)require(Math.abs(actual[i]-want[i])<.0001F,"Official 26.3 hand pose: "+name+"/"+third+"/"+left+"/"+i+" actual="+actual[i]+" expected="+want[i]);
                    MatrixProbe.matrix.identity();display.invoke(null,ItemTransformVec3f.DEFAULT,left,crossbow,third);MatrixProbe.matrix.translate(-.5F,-.5F,-.5F);
                    if(!same(MatrixProbe.matrix,expected))negative++;
                }
                models++;
            }
        }
        IBakedModel ordinary=new ItemLayerModel(ImmutableList.of(new ResourceLocation("minecraft:items/apple"))).bake(TRSRTransformation.identity(),DefaultVertexFormats.ITEM,t->new Sprite());
        require(ViaModernWeaponModel.wrap(new ModelResourceLocation("boop:modern/apple","inventory"),ordinary,resources)==ordinary,"Ordinary items keep their original model");
        require(negative==models*4,"Old generated DEFAULT implementation fails every weapon hand pose");
        Class<?> replay=replay();
        Method light=replay.getDeclaredMethod("withFrontLighting",boolean.class,boolean.class,Runnable.class);
        light.setAccessible(true);
        MatrixProbe.lighting.clear();
        light.invoke(null,true,true,new Runnable(){public void run(){}});
        require(MatrixProbe.lighting.equals(Arrays.asList("off","on")),"Only front-lit spear draw disables and restores existing lighting");
        MatrixProbe.lighting.clear();
        light.invoke(null,true,false,new Runnable(){public void run(){}});
        require(MatrixProbe.lighting.equals(Collections.singletonList("off")),"Front-lit draw preserves a previously disabled state");
        MatrixProbe.lighting.clear();
        light.invoke(null,false,true,new Runnable(){public void run(){}});
        require(MatrixProbe.lighting.isEmpty(),"Non-spear weapon draw leaves directional lighting untouched");
        System.out.println("PASS ViaModernWeaponPoseCheck ("+assertions+" assertions; "+models+" actual Forge generated meshes; "+negative+" vanilla 26.3 display matrices; no OpenGL/server)");
    }
    private static JsonObject official(ZipFile archive,String name)throws IOException {
        String path="assets/minecraft/models/item/"+name+".json";
        JsonObject json;
        try(Reader reader=new InputStreamReader(archive.getInputStream(archive.getEntry(path)),StandardCharsets.UTF_8)){json=new JsonParser().parse(reader).getAsJsonObject();}
        if(json.has("display"))return json.getAsJsonObject("display");
        String parent=json.get("parent").getAsString();return official(archive,parent.substring(parent.lastIndexOf('/')+1));
    }
    private static org.joml.Matrix4f officialMatrix(JsonObject display,boolean third,boolean left) {
        JsonObject t=display.getAsJsonObject((third?"thirdperson_":"firstperson_")+(left?"lefthand":"righthand"));
        JsonArray p=t.getAsJsonArray("translation"),r=t.getAsJsonArray("rotation"),s=t.getAsJsonArray("scale");
        int side=left?-1:1;
        return new org.joml.Matrix4f().translation(side*p.get(0).getAsFloat()/16F,p.get(1).getAsFloat()/16F,p.get(2).getAsFloat()/16F)
                .rotateXYZ(rad(r.get(0).getAsFloat()),side*rad(r.get(1).getAsFloat()),side*rad(r.get(2).getAsFloat()))
                .scale(s.get(0).getAsFloat(),s.get(1).getAsFloat(),s.get(2).getAsFloat()).translate(-.5F,-.5F,-.5F);
    }
    private static float rad(float degrees){return(float)Math.toRadians(degrees);}
    private static boolean equal(Matrix4f a,Matrix4f b){if(a==null||b==null)return a==b;return a.epsilonEquals(b,.0001F);}
    private static boolean same(org.joml.Matrix4f a,org.joml.Matrix4f b){float[] x=a.get(new float[16]),y=b.get(new float[16]);for(int i=0;i<16;i++)if(Math.abs(x[i]-y[i])>.0001F)return false;return true;}
    private static void require(boolean pass,String label){assertions++;if(!pass)throw new AssertionError(label);}
    private static Class<?> replay()throws Exception {
        final String name="xyz.daikirai.via.modern.ViaModernWeaponRenderer";
        return new ClassLoader(ViaModernWeaponPoseCheck.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String n,boolean resolve)throws ClassNotFoundException {
                if(!n.equals(name))return super.loadClass(n,resolve);
                try(InputStream in=getParent().getResourceAsStream(n.replace('.','/')+".class")) {
                    ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);
                    for(Object value:node.methods)for(AbstractInsnNode instruction:((MethodNode)value).instructions.toArray())if(instruction instanceof MethodInsnNode) {
                        MethodInsnNode call=(MethodInsnNode)instruction;
                        if(call.owner.equals("net/minecraft/client/renderer/GlStateManager"))call.owner="xyz/daikirai/via/modern/ViaModernWeaponPoseCheck$MatrixProbe";
                    }
                    ClassWriter writer=new ClassWriter(0);node.accept(writer);byte[] code=writer.toByteArray();
                    return defineClass(n,code,0,code.length);
                }catch(IOException e){throw new ClassNotFoundException(n,e);}
            }
        }.loadClass(name);
    }
    public static class MatrixProbe {
        static org.joml.Matrix4f matrix=new org.joml.Matrix4f();
        static final List<String> lighting=new ArrayList<String>();
        public static void translate(float x,float y,float z){matrix.translate(x,y,z);}
        public static void rotate(float angle,float x,float y,float z){matrix.rotate(rad(angle),x,y,z);}
        public static void scale(float x,float y,float z){matrix.scale(x,y,z);}
        public static void disableLighting(){lighting.add("off");}
        public static void enableLighting(){lighting.add("on");}
    }
    private static final class Sprite extends TextureAtlasSprite {
        Sprite(){super("weapon-probe");setIconWidth(16);setIconHeight(16);int[] pixels=new int[256];Arrays.fill(pixels,0xFFFFFFFF);setFramesTextureData(Collections.singletonList(new int[][]{pixels}));initSprite(16,16,0,0,false);}
    }
    private static final class Resources implements IResourceManager {
        final Path root;Resources(Path root){this.root=root;}
        public Set<String> getResourceDomains(){return Collections.singleton("boop");}
        public IResource getResource(final ResourceLocation location)throws IOException {
            final Path path=root.resolve("assets").resolve(location.getResourceDomain()).resolve(location.getResourcePath());
            return new IResource(){
                public ResourceLocation getResourceLocation(){return location;}public InputStream getInputStream(){try{return Files.newInputStream(path);}catch(IOException e){throw new RuntimeException(e);}}
                public boolean hasMetadata(){return false;}public<T extends IMetadataSection>T getMetadata(String s){return null;}public String getResourcePackName(){return"test-pack";}
            };
        }
        public List<IResource> getAllResources(ResourceLocation location)throws IOException{return Collections.singletonList(getResource(location));}
    }
}
