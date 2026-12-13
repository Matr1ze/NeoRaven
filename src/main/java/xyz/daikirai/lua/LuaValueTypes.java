package xyz.daikirai.lua;

import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

import static xyz.daikirai.lua.LuaApi.bind;
import static xyz.daikirai.lua.LuaApi.number;

final class LuaValueTypes {
    private LuaValueTypes() {}

    static LuaValue num(double value) {
        return LuaValue.valueOf(value);
    }

    static LuaValue bool(boolean value) {
        return LuaValue.valueOf(value);
    }

    static LuaTable vec(double x, double y) {
        LuaTable value = new LuaTable();
        value.set("x", x);
        value.set("y", y);
        return value;
    }

    static LuaTable vec(double x, double y, double z) {
        return LuaApi.table("x", x, "y", y, "z", z);
    }

    static LuaTable pos(BlockPos pos) {
        return vec(pos.getX(), pos.getY(), pos.getZ());
    }

    static BlockPos pos(LuaValue value) {
        Vec3 vector = vec(value);
        return new BlockPos(vector.xCoord, vector.yCoord, vector.zCoord);
    }

    static Vec3 vec(LuaValue value) {
        LuaTable table = value.checktable();
        return new Vec3(coordinate(table, "x"), coordinate(table, "y"), coordinate(table, "z"));
    }

    static double coordinate(LuaTable table, String axis) {
        double value = table.rawget(axis).checkdouble();
        if (!Double.isFinite(value)) throw new LuaError("Non-finite " + axis + " coordinate");
        return value;
    }

    static LuaTable enums() {
        LuaTable enums = new LuaTable();
        enums.set("facing", constants(EnumFacing.values()));
        LuaTable hit = constants(MovingObjectPosition.MovingObjectType.values());
        hit.set("ENITTY", hit.get("ENTITY"));
        enums.set("hittype", hit);
        enums.set("digging_action", constants(C07PacketPlayerDigging.Action.values()));
        enums.set("entity_action", constants(C0BPacketEntityAction.Action.values()));
        enums.set("interact_actions", constants(C02PacketUseEntity.Action.values()));
        enums.set("client_status_actions", constants(C16PacketClientStatus.EnumState.values()));
        enums.set("template_type", constants("RECT", "GRADIENT", "ROUNDED_RECT", "OUTLINED_ROUNDED_RECT", "TEXT", "TRIANGLE"));
        enums.set("custom_font_type", constants("ROBOTO_MEDIUM", "INTER_MEDIUM", "TAHOMA", "VERDANA", "SF",
                "PRODUCT_SANS", "MATERIAL_ICONS", "MATERIAL_SYMBOLS_OUTLINED_REGULAR", "VOLTE_SEMI_BOLD"));
        return enums;
    }

    static LuaTable types() {
        LuaTable types = new LuaTable();
        LuaTable vec2f = new LuaTable();
        bind(vec2f, "new", args -> vec((float) number(args, 1), (float) number(args, 2)));
        bind(vec2f, "empty", args -> vec(0, 0));
        types.set("vec2f", vec2f);
        types.set("vec3f", vectorType(false, true));
        types.set("vec3d", vectorType(false, false));
        types.set("vec3i", vectorType(true, false));
        types.set("template", LuaRenderApi.templates());
        return types;
    }

    private static LuaTable vectorType(boolean integer, boolean singlePrecision) {
        LuaTable type = new LuaTable();
        bind(type, "empty", args -> vec(0, 0, 0));
        bind(type, "new", args -> {
            if (integer) return vec(args.checkint(1), args.checkint(2), args.checkint(3));
            double x = number(args, 1);
            double y = number(args, 2);
            double z = number(args, 3);
            return singlePrecision ? vec((float) x, (float) y, (float) z) : vec(x, y, z);
        });
        return type;
    }

    private static LuaTable constants(Enum<?>[] values) {
        LuaTable table = new LuaTable();
        for (Enum<?> value : values) table.set(value.name(), value.ordinal());
        return table;
    }

    private static LuaTable constants(String... values) {
        LuaTable table = new LuaTable();
        for (int index = 0; index < values.length; index++) table.set(values[index], index);
        return table;
    }
}
