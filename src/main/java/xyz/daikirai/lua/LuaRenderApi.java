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
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.UI;

final class LuaRenderApi {
   private static final String[] SHAPES = new String[]{"rect", "gradient", "rounded_rect", "outlined_rounded_rect", "text", "triangle"};
   private static UI ui;
   private static boolean rendering;
   private static LuaRenderApi.Effect effect = LuaRenderApi.Effect.NONE;

   private LuaRenderApi() {
   }

   static void render(String event, LuaTable data, boolean overlay) {
      if (LuaScripts.hasHandler(event)) {
         if (overlay && ui == null) {
            ui = new UI();
         }

         rendering = true;
         GlStateManager.func_179094_E();
         if (overlay) {
            ui.begin();
         }

         try {
            LuaScripts.dispatch(event, data);
         } finally {
            if (overlay) {
               ui.end();
            } else {
               GlStateManager.func_179126_j();
               GlStateManager.func_179098_w();
               GlStateManager.func_179084_k();
               GlStateManager.func_179117_G();
            }

            GlStateManager.func_179121_F();
            rendering = false;
         }
      }
   }

   static void effects(float partialTicks) {
      if (LuaScripts.hasHandler("on_effect_render")) {
         Blur.prepare();
         LuaTable data = new LuaTable();
         data.set("partial_ticks", partialTicks);

         try {
            data.set("blur", LuaValue.FALSE);
            effect = LuaRenderApi.Effect.SHADOW;
            render("on_effect_render", data, true);
            LuaTable blur = new LuaTable();
            blur.set("partial_ticks", partialTicks);
            blur.set("blur", LuaValue.TRUE);
            effect = LuaRenderApi.Effect.BLUR;
            render("on_effect_render", blur, true);
         } finally {
            effect = LuaRenderApi.Effect.NONE;
         }
      }
   }

   static void install(LuaRuntime runtime) {
      LuaTable render = new LuaTable();
      LuaTable immediate = new LuaTable();
      LuaApi.bind(immediate, "rect", args -> draw(0, args));
      LuaApi.bind(immediate, "gradient_rect", args -> draw(1, args));
      LuaApi.bind(immediate, "rounded_rect", args -> draw(2, args));
      LuaApi.bind(immediate, "outline_rounded_rect", args -> draw(3, args));
      LuaApi.bind(immediate, "text", args -> draw(4, args));
      LuaApi.bind(immediate, "triangle", args -> draw(5, args));
      LuaApi.bind(immediate, "minecraft_text", args -> {
         requireRender();
         Minecraft.func_71410_x().field_71466_p.func_175065_a(args.checkjstring(1), f(args, 2), f(args, 3), args.checkint(4), args.optboolean(5, false));
         return LuaValue.NIL;
      });
      LuaTable batched = new LuaTable();
      LuaApi.bind(batched, "render_batch", args -> {
         drawBatch(args.checkint(1), args.checktable(2));
         return LuaValue.NIL;
      });
      LuaApi.bind(batched, "prepare_batch", args -> {
         int kind = args.checkint(1);
         LuaTable batch = new LuaTable();
         LuaTable entries = new LuaTable();
         LuaApi.bind(batch, "add", values -> {
            entries.set(entries.length() + 1, values.checktable(values.narg()));
            return LuaValue.NIL;
         });
         LuaApi.bind(batch, "render", values -> {
            drawBatch(kind, entries);
            return LuaValue.NIL;
         });
         LuaApi.bind(batch, "clear", values -> {
            for (int index = entries.length(); index > 0; index--) {
               entries.set(index, LuaValue.NIL);
            }

            return LuaValue.NIL;
         });
         return batch;
      });
      LuaTable state = new LuaTable();
      state(state, "enable_depth", GlStateManager::func_179126_j);
      state(state, "disable_depth", GlStateManager::func_179097_i);
      state(state, "enable_blend", GlStateManager::func_179147_l);
      state(state, "disable_blend", GlStateManager::func_179084_k);
      LuaApi.bind(state, "blend_func", args -> {
         requireRender();
         GlStateManager.func_179112_b(args.checkint(1), args.checkint(2));
         return LuaValue.NIL;
      });
      LuaApi.bind(state, "blend_func_separate", args -> {
         requireRender();
         GlStateManager.func_179120_a(args.checkint(1), args.checkint(2), args.checkint(3), args.checkint(4));
         return LuaValue.NIL;
      });
      render.set("immediate", immediate);
      render.set("batched", batched);
      render.set("state", state);
      runtime.add("render", render);
      LuaTable font = new LuaTable();
      LuaApi.bind(font, "minecraft_width", args -> LuaValue.valueOf(Minecraft.func_71410_x().field_71466_p.func_78256_a(args.checkjstring(1))));
      LuaApi.bind(font, "minecraft_height", args -> LuaValue.valueOf(Minecraft.func_71410_x().field_71466_p.field_78288_b));
      LuaApi.bind(
         font,
         "width",
         args -> LuaValue.valueOf(
            Minecraft.func_71410_x().field_71466_p.func_78256_a(args.checkjstring(3)) * f(args, 2) / Minecraft.func_71410_x().field_71466_p.field_78288_b
         )
      );
      LuaApi.bind(font, "height", args -> LuaValue.valueOf(f(args, args.narg())));
      runtime.add("font", font);
   }

