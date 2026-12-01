package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.MixinLayerArmorBaseVia;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Permission;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.entity.Entity;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.util.ResourceLocation;

/** Exercises actual Via wire stacks, the Forge armor hook, and bundled worn armor textures. */
public final class ViaModernArmorCheck {
    private static final String KEY = "VB|Protocol1_16To1_15_2|id";
    private static final String OUTER = "minecraft:textures/models/armor/netherite_layer_1.png";
    private static final String LEGGINGS = "minecraft:textures/models/armor/netherite_layer_2.png";
    private static int assertions;

    public static void main(String[] args) {
        int exit = 0;
        try { run(args); } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void run(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected repository root");
        Path root = Paths.get(args[0]);
        System.setSecurityManager(new SecurityManager() {
            public void checkPermission(Permission p) { }
            public void checkConnect(String h, int p) { throw new SecurityException("No sockets"); }
            public void checkListen(int p) { throw new SecurityException("No listeners"); }
            public void checkAccept(String h, int p) { throw new SecurityException("No accept"); }
        });
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true); registered.setBoolean(null, true);
        net.minecraft.block.Block.registerBlocks(); Item.registerItems();
        ViaClient.load(root.resolve("scratch/modern-armor-check").toFile(), "modern-armor-replay");
        require(ViaClient.ready(), "Actual Via initializes offline: " + ViaClient.problem());

        Item[] proxies = {Items.diamond_helmet, Items.diamond_chestplate, Items.diamond_leggings, Items.diamond_boots};
        String ordinary = "minecraft:textures/models/armor/diamond_layer_1.png";
        for (int i = 0; i < proxies.length; i++) {
            int sourceId = 642 + i, layer = sourceId == 644 ? 2 : 1;
            String expected = layer == 2 ? LEGGINGS : OUTER;
            ItemStack stack = stack(proxies[i], KEY, sourceId);
            NBTTagCompound before = (NBTTagCompound) stack.getTagCompound().copy();
            require(expected.equals(ViaModernArmorModels.texturePath(stack, layer, null, ordinary)), "Matching source/proxy selects correct layer " + sourceId);
            require(before.equals(stack.getTagCompound()), "Visual selection never changes wire NBT " + sourceId);
            stack.setItemDamage(17);
            require(expected.equals(ViaModernArmorModels.texturePath(stack, layer, null, ordinary)), "Damaged armor retains netherite layer " + sourceId);
            require(ViaModernArmorModels.texturePath(new ItemStack(proxies[i]), layer, null, ordinary) == ordinary, "Ordinary diamond armor remains diamond " + sourceId);
            require(ViaModernArmorModels.texturePath(stack, layer, "overlay", ordinary) == ordinary, "Unrequested overlay is preserved " + sourceId);
            require(ViaModernArmorModels.texturePath(stack, layer == 2 ? 1 : 2, null, ordinary) == ordinary, "Mismatched texture layer is not replaced " + sourceId);
            stack.stackSize = 0;
            require(ViaModernArmorModels.texturePath(stack, layer, null, ordinary) == ordinary, "Zero-count armor is not rendered " + sourceId);
            for (int wrong = 0; wrong < proxies.length; wrong++) if (wrong != i)
                require(ViaModernArmorModels.texturePath(stack(proxies[wrong], KEY, sourceId), layer, null, ordinary) == ordinary, "Another armor proxy cannot borrow source identity");
            require(ViaModernArmorModels.texturePath(stack(Items.iron_helmet, KEY, sourceId), layer, null, ordinary) == ordinary, "Non-diamond proxy is preserved");
            require(ViaModernArmorModels.texturePath(stack(proxies[i], "VB|Protocol1_16To1_15|id", sourceId), layer, null, ordinary) == ordinary, "A different protocol marker is not accepted");
            ItemStack wrongType = stack(proxies[i], KEY, sourceId);
            wrongType.getTagCompound().setString(KEY, Integer.toString(sourceId));
            require(ViaModernArmorModels.texturePath(wrongType, layer, null, ordinary) == ordinary, "String source marker is rejected");
            actualChain(sourceId, proxies[i], layer, expected);
        }
        require(ViaModernArmorModels.texturePath(null, 1, null, ordinary) == ordinary, "Null stack is unchanged");
        require(ViaModernArmorModels.texturePath(stack(Items.diamond_helmet, KEY, 641), 1, null, ordinary) == ordinary, "Adjacent source identity is unchanged");
        actualLatestChain(proxies);
        assertHook();
        assertResources(root);
        System.out.println("PASS ViaModernArmorCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static void actualChain(int id, Item proxy, int layer, String expected) throws Exception {
        List<ProtocolPathEntry> path = Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, ProtocolVersion.v1_16);
        require(path != null && !path.isEmpty(), "Actual 1.16-to-1.8 chain exists");
        com.viaversion.viaversion.api.minecraft.item.Item item = new DataItem(id, (byte) 1, (short) 0, null);
        for (int i = path.size() - 1; i >= 0; i--) if (path.get(i).protocol().getItemRewriter() != null)
            item = path.get(i).protocol().getItemRewriter().handleItemToClient(null, item);
        ByteBuf buffer = Unpooled.buffer();
        ItemStack stack;
        try { Types.ITEM1_8.write(buffer, item); stack = new PacketBuffer(buffer).readItemStackFromBuffer(); }
        finally { buffer.release(); }
        require(stack.getItem() == proxy, "Actual wire selects expected diamond proxy " + id);
        require(expected.equals(ViaModernArmorModels.texturePath(stack, layer, null, "diamond")), "Actual native wire selects netherite texture " + id);
        for (ProtocolPathEntry entry : path) if (entry.protocol().getItemRewriter() != null)
            item = entry.protocol().getItemRewriter().handleItemToServer(null, item);
        require(item.identifier() == id, "Armor appearance does not alter original source identity " + id);
    }

