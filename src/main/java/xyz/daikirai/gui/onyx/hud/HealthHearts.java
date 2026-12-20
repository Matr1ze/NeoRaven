package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.HealthHeartsModule;

public final class HealthHearts {
   private static final ResourceLocation HEART = new ResourceLocation("onyx", "textures/hud/heart_solid.png");
   private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");
   private static final float SPRITE = 9.0F;
   private static final float ICONS_SIZE = 256.0F;
   private static final int UV_EMPTY = 16;
   private static final int UV_FULL = 52;
   private static final int UV_HALF = 61;
   private static final int UV_ABSORB_FULL = 88;
   private static final int UV_ABSORB_HALF = 97;
   private static final float HEART_UNITS = 9.0F;
   private static final float GAP_MATERIAL = 1.4F;
   private static final float GAP_VANILLA = -1.0F;
   private static final float ROW_GAP_MATERIAL = 1.6F;
   private static final float ROW_GAP_VANILLA = 1.0F;
   private static final float BACKDROP_PAD = 5.0F;
   private static final float EDGE = 8.0F;
   private static final float BLUR_COVERAGE = 0.55F;
   private static final int PER_ROW = 10;
   private static final float LOW_HEALTH = 8.0F;
   private static final long PULSE_MS = 850L;
   private final UI ui = new UI();
   private final HudTransition transition = new HudTransition();
   private float x;
   private float y;
   private float w;
   private float h;

   public void render(HealthHeartsModule module, boolean preview) {
      if (module != null) {
         if (preview) {
            this.drawHud(module, true);
         } else {
            this.transition.render(module.isEnabled(), () -> this.drawHud(module, false));
         }
      }
   }

