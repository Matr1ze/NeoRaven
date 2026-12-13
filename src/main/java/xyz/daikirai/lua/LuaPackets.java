package xyz.daikirai.lua;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.*;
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

import static xyz.daikirai.lua.LuaApi.number;

final class LuaPackets {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static volatile boolean inbound;
    private static int depth;

    private LuaPackets() {}

    static void refresh() {
        inbound = LuaScripts.hasHandler("on_packet_receive");
    }

    static boolean outbound(Packet<?> packet) {
        if (!MC.isCallingFromMinecraftThread() || depth >= 4 || !LuaScripts.hasHandler("on_packet_send")) return true;
        return dispatch(packet, EnumPacketDirection.SERVERBOUND, "on_packet_send");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static boolean deferInbound(Packet packet, INetHandler handler) {
        if (!inbound || !(handler instanceof NetHandlerPlayClient)
                || EnumConnectionState.getFromPacket(packet) != EnumConnectionState.PLAY) return false;
        if (MC.isCallingFromMinecraftThread()) {
            if (dispatch(packet, EnumPacketDirection.CLIENTBOUND, "on_packet_receive")) packet.processPacket(handler);
        } else {
            MC.addScheduledTask(() -> {
                if (MC.getNetHandler() == handler && dispatch(packet, EnumPacketDirection.CLIENTBOUND, "on_packet_receive")) {
                    packet.processPacket(handler);
                }
            });
        }
        return true;
    }

    private static boolean dispatch(Packet<?> packet, EnumPacketDirection direction, String callback) {
        if (EnumConnectionState.getFromPacket(packet) != EnumConnectionState.PLAY) return true;
        Integer id = EnumConnectionState.PLAY.getPacketId(direction, packet);
        if (id == null) return true;
        LuaTable event = describe(packet);
        event.set("packet_id", id.intValue());
        event.set("cancel", LuaValue.FALSE);
        depth++;
        try {
            LuaScripts.dispatch(callback, event);
            if (event.rawget("cancel").toboolean()) return false;
            if (direction == EnumPacketDirection.SERVERBOUND) apply(packet, event);
            return true;
        } finally {
            depth--;
        }
    }

    private static LuaTable describe(Packet<?> packet) {
        LuaTable event = new LuaTable();
        if (packet instanceof C03PacketPlayer) {
            C03PacketPlayer motion = (C03PacketPlayer) packet;
            if (motion.isMoving()) setPosition(event, motion.getPositionX(), motion.getPositionY(), motion.getPositionZ());
            if (motion.getRotating()) {
                event.set("yaw", motion.getYaw());
                event.set("pitch", motion.getPitch());
            }
            event.set("on_ground", LuaValue.valueOf(motion.isOnGround()));
        } else if (packet instanceof C08PacketPlayerBlockPlacement) {
            C08PacketPlayerBlockPlacement placement = (C08PacketPlayerBlockPlacement) packet;
            BlockPos pos = placement.getPosition();
            setPosition(event, pos.getX(), pos.getY(), pos.getZ());
            event.set("direction", placement.getPlacedBlockDirection());
            event.set("facing_x", placement.getPlacedBlockOffsetX());
            event.set("facing_y", placement.getPlacedBlockOffsetY());
            event.set("facing_z", placement.getPlacedBlockOffsetZ());
        } else if (packet instanceof C09PacketHeldItemChange) {
            event.set("slot", ((C09PacketHeldItemChange) packet).getSlotId());
        } else if (packet instanceof C01PacketChatMessage) {
            event.set("message", ((C01PacketChatMessage) packet).getMessage());
        } else if (packet instanceof S08PacketPlayerPosLook) {
            S08PacketPlayerPosLook pos = (S08PacketPlayerPosLook) packet;
            setPosition(event, pos.getX(), pos.getY(), pos.getZ());
            event.set("yaw", pos.getYaw());
            event.set("pitch", pos.getPitch());
        } else if (packet instanceof S12PacketEntityVelocity) {
            S12PacketEntityVelocity velocity = (S12PacketEntityVelocity) packet;
            event.set("entity_id", velocity.getEntityID());
            setPosition(event, velocity.getMotionX(), velocity.getMotionY(), velocity.getMotionZ());
        } else if (packet instanceof S02PacketChat) {
            event.set("message", ((S02PacketChat) packet).getChatComponent().getFormattedText());
        } else if (packet instanceof S00PacketKeepAlive) {
            event.set("id", ((S00PacketKeepAlive) packet).func_149134_c());
        } else if (packet instanceof S27PacketExplosion) {
            S27PacketExplosion explosion = (S27PacketExplosion) packet;
            setPosition(event, explosion.getX(), explosion.getY(), explosion.getZ());
            event.set("strength", explosion.getStrength());
            event.set("relative_x", explosion.func_149149_c());
            event.set("relative_y", explosion.func_149144_d());
            event.set("relative_z", explosion.func_149147_e());
        } else if (packet instanceof S32PacketConfirmTransaction) {
            S32PacketConfirmTransaction transaction = (S32PacketConfirmTransaction) packet;
            event.set("window_id", transaction.getWindowId());
            event.set("action_number", transaction.getActionNumber());
            event.set("accepted", LuaValue.valueOf(transaction.func_148888_e()));
        } else if (packet instanceof S48PacketResourcePackSend) {
            S48PacketResourcePackSend resourcePack = (S48PacketResourcePackSend) packet;
            event.set("url", resourcePack.getURL());
            event.set("hash", resourcePack.getHash());
        } else if (packet instanceof C07PacketPlayerDigging) {
            C07PacketPlayerDigging digging = (C07PacketPlayerDigging) packet;
            BlockPos position = digging.getPosition();
            setPosition(event, position.getX(), position.getY(), position.getZ());
            event.set("status", digging.getStatus().ordinal());
            event.set("facing", digging.getFacing().getIndex());
        } else if (packet instanceof C00PacketKeepAlive) {
            event.set("key", ((C00PacketKeepAlive) packet).getKey());
        } else if (packet instanceof C0EPacketClickWindow) {
            C0EPacketClickWindow click = (C0EPacketClickWindow) packet;
            event.set("window_id", click.getWindowId());
            event.set("slot", click.getSlotId());
            event.set("button", click.getUsedButton());
            event.set("action", click.getActionNumber());
            event.set("mode", click.getMode());
        } else if (packet instanceof C0FPacketConfirmTransaction) {
            C0FPacketConfirmTransaction transaction = (C0FPacketConfirmTransaction) packet;
            event.set("window_id", transaction.getWindowId());
            event.set("uid", transaction.getUid());
        }
        return event;
    }

    private static void apply(Packet<?> packet, LuaTable event) {
        if (packet instanceof C03PacketPlayer) {
            C03PacketPlayer motion = (C03PacketPlayer) packet;
            LuaMotionPacketAccess access = (LuaMotionPacketAccess) motion;
            if (motion.isMoving()) {
                access.lua$x(finite(event, "x", motion.getPositionX()));
                access.lua$y(finite(event, "y", motion.getPositionY()));
                access.lua$z(finite(event, "z", motion.getPositionZ()));
            }
            if (motion.getRotating()) {
                access.lua$yaw((float) finite(event, "yaw", motion.getYaw()));
                access.lua$pitch((float) finite(event, "pitch", motion.getPitch()));
            }
            LuaValue ground = event.rawget("on_ground");
            if (ground.isboolean()) access.lua$ground(ground.toboolean());
        } else if (packet instanceof C08PacketPlayerBlockPlacement) {
            C08PacketPlayerBlockPlacement placement = (C08PacketPlayerBlockPlacement) packet;
            LuaPlacementPacketAccess access = (LuaPlacementPacketAccess) placement;
            BlockPos pos = placement.getPosition();
            access.lua$position(new BlockPos(finite(event, "x", pos.getX()), finite(event, "y", pos.getY()),
                    finite(event, "z", pos.getZ())));
            int direction = (int) finite(event, "direction", placement.getPlacedBlockDirection());
            if ((direction >= 0 && direction <= 5) || direction == 255) access.lua$direction(direction);
            access.lua$offsetX((float) finite(event, "facing_x", placement.getPlacedBlockOffsetX()));
            access.lua$offsetY((float) finite(event, "facing_y", placement.getPlacedBlockOffsetY()));
            access.lua$offsetZ((float) finite(event, "facing_z", placement.getPlacedBlockOffsetZ()));
        }
    }

    private static void setPosition(LuaTable event, double x, double y, double z) {
        event.set("x", x);
        event.set("y", y);
        event.set("z", z);
    }

    static double finite(LuaTable event, String field, double fallback) {
        LuaValue value = event.rawget(field);
        double result = value.isnumber() ? value.todouble() : fallback;
        return Double.isFinite(result) ? result : fallback;
    }

    static LuaValue send(Varargs args, boolean withoutEvents) {
        if (MC.thePlayer == null || MC.getNetHandler() == null) return LuaValue.NIL;
        LuaTable fields = args.checktable(2);
        Packet<?> packet;
        switch (args.checkint(1)) {
            case 0x01:
                packet = new C01PacketChatMessage(fields.get(1).checkjstring());
                break;
            case 0x02:
                Entity target = MC.theWorld.getEntityByID(fields.get(1).checkint());
                if (target == null) throw new LuaError("Unknown entity");
                LuaValue interaction = fields.get(2);
                packet = interaction.istable() ? new C02PacketUseEntity(target, LuaValueTypes.vec(interaction))
                        : new C02PacketUseEntity(target, enumAt(C02PacketUseEntity.Action.values(), interaction));
                break;
            case 0x03:
                packet = new C03PacketPlayer(fields.get(1).checkboolean());
                break;
            case 0x04:
                packet = new C03PacketPlayer.C04PacketPlayerPosition(field(fields, 1), field(fields, 2),
                        field(fields, 3), fields.get(4).checkboolean());
                break;
            case 0x05:
                packet = new C03PacketPlayer.C05PacketPlayerLook((float) field(fields, 1), (float) field(fields, 2),
                        fields.get(3).checkboolean());
                break;
            case 0x06:
                packet = new C03PacketPlayer.C06PacketPlayerPosLook(field(fields, 1), field(fields, 2), field(fields, 3),
                        (float) field(fields, 4), (float) field(fields, 5), fields.get(6).checkboolean());
                break;
            case 0x07:
                packet = new C07PacketPlayerDigging(enumAt(C07PacketPlayerDigging.Action.values(), fields.get(1)),
                        LuaValueTypes.pos(fields.get(2)), enumAt(EnumFacing.values(), fields.get(3)));
                break;
            case 0x09:
                int slot = fields.get(1).checkint();
                if (slot < 0 || slot > 8) throw new LuaError("Invalid hotbar slot");
                packet = new C09PacketHeldItemChange(slot);
                break;
            case 0x0A:
                packet = new C0APacketAnimation();
                break;
            case 0x0B:
                Entity actor = MC.theWorld.getEntityByID(fields.get(1).checkint());
                if (actor == null) throw new LuaError("Unknown entity");
                packet = new C0BPacketEntityAction(actor, enumAt(C0BPacketEntityAction.Action.values(), fields.get(2)),
                        fields.get(3).optint(0));
                break;
            case 0x0D:
                packet = new C0DPacketCloseWindow(fields.get(1).checkint());
                break;
            case 0x16:
                packet = new C16PacketClientStatus(enumAt(C16PacketClientStatus.EnumState.values(), fields.get(1)));
                break;
            default:
                throw new LuaError("Unsupported outbound packet constructor: " + args.checkint(1));
        }
        if (withoutEvents) PacketUtils.sendNoEvent(packet);
        else MC.getNetHandler().addToSendQueue(packet);
        return LuaValue.NIL;
    }

    private static double field(LuaTable fields, int index) {
        return number(fields.get(index), 1);
    }

    private static <E> E enumAt(E[] values, LuaValue value) {
        int index = value.checkint();
        if (index < 0 || index >= values.length) throw new LuaError("Invalid enum value");
        return values[index];
    }
}
