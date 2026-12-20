package xyz.daikirai.lua;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C00PacketKeepAlive;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;
import net.minecraft.network.play.client.C16PacketClientStatus.EnumState;
import net.minecraft.network.play.server.S00PacketKeepAlive;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import net.minecraft.network.play.server.S48PacketResourcePackSend;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import xyz.daikirai.mixin.LuaMotionPacketAccess;
import xyz.daikirai.mixin.LuaPlacementPacketAccess;
import xyz.daikirai.util.PacketUtils;

final class LuaPackets {
   private static final Minecraft MC = Minecraft.func_71410_x();
   private static volatile boolean inbound;
   private static int depth;

   private LuaPackets() {
   }

   static void refresh() {
      inbound = LuaScripts.hasHandler("on_packet_receive");
   }

   static boolean outbound(Packet<?> packet) {
      return MC.func_152345_ab() && depth < 4 && LuaScripts.hasHandler("on_packet_send")
         ? dispatch(packet, EnumPacketDirection.SERVERBOUND, "on_packet_send")
         : true;
   }

   static boolean deferInbound(Packet packet, INetHandler handler) {
      if (inbound && handler instanceof NetHandlerPlayClient && EnumConnectionState.func_150752_a(packet) == EnumConnectionState.PLAY) {
         if (MC.func_152345_ab()) {
            if (dispatch(packet, EnumPacketDirection.CLIENTBOUND, "on_packet_receive")) {
               packet.func_148833_a(handler);
            }
         } else {
            MC.func_152344_a(() -> {
               if (MC.func_147114_u() == handler && dispatch(packet, EnumPacketDirection.CLIENTBOUND, "on_packet_receive")) {
                  packet.func_148833_a(handler);
               }
            });
         }

         return true;
      } else {
         return false;
      }
   }

   private static boolean dispatch(Packet<?> packet, EnumPacketDirection direction, String callback) {
      if (EnumConnectionState.func_150752_a(packet) != EnumConnectionState.PLAY) {
         return true;
      }

      Integer id = EnumConnectionState.PLAY.func_179246_a(direction, packet);
      if (id == null) {
         return true;
      }

      LuaTable event = describe(packet);
      event.set("packet_id", id);
      event.set("cancel", LuaValue.FALSE);
      depth++;

      try {
         LuaScripts.dispatch(callback, event);
         if (event.rawget("cancel").toboolean()) {
            return false;
         }

         if (direction == EnumPacketDirection.SERVERBOUND) {
            apply(packet, event);
         }

         return true;
      } finally {
         depth--;
      }
   }