    private static void actualLatestChain(Item[] proxies) throws Exception {
        List<ProtocolPathEntry> path = Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, ProtocolVersion.v26_3);
        require(path != null && !path.isEmpty(), "Actual complete 26.3-to-1.8 chain exists");
        List<Protocol> protocols = new ArrayList<Protocol>();
        for (ProtocolPathEntry entry : path) {
            Via.getManager().getProtocolManager().completeMappingDataLoading(entry.protocol().getClass());
            protocols.add(entry.protocol());
        }
        EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl user = new UserConnectionImpl(channel, true);
        ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
        user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        user.getProtocolInfo().setClientState(State.PLAY);
        user.getProtocolInfo().setServerState(State.PLAY);
        pipeline.add(protocols);
        for (EntityTracker tracker : user.getEntityTrackers()) tracker.setInstaBuild(true);
        FullMappings mappings = path.get(path.size() - 1).protocol().getMappingData().getFullItemMappings();
        String[] slots = {"helmet", "chestplate", "leggings", "boots"};
        try {
            for (int i = 0; i < slots.length; i++) {
                int layer = i == 2 ? 2 : 1;
                String ordinary = "minecraft:textures/models/armor/diamond_layer_" + layer + ".png";
                String expected = layer == 2 ? LEGGINGS : OUTER;
                for (String material : new String[]{"diamond", "netherite"}) {
                    String name = material + "_" + slots[i];
                    int id = mappings.id("minecraft:" + name);
                    require(id >= 0, "Actual 26.3 registry contains " + name);
                    com.viaversion.viaversion.api.minecraft.item.Item item = new StructuredItem(id, 1);
                    for (int n = path.size() - 1; n >= 0; n--) if (path.get(n).protocol().getItemRewriter() != null)
                        item = path.get(n).protocol().getItemRewriter().handleItemToClient(user, item);
                    ByteBuf buffer = Unpooled.buffer();
                    ItemStack nativeStack;
                    try {
                        Types.ITEM1_8.write(buffer, item);
                        nativeStack = new PacketBuffer(buffer).readItemStackFromBuffer();
                        require(!buffer.isReadable(), "Actual 26.3 wire is fully consumed " + name);
                    } finally { buffer.release(); }
                    require(nativeStack != null && nativeStack.getItem() == proxies[i], "Actual 26.3 chain selects correct diamond proxy " + name);
                    NBTTagCompound before = nativeStack.hasTagCompound() ? (NBTTagCompound) nativeStack.getTagCompound().copy() : null;
                    if (material.equals("netherite")) {
                        require(before != null && before.hasKey(KEY, 3) && before.getInteger(KEY) == 642 + i,
                                "Actual 26.3 chain retains exact integer netherite marker " + name);
                        require(expected.equals(ViaModernArmorModels.texturePath(nativeStack, layer, null, ordinary)), "Actual 26.3 native armor selects netherite texture " + name);
                        nativeStack.setItemDamage(17);
                        require(expected.equals(ViaModernArmorModels.texturePath(nativeStack, layer, null, ordinary)), "Damaged 26.3 netherite armor retains texture " + name);
                    } else {
                        require(ViaModernArmorModels.texturePath(nativeStack, layer, null, ordinary) == ordinary, "Actual 26.3 diamond armor retains diamond texture " + name);
                    }
                    require(before == null ? !nativeStack.hasTagCompound() : before.equals(nativeStack.getTagCompound()), "Actual 26.3 visual selector preserves wire NBT " + name);
                    buffer = Unpooled.buffer();
                    try {
                        new PacketBuffer(buffer).writeItemStackToBuffer(nativeStack);
                        item = Types.ITEM1_8.read(buffer);
                        require(!buffer.isReadable(), "Reverse 26.3 fixture consumes complete native wire " + name);
                    } finally { buffer.release(); }
                    for (ProtocolPathEntry entry : path) if (entry.protocol().getItemRewriter() != null)
                        item = entry.protocol().getItemRewriter().handleItemToServer(user, item);
                    require(item.identifier() == id, "Native wire roundtrip restores 26.3 identity " + name);
                    System.out.println("26.3 armor " + name + " id=" + id + " sourceMarker=" + (before != null && before.hasKey(KEY, 3) ? before.getInteger(KEY) : "none") + " texture=" + ViaModernArmorModels.texturePath(nativeStack, layer, null, ordinary));
                }
            }
        } finally { channel.finish(); }
    }

    private static void assertHook() throws Exception {
        Method handler = MixinLayerArmorBaseVia.class.getDeclaredMethod("boop$modernArmorTexture", Entity.class, ItemStack.class, int.class, String.class, CallbackInfoReturnable.class);
        Inject annotation = handler.getAnnotation(Inject.class);
        require(annotation != null && annotation.cancellable() && !annotation.remap() && annotation.require() == 1, "Forge-added method uses a required, unmapped return hook");
        require(annotation.at().length == 1 && annotation.at()[0].value().equals("RETURN"), "Armor texture hook tolerates OptiFine's reflective Forge call");
        handler.setAccessible(true);
        ResourceLocation ordinary = new ResourceLocation("minecraft:textures/models/armor/diamond_layer_2.png");
        CallbackInfoReturnable<ResourceLocation> result = new CallbackInfoReturnable<ResourceLocation>("armor", true, ordinary);
        handler.invoke(new Layer(), null, stack(Items.diamond_leggings, KEY, 644), 2, null, result);
        require(LEGGINGS.equals(result.getReturnValue().toString()) && result.isCancelled(), "Actual compiled return handler selects netherite leggings");
        result = new CallbackInfoReturnable<ResourceLocation>("armor", true, ordinary);
        handler.invoke(new Layer(), null, new ItemStack(Items.diamond_leggings), 2, null, result);
        require(result.getReturnValue() == ordinary && !result.isCancelled(), "Ordinary armor retains the exact native/Forge resource");
        result = new CallbackInfoReturnable<ResourceLocation>("armor", true, ordinary);
        handler.invoke(new Layer(), null, stack(Items.diamond_leggings, KEY, 644), 2, "overlay", result);
        require(result.getReturnValue() == ordinary && !result.isCancelled(), "Overlay retains native/Forge resource");
        ClassNode target = readClass("net/minecraft/client/renderer/entity/layers/LayerArmorBase.class");
        int hookCalls = 0, armorResourceCalls = 0;
        for (Object value : target.methods) {
            MethodNode method = (MethodNode) value;
            for (AbstractInsnNode instruction : method.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("net/minecraftforge/client/ForgeHooksClient") && call.name.equals("getArmorTexture")) {
                    require(annotation.method()[0].equals(method.name + method.desc), "Hook's exact method selector matches actual Forge target");
                    hookCalls++;
                }
                if (method.name.equals("renderLayer") && call.name.equals("getArmorResource") && call.desc.startsWith("(Lnet/minecraft/entity/Entity;")) armorResourceCalls++;
            }
        }
        require(hookCalls == 1, "Exactly one Forge texture invocation is affected");
        require(armorResourceCalls == 2, "Native armor render path obtains both base/overlay textures from hooked Forge method");
    }

    private static void assertResources(Path root) throws Exception {
        String[] hashes = {"118ec4ea6f7adf31b962ef92cf851e4d569c37120eacd114e5282647139147d5", "745964d6b6ba6452eb38506cb6c8ad4147c8ed7f6b49f4569d247e4fd597e93f"};
        String[] diamondHashes = {"3831697bd3f65cd10cc7725e338c4456d3cd30e0f1d3c07394010ebaec8d09f0", "a2a435fbf364ed2399de22770fbad2ecd383faebc75df32e20e2826af0ca8c01"};
        for (int layer = 1; layer <= 2; layer++) {
            Path diamondPath = root.resolve("src/main/resources/assets/minecraft/textures/models/armor/diamond_layer_" + layer + ".png");
            BufferedImage diamond = ImageIO.read(diamondPath.toFile());
            require(diamond != null && diamond.getWidth() == 64 && diamond.getHeight() == 32, "Modern diamond armor texture uses legacy biped UV layout layer " + layer);
            require(diamondHashes[layer - 1].equals(sha256(Files.readAllBytes(diamondPath))), "Bundled diamond layer matches 26.3 official texture " + layer);
            try (InputStream stream = ViaModernArmorCheck.class.getClassLoader().getResourceAsStream("assets/minecraft/textures/models/armor/diamond_layer_" + layer + ".png")) {
                require(stream != null, "Modern diamond armor texture is available in classloader resources " + layer);
            }
            Path path = root.resolve("src/main/resources/assets/minecraft/textures/models/armor/netherite_layer_" + layer + ".png");
            BufferedImage image = ImageIO.read(path.toFile());
            require(image != null && image.getWidth() == 64 && image.getHeight() == 32, "Standard biped armor texture dimensions layer " + layer);
            StringBuilder sha = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))) sha.append(String.format("%02x", b & 255));
            require(hashes[layer - 1].equals(sha.toString()), "Bundled layer matches recorded Unfair reference asset " + layer);
            try (InputStream stream = ViaModernArmorCheck.class.getClassLoader().getResourceAsStream("assets/minecraft/textures/models/armor/netherite_layer_" + layer + ".png")) {
                require(stream != null, "Texture is available in classloader resources " + layer);
            }
        }
        String[] icons = {"helmet", "chestplate", "leggings", "boots"};
        String[] iconHashes = {"d95286bd20f5f444dd98d0e13cd8f5e89d6af458819537e3ff408d64153c5f0a", "930e7f139508543a66fa9335de1dcf1df910b27a325799f2a420fb0d1cc28359", "08ba1f85219d7fa96dca3cc7024ec5edea25d484d5874e712a6faa4fe15eb757", "8714f58c2a03425c38118646f6ecaf7a97a1b3b4b72d4ac8171f09249e6dd465"};
        for (int i = 0; i < icons.length; i++) {
            String resource = "assets/minecraft/textures/items/diamond_" + icons[i] + ".png";
            Path path = root.resolve("src/main/resources/" + resource);
            BufferedImage image = ImageIO.read(path.toFile());
            require(image != null && image.getWidth() == 16 && image.getHeight() == 16, "Modern diamond icon uses native 1.8 item path " + icons[i]);
            require(iconHashes[i].equals(sha256(Files.readAllBytes(path))), "Bundled diamond icon matches 26.3 official texture " + icons[i]);
            try (InputStream stream = ViaModernArmorCheck.class.getClassLoader().getResourceAsStream(resource)) {
                require(stream != null, "Modern diamond icon available in classloader resources " + icons[i]);
            }
        }
        String config = new String(Files.readAllBytes(root.resolve("src/main/resources/clickgui.mixins.json")), StandardCharsets.UTF_8);
        require(config.contains("client.MixinLayerArmorBaseVia"), "Actual Mixin config enables the worn armor hook");
    }

    private static String sha256(byte[] bytes) throws Exception {
        StringBuilder sha = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) sha.append(String.format("%02x", b & 255));
        return sha.toString();
    }

    private static ItemStack stack(Item item, String key, int id) {
        ItemStack stack = new ItemStack(item); NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(key, id); stack.setTagCompound(tag); return stack;
    }

    private static ClassNode readClass(String path) throws Exception {
        try (InputStream stream = ViaModernArmorCheck.class.getClassLoader().getResourceAsStream(path)) {
            if (stream == null) throw new AssertionError("Missing class: " + path);
            ClassNode node = new ClassNode(); new ClassReader(stream).accept(node, 0); return node;
        }
    }

    public static class Layer extends MixinLayerArmorBaseVia { }

    private static void require(boolean condition, String message) {
        assertions++; if (!condition) throw new AssertionError(message);
    }
}
