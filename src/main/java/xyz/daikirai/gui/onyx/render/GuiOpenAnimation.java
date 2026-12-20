package xyz.daikirai.gui.onyx.render;

import java.lang.ref.WeakReference;
import java.nio.Buffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.world.World;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.hud.FloatingChest;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class GuiOpenAnimation {
   private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);
   private static final Anim OPEN = new Anim(1.0F);
   private static GuiScreen screen;
   private static Framebuffer target;
   private static final int MAX_LEVELS = 8;
   private static final float OFFSET = 2.5F;
   private static final Framebuffer[] levels = new Framebuffer[8];
   private static Shader mixShader;
   private static Shader clickBlurShader;
   private static boolean blurTargetFailed;
   private static long lastFrame;
   private static float scale = 1.0F;
   private static boolean targetFailed;
   private static GuiScreen foreground;
   private static float backgroundAlpha = 1.0F;
   private static Framebuffer panelTarget;
   private static boolean captured;
   private static Class<?> panelType;
   private static WeakReference<World> panelWorld;
   private static long closingAt;
   private static float closingFrom;
   private static float closingDuration;
   private static final GuiOpenAnimation.Scrim SCRIM = new GuiOpenAnimation.Scrim();

   private GuiOpenAnimation() {
   }

   private static boolean supported(GuiScreen screen) {
      return screen instanceof GuiContainer || screen instanceof GuiIngameMenu;
   }

   private static float closingProgress(long now) {
      return closingAt == 0L ? 0.0F : Math.max(0.0F, closingFrom - (float)(now - closingAt) / (closingDuration * 1000000.0F));
   }

   public static void drawClosing() {
      if (closingAt != 0L) {
         Minecraft mc = Minecraft.func_71410_x();
         float raw = closingProgress(System.nanoTime());
         if (!(raw <= 0.0F)
            && mc.field_71462_r == null
            && mc.field_71441_e != null
            && panelWorld.get() == mc.field_71441_e
            && CustomGuiModule.animatesScreens()
            && CustomGuiModule.blurOpening()
            && OpenGlHelper.func_148822_b()
            && panelTarget != null
            && panelTarget.field_147621_c == mc.field_71443_c
            && panelTarget.field_147618_d == mc.field_71440_d) {
            float visible = ClickGuiBlur.eased(raw);
            Framebuffer previous = target;
            target = panelTarget;

            try {
               compositeBlurred(mc.field_71443_c, mc.field_71440_d, visible, ClickGuiBlur.zoom(visible), true);
            } finally {
               target = previous;
            }
         } else {
            closingAt = 0L;
         }
      }
   }

   public static void opened(GuiScreen next) {
      if (next != screen) {
         long now = System.nanoTime();
         boolean animate = CustomGuiModule.animatesScreens();
         boolean blur = animate && CustomGuiModule.blurOpening();
         float resume = blur && next != null && next.getClass() == panelType && panelWorld.get() == Minecraft.func_71410_x().field_71441_e
            ? closingProgress(now)
            : 0.0F;
         closingAt = 0L;
         if (next == null && captured && blur && screen != null && CustomGuiModule.openDuration() > 0.0F) {
            closingFrom = OPEN.progress();
            closingDuration = CustomGuiModule.openDuration();
            closingAt = now;
         }

         captured = false;
         screen = next;
         scale = 1.0F;
         lastFrame = 0L;
         animate &= supported(next);
         OPEN.set(animate ? 0.0F : 1.0F);
         if (animate) {
            OPEN.to(1.0F, CustomGuiModule.openDuration(), Ease.EMPHASIZED);
            if (resume > 0.0F) {
               OPEN.update(resume * CustomGuiModule.openDuration());
               scale = ClickGuiBlur.zoom(ClickGuiBlur.eased(resume));
               lastFrame = now;
            }
         }
      }
   }

   public static void reset() {
      closingAt = 0L;
      captured = false;
      panelType = null;
      panelWorld = null;
      if (panelTarget != null) {
         panelTarget.func_147608_a();
      }

      panelTarget = null;
      screen = null;
      scale = 1.0F;
      lastFrame = 0L;
      OPEN.set(1.0F);
      if (target != null) {
         target.func_147608_a();
         target = null;
      }

      releaseLevels();
      targetFailed = false;
      blurTargetFailed = false;
   }

   public static boolean drawTransition(GuiScreen gui, int mouseX, int mouseY, float partialTicks) {
      if (foreground != null) {
         return false;
      }

      if (ClickGuiBlur.enabled(gui)) {
         drawForeground(gui, mouseX(gui, mouseX), mouseY(gui, mouseY), partialTicks);
         return true;
      }

      if (supported(gui) && CustomGuiModule.animatesScreens()) {
         if (screen != gui) {
            opened(gui);
         }

         captured = false;
         boolean blur = CustomGuiModule.blurOpening();
         if (OPEN.isDone() && !blur) {
            return false;
         }

         if (gui != Minecraft.func_71410_x().field_71462_r || !WatermarkModule.replacesChestScreen() && !FloatingChest.replacesScreen()) {
            Framebuffer previous = target;
            if (blur) {
               target = panelTarget;
            }

            GuiFont.begin();

            try {
               long now = System.nanoTime();
               OPEN.update(lastFrame == 0L ? 16.0F : Math.min((float)(now - lastFrame) / 1000000.0F, 100.0F));
               lastFrame = now;
               if (OPEN.isDone() && !blur) {
                  scale = 1.0F;
                  return false;
               }

               float progress = blur ? ClickGuiBlur.eased(OPEN.progress()) : OPEN.value();
               scale = blur ? ClickGuiBlur.zoom(progress) : CustomGuiModule.openScale() + (1.0F - CustomGuiModule.openScale()) * progress;
               int x = mouseX(gui, mouseX);
               int y = mouseY(gui, mouseY);
               boolean fade = (blur || CustomGuiModule.openFade()) && !targetFailed && OpenGlHelper.func_148822_b();
               drawBackground(gui, fade ? progress : 1.0F);
               if (!fade || !capture(() -> drawForeground(gui, x, y, partialTicks))) {
                  drawScaled(gui, x, y, partialTicks);
               } else if (blur) {
                  if (screen == gui) {
                     captured = true;
                     panelType = gui.getClass();
                     Minecraft mc = Minecraft.func_71410_x();
                     if (panelWorld == null || panelWorld.get() != mc.field_71441_e) {
                        panelWorld = new WeakReference<>(mc.field_71441_e);
                     }
                  }

                  compositeBlurred(gui.field_146294_l, gui.field_146295_m, progress, scale, false);
               } else {
                  composite(gui.field_146294_l, gui.field_146295_m, scale, progress, 0.0F, 0.0F);
               }

               return true;
            } finally {
               if (blur) {
                  panelTarget = target;
                  target = previous;
               }

               GuiFont.end();
            }
         } else {
            scale = 1.0F;
            OPEN.set(1.0F);
            return false;
         }
      } else {
         return false;
      }
   }

   private static void drawBackground(GuiScreen gui, float alpha) {
      float previous = backgroundAlpha;
      backgroundAlpha = alpha;

      try {
         gui.func_146270_b(0);
      } finally {
         backgroundAlpha = previous;
      }
   }

   public static boolean skipsBackground(GuiScreen gui) {
      return gui == foreground;
   }

   public static int backgroundColor(int color) {
      return color & 16777215 | Math.round((color >>> 24) * backgroundAlpha) << 24;
   }

   private static void drawForeground(GuiScreen gui, int mouseX, int mouseY, float partialTicks) {
      GuiScreen previous = foreground;
      foreground = gui;

      try {
         ForgeHooksClient.drawScreen(gui, mouseX, mouseY, partialTicks);
      } finally {
         foreground = previous;
      }
   }

   private static void drawScaled(GuiScreen gui, int mouseX, int mouseY, float partialTicks) {
      GlStateManager.func_179094_E();

      try {
         GlStateManager.func_179109_b(gui.field_146294_l / 2.0F, gui.field_146295_m / 2.0F, 0.0F);
         GlStateManager.func_179152_a(scale, scale, 1.0F);
         GlStateManager.func_179109_b(-gui.field_146294_l / 2.0F, -gui.field_146295_m / 2.0F, 0.0F);
         drawForeground(gui, mouseX, mouseY, partialTicks);
      } finally {
         GlStateManager.func_179121_F();
      }
   }

   static void drawBlurred(int width, int height, Runnable drawPanels, float visibility, float zoom) {
      if (OpenGlHelper.func_148822_b() && !targetFailed && capture(drawPanels)) {
         compositeBlurred(width, height, visibility, zoom, false);
      } else {
         drawPanels.run();
      }
   }

   private static void compositeBlurred(int width, int height, float visibility, float zoom, boolean closing) {
      float alpha = Math.min(1.0F, 1.5F * visibility);
      float amount = 8.0F * (float)Math.sqrt(Math.max(0.0F, 1.0F - visibility));
      composite(width, height, zoom, alpha, amount, closing ? visibility : 0.0F);
   }

   private static boolean capture(Runnable draw) {
      Minecraft mc = Minecraft.func_71410_x();
      int previous = GL11.glGetInteger(36006);
      ((Buffer)VIEWPORT).clear();
      GL11.glGetInteger(2978, VIEWPORT);
      int vx = VIEWPORT.get(0);
      int vy = VIEWPORT.get(1);
      int vw = VIEWPORT.get(2);
      int vh = VIEWPORT.get(3);
      boolean ready = false;

      try {
         try {
            if (target == null) {
               target = new Framebuffer(mc.field_71443_c, mc.field_71440_d, true);
               target.func_147604_a(0.0F, 0.0F, 0.0F, 0.0F);
               target.func_147607_a(9729);
            } else if (target.field_147621_c != mc.field_71443_c || target.field_147618_d != mc.field_71440_d) {
               releaseLevels();
               target.func_147613_a(mc.field_71443_c, mc.field_71440_d);
               target.func_147607_a(9729);
            }

            boolean scissor = GL11.glIsEnabled(3089);
            if (scissor) {
               GL11.glDisable(3089);
            }

            try {
               target.func_147614_f();
            } finally {
               if (scissor) {
                  GL11.glEnable(3089);
               }
            }

            target.func_147610_a(true);
            ready = true;
         } catch (Throwable error) {
            targetFailed = true;
            System.err.println("[onyx] GUI animation fell back to scaling: " + error);
            if (target != null) {
               target.func_147608_a();
               target = null;
            }
         }

         if (ready) {
            draw.run();
         }
      } finally {
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previous);
         GlStateManager.func_179083_b(vx, vy, vw, vh);
      }

      return ready;
   }

   private static void releaseLevels() {
      for (int i = 0; i < levels.length; i++) {
         if (levels[i] != null) {
            levels[i].func_147608_a();
            levels[i] = null;
         }
      }
   }

   private static Framebuffer level(int index) {
      return index == 0 ? target : levels[index - 1];
   }

   private static float downsample(int width, int height, float amount) {
      int side = Math.min(target.field_147621_c, target.field_147618_d);
      int limit = 0;

      while (limit < levels.length && side >> limit + 1 >= 4) {
         limit++;
      }

      amount = Math.min(amount, limit);
      if (!(amount < 0.001F) && !blurTargetFailed) {
         if (clickBlurShader == null) {
            clickBlurShader = Shader.load("clickgui_transition_blur", "box_blur");
            mixShader = Shader.load("clickgui_transition_mix", "box_blur");
         }

         if (clickBlurShader.valid() && mixShader.valid()) {
            int previous = GL11.glGetInteger(36006);
            boolean scissor = GL11.glIsEnabled(3089);
            ((Buffer)VIEWPORT).clear();
            GL11.glGetInteger(2978, VIEWPORT);

            try {
               if (scissor) {
                  GL11.glDisable(3089);
               }

               GlStateManager.func_179084_k();
               clickBlurShader.use();
               clickBlurShader.uniform1i("Sampler0", 0);

               for (int i = 0; i < amount; i++) {
                  int w = target.field_147621_c >> i + 1;
                  int h = target.field_147618_d >> i + 1;
                  if (levels[i] == null) {
                     Framebuffer buffer = levels[i] = new Framebuffer(w, h, false);
                     buffer.func_147607_a(9729);
                     GlStateManager.func_179144_i(buffer.field_147617_g);
                     GL11.glTexParameteri(3553, 10242, 33071);
                     GL11.glTexParameteri(3553, 10243, 33071);
                     GlStateManager.func_179097_i();
                  }

                  levels[i].func_147610_a(true);
                  GlStateManager.func_179144_i(level(i).field_147617_g);
                  clickBlurShader.uniform2f("uStep", 1.25F / w, 1.25F / h);
                  quad(width, height, 1.0F);
               }

               return amount;
            } catch (RuntimeException error) {
               blurTargetFailed = true;
               System.err.println("[onyx] GUI blur fell back to a foreground fade: " + error);
               releaseLevels();
               return 0.0F;
            } finally {
               Shader.unbind();
               if (scissor) {
                  GL11.glEnable(3089);
               }

               OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previous);
               GlStateManager.func_179083_b(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
            }
         } else {
            return 0.0F;
         }
      } else {
         return 0.0F;
      }
   }

   private static void quad(int width, int height, float zoom) {
      float x = width * (1.0F - zoom) / 2.0F;
      float y = height * (1.0F - zoom) / 2.0F;
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, 1.0F);
      GL11.glVertex2f(x, y);
      GL11.glTexCoord2f(0.0F, 0.0F);
      GL11.glVertex2f(x, height - y);
      GL11.glTexCoord2f(1.0F, 0.0F);
      GL11.glVertex2f(width - x, height - y);
      GL11.glTexCoord2f(1.0F, 1.0F);
      GL11.glVertex2f(width - x, y);
      GL11.glEnd();
   }

   private static void composite(int width, int height, float zoom, float alpha, float amount, float scrim) {
      boolean blend = GL11.glIsEnabled(3042);
      boolean depth = GL11.glIsEnabled(2929);
      boolean alphaTest = GL11.glIsEnabled(3008);
      boolean lighting = GL11.glIsEnabled(2896);
      int activeTexture = GL11.glGetInteger(34016);
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      boolean texture = GL11.glIsEnabled(3553);
      int bound = GL11.glGetInteger(32873);
      int srcRgb = GL11.glGetInteger(32969);
      int dstRgb = GL11.glGetInteger(32968);
      int srcAlpha = GL11.glGetInteger(32971);
      int dstAlpha = GL11.glGetInteger(32970);
      int secondBinding = -1;
      int matrixMode = GL11.glGetInteger(2976);
      GlStateManager.func_179128_n(5889);
      GlStateManager.func_179094_E();
      GlStateManager.func_179096_D();
      GL11.glOrtho(0.0, width, height, 0.0, -1.0, 1.0);
      GlStateManager.func_179128_n(5888);
      GlStateManager.func_179094_E();
      GlStateManager.func_179096_D();

      try {
         GlStateManager.func_179140_f();
         GlStateManager.func_179097_i();
         GlStateManager.func_179118_c();
         GlStateManager.func_179098_w();
         if (scrim > 0.0F) {
            SCRIM.draw(width, height, scrim);
            GlStateManager.func_179118_c();
         }

         float depthLevel = amount > 0.0F ? downsample(width, height, amount) : 0.0F;
         int base = (int)depthLevel;
         float fraction = depthLevel - base;
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(1, 771, 1, 771);
         GlStateManager.func_179144_i(level(base).field_147617_g);
         GlStateManager.func_179131_c(alpha, alpha, alpha, alpha);
         if (fraction > 0.0F) {
            GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
            secondBinding = GL11.glGetInteger(32873);
            GlStateManager.func_179144_i(level(base + 1).field_147617_g);
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            mixShader.use();
            mixShader.uniform1i("Sampler0", 0);
            mixShader.uniform1i("Sampler1", 1);
            mixShader.uniform1f("uFraction", fraction);
            mixShader.uniform1f("uOpacity", alpha);
         }

         quad(width, height, zoom);
      } finally {
         if (secondBinding != -1) {
            Shader.unbind();
            GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
            GlStateManager.func_179144_i(secondBinding);
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         }

         GlStateManager.func_179121_F();
         GlStateManager.func_179128_n(5889);
         GlStateManager.func_179121_F();
         GlStateManager.func_179128_n(matrixMode);
         GlStateManager.func_179144_i(bound);
         GlStateManager.func_179120_a(srcRgb, dstRgb, srcAlpha, dstAlpha);
         if (blend) {
            GlStateManager.func_179147_l();
         } else {
            GlStateManager.func_179084_k();
         }

         if (!texture) {
            GlStateManager.func_179090_x();
         }

         if (depth) {
            GlStateManager.func_179126_j();
         }

         if (alphaTest) {
            GlStateManager.func_179141_d();
         }

         if (lighting) {
            GlStateManager.func_179145_e();
         }

         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         GlStateManager.func_179138_g(activeTexture);
      }
   }

   private static float inputScale(GuiScreen gui) {
      if (ClickGuiBlur.enabled(gui)) {
         return ClickGuiBlur.scale(gui);
      } else {
         return gui == screen && CustomGuiModule.animatesScreens() && supported(gui) ? Math.max(0.01F, scale) : 1.0F;
      }
   }

   public static int mouseX(GuiScreen gui, int x) {
      return Math.round((x - gui.field_146294_l / 2.0F) / inputScale(gui) + gui.field_146294_l / 2.0F);
   }

   public static int mouseY(GuiScreen gui, int y) {
      return Math.round((y - gui.field_146295_m / 2.0F) / inputScale(gui) + gui.field_146295_m / 2.0F);
   }

   private static final class Scrim extends Gui {
      private Scrim() {
      }

      void draw(int width, int height, float alpha) {
         this.func_73733_a(0, 0, width, height, Math.round(192.0F * alpha) << 24 | 1052688, Math.round(208.0F * alpha) << 24 | 1052688);
      }
   }
}
