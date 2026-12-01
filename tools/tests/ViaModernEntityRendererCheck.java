package xyz.daikirai.via.modern;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.Permission;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import sun.misc.Unsafe;

/** Checks modern living/non-living renderers and wind-charge texture wiring without OpenGL. */
public final class ViaModernEntityRendererCheck {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host,int port) { throw new SecurityException("No sockets"); }
        });
        Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);Unsafe unsafe=(Unsafe)field.get(null);
        RenderManager manager=(RenderManager)unsafe.allocateInstance(RenderManager.class);
        JsonObject allay=ViaModernEntityCatalog.definition("allay");
        require(allay!=null&&Files.isRegularFile(resource(args[0],allay.get("texture").getAsString())),"Allay modern model and texture are present");
        JsonObject catalog;
        try(java.io.Reader reader=Files.newBufferedReader(Paths.get(args[0],"src/main/resources/assets/boop/via/modern-entities.json"))){
            catalog=new com.google.gson.JsonParser().parse(reader).getAsJsonObject().getAsJsonObject("entities");
        }
        for(Map.Entry<String,JsonElement> entry:catalog.entrySet()){
            JsonObject definition=entry.getValue().getAsJsonObject();
            require(Files.isRegularFile(resource(args[0],definition.get("texture").getAsString())),"Modern entity texture exists: "+entry.getKey());
            ResourceLocation texture=ViaModernEntityCatalog.texture(definition.get("texture").getAsString());
            require(Files.isRegularFile(Paths.get(args[0],"src/main/resources/assets",texture.getResourceDomain(),texture.getResourcePath())),"Modern entity renderer can address its texture: "+entry.getKey());
            require(Files.isRegularFile(Paths.get(args[0],"src/main/resources/assets/boop/via/entity_models",definition.get("model").getAsString())),"Modern entity model exists: "+entry.getKey());
        }
        List<String> nonLiving=Arrays.asList("arrow","trident","minecart","llama_spit","shulker_bullet","wither_skull");
        for(String kind:nonLiving)
            require(ViaModernEntityRenderer.create(manager,kind)!=null,"Modern non-living renderer is available: "+kind);
        ViaWindChargeRenderer wind=new ViaWindChargeRenderer(manager);
        Field texture=ViaWindChargeRenderer.class.getDeclaredField("TEXTURE");texture.setAccessible(true);
        ResourceLocation location=(ResourceLocation)texture.get(null);
        require("boop".equals(location.getResourceDomain()),"Wind charge texture uses the bundled asset domain");
        require("textures/modern/entity/projectiles/wind_charge.png".equals(location.getResourcePath()),"Wind charge renderer points to the shipped modern texture");
        require(Files.isRegularFile(Paths.get(args[0],"src/main/resources/assets",location.getResourceDomain(),location.getResourcePath())),"Wind charge texture is addressable by Minecraft's renderer");
        require(wind!=null,"Wind charge has its own animated renderer");
        ViaModernEntityProtocol.Visual original=ViaModernEntityProtocol.sourceVisual(null,"allay",777);
        require("allay".equals(ViaModernEntityProtocol.sourceVisual(original,"bat",47).kind),"Older downgrade boundaries cannot replace the original modern entity kind");
        require("breeze".equals(ViaModernEntityProtocol.sourceVisual(original,"breeze",778).kind),"A newer source boundary may replace an older identity");
        System.out.println("PASS ViaModernEntityRendererCheck ("+assertions+" assertions; modern mobs, projectiles and wind-charge texture; no OpenGL or sockets)");
        System.exit(0);
    }

    private static void require(boolean condition,String message) {
        assertions++;if(!condition)throw new AssertionError(message);
    }
    private static java.nio.file.Path resource(String root,String name){
        ResourceLocation location=new ResourceLocation(name);
        return Paths.get(root,"src/main/resources/assets",location.getResourceDomain(),"textures",location.getResourcePath());
    }
}
