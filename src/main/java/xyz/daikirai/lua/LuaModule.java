package xyz.daikirai.lua;

import java.util.LinkedHashMap;
import java.util.Map;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;

public final class LuaModule extends Module {
   private final String displayName;
   private final String description;
   private final String source;
   private final LuaRuntime runtime;
   private final LuaTable callbacks;
   final Map<String, Setting> settingsById = new LinkedHashMap<>();

   LuaModule(String id, String displayName, String description, String source, LuaRuntime runtime, LuaTable callbacks) {
      super(id, Category.lua, 0);
      this.displayName = displayName;
      this.description = description;
      this.source = source;
      this.runtime = runtime;
      this.callbacks = callbacks;
      this.lite = true;
   }

   @Override
   public String getDisplayName() {
      return this.displayName;
   }

   public String description() {
      return this.description;
   }

   @Override
   public String saveName() {
      return "lua-" + this.getName();
   }

   @Override
   public void onEnable() {
      this.dispatch("on_enable", LuaValue.NIL);
   }

   @Override
   public void onDisable() {
      this.dispatch("on_disable", LuaValue.NIL);
   }

   @Override
   public void guiButtonToggled(ButtonSetting setting) {
      if (setting instanceof LuaTextSetting) {
         ((LuaTextSetting)setting).edit();
      }
   }

   boolean handles(String event) {
      return this.isEnabled() && this.callbacks.rawget(event).isfunction();
   }

   void dispatch(String event, LuaValue argument) {
      LuaValue callback = this.callbacks.rawget(event);
      if (callback.isfunction()) {
         try {
            this.runtime.invoke(callback, argument, "on_disable".equals(event));
         } catch (RuntimeException | LuaRuntime.LimitExceeded error) {
            LuaScripts.report(this.source + " / " + this.getName() + " / " + event, error, true);
            if (this.isEnabled()) {
               this.disable();
            }
         }
      }
   }

   void addSetting(String id, Setting setting) {
      if (this.settingsById.putIfAbsent(id, setting) != null) {
         throw new LuaError("Duplicate setting ID " + id);
      }

      this.registerSetting(setting);
   }
}
