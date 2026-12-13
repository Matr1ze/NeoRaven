package xyz.daikirai.lua;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import xyz.daikirai.event.MotionEvent;

public final class LuaEvents {
    private static final Minecraft MC = Minecraft.getMinecraft();

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (MC.thePlayer == null) return;
        if (LuaScripts.hasHandler("on_tick")) LuaScripts.dispatch("on_tick", phase(event.phase == TickEvent.Phase.START));
        if (event.phase == TickEvent.Phase.END) LuaPackets.refresh();
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Pre event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            LuaRenderApi.effects(event.partialTicks);
            render("on_overlay_render", true, event.partialTicks);
        }
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            render("on_overlay_render", false, event.partialTicks);
        }
    }

    @SubscribeEvent
    public void world(RenderWorldLastEvent event) {
        render("on_world_render", true, event.partialTicks);
    }

    public static void motion(MotionEvent event, boolean pre) {
        if (!LuaScripts.hasHandler("on_update")) return;
        LuaTable data = phase(pre);
        data.set("x", event.x);
        data.set("y", event.y);
        data.set("z", event.z);
        data.set("yaw", event.yaw);
        data.set("pitch", event.pitch);
        data.set("ground", LuaValue.valueOf(event.onGround));
        LuaScripts.dispatch("on_update", data);
        if (pre) {
            event.x = LuaPackets.finite(data, "x", event.x);
            event.y = LuaPackets.finite(data, "y", event.y);
            event.z = LuaPackets.finite(data, "z", event.z);
            event.yaw = (float) LuaPackets.finite(data, "yaw", event.yaw);
            event.pitch = (float) LuaPackets.finite(data, "pitch", event.pitch);
            if (data.rawget("ground").isboolean()) event.onGround = data.rawget("ground").toboolean();
        }
    }

    public static double[] move(double x, double y, double z) {
        if (!LuaScripts.hasHandler("on_move")) return null;
        LuaTable data = LuaApi.table("x", x, "y", y, "z", z);
        LuaScripts.dispatch("on_move", data);
        double nextX = LuaPackets.finite(data, "x", x);
        double nextY = LuaPackets.finite(data, "y", y);
        double nextZ = LuaPackets.finite(data, "z", z);
        if (x == nextX && y == nextY && z == nextZ) return null;
        return new double[]{nextX, nextY, nextZ};
    }

    public static boolean send(Packet<?> packet) {
        return LuaPackets.outbound(packet);
    }

    public static boolean receive(Packet<?> packet, INetHandler handler) {
        return LuaPackets.deferInbound(packet, handler);
    }

    private static LuaTable phase(boolean pre) {
        LuaTable table = new LuaTable();
        table.set("pre", LuaValue.valueOf(pre));
        return table;
    }

    private static void render(String callback, boolean pre, float partialTicks) {
        if (MC.thePlayer == null || !LuaScripts.hasHandler(callback)) return;
        LuaTable table = phase(pre);
        table.set("partial_ticks", partialTicks);
        LuaRenderApi.render(callback, table, callback.equals("on_overlay_render"));
    }
}
