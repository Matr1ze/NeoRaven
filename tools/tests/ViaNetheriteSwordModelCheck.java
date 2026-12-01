package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.MixinRenderItemModernVia;
import xyz.daikirai.mixin.via.client.MixinItemModelMesherVia;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.viaversion.viabackwards.protocol.v1_16to1_15_2.Protocol1_16To1_15_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Permission;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.client.resources.model.*;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sun.misc.Unsafe;

/** Offline identity/model wiring regression. Does not launch a client or open a socket. */
public final class ViaNetheriteSwordModelCheck implements Opcodes {
    private static int assertions;

    private ViaNetheriteSwordModelCheck() { }

    public static void main(String[] args) throws Exception {
        int exit = 0;
        try { run(args); } catch(Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void run(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected NeoRaven repository root");
        Path root = Paths.get(args[0]);
        System.setSecurityManager(new SecurityManager() {
            public void checkPermission(Permission p) { }
            public void checkConnect(String h,int p) { throw new SecurityException("No sockets"); }
            public void checkListen(int p) { throw new SecurityException("No listeners"); }
            public void checkAccept(String h,int p) { throw new SecurityException("No accept"); }
        });
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true); registered.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks(); net.minecraft.item.Item.registerItems();
        ViaClient.load(root.resolve("scratch/netherite-model-check").toFile(),"netherite-model-replay");
        require(ViaClient.ready(), "Actual Via initializes offline: " + ViaClient.problem());
        actualItemChain();

        ItemStack netherite = stack(Items.diamond_sword, 606, "VB|Protocol1_16To1_15_2|id");
        require(ViaModernItemModels.isNetheriteSword(netherite), "Exact Via 1.16 source id identifies the diamond-sword proxy as netherite");
        require(ViaModernItemModels.modelLocation(netherite) != null
                && ViaModernItemModels.modelLocation(netherite).toString().contains("netherite_sword"),
                "Exact proxy selects the netherite_sword baked model");

        require(!ViaModernItemModels.isNetheriteSword(new ItemStack(Items.diamond_sword)),
                "Unmarked local diamond sword keeps the native model");
        require(ViaModernItemModels.modelLocation(new ItemStack(Items.diamond_sword)) == null,
                "Unmarked native stack has no replacement model");
        require(!ViaModernItemModels.isNetheriteSword(stack(Items.diamond_sword, 605,
                        "VB|Protocol1_16To1_15_2|id")), "Adjacent modern source id is not mistaken for netherite sword");
        require(!ViaModernItemModels.isNetheriteSword(stack(Items.diamond_sword, 606,
                        "VB|Protocol1_16To1_15|id")), "Wrong Via protocol backup key is rejected");
        require(!ViaModernItemModels.isNetheriteSword(stack(Items.iron_sword, 606,
                        "VB|Protocol1_16To1_15_2|id")), "Same source marker on a non-proxy item is rejected");
        require(!ViaModernItemModels.isNetheriteSword(null), "Null stack remains native");

        assertRenderHooks();
        modelReplay(netherite);
        assertResources(root);
        assertNoPacketMutation();
        System.out.println("PASS ViaNetheriteSwordModelCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static ItemStack stack(net.minecraft.item.Item item, int sourceId, String key) {
        ItemStack stack = new ItemStack(item);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(key, sourceId);
        stack.setTagCompound(tag);
        return stack;
    }

    private static void assertRenderHooks() throws Exception {
        int redirects = 0;
        for (java.lang.reflect.Method method : MixinRenderItemModernVia.class.getDeclaredMethods()) {
            Redirect redirect = method.getAnnotation(Redirect.class);
            if (redirect != null) redirects++;
        }
        require(redirects == 0, "One shared mesher hook replaces fragile individual renderer redirects");

        ClassNode init = readClass("xyz/daikirai/via/modern/NeoRavenModernContent.class");
        MethodNode register = method(init, "register");
        boolean variant = false;
        for (AbstractInsnNode instruction : register.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("xyz/daikirai/via/modern/ViaModernItemModels")
                        && call.name.equals("registerModelVariants")) variant = true;
            }
        }
        require(variant, "PreInit registers the extra proxy model variants before the first model bake");
        String desc="(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/client/resources/model/IBakedModel;";
        String mesher="net/minecraft/client/renderer/ItemModelMesher";
        ClassNode forge=readClass("net/minecraftforge/client/ItemModelMesherForge.class");
        require(forge.superName.equals(mesher),"Actual Forge mesher extends hooked class");
        for(Object value:forge.methods) { MethodNode m=(MethodNode)value;
            require(!(m.name.equals("getItemModel") && m.desc.equals(desc)),"Forge inherits ItemStack overload"); }
        ClassNode renderer=readClass("net/minecraft/client/renderer/entity/RenderItem.class");
        for(String name:new String[]{"renderItem","renderItemModelForEntity","renderItemIntoGUI"})
            require(modelCalls(renderer,name,mesher,"getItemModel",desc)>=1,"Native "+name+" uses shared mesher");
        require(modelCalls(readClass("net/minecraft/client/renderer/entity/RenderEntityItem.class"),"doRender",mesher,"getItemModel",desc)==1,
                "Dropped items use shared mesher directly");
    }