   private static LuaTable describe(Packet<?> packet) {
      LuaTable event = new LuaTable();
      if (packet instanceof C03PacketPlayer) {
         C03PacketPlayer motion = (C03PacketPlayer)packet;
         if (motion.func_149466_j()) {
            setPosition(event, motion.func_149464_c(), motion.func_149467_d(), motion.func_149472_e());
         }

         if (motion.func_149463_k()) {
            event.set("yaw", motion.func_149462_g());
            event.set("pitch", motion.func_149470_h());
         }

         event.set("on_ground", LuaValue.valueOf(motion.func_149465_i()));
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         C08PacketPlayerBlockPlacement placement = (C08PacketPlayerBlockPlacement)packet;
         BlockPos pos = placement.func_179724_a();
         setPosition(event, pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
         event.set("direction", placement.func_149568_f());
         event.set("facing_x", placement.func_149573_h());
         event.set("facing_y", placement.func_149569_i());
         event.set("facing_z", placement.func_149575_j());
      } else if (packet instanceof C09PacketHeldItemChange) {
         event.set("slot", ((C09PacketHeldItemChange)packet).func_149614_c());
      } else if (packet instanceof C01PacketChatMessage) {
         event.set("message", ((C01PacketChatMessage)packet).func_149439_c());
      } else if (packet instanceof S08PacketPlayerPosLook) {
         S08PacketPlayerPosLook pos = (S08PacketPlayerPosLook)packet;
         setPosition(event, pos.func_148932_c(), pos.func_148928_d(), pos.func_148933_e());
         event.set("yaw", pos.func_148931_f());
         event.set("pitch", pos.func_148930_g());
      } else if (packet instanceof S12PacketEntityVelocity) {
         S12PacketEntityVelocity velocity = (S12PacketEntityVelocity)packet;
         event.set("entity_id", velocity.func_149412_c());
         setPosition(event, velocity.func_149411_d(), velocity.func_149410_e(), velocity.func_149409_f());
      } else if (packet instanceof S02PacketChat) {
         event.set("message", ((S02PacketChat)packet).func_148915_c().func_150254_d());
      } else if (packet instanceof S00PacketKeepAlive) {
         event.set("id", ((S00PacketKeepAlive)packet).func_149134_c());
      } else if (packet instanceof S27PacketExplosion) {
         S27PacketExplosion explosion = (S27PacketExplosion)packet;
         setPosition(event, explosion.func_149148_f(), explosion.func_149143_g(), explosion.func_149145_h());
         event.set("strength", explosion.func_149146_i());
         event.set("relative_x", explosion.func_149149_c());
         event.set("relative_y", explosion.func_149144_d());
         event.set("relative_z", explosion.func_149147_e());
      } else if (packet instanceof S32PacketConfirmTransaction) {
         S32PacketConfirmTransaction transaction = (S32PacketConfirmTransaction)packet;
         event.set("window_id", transaction.func_148889_c());
         event.set("action_number", transaction.func_148890_d());
         event.set("accepted", LuaValue.valueOf(transaction.func_148888_e()));
      } else if (packet instanceof S48PacketResourcePackSend) {
         S48PacketResourcePackSend resourcePack = (S48PacketResourcePackSend)packet;
         event.set("url", resourcePack.func_179783_a());
         event.set("hash", resourcePack.func_179784_b());
      } else if (packet instanceof C07PacketPlayerDigging) {
         C07PacketPlayerDigging digging = (C07PacketPlayerDigging)packet;
         BlockPos position = digging.func_179715_a();
         setPosition(event, position.func_177958_n(), position.func_177956_o(), position.func_177952_p());
         event.set("status", digging.func_180762_c().ordinal());
         event.set("facing", digging.func_179714_b().func_176745_a());
      } else if (packet instanceof C00PacketKeepAlive) {
         event.set("key", ((C00PacketKeepAlive)packet).func_149460_c());
      } else if (packet instanceof C0EPacketClickWindow) {
         C0EPacketClickWindow click = (C0EPacketClickWindow)packet;
         event.set("window_id", click.func_149548_c());
         event.set("slot", click.func_149544_d());
         event.set("button", click.func_149543_e());
         event.set("action", click.func_149547_f());
         event.set("mode", click.func_149542_h());
      } else if (packet instanceof C0FPacketConfirmTransaction) {
         C0FPacketConfirmTransaction transaction = (C0FPacketConfirmTransaction)packet;
         event.set("window_id", transaction.func_149532_c());
         event.set("uid", transaction.func_149533_d());
      }

      return event;
   }

   private static void apply(Packet<?> packet, LuaTable event) {
      if (packet instanceof C03PacketPlayer) {
         C03PacketPlayer motion = (C03PacketPlayer)packet;
         LuaMotionPacketAccess access = (LuaMotionPacketAccess)motion;
         if (motion.func_149466_j()) {
            access.lua$x(finite(event, "x", motion.func_149464_c()));
            access.lua$y(finite(event, "y", motion.func_149467_d()));
            access.lua$z(finite(event, "z", motion.func_149472_e()));
         }

         if (motion.func_149463_k()) {
            access.lua$yaw((float)finite(event, "yaw", motion.func_149462_g()));
            access.lua$pitch((float)finite(event, "pitch", motion.func_149470_h()));
         }

         LuaValue ground = event.rawget("on_ground");
         if (ground.isboolean()) {
            access.lua$ground(ground.toboolean());
         }
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         C08PacketPlayerBlockPlacement placement = (C08PacketPlayerBlockPlacement)packet;
         LuaPlacementPacketAccess access = (LuaPlacementPacketAccess)placement;
         BlockPos pos = placement.func_179724_a();
         access.lua$position(
            new BlockPos(finite(event, "x", pos.func_177958_n()), finite(event, "y", pos.func_177956_o()), finite(event, "z", pos.func_177952_p()))
         );
         int direction = (int)finite(event, "direction", placement.func_149568_f());
         if (direction >= 0 && direction <= 5 || direction == 255) {
            access.lua$direction(direction);
         }

         access.lua$offsetX((float)finite(event, "facing_x", placement.func_149573_h()));
         access.lua$offsetY((float)finite(event, "facing_y", placement.func_149569_i()));
         access.lua$offsetZ((float)finite(event, "facing_z", placement.func_149575_j()));
      }
   }

   private static void setPosition(LuaTable event, double x, double y, double z) {
      event.set("x", (double)x);
      event.set("y", (double)y);
      event.set("z", (double)z);
   }

   static double finite(LuaTable event, String field, double fallback) {
      LuaValue value = event.rawget(field);
      double result = value.isnumber() ? value.todouble() : fallback;
      return Double.isFinite(result) ? result : fallback;
   }

   static LuaValue send(Varargs args, boolean withoutEvents) {
      if (MC.field_71439_g != null && MC.func_147114_u() != null) {
         LuaTable fields = args.checktable(2);
         Packet<?> packet;
         switch (args.checkint(1)) {
            case 1:
               packet = new C01PacketChatMessage(fields.get(1).checkjstring());
               break;
            case 2:
               Entity target = MC.field_71441_e.func_73045_a(fields.get(1).checkint());
               if (target == null) {
                  throw new LuaError("Unknown entity");
               }

               LuaValue interaction = fields.get(2);
               packet = interaction.istable()
                  ? new C02PacketUseEntity(target, LuaValueTypes.vec(interaction))
                  : new C02PacketUseEntity(target, enumAt(Action.values(), interaction));
               break;
            case 3:
               packet = new C03PacketPlayer(fields.get(1).checkboolean());
               break;
            case 4:
               packet = new C04PacketPlayerPosition(field(fields, 1), field(fields, 2), field(fields, 3), fields.get(4).checkboolean());
               break;
            case 5:
               packet = new C05PacketPlayerLook((float)field(fields, 1), (float)field(fields, 2), fields.get(3).checkboolean());
               break;
            case 6:
               packet = new C06PacketPlayerPosLook(
                  field(fields, 1), field(fields, 2), field(fields, 3), (float)field(fields, 4), (float)field(fields, 5), fields.get(6).checkboolean()
               );
               break;
            case 7:
               packet = new C07PacketPlayerDigging(
                  enumAt(net.minecraft.network.play.client.C07PacketPlayerDigging.Action.values(), fields.get(1)),
                  LuaValueTypes.pos(fields.get(2)),
                  enumAt(EnumFacing.values(), fields.get(3))
               );
               break;
            case 8:
            case 12:
            case 14:
            case 15:
            case 16:
            case 17:
            case 18:
            case 19:
            case 20:
            case 21:
            default:
               throw new LuaError("Unsupported outbound packet constructor: " + args.checkint(1));
            case 9:
               int slot = fields.get(1).checkint();
               if (slot < 0 || slot > 8) {
                  throw new LuaError("Invalid hotbar slot");
               }

               packet = new C09PacketHeldItemChange(slot);
               break;
            case 10:
               packet = new C0APacketAnimation();
               break;
            case 11:
               Entity actor = MC.field_71441_e.func_73045_a(fields.get(1).checkint());
               if (actor == null) {
                  throw new LuaError("Unknown entity");
               }

               packet = new C0BPacketEntityAction(
                  actor, enumAt(net.minecraft.network.play.client.C0BPacketEntityAction.Action.values(), fields.get(2)), fields.get(3).optint(0)
               );
               break;
            case 13:
               packet = new C0DPacketCloseWindow(fields.get(1).checkint());
               break;
            case 22:
               packet = new C16PacketClientStatus(enumAt(EnumState.values(), fields.get(1)));
         }

         if (withoutEvents) {
            PacketUtils.sendNoEvent(packet);
         } else {
            MC.func_147114_u().func_147297_a(packet);
         }

         return LuaValue.NIL;
      } else {
         return LuaValue.NIL;
      }
   }

   private static double field(LuaTable fields, int index) {
      return LuaApi.number(fields.get(index), 1);
   }

   private static <E> E enumAt(E[] values, LuaValue value) {
      int index = value.checkint();
      if (index >= 0 && index < values.length) {
         return values[index];
      } else {
         throw new LuaError("Invalid enum value");
      }
   }
}
