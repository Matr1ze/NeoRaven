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
    private final Budget budget = new Budget();
    private boolean registering;
    private boolean disabling;

    LuaRuntime() {
        globals.load(new BaseLib());
        globals.load(new PackageLib());
        globals.load(new Bit32Lib());
        globals.load(new TableLib());
        globals.load(new StringLib());
        globals.load(new JseMathLib());
        globals.load(budget);
        LuaC.install(globals);
        for (String name : new String[]{"collectgarbage", "debug", "dofile", "load", "loadfile", "package", "require"}) {
            globals.set(name, LuaValue.NIL);
        }
    }

    void add(String name, LuaValue value) {
        globals.set(name, value);
    }

    boolean registering() {
        return registering;
    }

    void load(String source, String name) {
        LuaValue chunk = globals.load(new StringReader(source), "@" + name);
        registering = true;
        try {
            withBudget(1_000_000, chunk::call);
        } finally {
            registering = false;
        }
    }

    boolean disabling() {
        return disabling;
    }

    void invoke(LuaValue function, LuaValue event, boolean onDisable) {
        boolean previous = disabling;
        disabling = previous || onDisable;
        try {
            withBudget(300_000, () -> event.isnil() ? function.call() : function.call(event));
        } finally {
            disabling = previous;
        }
    }

    private void withBudget(int amount, Supplier<LuaValue> action) {
        boolean outer = !budget.active;
        if (outer) {
            budget.active = true;
            budget.remaining = amount;
        }
        try {
            action.get();
        } finally {
            if (outer) budget.active = false;
        }
    }

    static final class LimitExceeded extends Error {
        LimitExceeded() {
            super("Lua instruction limit exceeded", null, false, false);
        }
    }

    private static final class Budget extends DebugLib {
        private boolean active;
        private int remaining;

        @Override
        public void onInstruction(int pc, Varargs values, int top) {
            if (--remaining < 0) throw new LimitExceeded();
        }
    }
}
