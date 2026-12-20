package xyz.daikirai.lua;

import java.io.StringReader;
import java.util.function.Supplier;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.compiler.LuaC;
import org.luaj.vm2.lib.BaseLib;
import org.luaj.vm2.lib.Bit32Lib;
import org.luaj.vm2.lib.DebugLib;
import org.luaj.vm2.lib.PackageLib;
import org.luaj.vm2.lib.StringLib;
import org.luaj.vm2.lib.TableLib;
import org.luaj.vm2.lib.jse.JseMathLib;

final class LuaRuntime {
   private final Globals globals = new Globals();
   private final LuaRuntime.Budget budget = new LuaRuntime.Budget();
   private boolean registering;
   private boolean disabling;

   LuaRuntime() {
      this.globals.load(new BaseLib());
      this.globals.load(new PackageLib());
      this.globals.load(new Bit32Lib());
      this.globals.load(new TableLib());
      this.globals.load(new StringLib());
      this.globals.load(new JseMathLib());
      this.globals.load(this.budget);
      LuaC.install(this.globals);

      for (String name : new String[]{"collectgarbage", "debug", "dofile", "load", "loadfile", "package", "require"}) {
         this.globals.set(name, LuaValue.NIL);
      }
   }

   void add(String name, LuaValue value) {
      this.globals.set(name, value);
   }

   boolean registering() {
      return this.registering;
   }

   void load(String source, String name) {
      LuaValue chunk = this.globals.load(new StringReader(source), "@" + name);
      this.registering = true;

      try {
         this.withBudget(1000000, chunk::call);
      } finally {
         this.registering = false;
      }
   }

   boolean disabling() {
      return this.disabling;
   }

   void invoke(LuaValue function, LuaValue event, boolean onDisable) {
      boolean previous = this.disabling;
      this.disabling = previous || onDisable;

      try {
         this.withBudget(300000, () -> event.isnil() ? function.call() : function.call(event));
      } finally {
         this.disabling = previous;
      }
   }

   private void withBudget(int amount, Supplier<LuaValue> action) {
      boolean outer = !this.budget.active;
      if (outer) {
         this.budget.active = true;
         this.budget.remaining = amount;
      }

      try {
         action.get();
      } finally {
         if (outer) {
            this.budget.active = false;
         }
      }
   }

   private static final class Budget extends DebugLib {
      private boolean active;
      private int remaining;

      private Budget() {
      }

      @Override
      public void onInstruction(int pc, Varargs values, int top) {
         if (--this.remaining < 0) {
            throw new LuaRuntime.LimitExceeded();
         }
      }
   }

   static final class LimitExceeded extends Error {
      LimitExceeded() {
         super("Lua instruction limit exceeded", null, false, false);
      }
   }
}
