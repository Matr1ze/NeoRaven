package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Permission;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.input.Keyboard;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.RemappingClassAdapter;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.via.ViaCompatibility;
import sun.misc.Unsafe;

/** Runs the compiled list handlers and real target-file persistence without a game/GL context. */
public final class ViaProtocolScreenCheck implements Opcodes {
    private static final String BASE = "xyz.daikirai.gui.onyx.menu.AndroidListScreen";
    private static final String PICKER = "xyz.daikirai.gui.onyx.menu.ViaProtocolScreen";
    private static final String SELF = "xyz/daikirai/via/modern/ViaProtocolScreenCheck$";
    private static int assertions;
    private static Class<?> base, picker;
    private static Path targetFile;

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
                @Override public void checkListen(int port) { throw new SecurityException("No sockets"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("No sockets"); }
            });
            Path scratch = new File(args[0]).toPath(); Files.createDirectories(scratch);
            ViaClient.load(scratch.resolve("via").toFile(), "protocol-screen-replay");
            require(ViaClient.ready(), "Real bundled protocol catalogue initializes");
            targetFile = scratch.resolve("target.txt");
            setStatic(ViaCompatibility.class, "targetFile", targetFile);
            Loader loader = new Loader(); base = loader.loadClass(BASE); picker = loader.loadClass(PICKER);
            require(picker.getSuperclass() == base, "Protocol picker uses the production shared list screen");
            require(ViaCompatibility.versions().contains(ProtocolVersion.v26_3), "Catalogue includes actual 26.3");
            cancelAndApply(); keyboardAndMouse(); sizingAndFailure();
            System.out.println("PASS ViaProtocolScreenCheck (" + assertions
                    + " assertions; compiled list interaction/layout and real protocol persistence; UI construction/sound/game-screen boundary substituted, no GL or sockets)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void cancelAndApply() throws Exception {
        nativeTarget();
        Screen parent = new Screen(); Object screen = screen(parent, 640, 360);
        require(selected(screen) == 0, "Opening highlights the persisted native version");
        require(!canApply(screen), "Current version cannot be applied again");
        require(!Files.exists(targetFile), "Opening performs no persistence");
        key(screen, Keyboard.KEY_DOWN);
        require(selected(screen) == 1 && canApply(screen), "Arrow selection enables Apply without saving");
        require(ViaCompatibility.target() == ProtocolVersion.v1_8 && !Files.exists(targetFile), "Selection remains pending");
        key(screen, Keyboard.KEY_ESCAPE);
        require(Client.instance.shown == parent, "ESC returns to the caller");
        require(ViaCompatibility.target() == ProtocolVersion.v1_8 && !Files.exists(targetFile), "ESC discards the pending selection");

        screen = screen(parent, 640, 360); key(screen, Keyboard.KEY_DOWN);
        click(screen, center(screen, "doneX", "doneY", "doneWidth", "doneHeight"));
        require(Client.instance.shown == parent && !Files.exists(targetFile), "Header close/cancel discards selection");
        require(ViaCompatibility.target() == ProtocolVersion.v1_8, "Header cancel leaves the target unchanged");

        screen = screen(parent, 640, 360); key(screen, Keyboard.KEY_DOWN); actions(screen);
        float[] apply = (float[]) base.getMethod("actionCenter", String.class).invoke(screen, "Apply");
        require(apply != null, "Apply action has a real shared footer hit target");
        click(screen, apply);
        ProtocolVersion expected = ViaCompatibility.versions().get(1);
        require(ViaCompatibility.target().equalTo(expected), "Apply commits the selected real protocol");
        require(readTarget().equals(Integer.toString(expected.getVersion())), "Apply saves the wire protocol id");
        require(Client.instance.shown == parent, "Successful Apply returns to the caller");
        require(noTemporaryFiles(), "Atomic persistence leaves no temporary selection file");
    }

    private static void keyboardAndMouse() throws Exception {
        nativeTarget(); Screen parent = new Screen(); Object screen = screen(parent, 640, 360);
        key(screen, Keyboard.KEY_UP); require(selected(screen) == 0, "Up at the first row stays in bounds");
        for (int i = 0; i < ViaCompatibility.versions().size() + 5; i++) key(screen, Keyboard.KEY_DOWN);
        int last = ViaCompatibility.versions().size() - 1;
        require(selected(screen) == last, "Down at the final row stays in bounds");
        require(floatField(screen, "scrollTarget") > 0, "Keyboard selection scrolls down to an offscreen protocol");
        require(ViaCompatibility.target() == ProtocolVersion.v1_8, "Keyboard navigation does not save");
        key(screen, Keyboard.KEY_RETURN);
        require(ViaCompatibility.target().equalTo(ViaCompatibility.versions().get(last)), "Enter commits the focused protocol");
        require(Client.instance.shown == parent, "Enter returns to the caller");

        nativeTarget(); screen = screen(parent, 640, 360); actions(screen);
        float[] second = (float[]) base.getMethod("rowCenter", int.class).invoke(screen, 1);
        click(screen, second);
        require(selected(screen) == 1 && !Files.exists(targetFile), "Single click selects without writing");
        click(screen, second);
        require(ViaCompatibility.target().equalTo(ViaCompatibility.versions().get(1)), "Double click commits the clicked protocol");
        require(Client.instance.shown == parent, "Double click returns to the caller");

        nativeTarget(); screen = screen(parent, 640, 360); actions(screen);
        click(screen, new float[]{1, 1});
        require(selected(screen) == 0 && !Files.exists(targetFile), "Clicks outside the list and actions leave selection unchanged");
        call(screen, "mouseClicked", new Class<?>[]{int.class,int.class,int.class}, 80, 130, 1);
        require(selected(screen) == 0, "Right click does not select or apply");
    }

    private static void sizingAndFailure() throws Exception {
        ProtocolVersion target = ProtocolVersion.v26_3;
        setStatic(ViaCompatibility.class, "target", target);
        Screen parent = new Screen(); Object screen = null;
        for (int[] size : new int[][]{{320,240},{640,360},{854,480},{1920,1080}}) {
            screen = screen(parent, size[0], size[1]);
            int current = ViaCompatibility.versions().indexOf(target);
            require(selected(screen) == current, "Opening at each size selects the saved target");
            float scale = floatField(screen, "scale"), ox = floatField(screen, "ox"), oy = floatField(screen, "oy");
            require(scale > 0 && Float.isFinite(scale), "Window fit remains finite and positive");
            float x = (floatField(screen, "cardX") + ox) * scale;
            float y = (floatField(screen, "cardY") + oy) * scale;
            require(x >= -0.01F && y >= -0.01F, "Shared card begins inside the window");
            require(x + floatField(screen, "cardWidth") * scale <= size[0] + 0.01F,
                    "Shared card fits the window width");
            require(y + floatField(screen, "cardHeight") * scale <= size[1] + 0.01F,
                    "Shared card fits the window height");
            float[] center = (float[]) base.getMethod("rowCenter", int.class).invoke(screen, current);
            require(center[1] >= floatField(screen, "cardY") && center[1] < floatField(screen, "cardY") + floatField(screen, "cardHeight"),
                    "Saved target is visible on opening");
        }
        // Same live screen receives initGui on resize; selecting must remain bounded and recover the saved target.
        ((Screen) screen).width = 320; ((Screen) screen).height = 240;
        picker.getMethod("initGui").invoke(screen);
        require(selected(screen) == ViaCompatibility.versions().indexOf(target), "Resize selects the current persisted protocol");

        nativeTarget(); screen = screen(parent, 640, 360); key(screen, Keyboard.KEY_DOWN);
        setStatic(ViaCompatibility.class, "targetFile", null);
        key(screen, Keyboard.KEY_RETURN);
        require(ViaCompatibility.target() == ProtocolVersion.v1_8 && !Files.exists(targetFile), "A save error does not change the live target");
        require(Client.instance.shown == null, "A save error keeps the selector open");
        require(canApply(screen), "Failed Apply keeps the pending protocol available for retry");
        Object caption = call(screen, "caption", new Class<?>[0]);
        require(caption != null && caption.toString().toLowerCase().contains("save"), "Save failure is displayed in the screen caption");
        setStatic(ViaCompatibility.class, "targetFile", targetFile);
        key(screen, Keyboard.KEY_RETURN);
        require(ViaCompatibility.target().equalTo(ViaCompatibility.versions().get(1)), "Apply can retry after persistence recovers");
    }

    private static Object screen(Screen parent, int width, int height) throws Exception {
        Client.instance = new Client(); Object screen = picker.getConstructor(Screen.class).newInstance(parent);
        Screen gui = (Screen) screen; gui.width = width; gui.height = height; gui.mc = Client.instance;
        // The constructor's GL-backed UI is removed by the replay loader; caption truncation is
        // still production code, so provide an uninitialised UI object for its pure text helpers.
        Field ui = field(base, "ui"); ui.set(screen, unsafe().allocateInstance(ui.getType()));
        picker.getMethod("initGui").invoke(screen); return screen;
    }
    private static void nativeTarget() throws Exception {
        setStatic(ViaCompatibility.class, "target", ProtocolVersion.v1_8);
        setStatic(ViaCompatibility.class, "targetFile", targetFile); Files.deleteIfExists(targetFile);
    }
    private static int selected(Object screen) throws Exception { return (Integer) base.getMethod("selectedRow").invoke(screen); }
    private static boolean canApply(Object screen) throws Exception { return (Boolean) picker.getMethod("canApplyPublic").invoke(screen); }
    private static String readTarget() throws Exception { return new String(Files.readAllBytes(targetFile), StandardCharsets.UTF_8).trim(); }
    private static boolean noTemporaryFiles() throws Exception {
        try (java.util.stream.Stream<Path> files = Files.list(targetFile.getParent())) {
            return files.noneMatch(path -> path.getFileName().toString().startsWith("target-"));
        }
    }
    private static void actions(Object screen) throws Exception {
        List<Object> actions = (List<Object>) field(base, "actions").get(screen); actions.clear();
        call(screen, "buildActions", new Class<?>[]{List.class}, actions);
    }
    private static void key(Object screen, int key) throws Exception { call(screen, "keyTyped", new Class<?>[]{char.class,int.class}, '\0',key); }
    private static void click(Object screen, float[] point) throws Exception {
        float scale = floatField(screen,"scale"), ox = floatField(screen,"ox"), oy = floatField(screen,"oy");
        call(screen, "mouseClicked", new Class<?>[]{int.class,int.class,int.class}, Math.round((point[0]+ox)*scale),Math.round((point[1]+oy)*scale),0);
    }
    private static float[] center(Object screen, String x, String y, String w, String h) throws Exception {
        return new float[]{floatField(screen,x)+floatField(screen,w)/2,floatField(screen,y)+floatField(screen,h)/2};
    }
    private static float floatField(Object screen, String name) throws Exception { return field(base,name).getFloat(screen); }
    private static Field field(Class<?> type, String name) throws Exception { Field field=type.getDeclaredField(name);field.setAccessible(true);return field; }
    private static void setStatic(Class<?> type,String name,Object value) throws Exception { field(type,name).set(null,value); }
    private static Object call(Object target,String name,Class<?>[] types,Object... args) throws Exception {
        for (Class<?> type=target.getClass();type!=null;type=type.getSuperclass()) try {
            Method method=type.getDeclaredMethod(name,types);method.setAccessible(true);return method.invoke(target,args);
        } catch(NoSuchMethodException absent) { }
        throw new NoSuchMethodException(name);
    }
    private static void require(boolean condition,String message) { assertions++;if(!condition)throw new AssertionError(message); }
    private static Unsafe unsafe() throws Exception { Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);return (Unsafe)field.get(null); }

    /** Only game-window construction/navigation and render/sound boundaries are substituted. */
    private static final class Loader extends ClassLoader {
        private final Map<String,String> mappings = new HashMap<String,String>();
        Loader() {
            super(ViaProtocolScreenCheck.class.getClassLoader());
            mappings.put("net/minecraft/client/gui/GuiScreen",SELF+"Screen");
            mappings.put("net/minecraft/client/gui/GuiMainMenu",SELF+"MainMenu");
            mappings.put("net/minecraft/client/gui/GuiIngameMenu",SELF+"PauseMenu");
            mappings.put("net/minecraft/client/Minecraft",SELF+"Client");
            mappings.put("net/minecraft/client/multiplayer/WorldClient","java/lang/Object");
            mappings.put("xyz/daikirai/gui/onyx/menu/AndroidScreens",SELF+"Screens");
        }
        @Override protected Class<?> loadClass(String name,boolean resolve) throws ClassNotFoundException {
            if (!name.equals(BASE) && !name.startsWith(BASE+"$") && !name.equals(PICKER)) return super.loadClass(name,resolve);
            Class<?> known=findLoadedClass(name);if(known!=null)return known;
            try(InputStream in=getParent().getResourceAsStream(name.replace('.','/')+".class")) {
                if(in==null)throw new ClassNotFoundException(name);
                ClassNode node=new ClassNode();new ClassReader(in).accept(node,ClassReader.EXPAND_FRAMES);
                for(Object item:node.methods) {
                    MethodNode method=(MethodNode)item;
                    if(name.equals(BASE)&&method.name.equals("click")) {
                        method.instructions.clear();method.instructions.add(new InsnNode(RETURN));method.tryCatchBlocks.clear();
                        method.localVariables=null;method.maxStack=0;method.maxLocals=1;
                    }
                    if(name.equals(BASE)&&method.name.equals("<init>")) for(AbstractInsnNode instruction:method.instructions.toArray()) {
                        if(instruction instanceof TypeInsnNode&&instruction.getOpcode()==NEW&&((TypeInsnNode)instruction).desc.equals("xyz/daikirai/gui/onyx/render/UI")) {
                            AbstractInsnNode dup=instruction.getNext(),ctor=dup.getNext();
                            if(!(ctor instanceof MethodInsnNode)||!((MethodInsnNode)ctor).name.equals("<init>"))throw new AssertionError("Unexpected UI constructor sequence");
                            method.instructions.set(instruction,new InsnNode(ACONST_NULL));method.instructions.remove(dup);method.instructions.remove(ctor);
                        }
                    }
                }
                ClassWriter out=new ClassWriter(0);node.accept(new RemappingClassAdapter(out,new SimpleRemapper(mappings)));
                byte[] bytes=out.toByteArray();Class<?> loaded=defineClass(name,bytes,0,bytes.length);if(resolve)resolveClass(loaded);return loaded;
            } catch(Exception failure) { throw new ClassNotFoundException(name,failure); }
        }
    }
    public static class Screen {
        public int width,height;public Client mc=Client.instance;
        public void initGui() { }
        public void drawScreen(int x,int y,float partialTicks) { }
        public boolean doesGuiPauseGame() { return false; }
        public void handleMouseInput() throws java.io.IOException { }
        protected void mouseClicked(int x,int y,int button) { }
        protected void keyTyped(char character,int key) { }
    }
    public static final class MainMenu extends Screen { }
    public static final class PauseMenu extends Screen { }
    public static final class Client {
        public static Client instance=new Client();public Object theWorld;public Screen shown;
        public static Client getMinecraft(){return instance;}
        public void displayGuiScreen(Screen screen){shown=screen;}
    }
    public static final class Screens { public static boolean needsWorld(Screen screen){return screen instanceof PauseMenu;} }
}
