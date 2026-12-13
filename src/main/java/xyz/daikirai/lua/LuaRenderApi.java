package xyz.daikirai.lua;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.UI;

import static xyz.daikirai.lua.LuaApi.bind;
import static xyz.daikirai.lua.LuaApi.number;

final class LuaRenderApi {
    private static final String[] SHAPES = {"rect", "gradient", "rounded_rect", "outlined_rounded_rect", "text", "triangle"};
    private static UI ui;
    private static boolean rendering;
    private static Effect effect = Effect.NONE;

    private enum Effect { NONE, SHADOW, BLUR }

    private LuaRenderApi() {}

    static void render(String event, LuaTable data, boolean overlay) {
        if (!LuaScripts.hasHandler(event)) return;
        if (overlay && ui == null) ui = new UI();
        rendering = true;
        GlStateManager.pushMatrix();
        if (overlay) ui.begin();
        try {
            LuaScripts.dispatch(event, data);
        } finally {
            if (overlay) ui.end();
            else {
                GlStateManager.enableDepth();
                GlStateManager.enableTexture2D();
                GlStateManager.disableBlend();
                GlStateManager.resetColor();
            }
            GlStateManager.popMatrix();
            rendering = false;
        }
    }

    static void effects(float partialTicks) {
        if (!LuaScripts.hasHandler("on_effect_render")) return;
        xyz.daikirai.gui.onyx.render.Blur.prepare();
        LuaTable data = new LuaTable();
        data.set("partial_ticks", partialTicks);
        try {
            data.set("blur", LuaValue.FALSE);
            effect = Effect.SHADOW;
            render("on_effect_render", data, true);
            LuaTable blur = new LuaTable();
            blur.set("partial_ticks", partialTicks);
            blur.set("blur", LuaValue.TRUE);
            effect = Effect.BLUR;
            render("on_effect_render", blur, true);
        } finally {
            effect = Effect.NONE;
        }
    }

    static void install(LuaRuntime runtime) {
        LuaTable render = new LuaTable();
        LuaTable immediate = new LuaTable();
        bind(immediate, "rect", args -> draw(0, args));
        bind(immediate, "gradient_rect", args -> draw(1, args));
        bind(immediate, "rounded_rect", args -> draw(2, args));
        bind(immediate, "outline_rounded_rect", args -> draw(3, args));
        bind(immediate, "text", args -> draw(4, args));
        bind(immediate, "triangle", args -> draw(5, args));
        bind(immediate, "minecraft_text", args -> {
            requireRender();
            Minecraft.getMinecraft().fontRendererObj.drawString(args.checkjstring(1), f(args, 2), f(args, 3),
                    args.checkint(4), args.optboolean(5, false));
            return LuaValue.NIL;
        });

        LuaTable batched = new LuaTable();
        bind(batched, "render_batch", args -> {
            drawBatch(args.checkint(1), args.checktable(2));
            return LuaValue.NIL;
        });
        bind(batched, "prepare_batch", args -> {
            int kind = args.checkint(1);
            LuaTable batch = new LuaTable();
            LuaTable entries = new LuaTable();
            bind(batch, "add", values -> {
                entries.set(entries.length() + 1, values.checktable(values.narg()));
                return LuaValue.NIL;
            });
            bind(batch, "render", values -> {
                drawBatch(kind, entries);
                return LuaValue.NIL;
            });
            bind(batch, "clear", values -> {
                for (int index = entries.length(); index > 0; index--) entries.set(index, LuaValue.NIL);
                return LuaValue.NIL;
            });
            return batch;
        });

        LuaTable state = new LuaTable();
        state(state, "enable_depth", GlStateManager::enableDepth);
        state(state, "disable_depth", GlStateManager::disableDepth);
        state(state, "enable_blend", GlStateManager::enableBlend);
        state(state, "disable_blend", GlStateManager::disableBlend);
        bind(state, "blend_func", args -> {
            requireRender();
            GlStateManager.blendFunc(args.checkint(1), args.checkint(2));
            return LuaValue.NIL;
        });
        bind(state, "blend_func_separate", args -> {
            requireRender();
            GlStateManager.tryBlendFuncSeparate(args.checkint(1), args.checkint(2), args.checkint(3), args.checkint(4));
            return LuaValue.NIL;
        });
        render.set("immediate", immediate);
        render.set("batched", batched);
        render.set("state", state);
        runtime.add("render", render);

        LuaTable font = new LuaTable();
        bind(font, "minecraft_width", args -> LuaValue.valueOf(Minecraft.getMinecraft().fontRendererObj.getStringWidth(args.checkjstring(1))));
        bind(font, "minecraft_height", args -> LuaValue.valueOf(Minecraft.getMinecraft().fontRendererObj.FONT_HEIGHT));
        bind(font, "width", args -> LuaValue.valueOf(Minecraft.getMinecraft().fontRendererObj.getStringWidth(args.checkjstring(3))
                * f(args, 2) / Minecraft.getMinecraft().fontRendererObj.FONT_HEIGHT));
        bind(font, "height", args -> LuaValue.valueOf(f(args, args.narg())));
        runtime.add("font", font);
    }

