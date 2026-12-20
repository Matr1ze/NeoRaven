package xyz.daikirai.gui.onyx.hud;

import java.awt.Color;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.InfoSuffix;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.ArrayListModule;
import xyz.daikirai.module.render.SilenceFixModule;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class ArrayListHud {
   public static final int STYLE_ACCENT_BAR = 0;
   public static final int STYLE_PILLS = 1;
   public static final int STYLE_TEXT = 2;
   private static final float ROW_H = 16.0F;
   private static final float MOON_ROW_H = 13.0F;
   private static final Typeface.Style MOON_NAME = Typeface.BODY_MEDIUM;
   private static final Typeface.Style MOON_SUFFIX = Typeface.CAPTION;
   private static final float BAR = 2.0F;
   private static final float PAD = 6.0F;
   private static final float PILL_RADIUS = 8.0F;
   private static final float BLOCK_RADIUS = 6.0F;
   private static final float STRIPE_PAD = 3.0F;
   private static final float MAX_NAME = 140.0F;
   private static final float SUFFIX_GAP = 4.0F;
   private static final float BLUR_COVERAGE = 0.55F;
   private static final float SLIDE = 14.0F;
   private static final float ENTER_MS = 250.0F;
   private static final float MOVE_MS = 100.0F;
   private static final int TEXT_SHADOW = 1929379840;
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private final Anim cardWidth = new Anim(60.0F);
   private final Anim cardHeight = new Anim(16.0F);
   private final Map<Module, ArrayListHud.Row> rows = new IdentityHashMap<>();
   private final List<Module> order = new ArrayList<>();
   private long lastFrame;
   private float x;
   private float y;
   private float w = 60.0F;
   private float h = 16.0F;
   private final HudTransition transition = new HudTransition();
   private boolean moonMode;

   public void render(ArrayListModule module, boolean preview) {
      if (module != null) {
         if (this.moonMode != module.isMoon()) {
            this.reset();
            this.moonMode = module.isMoon();
         }

         if (preview) {
            this.drawHud(module, true);
         } else {
            this.transition.render(module.isEnabled(), () -> this.drawHud(module, false));
         }
      }
   }

   private void drawHud(ArrayListModule module, boolean preview) {
      float delta = this.tick();
      Minecraft mc = Minecraft.func_71410_x();
      boolean chatOpen = mc.field_71462_r instanceof GuiChat;
      this.refresh(module, delta);
      boolean active = !this.order.isEmpty();
      this.visible.to(active ? 1.0F : 0.0F, active ? 260.0F : 180.0F, active ? Ease.EMPHASIZED : Ease.DECELERATE);
      this.visible.update(delta);
      float fade = this.visible.value();
      if (fade <= 0.002F) {
         if (!preview) {
            return;
         }

         fade = 1.0F;
      }

      Scheme scheme = Theme.scheme();
      ScaledResolution resolution = new ScaledResolution(mc);
      int style = module.style();
      float rowHeight = this.moonMode ? 13.0F : 16.0F;
      float rowH = rowHeight + module.rowSpacing();
      boolean rowStripes = style == 0 && module.background() && module.backgroundStyle() == 1;
      float inset;
      if (this.moonMode) {
         inset = (float)module.moon.padding.getInput();
      } else if (style == 1) {
         inset = 6.0F;
      } else if (rowStripes) {
         inset = 5.0F;
      } else {
         inset = style == 0 ? 8.0F : 6.0F;
      }

      float textMax = 0.0F;

      for (Module entry : this.order) {
         textMax = Math.max(textMax, this.rows.get(entry).textWidth);
      }

      float targetWidth = textMax + inset * 2.0F;
      float targetHeight = this.order.size() * rowH - (this.moonMode && moonStepped(module) ? 0.0F : module.rowSpacing());
      this.cardWidth.to(targetWidth, 300.0F, Ease.EMPHASIZED_DECELERATE);
      this.cardHeight.to(targetHeight, 300.0F, Ease.EMPHASIZED_DECELERATE);
      this.cardWidth.update(delta);
      this.cardHeight.update(delta);
      float base = module.scale();
      float scale = base * (0.94F + 0.06F * fade);
      float layoutWidth = this.cardWidth.value();
      float layoutHeight = Math.max(this.cardHeight.value(), rowHeight);
      this.w = layoutWidth * base;
      this.h = layoutHeight * base;
      float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h);
      this.x = maxX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
      this.y = maxY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);
      if (!preview) {
         ChatHudDrag.update(this, resolution, this.x, this.y, this.w, this.h, (left, top) -> this.dragTo(module, left, top));
      }

      boolean rightAnchored = module.positionX() > 50.0F;
      boolean frost = this.moonMode
         ? module.moon.background.isToggled() && module.moon.blur.isToggled() && module.moon.backgroundOpacity.getInput() > 0.0
         : Theme.frost() && module.background() && style != 2 && (module.blur() || Theme.hudDispersion() && module.dispersionBlur());

      try {
         if (!preview) {
            GlStateManager.func_179094_E();
            mc.field_71460_t.func_78478_c();
         }

         if (frost && Theme.frost() && fade > 0.01F) {
            Blur.prepare();
         }

         this.ui.begin();
         this.ui.alphaPush(fade);
         this.ui.push();
         this.ui.translate(this.x, this.y);
         this.ui.scale(scale, 0.0F, 0.0F);
         if (this.moonMode) {
            if (moonStepped(module)) {
               this.drawMoonSteps(module, scheme, inset, layoutWidth, rightAnchored, frost);
            } else {
               boolean separateBackdrops = frost && (Theme.hudDispersion() || HudBlur.layered());
               if (separateBackdrops) {
                  this.drawMoonRows(module, scheme, inset, layoutWidth, rightAnchored, frost, true, true);
               }

               this.drawMoonRows(module, scheme, inset, layoutWidth, rightAnchored, frost, !separateBackdrops, false);
            }
         } else {
            this.drawList(module, scheme, style, inset, layoutWidth, layoutHeight, rightAnchored, frost);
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

   private void refresh(ArrayListModule module, float delta) {
      this.order.clear();
      Module pinned = null;
      float speed = Math.max(0.25F, module.animationSpeed());
      Typeface.Style nameFont = this.moonMode ? MOON_NAME : Typeface.HEADLINE;
      Typeface.Style suffixFont = this.moonMode ? moonSuffixFont(module) : Typeface.BODY;
      int suffixStyle = this.moonMode ? (int)module.moon.suffixStyle.getInput() : (module.suffix() ? 0 : 3);
      boolean lowercase = this.moonMode ? module.moon.lowercase.isToggled() : module.lowercase();

      for (Module candidate : ModuleManager.modules) {
         boolean pin = candidate instanceof SilenceFixModule;
         if (candidate.isEnabled() && (pin || module.includes(candidate))) {
            ArrayListHud.Row row = this.rows.get(candidate);
            if (row == null) {
               row = new ArrayListHud.Row(candidate);
               this.rows.put(candidate, row);
            }

            String base = pin ? "-----空岛高性能模式-----" : UiLanguage.moduleName(candidate);
            if (base != null) {
               if (this.moonMode && lowercase && !pin) {
                  base = base.toLowerCase(Locale.ROOT);
               }

               row.name = pin ? base : this.ui.truncate(nameFont, base, 140.0F);
               String suffix = !pin && suffixStyle != 3 ? UiLanguage.text(suffix(candidate)) : null;
               if (suffix != null && lowercase) {
                  suffix = suffix.toLowerCase(Locale.ROOT);
               }

               if (suffix != null && !suffix.isEmpty()) {
                  if (suffixStyle == 1) {
                     suffix = "– " + suffix;
                  }

                  if (suffixStyle == 2) {
                     suffix = "(" + suffix + ")";
                  }

                  row.suffix = suffix;
               } else {
                  row.suffix = null;
               }

               row.textWidth = nameFont.width(row.name) + (row.suffix == null ? 0.0F : 4.0F + suffixFont.width(row.suffix));
               row.visible.to(1.0F, 250.0F / speed, Ease.EMPHASIZED_DECELERATE);
               if (pin) {
                  pinned = candidate;
               } else {
                  this.order.add(candidate);
               }
            }
         }
      }

      for (Module candidate : new ArrayList<>(this.rows.keySet())) {
         if (candidate != pinned && !this.order.contains(candidate)) {
            this.rows.remove(candidate);
         }
      }

      this.sort(module);
      float rowH = (this.moonMode ? 13.0F : 16.0F) + module.rowSpacing();

      for (int i = 0; i < this.order.size(); i++) {
         ArrayListHud.Row row = this.rows.get(this.order.get(i));
         row.offset.to(i * rowH, 100.0F / speed, Ease.DECELERATE);
      }

      if (pinned != null) {
         this.order.add(0, pinned);
      }

      for (ArrayListHud.Row row : this.rows.values()) {
         row.visible.update(delta);
         row.offset.update(delta);
      }
   }

   private void sort(ArrayListModule module) {
      int mode = this.moonMode ? 0 : module.sortMode();
      if (mode == 1) {
         this.order.sort((a, b) -> Float.compare(this.rows.get(a).textWidth, this.rows.get(b).textWidth));
      } else if (mode == 2) {
         this.order.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
      } else {
         this.order.sort((a, b) -> Float.compare(this.rows.get(b).textWidth, this.rows.get(a).textWidth));
      }
   }

   private static String suffix(Module module) {
      String info = InfoSuffix.get(module);
      if (info != null && !info.isEmpty()) {
         return info;
      }

      for (Setting setting : module.getSettings()) {
         if (setting instanceof SliderSetting && ((SliderSetting)setting).isMode()) {
            return ((SliderSetting)setting).getDisplay(false);
         }
      }

      return null;
   }

   private static boolean moonStepped(ArrayListModule module) {
      return module.moon.backgroundShape.getInput() == 0.0;
   }

   private static Typeface.Style moonSuffixFont(ArrayListModule module) {
      return moonStepped(module) ? MOON_NAME : MOON_SUFFIX;
   }

   private void drawMoonRows(
      ArrayListModule module,
      Scheme scheme,
      float inset,
      float layoutWidth,
      boolean rightAnchored,
      boolean frost,
      boolean drawBackgrounds,
      boolean backgroundOnly
   ) {
      ArrayListModule.MoonSettings moon = module.moon;
      int sidebar = (int)moon.sidebar.getInput();
      float thickness = (float)moon.sidebarWidth.getInput();
      float radius = (float)moon.cornerRadius.getInput();
      float opacity = (float)moon.backgroundOpacity.getInput() / 100.0F;
      float pinnedHeight = !this.order.isEmpty() && this.order.get(0) instanceof SilenceFixModule ? 13.0F + module.rowSpacing() : 0.0F;
      double colorClock = System.nanoTime() / 1.0E9 * moon.colorSpeed.getInput();

      for (int i = 0; i < this.order.size(); i++) {
         ArrayListHud.Row row = this.rows.get(this.order.get(i));
         float alpha = row.visible.value();
         if (!(alpha <= 0.004F)) {
            float top = row.offset.value() + (i == 0 ? 0.0F : pinnedHeight);
            float width = row.textWidth + inset * 2.0F;
            float left = rightAnchored ? layoutWidth - width : 0.0F;
            float center = top + 6.5F;
            int ink = this.moonColor(moon, row, i, colorClock);
            int marker = moon.sidebarSync.isToggled() ? ink : moon.sidebarColor.color();
            this.ui.alphaPush(alpha);
            this.ui.push();

            try {
               this.ui.translate((rightAnchored ? 14.0F : -14.0F) * (1.0F - alpha), 0.0F);
               if (drawBackgrounds && moon.background.isToggled() && opacity > 0.0F) {
                  int fill = Material.withAlpha(mix(moon.backgroundColor.color(), ink, 0.12F), opacity);
                  if (!frost) {
                     this.ui.rounded(left, top, width, 13.0F, radius, fill);
                  } else if (!this.ui.rainLayer(left, top, width, 13.0F, radius, fill, 0.55F)) {
                     this.ui.hudBackground(left, top, width, 13.0F, radius, fill, true, 0.55F);
                  }
               }

               if (!backgroundOnly) {
                  if (sidebar == 3) {
                     this.ui.outline(left, top, width, 13.0F, radius, thickness, marker);
                  } else if (sidebar != 0) {
                     float edge = sidebar == 1 ? left + width - thickness : left;
                     this.ui.rounded(edge, top + 2.5F, thickness, 8.0F, thickness / 2.0F, marker);
                  }

                  this.drawMoonLabel(module, scheme, row, left + inset, center, ink);
               }
            } finally {
               this.ui.pop();
               this.ui.alphaPop();
            }
         }
      }
   }

   private void drawMoonSteps(ArrayListModule module, Scheme scheme, float inset, float layoutWidth, boolean rightAnchored, boolean frost) {
      ArrayListModule.MoonSettings moon = module.moon;
      int count = this.order.size();
      int sidebar = (int)moon.sidebar.getInput();
      float thickness = (float)moon.sidebarWidth.getInput();
      float radius = (float)moon.cornerRadius.getInput();
      float opacity = (float)moon.backgroundOpacity.getInput() / 100.0F;
      float rowHeight = 13.0F + module.rowSpacing();
      float anchor = rightAnchored ? layoutWidth : 0.0F;
      boolean alignedBar = sidebar == (rightAnchored ? 1 : 2);
      double clock = System.nanoTime() / 1.0E9 * moon.colorSpeed.getInput();
      int fill = Material.withAlpha(moon.backgroundColor.color(), opacity);
      float[] widths = new float[count];
      int[] inks = new int[count];

      for (int i = 0; i < count; i++) {
         ArrayListHud.Row row = this.rows.get(this.order.get(i));
         widths[i] = row.textWidth + inset * 2.0F;
         inks[i] = this.moonColor(moon, row, i, clock);
      }

      for (int i = 0; i < count; i++) {
         float width = widths[i];
         float top = i * rowHeight;
         float height = (i + 1) * rowHeight - top;
         float left = rightAnchored ? anchor - width : anchor;
         int marker = moon.sidebarSync.isToggled() ? inks[i] : moon.sidebarColor.color();
         if (moon.background.isToggled() && opacity > 0.0F) {
            float previous = i == 0 ? 0.0F : widths[i - 1];
            float next = i + 1 == count ? 0.0F : widths[i + 1];
            this.ui.steppedRow(anchor, top, height, width, previous, next, radius, rightAnchored, fill, frost, 0.55F, count * rowHeight);
         }

         if (alignedBar) {
            float edge = rightAnchored ? anchor - thickness : anchor;
            this.ui.roundedCorners(edge, top, thickness, height, 0.0F, 0.0F, 0.0F, 0.0F, marker, i > 0, i + 1 < count);
         } else if (sidebar == 3) {
            this.ui.outline(left, top, width, height, radius, thickness, marker);
         } else if (sidebar != 0) {
            float edge = sidebar == 1 ? left + width - thickness : left;
            this.ui.rounded(edge, top + 2.5F, thickness, height - 5.0F, thickness / 2.0F, marker);
         }
      }

      for (int i = 0; i < count; i++) {
         ArrayListHud.Row row = this.rows.get(this.order.get(i));
         float alpha = row.visible.value();
         float left = rightAnchored ? anchor - widths[i] : anchor;
         float offset = (rightAnchored ? 14.0F : -14.0F) * (1.0F - alpha);
         this.ui.alphaPush(alpha);
         this.drawMoonLabel(module, scheme, row, left + inset + offset, (i + 0.5F) * rowHeight, inks[i]);
         this.ui.alphaPop();
      }
   }

   private void drawMoonLabel(ArrayListModule module, Scheme scheme, ArrayListHud.Row row, float x, float y, int ink) {
      boolean shadow = module.moon.shadow.isToggled();
      this.drawMoonText(MOON_NAME, row.name, x, y, ink, shadow);
      if (row.suffix != null) {
         this.drawMoonText(moonSuffixFont(module), row.suffix, x + MOON_NAME.width(row.name) + 4.0F, y, Material.withAlpha(scheme.onSurface, 0.79F), shadow);
      }
   }

   private void drawMoonText(Typeface.Style font, String text, float x, float y, int color, boolean shadow) {
      if (shadow) {
         this.ui.text(font, text, x + 0.6F, y + 0.6F, 1929379840, 0);
      }

      this.ui.text(font, text, x, y, color, 0);
   }

   private int moonColor(ArrayListModule.MoonSettings moon, ArrayListHud.Row row, int index, double clock) {
      int primary = moon.color.color();
      float phase = (float)(0.5 + 0.5 * Math.sin(clock * 2.0 + index * 0.48));
      switch ((int)moon.colors.getInput()) {
         case 1:
            return mix(primary, moon.secondColor.color(), phase);
         case 2:
            return mix(primary, -14342861, phase * 0.55F);
         case 3:
            return Color.HSBtoRGB((float)((clock * 0.15 + index * 0.045) % 1.0), 0.57F, 1.0F);
         case 4:
            return categoryColor(row);
         default:
            return primary;
      }
   }

   private void drawList(
      ArrayListModule module, Scheme scheme, int style, float inset, float layoutWidth, float layoutHeight, boolean rightAnchored, boolean frost
   ) {
      boolean background = module.background() && style != 2;
      boolean blurred = frost && module.blur() && Blur.ready();
      boolean rowBlocks = background && style == 0 && module.backgroundStyle() == 1;
      UI.Dispersion dispersion = HudBlur.texture() == 0 && frost && Theme.hudDispersion() && module.dispersionBlur() && this.ui.dispersionReady()
         ? new UI.Dispersion(
            layoutHeight,
            module.dispersionStrength(),
            module.firstColor().color(),
            module.secondColor().color(),
            rowBlocks && module.rowSpacing() == 0.0F ? this.settledRowWidths(inset) : null,
            rightAnchored
         )
         : null;
      if (background && style == 0 && !rowBlocks) {
         this.drawBackdrop(scheme, 0.0F, 0.0F, layoutWidth, layoutHeight, 0.0F, 6.0F, 0.55F, blurred, dispersion, false, false);
      }

      boolean separateBackdrops = dispersion != null && (rowBlocks || style == 1);
      if (separateBackdrops) {
         this.drawRows(module, scheme, style, inset, layoutWidth, rightAnchored, background, rowBlocks, blurred, dispersion, true);
      }

      this.drawRows(module, scheme, style, inset, layoutWidth, rightAnchored, background, rowBlocks, blurred, separateBackdrops ? dispersion : null, false);
   }

   private float[] settledRowWidths(float inset) {
      int count = this.order.size();
      if (count < 2) {
         return null;
      }

      for (Module entry : this.order) {
         ArrayListHud.Row row = this.rows.get(entry);
         if (!row.offset.isDone() || !row.visible.isDone()) {
            return null;
         }
      }

      float[] widths = new float[count];

      for (int i = 0; i < count; i++) {
         widths[i] = this.rows.get(this.order.get(i)).textWidth + inset * 2.0F;
      }

      return widths;
   }

   private void drawRows(
      ArrayListModule module,
      Scheme scheme,
      int style,
      float inset,
      float layoutWidth,
      boolean rightAnchored,
      boolean background,
      boolean rowBlocks,
      boolean blurred,
      UI.Dispersion dispersion,
      boolean backdropOnly
   ) {
      boolean drawBackdrops = dispersion == null || backdropOnly;
      boolean joinRows = module.rowSpacing() == 0.0F;
      boolean shadowText = module.textShadow() && !background;
      int count = this.order.size();
      float pinnedHeight = count > 0 && this.order.get(0) instanceof SilenceFixModule ? 16.0F + module.rowSpacing() : 0.0F;

      for (int i = 0; i < count; i++) {
         ArrayListHud.Row row = this.rows.get(this.order.get(i));
         float alpha = Material.clamp(row.visible.value(), 0.0F, 1.0F);
         if (!(alpha <= 0.004F)) {
            float top = row.offset.value() + (i == 0 ? 0.0F : pinnedHeight);
            float rowWidth = row.textWidth + inset * 2.0F;
            float left = rightAnchored ? layoutWidth - rowWidth : 0.0F;
            float centerY = top + 8.0F;
            this.ui.alphaPush(alpha);
            this.ui.push();
            int animation = module.animation();
            if (animation == 0 || animation == 2) {
               this.ui.translate(rightAnchored ? (1.0F - alpha) * 14.0F : -(1.0F - alpha) * 14.0F, 0.0F);
            }

            if (animation == 3) {
               float pivotX = rightAnchored ? layoutWidth : 0.0F;
               this.ui.scale(0.9F + 0.1F * alpha, pivotX, centerY);
            }

            boolean joinTop = joinRows && i > 0;
            boolean joinBottom = joinRows && i < count - 1;
            if (drawBackdrops && rowBlocks) {
               float bottomRadius = i == count - 1 ? 6.0F : 0.0F;
               if (dispersion != null) {
                  this.ui.dispersionGlass(left, top, rowWidth, 16.0F, 0.0F, bottomRadius, dispersion, i);
               } else {
                  this.drawBackdrop(scheme, left, top, rowWidth, 16.0F, 0.0F, bottomRadius, 0.55F, blurred, null, joinTop, joinBottom);
               }
            } else if (drawBackdrops && background && style == 1) {
               this.drawBackdrop(scheme, left, top, rowWidth, 16.0F, 8.0F, 8.0F, 0.72F, blurred, dispersion, false, false);
            } else if (drawBackdrops && !background) {
               this.ui.softHudBackdrop(left - 2.0F, top, rowWidth + 4.0F, 16.0F, 4.0F, scheme.surface);
            }

            if (backdropOnly) {
               this.ui.pop();
               this.ui.alphaPop();
            } else {
               int accent = this.accentColor(module, scheme, row, i, count);
               int nameColor = Theme.hudText(accent, style == 0 ? scheme.onSurface : accent);
               int suffixColor = Material.withAlpha(Theme.hudText(accent, style == 2 ? accent : scheme.onSurface), style == 2 ? 1.0F : 0.72F);
               if (background && style == 1) {
                  if (dispersion == null) {
                     this.ui.rounded(left, top, rowWidth, 16.0F, 8.0F, Material.withAlpha(accent, 0.22F));
                  }

                  if (module.outline()) {
                     this.ui.outline(left, top, rowWidth, 16.0F, 8.0F, 1.0F, Material.withAlpha(accent, 0.5F));
                  }
               }

               if (background && style == 0) {
                  float barX = rightAnchored ? layoutWidth - 2.0F : 0.0F;
                  float bottomInset = !rowBlocks && i == count - 1 ? 3.0F : 0.0F;
                  this.ui.roundedCorners(barX, top, 2.0F, 16.0F - bottomInset, 0.0F, 0.0F, 0.0F, 0.0F, accent, joinTop, joinBottom);
               }

               float textRight = layoutWidth - inset;
               float textLeft = inset;
               if (rightAnchored) {
                  float cursor = textRight;
                  if (row.suffix != null) {
                     if (shadowText) {
                        this.ui.text(Typeface.BODY, row.suffix, cursor + 1.0F, centerY + 1.0F, shadow(), 2);
                     }

                     this.ui.text(Typeface.BODY, row.suffix, cursor, centerY, suffixColor, 2);
                     cursor -= Typeface.BODY.width(row.suffix) + 4.0F;
                  }

                  if (shadowText) {
                     this.ui.text(Typeface.HEADLINE, row.name, cursor + 1.0F, centerY + 1.0F, shadow(), 2);
                  }

                  this.ui.text(Typeface.HEADLINE, row.name, cursor, centerY, nameColor, 2);
               } else {
                  float cursor = textLeft;
                  if (shadowText) {
                     this.ui.text(Typeface.HEADLINE, row.name, cursor + 1.0F, centerY + 1.0F, shadow(), 0);
                  }

                  this.ui.text(Typeface.HEADLINE, row.name, cursor, centerY, nameColor, 0);
                  cursor += Typeface.HEADLINE.width(row.name) + 4.0F;
                  if (row.suffix != null) {
                     if (shadowText) {
                        this.ui.text(Typeface.BODY, row.suffix, cursor + 1.0F, centerY + 1.0F, shadow(), 0);
                     }

                     this.ui.text(Typeface.BODY, row.suffix, cursor, centerY, suffixColor, 0);
                  }
               }

               this.ui.pop();
               this.ui.alphaPop();
            }
         }
      }
   }

   private void drawBackdrop(
      Scheme scheme,
      float x,
      float y,
      float width,
      float height,
      float topRadius,
      float bottomRadius,
      float fillOpacity,
      boolean blurred,
      UI.Dispersion dispersion,
      boolean joinTop,
      boolean joinBottom
   ) {
      if (dispersion != null) {
         this.ui.dispersionGlass(x, y, width, height, topRadius, bottomRadius, dispersion, -1);
      } else {
         if (!blurred && HudBlur.texture() <= 0
            || !this.ui
               .hudFrostCorners(
                  x, y, width, height, topRadius, topRadius, bottomRadius, bottomRadius, Material.withAlpha(scheme.surface, 1.0F), 0.55F, joinTop, joinBottom
               )) {
            this.ui
               .roundedCorners(
                  x, y, width, height, topRadius, topRadius, bottomRadius, bottomRadius, Material.withAlpha(scheme.surface, fillOpacity), joinTop, joinBottom
               );
         }
      }
   }

   private int accentColor(ArrayListModule module, Scheme scheme, ArrayListHud.Row row, int index, int count) {
      switch (module.colors()) {
         case 1:
            return module.color().color();
         case 2:
            float phase = (float)(Math.sin(System.nanoTime() / 1.0E9 * module.colorSpeed() + Math.toRadians(index * module.colorSpread())) * 0.5 + 0.5);
            return mix(module.firstColor().color(), module.secondColor().color(), phase);
         case 3:
            float t = count <= 1 ? 0.0F : (float)index / (count - 1);
            return mix(module.firstColor().color(), module.secondColor().color(), t);
         case 4:
            float hue = (float)((System.nanoTime() / 1.0E9 * 60.0 * module.colorSpeed() + index * module.colorSpread()) % 360.0);
            return Color.HSBtoRGB((hue < 0.0F ? hue + 360.0F : hue) / 360.0F, 0.75F, 1.0F);
         case 5:
            return categoryColor(row);
         default:
            return scheme.primary;
      }
   }

   private static int categoryColor(ArrayListHud.Row row) {
      float hue = row.module.moduleCategory().ordinal() * 67.0F % 360.0F;
      return Color.HSBtoRGB(hue / 360.0F, 0.7F, 1.0F);
   }

   private static int shadow() {
      return 1929379840;
   }

   private static int mix(int from, int to, float t) {
      t = Material.clamp(t, 0.0F, 1.0F);
      return Material.argb(
         255,
         Math.round(Material.red(from) + (Material.red(to) - Material.red(from)) * t),
         Math.round(Material.green(from) + (Material.green(to) - Material.green(from)) * t),
         Math.round(Material.blue(from) + (Material.blue(to) - Material.blue(from)) * t)
      );
   }

   public void dragTo(ArrayListModule module, float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float maxX = Math.max(1.0F, resolution.func_78326_a() - this.w);
      float maxY = Math.max(1.0F, resolution.func_78328_b() - this.h);
      float percentX = Material.clamp(desiredX / maxX * 100.0F, 0.0F, 100.0F);
      float percentY = Material.clamp(desiredY / maxY * 100.0F, 0.0F, 100.0F);
      module.setPosition(percentX, percentY);
      this.x = maxX * (percentX / 100.0F);
      this.y = maxY * (percentY / 100.0F);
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
      this.rows.clear();
      this.order.clear();
      this.visible.set(0.0F);
      this.cardWidth.set(60.0F);
      this.cardHeight.set(16.0F);
      ChatHudDrag.release(this);
      this.lastFrame = 0L;
   }

   private float tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      return delta;
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static final class Row {
      private final Module module;
      private final Anim visible = new Anim(0.0F);
      private final Anim offset = new Anim(0.0F);
      private String name = "";
      private String suffix;
      private float textWidth;

      private Row(Module module) {
         this.module = module;
      }
   }
}