   private void drawHud(HealthHeartsModule module, boolean preview) {
      Minecraft mc = Minecraft.func_71410_x();
      if (preview || mc.field_71439_g != null && mc.field_71441_e != null) {
         List<HealthHearts.Row> rows = this.collect(module, preview);
         if (!rows.isEmpty()) {
            Scheme scheme = Theme.scheme();
            ScaledResolution resolution = new ScaledResolution(mc);
            boolean vanilla = module.vanillaHearts();
            float scale = Math.max(0.1F, module.scale());
            float reveal = preview ? 1.0F : Math.max(0.0F, Math.min(1.0F, this.transition.reveal()));
            if (!(reveal <= 0.001F)) {
               scale *= 0.94F + 0.06F * reveal;
               float heart = 9.0F * scale;
               float gap = (vanilla ? -1.0F : 1.4F) * scale;
               float rowGap = (vanilla ? 1.0F : 1.6F) * scale;
               int widest = 1;

               for (HealthHearts.Row row : rows) {
                  widest = Math.max(widest, row.fractions.length);
               }

               float contentWidth = heart * widest + gap * (widest - 1);
               float contentHeight = heart * rows.size() + rowGap * (rows.size() - 1);
               boolean backdrop = module.backdrop();
               float pad = backdrop ? 5.0F * scale : 0.0F;
               float elementWidth = contentWidth + pad * 2.0F;
               float elementHeight = contentHeight + pad * 2.0F;
               float availableX = Math.max(0.0F, resolution.func_78326_a() - elementWidth - 16.0F);
               float availableY = Math.max(0.0F, resolution.func_78328_b() - elementHeight - 16.0F);
               this.w = elementWidth;
               this.h = elementHeight;
               this.x = 8.0F + availableX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
               this.y = 8.0F + availableY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);
               if (!preview) {
                  ChatHudDrag.update(this, resolution, this.x, this.y, this.w, this.h, (leftx, topx) -> this.dragTo(module, leftx, topx));
               }

               int accent = module.heartColor() == null ? scheme.primary : module.heartColor().color();
               int container = Material.withAlpha(Material.mix(scheme.surfaceContainerHighest, scheme.onSurfaceVariant, 0.55F), 0.9F);
               int absorption = scheme.tertiary;
               float pulse = module.lowHealthPulse() ? pulse(mc, preview) : 1.0F;

               try {
                  if (!preview) {
                     GlStateManager.func_179094_E();
                     mc.field_71460_t.func_78478_c();
                  }

                  if (Theme.frost() && backdrop && module.frosted() && reveal > 0.01F) {
                     Blur.prepare();
                  }

                  this.ui.begin();
                  this.ui.alphaPush(reveal);
                  this.ui.push();
                  this.ui.translate(this.x, this.y);
                  if (backdrop) {
                     this.ui
                        .hudBackground(
                           0.0F,
                           0.0F,
                           elementWidth,
                           elementHeight,
                           elementHeight / 2.0F,
                           Material.withAlpha(scheme.surfaceContainerHigh, 1.0F),
                           module.frosted(),
                           0.55F
                        );
                  } else {
                     this.ui.softHudBackdrop(-3.0F, -2.0F, elementWidth + 6.0F, elementHeight + 4.0F, 5.0F, scheme.surfaceContainerHigh);
                  }

                  float top = pad;

                  for (int index = 0; index < rows.size(); index++) {
                     HealthHearts.Row row = rows.get(index);
                     int rowWidth = row.fractions.length;
                     float left = pad + (contentWidth - (heart * rowWidth + gap * (rowWidth - 1))) / 2.0F;
                     float rowTop = top + index * (heart + rowGap);
                     int fill = row.absorption ? absorption : accent;
                     float fillAlpha = row.absorption ? 1.0F : pulse;

                     for (int i = 0; i < rowWidth; i++) {
                        float heartX = left + i * (heart + gap);
                        float fraction = row.fractions[i];
                        if (vanilla) {
                           this.vanillaHeart(heartX, rowTop, heart, fraction, row.absorption);
                        } else {
                           this.materialHeart(heartX, rowTop, heart, fraction, container, fill, fillAlpha);
                        }
                     }
                  }

                  this.ui.pop();
                  this.ui.alphaPop();
               } finally {
                  this.ui.end();
                  if (!preview) {
                     GlStateManager.func_179121_F();
                  }

                  restoreHudState();
               }
            }
         }
      }
   }

   private void materialHeart(float x, float y, float size, float fraction, int container, int fill, float fillAlpha) {
      this.ui.image(HEART, x, y, size, size, 0.0F, 0.0F, 1.0F, 1.0F, container);
      if (!(fraction <= 0.0F)) {
         int colour = Material.scaleAlpha(fill, fillAlpha);
         if (fraction >= 1.0F) {
            this.ui.image(HEART, x, y, size, size, 0.0F, 0.0F, 1.0F, 1.0F, colour);
         } else {
            this.ui.image(HEART, x, y, size / 2.0F, size, 0.0F, 0.0F, 0.5F, 1.0F, colour);
         }
      }
   }

   private void vanillaHeart(float x, float y, float size, float fraction, boolean absorption) {
      this.sprite(x, y, size, 16);
      if (fraction >= 1.0F) {
         this.sprite(x, y, size, absorption ? 88 : 52);
      } else if (fraction >= 0.5F) {
         this.sprite(x, y, size, absorption ? 97 : 61);
      }
   }

   private void sprite(float x, float y, float size, int u) {
      float u0 = u / 256.0F;
      float v0 = 0.0F;
      float step = 0.03515625F;
      this.ui.imageNearest(ICONS, x, y, size, size, u0, v0, u0 + step, v0 + step, -1);
   }

   private List<HealthHearts.Row> collect(HealthHeartsModule module, boolean preview) {
      List<HealthHearts.Row> rows = new ArrayList<>();
      if (preview) {
         rows.add(row(14.5F, 10, 0));
         if (module.showAbsorption()) {
            rows.add(0, absorptionRow(3.0F, 2));
         }

         return rows;
      } else {
         Minecraft mc = Minecraft.func_71410_x();
         EntityPlayerSP player = mc.field_71439_g;
         if (player == null) {
            return rows;
         }

         float maxHealth = Math.max(1.0F, player.func_110138_aP());
         float health = Math.max(0.0F, player.func_110143_aJ());
         int hearts = (int)Math.ceil(maxHealth / 2.0);

         for (int start = 0; start < hearts; start += 10) {
            rows.add(row(health, Math.min(10, hearts - start), start));
         }

         float absorption = player.func_110139_bj();
         if (module.showAbsorption() && absorption > 0.0F) {
            int count = Math.min(10, (int)Math.ceil(absorption / 2.0F));
            rows.add(0, absorptionRow(absorption, count));
         }

         return rows;
      }
   }

   private static HealthHearts.Row row(float health, int count, int start) {
      float[] fractions = new float[count];

      for (int i = 0; i < count; i++) {
         float points = health - (start + i) * 2.0F;
         fractions[i] = points >= 2.0F ? 1.0F : (points >= 1.0F ? 0.5F : 0.0F);
      }

      return new HealthHearts.Row(fractions, false);
   }

   private static HealthHearts.Row absorptionRow(float absorption, int count) {
      float[] fractions = new float[count];

      for (int i = 0; i < count; i++) {
         float points = absorption - i * 2.0F;
         fractions[i] = points >= 2.0F ? 1.0F : (points >= 1.0F ? 0.5F : 0.0F);
      }

      return new HealthHearts.Row(fractions, true);
   }

   private static float pulse(Minecraft mc, boolean preview) {
      float health = preview ? 6.0F : (mc.field_71439_g == null ? 20.0F : mc.field_71439_g.func_110143_aJ());
      if (!(health <= 0.0F) && !(health > 8.0F)) {
         float phase = (float)(System.currentTimeMillis() % 850L) / 850.0F;
         return 0.65F + 0.35F * (float)Math.sin(phase * Math.PI * 2.0);
      } else {
         return 1.0F;
      }
   }

   public void dragTo(HealthHeartsModule module, float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float availableX = Math.max(1.0F, resolution.func_78326_a() - this.w - 16.0F);
      float availableY = Math.max(1.0F, resolution.func_78328_b() - this.h - 16.0F);
      float percentX = Material.clamp((desiredX - 8.0F) / availableX * 100.0F, 0.0F, 100.0F);
      float percentY = Material.clamp((desiredY - 8.0F) / availableY * 100.0F, 0.0F, 100.0F);
      module.setPosition(percentX, percentY);
      this.x = desiredX;
      this.y = desiredY;
   }

   public boolean inside(float mouseX, float mouseY) {
      return mouseX >= this.x && mouseX < this.x + this.w && mouseY >= this.y && mouseY < this.y + this.h;
   }

   public float left() {
      return this.x;
   }

   public float top() {
      return this.y;
   }

   public float width() {
      return this.w;
   }

   public float height() {
      return this.h;
   }

   public void reset() {
      ChatHudDrag.release(this);
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static final class Row {
      private final float[] fractions;
      private final boolean absorption;

      private Row(float[] fractions, boolean absorption) {
         this.fractions = fractions;
         this.absorption = absorption;
      }
   }
}