    private static int modelCalls(ClassNode node,String method,String owner,String name,String desc) {
        int count=0; for(Object value:node.methods) {MethodNode m=(MethodNode)value;if(!m.name.equals(method))continue;
            for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof MethodInsnNode){MethodInsnNode c=(MethodInsnNode)i;
                if(c.owner.equals(owner)&&c.name.equals(name)&&c.desc.equals(desc))count++;}}
        return count;
    }

    private static void actualItemChain() throws Exception {
        Protocol1_16To1_15_2 p=Via.getManager().getProtocolManager().getProtocol(Protocol1_16To1_15_2.class);
        require(p.getMappingData().getMappedItem(606).jsonName().toLowerCase(Locale.ROOT).contains("netherite sword"),
                "606 is actual bundled Netherite Sword mapping");
        require(p.getItemRewriter().nbtTagName("id").equals("VB|Protocol1_16To1_15_2|id"),"Actual bundled rewriter identity key");
        List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v1_16);
        require(path!=null&&!path.isEmpty(),"Actual complete 1.16 to 1.8 item path");
        com.viaversion.viaversion.api.minecraft.item.Item item=new DataItem(606,(byte)1,(short)0,null);
        for(int i=path.size()-1;i>=0;i--)if(path.get(i).protocol().getItemRewriter()!=null)
            item=path.get(i).protocol().getItemRewriter().handleItemToClient(null,item);
        ByteBuf buffer=Unpooled.buffer();
        try {Types.ITEM1_8.write(buffer,item);ItemStack nativeStack=new PacketBuffer(buffer).readItemStackFromBuffer();
            require(nativeStack.getItem()==Items.diamond_sword,"Actual full chain yields native diamond proxy");
            require(ViaModernItemModels.isNetheriteSword(nativeStack),"Actual Via wire NBT selects netherite model");
        } finally {buffer.release();}
        for(ProtocolPathEntry entry:path)if(entry.protocol().getItemRewriter()!=null)item=entry.protocol().getItemRewriter().handleItemToServer(null,item);
        require(item.identifier()==606,"Actual unchanged Via chain round-trips original identity");
    }

    private static void modelReplay(ItemStack netherite) throws Exception {
        Field uf=Unsafe.class.getDeclaredField("theUnsafe");uf.setAccessible(true);
        FakeManager manager=(FakeManager)((Unsafe)uf.get(null)).allocateInstance(FakeManager.class);
        IBakedModel nativeModel=fakeModel(), modern=fakeModel(), missing=fakeModel();manager.model=modern;manager.missing=missing;
        NBTTagCompound original=(NBTTagCompound)netherite.getTagCompound().copy();
        require(ViaModernItemModels.selectModel(netherite,manager,nativeModel)==modern,"Loaded modern model selected");
        require(ViaModernItemModels.selectModel(new ItemStack(Items.diamond_sword),manager,nativeModel)==nativeModel,"Native diamond model retained");
        manager.model=missing;
        require(ViaModernItemModels.selectModel(netherite,manager,nativeModel)==nativeModel,"Missing modern model falls back to native");
        manager.model=null;
        require(ViaModernItemModels.selectModel(netherite,manager,nativeModel)==nativeModel,"Null modern model falls back");
        manager.model=modern;FakeMesher fixture=new FakeMesher();fixture.manager=manager;
        Method handler=MixinItemModelMesherVia.class.getDeclaredMethod("boop$modernSwordModel",ItemStack.class,CallbackInfoReturnable.class);handler.setAccessible(true);
        CallbackInfoReturnable<IBakedModel> callback=new CallbackInfoReturnable<IBakedModel>("getItemModel",true,nativeModel);
        handler.invoke(fixture,netherite,callback);
        require(callback.isCancelled()&&callback.getReturnValue()==modern,"Compiled hook returns modern visual");
        callback=new CallbackInfoReturnable<IBakedModel>("getItemModel",true,nativeModel);
        handler.invoke(fixture,new ItemStack(Items.diamond_sword),callback);
        require(!callback.isCancelled()&&callback.getReturnValue()==nativeModel,"Compiled hook leaves normal stacks unchanged");
        require(original.equals(netherite.getTagCompound()),"Model selection never mutates Via NBT");
        ViaModernItemModels.registerModelVariants();ModelBakery bakery=new ModelBakery(null,null,null);
        Method register=ModelBakery.class.getDeclaredMethod("registerVariantNames");register.setAccessible(true);register.invoke(bakery);
        Method variants=ModelBakery.class.getDeclaredMethod("getVariantNames",net.minecraft.item.Item.class);variants.setAccessible(true);
        List<?> names=(List<?>)variants.invoke(bakery,Items.diamond_sword);
        require(names.contains("diamond_sword")&&names.contains("netherite_sword"),"Actual Forge bakery retains both sword variants");
    }

    public static class FakeManager extends ModelManager {
        IBakedModel model,missing;public FakeManager(){super(null);}
        @Override public IBakedModel getModel(ModelResourceLocation key){return model;}
        @Override public IBakedModel getMissingModel(){return missing;}
    }
    public static class FakeMesher extends MixinItemModelMesherVia {
        ModelManager manager;@Override public ModelManager getModelManager(){return manager;}
    }
    private static IBakedModel fakeModel(){return (IBakedModel)Proxy.newProxyInstance(ViaNetheriteSwordModelCheck.class.getClassLoader(),new Class<?>[]{IBakedModel.class},(p,m,a)->null);}

    private static void assertResources(Path root) throws Exception {
        Path model = root.resolve("src/main/resources/assets/minecraft/models/item/netherite_sword.json");
        Path texture = root.resolve("src/main/resources/assets/minecraft/textures/items/netherite_sword.png");
        String json = new String(Files.readAllBytes(model), StandardCharsets.UTF_8);
        require(json.contains("builtin/generated") && json.contains("items/netherite_sword"),
                "Legacy item-model resource references the matching texture");
        require(ImageIO.read(texture.toFile()) != null, "Netherite sword texture is a readable PNG");
        JsonObject modern=new JsonParser().parse(json).getAsJsonObject();
        try(InputStream in=ViaNetheriteSwordModelCheck.class.getClassLoader().getResourceAsStream("assets/minecraft/models/item/diamond_sword.json")) {
            require(in!=null,"Native sword model resource exists");
            JsonObject nativeModel=new JsonParser().parse(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            require(modern.get("display").equals(nativeModel.get("display")),"Hand transforms exactly match native sword");
        }
        String config=new String(Files.readAllBytes(root.resolve("src/main/resources/clickgui.mixins.json")),StandardCharsets.UTF_8);
        require(config.contains("client.MixinItemModelMesherVia"),"Shared hook enabled in actual Mixin config");
    }

    private static void assertNoPacketMutation() throws Exception {
        ClassNode helper = readClass("xyz/daikirai/via/modern/ViaModernItemModels.class");
        for (Object value : helper.methods) {
            MethodNode method = (MethodNode) value;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                require(!call.owner.startsWith("net/minecraft/network/"),
                        "Model selector never constructs or mutates a network packet");
                require(!call.owner.equals("net/minecraft/client/renderer/ItemModelMesher")
                                || !call.name.equals("getItemModel"),
                        "Model selector cannot recurse into its injected method");
                require(!call.name.toLowerCase().contains("sendpacket"),
                        "Model selector never sends a packet");
                require(!call.owner.contains("GameRegistry")
                                && !call.name.toLowerCase().contains("registeritem"),
                        "Model selector never registers a new visible item");
            }
        }
    }

    private static ClassNode readClass(String name) throws Exception {
        try (InputStream stream = ViaNetheriteSwordModelCheck.class.getClassLoader().getResourceAsStream(name)) {
            if (stream == null) throw new AssertionError("Missing class resource " + name);
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, 0);
            return node;
        }
    }

    private static MethodNode method(ClassNode node, String name) {
        for (Object value : node.methods) {
            MethodNode method = (MethodNode) value;
            if (method.name.equals(name)) return method;
        }
        throw new AssertionError("Missing method " + name);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
