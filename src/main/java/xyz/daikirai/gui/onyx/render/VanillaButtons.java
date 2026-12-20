package xyz.daikirai.gui.onyx.render;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiButtonRealmsProxy;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import net.minecraft.client.gui.GuiSlider;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.realms.RealmsSliderButton;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.LegacyText;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;

public final class VanillaButtons {
   private static final Typeface.Style LABEL = Typeface.custom(24.0F, 10.5F, 14.0F, true);
   private static final Typeface.Style SLIDER_LABEL = Typeface.custom(24.0F, 9.0F, 11.0F, true);
   private static final float SQUARED_RADIUS = 0.24F;
   private static final Map<GuiButton, VanillaButtons.Motion> MOTION = new WeakHashMap<>();
   private static UI ui;

   private VanillaButtons() {
   }

   public static boolean textButton(GuiButton button) {
      String name = button.getClass().getName();
      return name.startsWith("net.minecraft.client.gui.")
         || name.equals("net.optifine.gui.GuiButtonOF")
         || name.equals("net.optifine.gui.GuiOptionButtonOF")
         || name.equals("net.optifine.gui.GuiOptionSliderOF")
         || name.equals("xyz.daikirai.via.ViaMenuButton$ProtocolButton");
   }

   public static boolean sliderButton(GuiButton button) {
      return button instanceof GuiOptionSlider
         || button instanceof GuiSlider
         || button.getClass().getEnclosingClass() == GuiScreenOptionsSounds.class
         || button instanceof GuiButtonRealmsProxy && ((GuiButtonRealmsProxy)button).func_154317_g() instanceof RealmsSliderButton;
   }

   public static void groupDifficulty(GuiButton difficulty, GuiButton lock) {
      MOTION.computeIfAbsent(difficulty, ignored -> new VanillaButtons.Motion()).segment = VanillaButtons.Segment.LEADING;
      MOTION.computeIfAbsent(lock, ignored -> new VanillaButtons.Motion()).segment = VanillaButtons.Segment.TRAILING;
   }

   private static boolean primary(GuiButton button) {
      return button.field_146127_k == 4 && Minecraft.func_71410_x().field_71462_r instanceof GuiIngameMenu;
   }

   public static void surface(GuiButton button, boolean hovered, boolean selected, float z) {
      VanillaButtons.Motion motion = MOTION.computeIfAbsent(button, ignored -> new VanillaButtons.Motion());
      boolean active = button.field_146124_l && hovered;
      float amount = motion.update(button.field_146124_l, active, active && Mouse.isButtonDown(0));
      float outerInset = 1.35F;
      float leftInset = motion.segment == VanillaButtons.Segment.TRAILING ? 0.75F : outerInset;
      float rightInset = motion.segment == VanillaButtons.Segment.LEADING ? 0.75F : outerInset;
      float verticalInset = 0.65F;
      float width = button.field_146120_f - leftInset - rightInset;
      float height = button.field_146121_g - verticalInset * 2.0F;
      float pillRadius = height * 0.5F;
      float squaredRadius = height * 0.24F;
      float radius = pillRadius + (squaredRadius - pillRadius) * Math.min(amount, 1.0F);
      float leftRadius = motion.segment == VanillaButtons.Segment.TRAILING ? 1.0F : radius;
      float rightRadius = motion.segment == VanillaButtons.Segment.LEADING ? 1.0F : radius;
      float x = button.field_146128_h + leftInset;
      float y = button.field_146129_i + verticalInset;
      Scheme scheme = Theme.scheme();
      boolean primary = primary(button) || selected;
      int base = primary ? scheme.primary : scheme.secondaryContainer;
      int ink = primary ? scheme.onPrimary : scheme.onSecondaryContainer;
      int fill = button.field_146124_l ? Material.mix(base, ink, amount * 0.1F) : Material.mix(scheme.surfaceContainerHigh, scheme.onSurface, 0.09F);
      paint(z, () -> renderer().roundedCorners(x, y, width, height, leftRadius, rightRadius, rightRadius, leftRadius, fill));
   }

   public static void label(GuiButton button, FontRenderer font, String text, int vanillaColor, float z) {
      if (text != null && !text.isEmpty()) {
         Scheme scheme = Theme.scheme();
         boolean slider = sliderButton(button);
         int foreground = slider
            ? (button.field_146124_l ? -790536 : -5857105)
            : (
               button.field_146124_l
                  ? (primary(button) ? scheme.onPrimary : scheme.onSecondaryContainer)
                  : Material.mix(scheme.onSurface, scheme.surfaceContainerHigh, 0.5F)
            );
         int color = button.packedFGColour != 0 ? vanillaColor | 0xFF000000 : foreground;
         Typeface.Style style = slider ? SLIDER_LABEL : LABEL;
         float x = button.field_146128_h + (slider ? 4.0F : button.field_146120_f / 2.0F);
         float y = button.field_146129_i + (slider ? 4.75F : button.field_146121_g / 2.0F);
         paint(z, () -> {
            if (!style.supports(Text.strip(text))) {
               float textX = slider ? x : x - font.func_78256_a(text) / 2.0F;
               font.func_175065_a(text, textX, y - font.field_78288_b / 2.0F, color, false);
            } else {
               UI canvas = renderer();
               float fit = Math.min(1.0F, (button.field_146120_f - (slider ? 8.0F : 6.0F)) / Math.max(1.0F, LegacyText.width(style, text)));
               canvas.push();

               try {
                  canvas.scale(Math.max(0.3F, fit), x, y);
                  canvas.text(style, text, x, y, color, slider ? 0 : 1);
               } finally {
                  canvas.pop();
               }
            }
         });
      }
   }

