package xyz.daikirai.via.modern;

import com.mojang.authlib.GameProfile;
import net.minecraft.block.Block;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.*;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.*;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.*;

/** Executes real native controller methods with compiled compatibility handlers and explicit headless selectors. */
public final class ViaCosmeticSwordCheck {
    private static int assertions;
    private static Object session = new Object();
    private static boolean enabled;
    private static final String CONTROLLER = "net/minecraft/client/multiplayer/PlayerControllerMP";
    private static final String SWORD_MIXIN = "xyz/daikirai/mixin/via/client/MixinPlayerControllerMPSwordVia";
    private static final String PLAYER_MIXIN = "xyz/daikirai/mixin/via/client/MixinEntityPlayerSPSwordVia";
    private static final String SELECTOR = "xyz/daikirai/via/modern/ViaCosmeticSwordCheck$Selector";
    private ViaCosmeticSwordCheck() { }

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets in sword replay"); }
            @Override public void checkListen(int port) { throw new SecurityException("No listeners in sword replay"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("No accept in sword replay"); }
        });
        stateIdentityChecks();
        nativeTargets();
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered"); registered.setAccessible(true); registered.setBoolean(null, true); Block.registerBlocks();
        controllerReplay();
        movementReplay();
        System.out.println("PASS ViaCosmeticSwordCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static void stateIdentityChecks() {
        ViaCosmeticSwordUseState state = new ViaCosmeticSwordUseState();
        Object player = new Object(), stack = new Object(), connection = new Object();
        require(!state.active(player, stack, connection), "No synthetic state before an omitted air-use");
        state.begin(player, stack, connection);
        require(state.active(player, stack, connection), "Exact identity triplet matches");
        require(!state.active(new Object(), stack, connection), "Respawn does not inherit cosmetic use");
        require(!state.active(player, new Object(), connection), "New slot/use stack does not inherit cosmetic use");
        require(!state.active(player, stack, new Object()), "New session does not inherit cosmetic use");
        require(!state.finish(player, new Object(), connection), "Unrelated release must remain native");
        require(!state.active(player, stack, connection), "A failed finish clears stale state");
        state.begin(player, stack, connection);
        require(state.finish(player, stack, connection), "Matching release consumed exactly once");
        require(!state.finish(player, stack, connection), "Repeated release is not hidden");
        state.begin(player, stack, connection); state.clear();
        require(!state.active(player, stack, connection), "Beginning a real use clears cosmetic history");
        for (Object[] triple : new Object[][] {{null,stack,connection},{player,null,connection},{player,stack,null}}) {
            state.begin(triple[0], triple[1], triple[2]); require(!state.active(triple[0], triple[1], triple[2]), "Null identity cannot arm cosmetic use");
        }
    }

    private static void nativeTargets() throws Exception {
        ClassNode controller = read(CONTROLLER);
        MethodNode use = method(controller, "sendUseItem", "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;)Z");
        MethodNode stop = method(controller, "onStoppedUsingItem", "(Lnet/minecraft/entity/player/EntityPlayer;)V");
        require(calls(use, "addToSendQueue") == 1 && calls(stop, "addToSendQueue") == 1, "Controller targets have exactly one own queue call");
        require(calls(use, "syncCurrentPlayItem") == 1 && calls(stop, "syncCurrentPlayItem") == 1, "Native held-slot sync remains before both queue calls");
        require(calls(use, "useItemRightClick") == 1 && calls(stop, "stopUsingItem") == 1, "Native local start/stop remain after both queue calls");
        MethodNode update = method(read("net/minecraft/client/entity/EntityPlayerSP"), "onLivingUpdate", "()V");
        int strafeReads = 0, originalScale = 0, parent = 0;
        for (AbstractInsnNode i : update.instructions.toArray()) {
            if (i instanceof FieldInsnNode && i.getOpcode() == Opcodes.GETFIELD && ((FieldInsnNode)i).owner.equals("net/minecraft/util/MovementInput") && ((FieldInsnNode)i).name.equals("moveStrafe")) strafeReads++;
            if (i instanceof LdcInsnNode && Float.valueOf(.2F).equals(((LdcInsnNode)i).cst)) originalScale++;
            if (i instanceof MethodInsnNode && ((MethodInsnNode)i).owner.equals("net/minecraft/client/entity/AbstractClientPlayer") && ((MethodInsnNode)i).name.equals("onLivingUpdate")) parent++;
        }
        require(strafeReads == 1 && originalScale == 2 && parent == 1, "Movement targets precisely match the original item slowdown and parent call");
        ClassNode movement = read(PLAYER_MIXIN);
        String annotations = flatten(method(movement, "boop$walkBeforeTravel", "(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V").visibleAnnotations);
        require(annotations.contains("order, 2000") && annotations.contains("require, 1"), "Restoration explicitly runs after ordinary input listeners");
        require(flatten(movement.invisibleAnnotations).contains("priority, 500") || flatten(movement.visibleAnnotations).contains("priority, 500"), "Cosmetic movement Mixin has lower priority than existing 9999 input events");
    }

    private static void controllerReplay() throws Exception {
        String generated = "xyz/daikirai/via/modern/SwordControllerReplay";
        ClassNode node = fresh(generated, "java/lang/Object");
        node.interfaces.add("xyz/daikirai/via/modern/ViaCosmeticSwordController");
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "currentGameType", "Lnet/minecraft/world/WorldSettings$GameType;", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "netClientHandler", "Lnet/minecraft/client/network/NetHandlerPlayClient;", null, null));
        ClassNode mixin = read(SWORD_MIXIN);
        merge(node, mixin, SWORD_MIXIN, generated, false);
        ClassNode nativeClass = read(CONTROLLER);
        MethodNode use = copy(method(nativeClass, "sendUseItem", "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;)Z"));
        MethodNode stop = copy(method(nativeClass, "onStoppedUsingItem", "(Lnet/minecraft/entity/player/EntityPlayer;)V"));
        for (MethodNode target : new MethodNode[] {use, stop}) {
            remap(target, CONTROLLER, generated);
            for (AbstractInsnNode i : target.instructions.toArray()) if (i instanceof MethodInsnNode && ((MethodInsnNode)i).name.equals("addToSendQueue")) {
                InsnList replacement = new InsnList(); replacement.add(new VarInsnNode(Opcodes.ASTORE, 31)); replacement.add(new VarInsnNode(Opcodes.ASTORE, 30)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 0)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 30)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 31)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 1));
                String desc;
                if (target == use) { replacement.add(new VarInsnNode(Opcodes.ALOAD, 2)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 3)); desc = "(Lnet/minecraft/client/network/NetHandlerPlayClient;Lnet/minecraft/network/Packet;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;)V"; }
                else desc = "(Lnet/minecraft/client/network/NetHandlerPlayClient;Lnet/minecraft/network/Packet;Lnet/minecraft/entity/player/EntityPlayer;)V";
                replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, generated, target == use ? "boop$swordAirUse" : "boop$swordRelease", desc, false)); target.instructions.insertBefore(i, replacement); target.instructions.remove(i);
            }
            node.methods.add(target);
        }
        MethodNode sync = new MethodNode(Opcodes.ACC_PUBLIC, "syncCurrentPlayItem", "()V", null, null); sync.instructions.add(new InsnNode(Opcodes.RETURN)); node.methods.add(sync);
        Class<?> type = define(node);
        Object controller = unsafe().allocateInstance(type);
        set(type, controller, "boop$cosmeticSword", new ViaCosmeticSwordUseState());
        set(type, controller, "currentGameType", WorldSettings.GameType.SURVIVAL);
        Handler handler = (Handler) unsafe().allocateInstance(Handler.class); handler.packets = new ArrayList<Packet<?>>(); set(type, controller, "netClientHandler", handler);
        Player player = (Player) unsafe().allocateInstance(Player.class); player.inventory = new InventoryPlayer(player); player.capabilities = new PlayerCapabilities();
        Method start = type.getMethod("sendUseItem", EntityPlayer.class, World.class, ItemStack.class);
        Method release = type.getMethod("onStoppedUsingItem", EntityPlayer.class);
        ItemStack sword = new ItemStack(new ItemSword(Item.ToolMaterial.IRON));
        for (boolean compatible : new boolean[] {false, true}) {
            enabled = compatible; player.inventory.mainInventory[0] = sword; player.inventory.currentItem = 0; player.use = null; handler.packets.clear();
            start.invoke(controller, player, null, sword);
            require(player.getItemInUse() == sword && player.useTicks == 72000, "Native ItemSword still starts the real local blocking pose");
            require(handler.packets.size() == (compatible ? 0 : 1), "Only eligible legacy sword air-use is omitted");
            require(((ViaCosmeticSwordController)controller).boop$isCosmeticSwordUse(player) == compatible, "Movement state exists only after an actually omitted air-use");
            release.invoke(controller, player);
            require(player.use == null && player.stops > 0, "Native local stop still runs after redirect");
            require(handler.packets.size() == (compatible ? 0 : 2), "Only matching cosmetic release is omitted");
            release.invoke(controller, player);
            require(handler.packets.get(handler.packets.size() - 1) instanceof C07PacketPlayerDigging, "Unpaired repeated release is not swallowed");
        }
        enabled = true;
        for (Item item : new Item[] {new ItemBow(), new ItemFood(4, .3F, false), new Item()}) {
            ItemStack real = new ItemStack(item); player.inventory.mainInventory[0] = real; player.use = null; handler.packets.clear(); start.invoke(controller, player, null, real);
            require(handler.packets.size() == 1 && handler.packets.get(0) instanceof C08PacketPlayerBlockPlacement, "Food/bow/non-sword air-use retained");
            player.use = real; release.invoke(controller, player);
            require(handler.packets.size() == 2 && handler.packets.get(1) instanceof C07PacketPlayerDigging, "Food/bow/non-sword release retained");
        }
        player.inventory.mainInventory[0] = sword; player.use = null; handler.packets.clear(); start.invoke(controller, player, null, sword);
        Object oldSession = session; session = new Object(); release.invoke(controller, player);
        require(handler.packets.size() == 1, "A new connection cannot inherit cancellation of the old release"); session = oldSession;
        player.inventory.mainInventory[0] = sword; player.use = null; handler.packets.clear(); start.invoke(controller, player, null, sword);
        player.use = new ItemStack(new ItemBow()); release.invoke(controller, player);
        require(handler.packets.size() == 1, "A different active use does not inherit sword release cancellation");
        Method direct = type.getMethod("boop$swordAirUse", NetHandlerPlayClient.class, Packet.class, EntityPlayer.class, World.class, ItemStack.class);
        player.inventory.mainInventory[0] = sword;
        for (Packet<?> packet : new Packet<?>[] {
                new C08PacketPlayerBlockPlacement(new BlockPos(1, 64, 1), 1, sword, .5F, .5F, .5F),
                new C08PacketPlayerBlockPlacement((ItemStack)null),
                new C08PacketPlayerBlockPlacement(new ItemStack(new ItemBow()))}) {
            handler.packets.clear(); direct.invoke(controller, handler, packet, player, null, sword);
            require(handler.packets.size() == 1 && handler.packets.get(0) == packet, "Block-use, empty-hand and mismatched packets preserve original identity");
            require(!((ViaCosmeticSwordController)controller).boop$isCosmeticSwordUse(player), "Non-cosmetic sends cannot arm movement state");
        }
        player.use = null; start.invoke(controller, player, null, sword);
        ItemStack food = new ItemStack(new ItemFood(4, .3F, false)); player.inventory.mainInventory[0] = food;
        handler.packets.clear(); start.invoke(controller, player, null, food); player.use = food; release.invoke(controller, player);
        require(handler.packets.size() == 2, "A real food use replaces prior cosmetic history and retains its paired release");
        ItemStack translatedSword = sword.copy();
        net.minecraft.nbt.NBTTagCompound originalIdentity = new net.minecraft.nbt.NBTTagCompound();
        originalIdentity.setInteger("VB|ProtocolUnknownModernItem|id", 123456);
        translatedSword.setTagCompound(originalIdentity);
        player.inventory.mainInventory[0] = translatedSword; player.use = null; handler.packets.clear();
        start.invoke(controller, player, null, translatedSword);
        require(!((ViaCosmeticSwordController) controller).boop$isCosmeticSwordUse(player), "An unknown modern source represented by a legacy sword never arms cosmetic movement");
        release.invoke(controller, player);
        require(handler.packets.size() == 2, "Unknown modern sword substitute retains its actual use and release packets");
        System.out.println("Native sendUseItem/onStoppedUsingItem ran with production redirects; only session/type selection and held-slot sync use headless fixtures.");
    }

    private static void movementReplay() throws Exception {
        String name = "xyz/daikirai/via/modern/SwordMovementReplay";
        ClassNode node = fresh(name, "xyz/daikirai/via/modern/ViaCosmeticSwordCheck$MovingPlayer");
        merge(node, read(PLAYER_MIXIN), PLAYER_MIXIN, name, true);
        Class<?> type = define(node);
        MovingPlayer player = (MovingPlayer)unsafe().allocateInstance(type); player.movementInput = new MovementInput();
        Method reset = type.getMethod("boop$resetCosmeticWalk", org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method capture = type.getMethod("boop$captureCosmeticWalk", org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method restore = type.getMethod("boop$walkBeforeTravel", org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        for (boolean active : new boolean[] {false, true}) for (float strafe : new float[] {-1F, -.3F, 0F, .3F, 1F}) for (float forward : new float[] {-1F, -.3F, 0F, .3F, 1F}) for (float moduleScale : new float[] {.2F, 1F, 5F}) {
            player.active = active; player.sprinting = true; player.movementInput.moveStrafe = strafe; player.movementInput.moveForward = forward;
            reset.invoke(player, new Object[] {null}); capture.invoke(player, new Object[] {null});
            player.movementInput.moveStrafe *= .2F; player.movementInput.moveForward *= .2F;
            player.movementInput.moveStrafe *= moduleScale; player.movementInput.moveForward *= moduleScale;
            restore.invoke(player, new Object[] {null});
            equal(player.movementInput.moveStrafe, active ? strafe * .2F : strafe * .2F * moduleScale, "Local sword block applies native strafe slowdown once despite input listener changes");
            equal(player.movementInput.moveForward, active ? forward * .2F : forward * .2F * moduleScale, "Local sword block applies native forward slowdown once");
            require(player.sprinting != active, "Cosmetic use clears actual sprint; disabled path is untouched");
        }
        player.active = true; player.movementInput.moveForward = 1F; reset.invoke(player, new Object[]{null}); capture.invoke(player, new Object[]{null});
        player.active = false; player.movementInput.moveForward = .04F; restore.invoke(player, new Object[]{null});
        equal(player.movementInput.moveForward, .04F, "A use/session that ended during listeners cannot restore stale raw input");
        System.out.println("Compiled production movement handlers replayed raw/.2/module-adjusted input; controller/session selector is deterministic, no full client boot.");
    }

    public static final class Selector {
        public static Object nativeInteractionSessionIdentity(EntityPlayer player) { return enabled ? session : null; }
        public static boolean nativeCosmeticSwordBlock(EntityPlayer player, ItemStack stack) { return enabled && stack != null && stack.getItem() instanceof ItemSword && stack.getItemUseAction() == EnumAction.BLOCK && !ViaModernItemUsePhysics.hasTranslatedIdentity(stack); }
        public static boolean cosmeticUse(EntityPlayerSP player) { return ((MovingPlayer)player).active; }
    }
    public static class Player extends EntityPlayer {
        ItemStack use; int useTicks, stops;
        public Player() { super(null, new GameProfile(new java.util.UUID(0L, 1L), "offlineTest")); }
        @Override public boolean isSpectator() { return false; }
        @Override public ItemStack getItemInUse() { return use; }
        @Override public void setItemInUse(ItemStack item, int ticks) { use = item; useTicks = ticks; }
        @Override public void stopUsingItem() { use = null; stops++; }
        @Override public boolean canEat(boolean ignoreHunger) { return false; }
    }
    public static class MovingPlayer extends EntityPlayerSP {
        boolean active, sprinting;
        public MovingPlayer() { super(null, null, null, null); }
        @Override public void setSprinting(boolean sprinting) { this.sprinting = sprinting; }
    }
    public static final class Handler extends NetHandlerPlayClient {
        List<Packet<?>> packets;
        public Handler() { super(null, null, null, null); }
        @Override public void addToSendQueue(Packet packet) { packets.add(packet); }
    }

    private static void merge(ClassNode target, ClassNode source, String oldName, String name, boolean movement) {
        for (Object value : source.fields) { FieldNode field = (FieldNode)value; field.access = Opcodes.ACC_PUBLIC; field.visibleAnnotations = field.invisibleAnnotations = null; target.fields.add(field); }
        for (Object value : source.methods) {
            MethodNode method = (MethodNode)value; if (method.name.equals("<init>")) continue;
            method.access = (method.access & Opcodes.ACC_STATIC) | Opcodes.ACC_PUBLIC; method.visibleAnnotations = method.invisibleAnnotations = null;
            if (movement && method.name.equals("boop$cosmeticUse")) {
                method.instructions.clear(); method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0)); method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SELECTOR, "cosmeticUse", "(Lnet/minecraft/client/entity/EntityPlayerSP;)Z", false)); method.instructions.add(new InsnNode(Opcodes.IRETURN)); method.tryCatchBlocks.clear(); method.localVariables = null;
            } else remap(method, oldName, name);
            target.methods.add(method);
        }
    }
    private static void remap(MethodNode method, String oldName, String name) {
        for (AbstractInsnNode i : method.instructions.toArray()) {
            if (i instanceof FrameNode || i instanceof LineNumberNode) { method.instructions.remove(i); continue; }
            if (i instanceof FieldInsnNode && ((FieldInsnNode)i).owner.equals(oldName)) ((FieldInsnNode)i).owner = name;
            if (i instanceof MethodInsnNode) { MethodInsnNode m = (MethodInsnNode)i; if (m.owner.equals(oldName)) m.owner = name; if (m.owner.equals("xyz/daikirai/via/modern/ViaHooks")) m.owner = SELECTOR; }
        }
    }
    private static ClassNode fresh(String name, String parent) { ClassNode node = new ClassNode(); node.version = Opcodes.V1_8; node.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER; node.name = name; node.superName = parent; return node; }
    private static Class<?> define(ClassNode node) { ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS); node.accept(writer); return new ReplayLoader().define(writer.toByteArray()); }
    private static final class ReplayLoader extends ClassLoader { ReplayLoader() { super(ViaCosmeticSwordCheck.class.getClassLoader()); } Class<?> define(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); } }
    private static void set(Class<?> type, Object target, String name, Object value) throws Exception { Field field = type.getDeclaredField(name); field.setAccessible(true); field.set(target, value); }
    private static Unsafe unsafe() throws Exception { Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe)field.get(null); }
    private static ClassNode read(String name) throws Exception { InputStream input = ViaCosmeticSwordCheck.class.getClassLoader().getResourceAsStream(name + ".class"); if (input == null) throw new AssertionError("Missing " + name); try { ClassNode node = new ClassNode(); new ClassReader(input).accept(node, 0); return node; } finally { input.close(); } }
    private static MethodNode method(ClassNode node, String name, String desc) { for (Object value : node.methods) { MethodNode method = (MethodNode)value; if (method.name.equals(name) && method.desc.equals(desc)) return method; } throw new AssertionError("Missing " + node.name + "." + name); }
    private static MethodNode copy(MethodNode source) { MethodNode target = new MethodNode(source.access, source.name, source.desc, source.signature, null); source.accept(target); return target; }
    private static int calls(MethodNode method, String name) { int count=0; for (AbstractInsnNode i:method.instructions.toArray()) if(i instanceof MethodInsnNode && ((MethodInsnNode)i).name.equals(name))count++; return count; }
    private static String flatten(Object value) { if(value==null)return ""; if(value instanceof AnnotationNode)return flatten(((AnnotationNode)value).values); if(value instanceof List){StringBuilder s=new StringBuilder();for(Object item:(List<?>)value)s.append(flatten(item)).append(", ");return s.toString();}return String.valueOf(value); }
    private static void equal(float actual,float expected,String message){require(Float.floatToIntBits(actual)==Float.floatToIntBits(expected)||actual==expected,message+": "+actual+" != "+expected);}
    private static void require(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
}