    static LuaTable templates() {
        LuaTable result = new LuaTable();
        for (int index = 0; index < SHAPES.length; index++) {
            LuaTable type = new LuaTable();
            bind(type, "new", args -> {
                LuaTable template = new LuaTable();
                for (int arg = 1; arg <= args.narg(); arg++) template.set(arg, args.arg(arg));
                return template;
            });
            result.set(SHAPES[index], type);
        }
        return result;
    }

    private static void state(LuaTable table, String name, Runnable action) {
        bind(table, name, args -> {
            requireRender();
            action.run();
            return LuaValue.NIL;
        });
    }

    private static void drawBatch(int type, LuaTable entries) {
        for (int index = 1; index <= entries.length(); index++) {
            LuaTable entry = entries.get(index).checktable();
            LuaValue[] values = new LuaValue[entry.length()];
            for (int arg = 0; arg < values.length; arg++) values[arg] = entry.get(arg + 1);
            draw(type, LuaValue.varargsOf(values));
        }
    }

    private static LuaValue draw(int type, Varargs args) {
        requireRender();
        if (ui == null) ui = new UI();
        switch (type) {
            case 0:
                rectangle(args, 0, 5);
                break;
            case 1:
                int from = args.checkint(5);
                int to = args.checkint(6);
                boolean vertical = args.optboolean(7, true);
                ui.gradient4(f(args, 1), f(args, 2), f(args, 3), f(args, 4), 0, from,
                        vertical ? from : to, to, vertical ? to : from);
                break;
            case 2:
                rectangle(args, f(args, 5), 6);
                break;
            case 3:
                ui.outline(f(args, 1), f(args, 2), f(args, 3), f(args, 4), f(args, 5), f(args, 6), args.checkint(7));
                break;
            case 4:
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(f(args, 4), f(args, 5), 0);
                    float scale = f(args, 3) / Minecraft.getMinecraft().fontRendererObj.FONT_HEIGHT;
                    GlStateManager.scale(scale, scale, 1);
                    Minecraft.getMinecraft().fontRendererObj.drawString(args.checkjstring(2), 0, 0,
                            args.checkint(6), args.optboolean(7, false));
                } finally {
                    GlStateManager.popMatrix();
                }
                break;
            case 5:
                triangle(args);
                break;
            default:
                throw new LuaError("Unknown render template");
        }
        return LuaValue.NIL;
    }

    private static void rectangle(Varargs args, float radius, int colorIndex) {
        float x = f(args, 1);
        float y = f(args, 2);
        float width = f(args, 3);
        float height = f(args, 4);
        int color = args.checkint(colorIndex);
        switch (effect) {
            case SHADOW:
                ui.softShadow(x, y, width, height, radius, 6, color & 0x66000000);
                break;
            case BLUR:
                ui.frost(x, y, width, height, radius, color, 0);
                break;
            default:
                if (radius == 0) ui.rect(x, y, width, height, color);
                else ui.rounded(x, y, width, height, radius, color);
        }
    }

    private static void triangle(Varargs args) {
        float[] xy = {f(args, 1), f(args, 2), f(args, 3), f(args, 4), f(args, 5), f(args, 6)};
        int color = args.checkint(7);
        GlStateManager.disableTexture2D();
        try {
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer buffer = tessellator.getWorldRenderer();
            buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
            for (int index = 0; index < xy.length; index += 2) {
                buffer.pos(xy[index], xy[index + 1], 0).color(color >> 16 & 255, color >> 8 & 255,
                        color & 255, color >>> 24).endVertex();
            }
            tessellator.draw();
        } finally {
            GlStateManager.enableTexture2D();
        }
    }

    private static void requireRender() {
        if (!rendering) throw new LuaError("Rendering requires a render callback");
    }

    private static float f(Varargs args, int index) {
        return (float) number(args, index);
    }
}