   public static void slider(GuiButton button, float value, boolean dragging, float z) {
      float x = button.field_146128_h + 4.0F;
      float right = button.field_146128_h + button.field_146120_f - 4.0F;
      float centerY = button.field_146129_i + button.field_146121_g - 5.65F;
      float thumbX = x + (right - x) * Material.clamp(value, 0.0F, 1.0F);
      float trackHeight = 5.5F;
      float trackY = centerY - trackHeight * 0.5F;
      float outer = trackHeight * 0.5F;
      float inner = 0.75F;
      boolean pressed = button.field_146124_l && dragging;
      boolean hovered = button.field_146124_l && button.func_146115_a();
      float thumbWidth = pressed ? 1.5F : (hovered ? 2.6F : 2.0F);
      float gap = thumbWidth * 0.5F + 2.2F;
      float activeWidth = thumbX - gap - x;
      float inactiveX = thumbX + gap;
      Scheme scheme = Theme.scheme();
      int inactive = Material.mix(scheme.secondaryContainer, scheme.onSecondaryContainer, 0.16F);
      int active = button.field_146124_l ? scheme.primary : Material.mix(inactive, scheme.onSurface, 0.38F);
      int thumb = !hovered && !pressed ? active : Material.mix(active, scheme.onPrimary, 0.13F);
      paint(z, () -> {
         UI canvas = renderer();
         if (activeWidth > 0.0F) {
            canvas.roundedCorners(x, trackY, activeWidth, trackHeight, outer, inner, inner, outer, active);
         }

         if (inactiveX < right) {
            canvas.roundedCorners(inactiveX, trackY, right - inactiveX, trackHeight, inner, outer, outer, inner, inactive);
         }

         if (right - inactiveX >= 5.0F) {
            canvas.circle(right - 2.5F, centerY, 0.8F, scheme.onSurfaceVariant);
         }

         canvas.rounded(thumbX - thumbWidth * 0.5F, centerY - 5.1F, thumbWidth, 10.2F, thumbWidth * 0.5F, thumb);
      });
   }

   public static void icon(GuiButton button, boolean hovered, String glyph, float z) {
      surface(button, hovered, false, z);
      Scheme scheme = Theme.scheme();
      int foreground = button.field_146124_l ? scheme.onSecondaryContainer : Material.mix(scheme.onSurface, scheme.surfaceContainerHigh, 0.5F);
      float size = Math.min(15.0F, Math.min(button.field_146120_f, button.field_146121_g) - 3.0F);
      paint(
         z,
         () -> renderer()
            .icon(glyph, button.field_146128_h + button.field_146120_f / 2.0F, button.field_146129_i + button.field_146121_g / 2.0F, size, foreground)
      );
   }

   private static UI renderer() {
      if (ui == null) {
         ui = new UI();
      }

      return ui;
   }

   private static void paint(float z, Runnable draw) {
      int unit = GL11.glGetInteger(34016);
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      int boundTexture = GL11.glGetInteger(32873);
      boolean textured = GL11.glIsEnabled(3553);
      boolean alpha = GL11.glIsEnabled(3008);
      boolean blend = GL11.glIsEnabled(3042);
      int src = GL11.glGetInteger(32969);
      int dst = GL11.glGetInteger(32968);
      int srcAlpha = GL11.glGetInteger(32971);
      int dstAlpha = GL11.glGetInteger(32970);
      int program = OpenGlHelper.field_148824_g ? GL11.glGetInteger(35725) : 0;
      GlStateManager.func_179094_E();

      try {
         GlStateManager.func_179109_b(0.0F, 0.0F, z);
         GlStateManager.func_179118_c();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 771);
         draw.run();
      } finally {
         GlStateManager.func_179121_F();
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179144_i(boundTexture);
         if (textured) {
            GlStateManager.func_179098_w();
         } else {
            GlStateManager.func_179090_x();
         }

         if (alpha) {
            GlStateManager.func_179141_d();
         } else {
            GlStateManager.func_179118_c();
         }

         GlStateManager.func_179120_a(src, dst, srcAlpha, dstAlpha);
         if (blend) {
            GlStateManager.func_179147_l();
         } else {
            GlStateManager.func_179084_k();
         }

         if (OpenGlHelper.field_148824_g) {
            OpenGlHelper.func_153161_d(program);
         }

         GlStateManager.func_179138_g(unit);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      }
   }

   private static final class Motion {
      private final Spring shape = new Spring(0.0F);
      private VanillaButtons.Segment segment = VanillaButtons.Segment.NONE;
      private long lastFrame;

      private Motion() {
      }

      float update(boolean enabled, boolean hovered, boolean pressed) {
         long now = System.nanoTime();
         float delta = this.lastFrame == 0L ? 16.0F : (float)(now - this.lastFrame) / 1000000.0F;
         this.lastFrame = now;
         if (!enabled || delta > 250.0F) {
            this.shape.set(0.0F);
         }

         this.shape.target(!hovered ? 0.0F : (pressed ? 1.24F : 1.0F));
         this.shape.update(delta);
         return Material.clamp(this.shape.value(), 0.0F, 1.32F);
      }
   }

   private enum Segment {
      NONE,
      LEADING,
      TRAILING;
   }
}
