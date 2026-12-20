package xyz.daikirai.lua;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.gui.Component;
import xyz.daikirai.gui.ModuleComponent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;

public final class LuaScripts {
   private static final Map<Path, LuaScripts.LoadedScript> SCRIPTS = new LinkedHashMap<>();
   private static final int MAX_SOURCE_BYTES = 2097152;
   private static LuaModule[] modules = new LuaModule[0];
   private static int revision;

   private LuaScripts() {
   }

   public static int revision() {
      return revision;
   }

   public static Path directory() {
      return Paths.get(ClientConfig.DIR, "lua");
   }

   public static void registerManager() {
      ModuleManager.add(new LuaScripts.Manager());

      try {
         Files.createDirectories(directory());
      } catch (IOException error) {
         report("Creating Lua folder", error, false);
      }
   }

   public static void reload(boolean announce) {
      try {
         Files.createDirectories(directory());

         List<Path> files;
         try (Stream<Path> paths = Files.list(directory())) {
            files = paths.filter(pathx -> Files.isRegularFile(pathx, LinkOption.NOFOLLOW_LINKS))
               .filter(pathx -> pathx.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".lua"))
               .sorted(Comparator.comparing(Path::toString, String.CASE_INSENSITIVE_ORDER))
               .collect(Collectors.toList());
         }

         for (Path old : new ArrayList<>(SCRIPTS.keySet())) {
            if (!files.contains(old)) {
               uninstall(SCRIPTS.remove(old));
            }
         }

         int failures = 0;

         for (Path path : files) {
            if (!reloadFile(path, announce)) {
               failures++;
            }
         }

         if (announce) {
            Chat.print(
               "&7Loaded &b"
                  + SCRIPTS.size()
                  + "&7 Lua files, &b"
                  + modules.length
                  + "&7 modules"
                  + (failures > 0 ? ", &c" + failures + " failed to load" : "")
                  + "."
            );
         }
      } catch (IOException error) {
         report("Reading Lua folder", error, announce);
      }
   }

   private static boolean reloadFile(Path path, boolean announce) {
      LuaScripts.LoadedScript previous = SCRIPTS.get(path);
      String source = path.getFileName().toString();
      List<LuaModule> staged = new ArrayList<>();

      byte[] bytes;
      try {
         if (Files.size(path) > 2097152L) {
            throw new IOException("Script exceeds 2 MiB");
         }

         bytes = Files.readAllBytes(path);
         if (bytes.length > 2097152) {
            throw new IOException("Script exceeds 2 MiB");
         }

         if (previous != null && Arrays.equals(previous.bytes, bytes)) {
            return true;
         }

         LuaRuntime runtime = new LuaRuntime();
         LuaApi.install(
            runtime,
            (id, name, description, callbacks) -> {
               if (!runtime.registering()) {
                  throw new LuaError("Register modules in the script body");
               }

               if (id.matches("[a-zA-Z0-9_. -]{1,64}") && !id.trim().isEmpty()) {
                  Module conflict = ModuleManager.getIgnoreCase(id);
                  if ((conflict == null || previous != null && previous.modules.contains(conflict))
                     && !staged.stream().anyMatch(modulexx -> modulexx.getName().equalsIgnoreCase(id))) {
                     LuaModule modulex = new LuaModule(id, name, description, source, runtime, callbacks);
                     staged.add(modulex);
                  } else {
                     throw new LuaError("Module ID already registered: " + id);
                  }
               } else {
                  throw new LuaError("Invalid module ID: " + id);
               }
            },
            id -> staged.stream().filter(modulex -> modulex.getName().equalsIgnoreCase(id)).findFirst().orElse(null)
         );
         String code = new String(bytes, StandardCharsets.UTF_8);
         if (code.startsWith("\ufeff")) {
            code = code.substring(1);
         }

         runtime.load(code, source);
      } catch (IOException | RuntimeException | LuaRuntime.LimitExceeded error) {
         report(source, error, announce);
         return false;
      }

      List<LuaModule> restoreEnabled = new ArrayList<>();

      for (LuaModule replacement : staged) {
         Module current = ModuleManager.getIgnoreCase(replacement.getName());
         if (current instanceof LuaModule) {
            LuaModule old = (LuaModule)current;
            replacement.keycode = old.keycode;
            replacement.hidden = old.hidden;
            replacement.setHoldBind(old.isHoldBind());

            for (Entry<String, Setting> entry : replacement.settingsById.entrySet()) {
               Setting oldSetting = old.settingsById.get(entry.getKey());
               if (oldSetting != null && oldSetting.getClass() == entry.getValue().getClass()) {
                  LuaApi.writeSetting(entry.getValue(), LuaApi.readSetting(oldSetting));
               }
            }

            if (old.isEnabled()) {
               restoreEnabled.add(replacement);
            }
         }
      }

      if (previous != null) {
         uninstall(previous);
      }

      for (LuaModule module : staged) {
         ModuleManager.add(module);
         Category.lua.manager.addModule(module);
      }

      SCRIPTS.put(path, new LuaScripts.LoadedScript(bytes, staged));
      refresh();

      for (LuaModule module : restoreEnabled) {
         module.enable();
      }

      return true;
   }

   private static void uninstall(LuaScripts.LoadedScript script) {
      for (LuaModule module : script.modules) {
         module.disable();

         for (Component row : new ArrayList<>(Category.lua.manager.modules)) {
            if (row instanceof ModuleComponent && ((ModuleComponent)row).mod == module) {
               Category.lua.manager.removeModule(module, (ModuleComponent)row);
               break;
            }
         }
      }

      refresh();
   }

   private static void refresh() {
      modules = SCRIPTS.values()
         .stream()
         .flatMap(script -> script.modules.stream())
         .filter(module -> ModuleManager.get(module.getName()) == module)
         .toArray(LuaModule[]::new);
      revision++;
   }

   static boolean hasHandler(String name) {
      for (LuaModule module : modules) {
         if (module.handles(name)) {
            return true;
         }
      }

      return false;
   }

   static void dispatch(String name, LuaTable event) {
      for (LuaModule module : modules) {
         if (module.handles(name)) {
            module.dispatch(name, event);
         }
      }
   }

   static void report(String name, Throwable error, boolean announce) {
      LogManager.getLogger("NeoRaven Lua").warn(name + ": " + error.getMessage(), error);
      if (announce) {
         Chat.print("&cLua " + name + ": " + error.getMessage());
      }
   }

   private static final class LoadedScript {
      final byte[] bytes;
      final List<LuaModule> modules;

      LoadedScript(byte[] bytes, List<LuaModule> modules) {
         this.bytes = bytes;
         this.modules = Collections.unmodifiableList(new ArrayList<>(modules));
      }
   }

   private static final class Manager extends Module {
      private final ButtonSetting reload = new ButtonSetting("Reload Lua scripts");
      private final ButtonSetting open = new ButtonSetting("Open Lua folder");

      Manager() {
         super("Lua Manager", Category.lua, 0);
         this.noToggle = true;
         this.registerSetting(new DescriptionSetting("keystrokes/lua"));
         this.registerSetting(this.reload);
         this.registerSetting(this.open);
      }

      @Override
      public void guiButtonToggled(ButtonSetting button) {
         if (button == this.reload) {
            Minecraft.func_71410_x().func_152344_a(() -> LuaScripts.reload(true));
         } else if (button == this.open) {
            try {
               Files.createDirectories(LuaScripts.directory());
               Desktop.getDesktop().open(LuaScripts.directory().toFile());
            } catch (Exception error) {
               LuaScripts.report("Opening Lua folder", error, true);
            }
         }
      }
   }
}
