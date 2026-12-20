package xyz.daikirai.lua;

import java.util.function.Function;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.VarArgFunction;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

final class LuaApi {
   private LuaApi() {
   }

   static void install(LuaRuntime runtime, LuaApi.Registration register, Function<String, LuaModule> staged) {
      LuaTable modules = new LuaTable();
      Function<String, LuaModule> registration = id -> runtime.registering() ? staged.apply(id) : null;
      bind(modules, "register", args -> {
         boolean hasDescription = args.narg() >= 4;
         register.register(args.checkjstring(1), args.checkjstring(2), hasDescription ? args.checkjstring(3) : "", args.checktable(hasDescription ? 4 : 3));
         return LuaValue.NIL;
      });
      bind(modules, "is_enabled", args -> LuaValue.valueOf(enabled(find(args.checkjstring(1), staged))));
      bind(modules, "set_state", args -> {
         Module module = find(args.checkjstring(1), staged);
         if (runtime.registering()) {
            throw new LuaError("Module state changes require a callback");
         }

         setEnabled(module, args.checkboolean(2));
         return LuaValue.NIL;
      });
      bind(modules, "toggle", args -> {
         Module module = find(args.checkjstring(1), staged);
         if (runtime.registering()) {
            throw new LuaError("Module state changes require a callback");
         }

         setEnabled(module, !enabled(module));
         return LuaValue.NIL;
      });
      bind(modules, "get_setting", args -> readSetting(setting(find(args.checkjstring(1), staged), args.checkjstring(2))));
      bind(modules, "set_setting", args -> {
         String id = args.checkjstring(1);
         if (runtime.registering() && staged.apply(id) == null) {
            throw new LuaError("External settings require a callback");
         }

         writeSetting(setting(find(id, staged), args.checkjstring(2)), args.arg(3));
         return LuaValue.NIL;
      });
      bind(modules, "create_boolean_setting", args -> addSetting(registration, args, new ButtonSetting(args.checkjstring(2), args.checkboolean(4))));
      bind(modules, "create_integer_setting", args -> addSetting(registration, args, slider(args, true)));
      bind(modules, "create_float_setting", args -> addSetting(registration, args, slider(args, false)));
      bind(modules, "create_color_setting", args -> {
         ColorSetting setting = new ColorSetting(args.checkjstring(2), args.checkint(4));
         setting.setColor(args.checkint(4));
         return addSetting(registration, args, setting);
      });
      bind(modules, "create_text_setting", args -> addSetting(registration, args, new LuaTextSetting(args.checkjstring(2), args.checkjstring(4))));
      runtime.add("modules", modules);
      LuaGameApi.install(runtime);
      LuaRenderApi.install(runtime);
   }

   static void bind(LuaTable table, String name, Function<Varargs, LuaValue> function) {
      table.set(name, new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            return function.apply(args);
         }
      });
   }

   static LuaTable table(String a, double x, String b, double y, String c, double z) {
      LuaTable table = new LuaTable();
      table.set(a, (double)x);
      table.set(b, (double)y);
      table.set(c, (double)z);
      return table;
   }

   static double number(Varargs args, int index) {
      double value = args.checkdouble(index);
      if (!Double.isFinite(value)) {
         throw new LuaError("Expected a finite number");
      } else {
         return value;
      }
   }

   private static SliderSetting slider(Varargs args, boolean integer) {
      double value = integer ? args.checkint(4) : number(args, 4);
      double min = integer ? args.checkint(5) : number(args, 5);
      double max = integer ? args.checkint(6) : number(args, 6);
      double step = integer ? args.checkint(7) : number(args, 7);
      if (!(max < min) && !(step <= 0.0)) {
         return new SliderSetting(args.checkjstring(2), "", "", Math.max(min, Math.min(max, value)), min, max, step, null, null);
      } else {
         throw new LuaError("Invalid setting range or step");
      }
   }

   private static LuaValue addSetting(Function<String, LuaModule> staged, Varargs args, Setting setting) {
      LuaModule module = staged.apply(args.checkjstring(1));
      if (module == null) {
         throw new LuaError("Settings must belong to a module registered by this file");
      } else {
         String id = args.checkjstring(2);
         if (!id.isEmpty()
            && id.length() <= 96
            && !id.equals("name")
            && !id.equals("enabled")
            && !id.equals("keybind")
            && !id.equals("hidden")
            && !id.equals("holdBind")) {
            setting.setOnyxLabel(args.checkjstring(3));
            module.addSetting(id, setting);
            return LuaValue.NIL;
         } else {
            throw new LuaError("Invalid setting ID: " + id);
         }
      }
   }

   private static Module find(String id, Function<String, LuaModule> staged) {
      Module module = ModuleManager.getIgnoreCase(id);
      if (module == null && "ScaffoldWalk".equalsIgnoreCase(id)) {
         module = ModuleManager.get("Scaffold");
      }

      LuaModule local = staged.apply(id);
      return local == null ? module : local;
   }

   private static boolean enabled(Module module) {
      return module != null && module.isEnabled();
   }

   private static void setEnabled(Module module, boolean enabled) {
      if (module != null && ModuleManager.get(module.getName()) == module) {
         if (enabled) {
            module.enable();
         } else {
            module.disable();
         }

         Profiles.markModified();
      }
   }

   private static Setting setting(Module module, String name) {
      if (module == null) {
         return null;
      }

      if (module instanceof LuaModule) {
         return ((LuaModule)module).settingsById.get(name);
      }

      for (Setting setting : module.getSettings()) {
         if (setting.getName().equalsIgnoreCase(name)) {
            return setting;
         }
      }

      return null;
   }

   static LuaValue readSetting(Setting setting) {
      if (setting instanceof LuaTextSetting) {
         return LuaValue.valueOf(((LuaTextSetting)setting).value());
      } else if (setting instanceof ColorSetting) {
         return LuaValue.valueOf(((ColorSetting)setting).color());
      } else if (setting instanceof SliderSetting) {
         return LuaValue.valueOf(((SliderSetting)setting).getInput());
      } else {
         return setting instanceof ButtonSetting && !((ButtonSetting)setting).isMethodButton()
            ? LuaValue.valueOf(((ButtonSetting)setting).isToggled())
            : LuaValue.NIL;
      }
   }

   static void writeSetting(Setting setting, LuaValue value) {
      if (setting != null && !value.isnil()) {
         if (setting instanceof LuaTextSetting) {
            ((LuaTextSetting)setting).setValue(value.checkjstring());
         } else if (setting instanceof ColorSetting) {
            ((ColorSetting)setting).setColor(value.checkint());
         } else if (setting instanceof SliderSetting) {
            ((SliderSetting)setting).setValue(number(value, 1));
         } else {
            if (!(setting instanceof ButtonSetting) || ((ButtonSetting)setting).isMethodButton()) {
               return;
            }

            ((ButtonSetting)setting).set(value.checkboolean());
         }

         Profiles.markModified();
      }
   }

   interface Registration {
      void register(String var1, String var2, String var3, LuaTable var4);
   }
}