   static LuaTable templates() {
      LuaTable result = new LuaTable();

      for (int index = 0; index < SHAPES.length; index++) {
         LuaTable type = new LuaTable();
         LuaApi.bind(type, "new", args -> {
            LuaTable template = new LuaTable();

            for (int arg = 1; arg <= args.narg(); arg++) {
               template.set(arg, args.arg(arg));
            }

            return template;
         });
         result.set(SHAPES[index], type);
      }

      return result;
   }

   private static void state(LuaTable table, String name, Runnable action) {
      LuaApi.bind(table, name, args -> {
         requireRender();
         action.run();
         return LuaValue.NIL;
      });
   }

   private static void drawBatch(int type, LuaTable entries) {
      for (int index = 1; index <= entries.length(); index++) {
         LuaTable entry = entries.get(index).checktable();
         LuaValue[] values = new LuaValue[entry.length()];

         for (int arg = 0; arg < values.length; arg++) {
            values[arg] = entry.get(arg + 1);
         }

         draw(type, LuaValue.varargsOf(values));
      }
   }

   private static LuaValue draw(int type, Varargs args) {
      requireRender();
      if (ui == null) {
         ui = new UI();
      }

      switch (type) {
         case 0:
            rectangle(args, 0.0F, 5);
            break;
         case 1:
            int from = args.checkint(5);
            int to = args.checkint(6);
            boolean vertical = args.optboolean(7, true);
            ui.gradient4(f(args, 1), f(args, 2), f(args, 3), f(args, 4), 0.0F, from, vertical ? from : to, to, vertical ? to : from);
            break;
         case 2:
            rectangle(args, f(args, 5), 6);
            break;
         case 3:
            ui.outline(f(args, 1), f(args, 2), f(args, 3), f(args, 4), f(args, 5), f(args, 6), args.checkint(7));
            break;
         case 4:
            GlStateManager.func_179094_E();

            try {
               GlStateManager.func_179109_b(f(args, 4), f(args, 5), 0.0F);
               float scale = f(args, 3) / Minecraft.func_71410_x().field_71466_p.field_78288_b;
               GlStateManager.func_179152_a(scale, scale, 1.0F);
               Minecraft.func_71410_x().field_71466_p.func_175065_a(args.checkjstring(2), 0.0F, 0.0F, args.checkint(6), args.optboolean(7, false));
               break;
            } finally {
               GlStateManager.func_179121_F();
            }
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
            ui.softShadow(x, y, width, height, radius, 6.0F, color & 1711276032);
            break;
         case BLUR:
            ui.frost(x, y, width, height, radius, color, 0.0F);
            break;
         default:
            if (radius == 0.0F) {
               ui.rect(x, y, width, height, color);
            } else {
               ui.rounded(x, y, width, height, radius, color);
            }
      }
   }

   private static void triangle(Varargs args) {
      float[] xy = new float[]{f(args, 1), f(args, 2), f(args, 3), f(args, 4), f(args, 5), f(args, 6)};
      int color = args.checkint(7);
      GlStateManager.func_179090_x();

      try {
         Tessellator tessellator = Tessellator.func_178181_a();
         WorldRenderer buffer = tessellator.func_178180_c();
         buffer.func_181668_a(4, DefaultVertexFormats.field_181706_f);

         for (int index = 0; index < xy.length; index += 2) {
            buffer.func_181662_b(xy[index], xy[index + 1], 0.0)
               .func_181669_b(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24)
               .func_181675_d();
         }

         tessellator.func_78381_a();
      } finally {
         GlStateManager.func_179098_w();
      }
   }

   private static void requireRender() {
      if (!rendering) {
         throw new LuaError("Rendering requires a render callback");
      }
   }

   private static float f(Varargs args, int index) {
      return (float)LuaApi.number(args, index);
   }

   private enum Effect {
      NONE,
      SHADOW,
      BLUR;
   }
}
