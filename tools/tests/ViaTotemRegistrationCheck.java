package xyz.daikirai.via.modern;

import java.security.Permission;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.client.resources.model.ModelBakery;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraftforge.fml.common.Loader;

/** Replays the exact empty-stack failure without starting a window or using OpenGL. */
public final class ViaTotemRegistrationCheck {
    private static int assertions;

    public static void main(String[] args) {
        int exit = 0;
        try {
            // Forge's real ModClassLoader requires its Loader to be loaded by LaunchClassLoader.
            // Loading this isolated test through the same loader avoids mocking GameRegistry.
            List<URL> urls=new ArrayList<URL>();
            for(String path:System.getProperty("java.class.path").split(java.util.regex.Pattern.quote(File.pathSeparator)))
                urls.add(new File(path).toURI().toURL());
            LaunchClassLoader loader=new LaunchClassLoader(urls.toArray(new URL[urls.size()]));
            Launch.classLoader=loader;
            Launch.blackboard=new HashMap<String,Object>();
            Thread.currentThread().setContextClassLoader(loader);
            Method run=Class.forName(ViaTotemRegistrationCheck.class.getName(),true,loader).getDeclaredMethod("run");
            run.setAccessible(true);
            try { run.invoke(null); }
            catch(InvocationTargetException failure) { throw failure.getCause(); }
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void run() throws Exception {
        // Full Forge startup sets the relaunch side before its first log message.
        // This headless replay uses the same LaunchClassLoader but must supply that context.
        Field relaunchSide = net.minecraftforge.fml.relauncher.FMLRelaunchLog.class.getDeclaredField("side");
        relaunchSide.setAccessible(true);
        relaunchSide.set(null, net.minecraftforge.fml.relauncher.Side.CLIENT);
        Loader.injectData("8","0","99","99","1.8.9","9.19",new File("."),Collections.emptyList());
        System.setSecurityManager(new SecurityManager() {
            public void checkPermission(Permission permission) { }
            public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            public void checkListen(int port) { throw new SecurityException("No sockets"); }
        });
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true);
        registered.setBoolean(null, true);
        net.minecraft.block.Block.registerBlocks();
        Item.registerItems();
        field("item").set(null, null);
        field("stack").set(null, new ItemStack((Item) null));
        require(ViaTotemContent.activationStack() == null, "Missing item never exposes the malformed early stack");
        ViaTotemContent.register();
        Item item = ((Item) field("item").get(null));
        require(item != null && Item.getIdFromItem(item) >= 0, "Cosmetic item has a registered native ID");
        require("item.totem".equals(item.getUnlocalizedName()), "Named item setter works outside mixin remapping");
        ItemStack valid = ViaTotemContent.activationStack();
        require(valid != null && valid.getItem() == item, "Screen animation receives a usable item");
        require(!valid.hasEffect(), "Native glint check that crashed in FML is safe");
        field("stack").set(null, new ItemStack((Item) null));
        require(ViaTotemContent.activationStack().getItem() == item, "Malformed early stack is repaired after registration");
        field("stack").set(null, null);
        require(ViaTotemContent.activationStack().getItem() == item, "Null cached stack is rebuilt");
        ViaTotemContent.activationStack().stackSize = 0;
        require(ViaTotemContent.activationStack().stackSize == 1, "Empty stack is rebuilt");
        ViaTotemContent.register();
        require(((Item) field("item").get(null)) == item, "Registration is idempotent");
        boolean preloaded = false;
        for (Field field : ModelBakery.class.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) || !Map.class.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            Object value = ((Map<?, ?>)field.get(null)).get(item.delegate);
            if (value instanceof java.util.Collection && ((java.util.Collection<?>)value).contains("minecraft:totem")) preloaded = true;
        }
        require(preloaded, "Cosmetic model is declared for the first model bake");
        System.out.println("PASS ViaTotemRegistrationCheck (" + assertions + " assertions; real Forge registry, early malformed stack, native hasEffect, model preload; no GL or sockets)");
    }

    private static Field field(String name) throws Exception {
        Field field = ViaTotemContent.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void require(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
}
