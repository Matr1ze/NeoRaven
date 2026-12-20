package xyz.daikirai.lua;

import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.network.play.client.C16PacketClientStatus.EnumState;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

final class LuaValueTypes {
   private LuaValueTypes() {
   }

   static LuaValue num(double value) {
      return LuaValue.valueOf(value);
   }

   static LuaValue bool(boolean value) {
      return LuaValue.valueOf(value);
   }

   static LuaTable vec(double x, double y) {
      LuaTable value = new LuaTable();
      value.set("x", (double)x);
      value.set("y", (double)y);
      return value;
   }

   static LuaTable vec(double x, double y, double z) {
      return LuaApi.table("x", x, "y", y, "z", z);
   }

   static LuaTable pos(BlockPos pos) {
      return vec(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
   }

   static BlockPos pos(LuaValue value) {
      Vec3 vector = vec(value);
      return new BlockPos(vector.field_72450_a, vector.field_72448_b, vector.field_72449_c);
   }

   static Vec3 vec(LuaValue value) {
      LuaTable table = value.checktable();
      return new Vec3(coordinate(table, "x"), coordinate(table, "y"), coordinate(table, "z"));
   }

   static double coordinate(LuaTable table, String axis) {
      double value = table.rawget(axis).checkdouble();
      if (!Double.isFinite(value)) {
         throw new LuaError("Non-finite " + axis + " coordinate");
      } else {
         return value;
      }
   }

   static LuaTable enums() {
      LuaTable enums = new LuaTable();
      enums.set("facing", constants(EnumFacing.values()));
      LuaTable hit = constants(MovingObjectType.values());
      hit.set("ENITTY", hit.get("ENTITY"));
      enums.set("hittype", hit);
      enums.set("digging_action", constants(Action.values()));
      enums.set("entity_action", constants(net.minecraft.network.play.client.C0BPacketEntityAction.Action.values()));
      enums.set("interact_actions", constants(net.minecraft.network.play.client.C02PacketUseEntity.Action.values()));
      enums.set("client_status_actions", constants(EnumState.values()));
      enums.set("template_type", constants("RECT", "GRADIENT", "ROUNDED_RECT", "OUTLINED_ROUNDED_RECT", "TEXT", "TRIANGLE"));
      enums.set(
         "custom_font_type",
         constants(
            "ROBOTO_MEDIUM",
            "INTER_MEDIUM",
            "TAHOMA",
            "VERDANA",
            "SF",
            "PRODUCT_SANS",
            "MATERIAL_ICONS",
            "MATERIAL_SYMBOLS_OUTLINED_REGULAR",
            "VOLTE_SEMI_BOLD"
         )
      );
      return enums;
   }

   static LuaTable types() {
      LuaTable types = new LuaTable();
      LuaTable vec2f = new LuaTable();
      LuaApi.bind(vec2f, "new", args -> vec((float)LuaApi.number(args, 1), (float)LuaApi.number(args, 2)));
      LuaApi.bind(vec2f, "empty", args -> vec(0.0, 0.0));
      types.set("vec2f", vec2f);
      types.set("vec3f", vectorType(false, true));
      types.set("vec3d", vectorType(false, false));
      types.set("vec3i", vectorType(true, false));
      types.set("template", LuaRenderApi.templates());
      return types;
   }

   private static LuaTable vectorType(boolean integer, boolean singlePrecision) {
      LuaTable type = new LuaTable();
      LuaApi.bind(type, "empty", args -> vec(0.0, 0.0, 0.0));
      LuaApi.bind(type, "new", args -> {
         if (integer) {
            return vec(args.checkint(1), args.checkint(2), args.checkint(3));
         }

         double x = LuaApi.number(args, 1);
         double y = LuaApi.number(args, 2);
         double z = LuaApi.number(args, 3);
         return singlePrecision ? vec((float)x, (float)y, (float)z) : vec(x, y, z);
      });
      return type;
   }

   private static LuaTable constants(Enum<?>[] values) {
      LuaTable table = new LuaTable();

      for (Enum<?> value : values) {
         table.set(value.name(), value.ordinal());
      }

      return table;
   }

   private static LuaTable constants(String... values) {
      LuaTable table = new LuaTable();

      for (int index = 0; index < values.length; index++) {
         table.set(values[index], index);
      }

      return table;
   }
}
