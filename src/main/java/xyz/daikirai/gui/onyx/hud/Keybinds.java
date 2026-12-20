package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.BindComponent;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.KeybindsModule;

public final class Keybinds {
   private static final float PAD = 10.0F;
   private static final float HEADER = 30.0F;
   private static final float HEADER_ICON = 26.0F;
   private static final float HEADER_ICON_RADIUS = 9.0F;
   private static final float HEADER_TITLE_GAP = 8.0F;
   private static final float ROW_HEIGHT = 32.0F;
   private static final float ROW_GAP = 6.0F;
   private static final float ROW_PAD = 5.0F;
   private static final float CARD_RADIUS = 26.0F;
   private static final float KEYCAP_HEIGHT = 24.0F;
   private static final float KEYCAP_RADIUS = 9.0F;
   private static final float KEYCAP_MIN_WIDTH = 26.0F;
   private static final float KEYCAP_MAX_WIDTH = 66.0F;
   private static final float KEYCAP_TEXT_PAD = 12.0F;
   private static final float KEYCAP_NAME_GAP = 10.0F;
   private static final float NAME_MAX_WIDTH = 110.0F;
   private static final float CHIP_WIDTH = 30.0F;
   private static final float CHIP_MORPH = 4.0F;
   private static final float CHIP_HEIGHT = 16.0F;
   private static final float HEADER_COUNT_HEIGHT = 18.0F;
   private static final float MARGIN = 10.0F;
   private static final float EDGE = 20.0F;
   private static final float MIN_CARD_WIDTH = 132.0F;
   private static final float RETRO_PAD = 6.0F;
   private static final float RETRO_ROWS_TOP = 31.0F;
   private static final float RETRO_KEY = 20.0F;
   private static final float RETRO_ROW_GAP = 4.0F;
   private static final float RETRO_NAME_X = 32.0F;
   private static final float RETRO_NAME_MAX = 100.0F;
   private static final float RETRO_RADIUS = 12.0F;
   private static final float RETRO_MIN_WIDTH = 38.0F;
   private static final float RETRO_EMPTY_HEIGHT = 37.0F;
   private static final String KEYBOARD_ICON = "\ue312";
   private static final float ROW_VISIBLE = 0.002F;
   private static final float BLUR_COVERAGE = 0.55F;
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private final Anim cardWidth = new Anim(132.0F);
   private final Anim retroHeight = new Anim(57.0F);
   private final Anim retroHover = new Anim(0.0F);
   private final Map<Module, Keybinds.Entry> cache = new HashMap<>();
   private final List<Keybinds.Entry> entries = new ArrayList<>();
   private boolean retroStyle;
   private long lastFrame;
   private float x;
   private float y;
   private float w;
   private float h;
   private final HudTransition transition = new HudTransition();

   public void render(KeybindsModule module, boolean preview) {
      if (module != null) {
         if (preview) {
            this.drawHud(module, true);
         } else if (module.retro()) {
            Minecraft mc = Minecraft.func_71410_x();
            if (mc.field_71441_e != null && mc.field_71439_g != null && (module.isEnabled() || !this.entries.isEmpty() || !this.visible.isDone())) {
               this.drawHud(module, false);
            }
         } else {
            this.transition.render(module.isEnabled(), () -> this.drawHud(module, false));
         }
      }
   }

   private void drawHud(KeybindsModule module, boolean preview) {
      boolean retro = module.retro();
      if (this.retroStyle != retro) {
         this.retroStyle = retro;
         this.reset();
      }

      float delta = this.tick();
      Minecraft mc = Minecraft.func_71410_x();
      boolean chatOpen = mc.field_71462_r instanceof GuiChat;
      boolean active = this.updateEntries(module, retro, preview, chatOpen, delta);
      Ease exit = retro ? Ease.NOTIFICATION_EXIT : Ease.DECELERATE;
      this.visible.to(active ? 1.0F : 0.0F, active ? 300.0F : 200.0F, active ? Ease.EMPHASIZED : exit);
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
      float nameWidth = this.nameWidth(retro);
      float widthTarget = retro ? this.retroWidth(nameWidth) : this.cardWidth(module, this.keycapWidth(), nameWidth);
      this.cardWidth.to(widthTarget, retro ? 300.0F : 280.0F, Ease.EMPHASIZED_DECELERATE);
      this.cardWidth.update(delta);
      float base = module.scale();
      float entrance = 0.94F + 0.06F * fade;
      float scale = base * entrance;
      float layoutWidth = this.cardWidth.value();
      float layoutHeight;
      if (retro) {
         int count = this.entries.size();
         float heightTarget = 37.0F + count * 20.0F + Math.max(0, count - 1) * 4.0F;
         this.retroHeight.to(heightTarget, 300.0F, Ease.EMPHASIZED_DECELERATE);
         this.retroHeight.update(delta);
         layoutHeight = this.retroHeight.value();
      } else {
         layoutHeight = this.cardHeight();
      }

      float boundsScale = retro && !preview ? scale : base;
      this.w = layoutWidth * boundsScale;
      this.h = layoutHeight * boundsScale;
      float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F);
      this.x = 10.0F + maxX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
      this.y = 10.0F + maxY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);
      if (!preview) {
         ChatHudDrag.update(this, resolution, this.x, this.y, this.w, this.h, (left, top) -> this.dragTo(module, left, top));
      }

      if (retro) {
         boolean dragging = !preview && ChatHudDrag.owns(this);
         boolean hovered = !preview && chatOpen && this.hovered(mc, resolution);
         float hover = dragging ? 0.1F : (hovered ? 0.08F : 0.0F);
         this.retroHover.to(hover, dragging ? 100.0F : 150.0F, Ease.EMPHASIZED_DECELERATE);
         this.retroHover.update(delta);
      }

      try {
         if (!preview) {
            GlStateManager.func_179094_E();
            mc.field_71460_t.func_78478_c();
         }

         if (Theme.frost() && module.frosted() && fade > 0.01F) {
            Blur.prepare();
         }

         this.ui.begin();
         this.ui.alphaPush(fade);
         this.ui.push();
         if (retro) {
            this.ui.translate(this.x, this.y + (1.0F - fade) * 5.0F);
            this.ui.scale(preview ? base : scale, 0.0F, 0.0F);
            this.drawRetroCard(module, scheme, layoutWidth, layoutHeight);
         } else {
            this.ui.translate(this.x + this.w / 2.0F, this.y + this.h / 2.0F);
            this.ui.scale(scale, 0.0F, 0.0F);
            this.ui.translate(-layoutWidth / 2.0F, -layoutHeight / 2.0F);
            this.drawCard(module, scheme, layoutWidth, layoutHeight, this.cardWidth.target());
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

   private void drawCard(KeybindsModule module, Scheme scheme, float width, float height, float targetWidth) {
      int surface = Material.withAlpha(scheme.surfaceContainerHigh, 1.0F);
      this.ui.shadow(0.0F, 0.0F, width, height, 26.0F, 3);
      this.ui.hudBackground(0.0F, 0.0F, width, height, 26.0F, surface, module.frosted(), 0.55F);
      this.drawHeader(module, scheme, width);
      float rowsTop = 50.0F;
      float keycapWidth = this.keycapWidth();
      this.ui.scissorPush(0.0F, rowsTop - 4.0F, width, Math.max(0.0F, height - rowsTop - 10.0F + 4.0F));
      float cursor = rowsTop;

      for (Keybinds.Entry entry : this.entries) {
         float show = entry.reveal();
         if (show != 0.0F) {
            if (show < 1.0F) {
               this.ui.scissorPush(10.0F, cursor, width - 20.0F, 32.0F * show);
            }

            this.ui.push();
            this.ui.alphaPush(show);
            this.ui.translate(10.0F, cursor - (1.0F - show) * 6.0F);
            this.drawRow(scheme, entry, width - 20.0F, keycapWidth, surface, targetWidth - 20.0F);
            this.ui.alphaPop();
            this.ui.pop();
            if (show < 1.0F) {
               this.ui.scissorPop();
            }

            cursor += 38.0F * show;
         }
      }

      this.ui.scissorPop();
   }

   private void drawRetroCard(KeybindsModule module, Scheme scheme, float width, float height) {
      this.ui.softShadow(0.0F, 0.0F, width, height, 12.0F, 6.0F, Material.withAlpha(scheme.shadow, 0.055F));
      this.ui.softShadow(0.0F, 3.0F, width, height, 12.0F, 9.0F, Material.withAlpha(scheme.shadow, 0.075F));
      this.ui.hudBackground(0.0F, 0.0F, width, height, 12.0F, scheme.surfaceContainerHigh, module.frosted(), 0.55F);
      this.ui.icon("\ue312", 12.0F, 14.0F, 12.0F, scheme.primary);
      this.ui.text(Typeface.LABEL_TIGHT, UiLanguage.text("Keybinds"), 23.0F, 14.0F, scheme.onSurface, 0);
      this.ui.rect(6.0F, 25.0F, width - 12.0F, 1.0F, Material.withAlpha(scheme.outlineVariant, 0.7F));
      float rowY = 31.0F;

      for (Keybinds.Entry entry : this.entries) {
         float show = entry.reveal();
         if (show > 0.0F) {
            float slide = (1.0F - show) * 5.0F;
            float centerY = rowY + 10.0F;
            this.ui.alphaPush(show);
            this.ui.rounded(6.0F + slide, rowY, 20.0F, 20.0F, 4.0F, scheme.secondaryContainer);
            this.ui.text(Typeface.CAPTION, entry.label, 16.0F + slide, centerY, scheme.onSecondaryContainer, 1);
            String name = this.ui.truncate(Typeface.CAPTION, displayName(entry.module), 100.0F);
            this.ui.text(Typeface.CAPTION, name, 32.0F + slide, centerY, scheme.onSurface, 0);
            this.ui.alphaPop();
         }

         rowY += 24.0F;
      }

      if (this.retroHover.value() > 0.001F) {
         this.ui.rounded(0.0F, 0.0F, width, height, 12.0F, Material.withAlpha(scheme.onSurface, this.retroHover.value()));
      }
   }

   private void drawHeader(KeybindsModule module, Scheme scheme, float width) {
      float top = 10.0F;
      float iconY = top + 2.0F;
      this.ui.rounded(10.0F, iconY, 26.0F, 26.0F, 9.0F, scheme.primaryContainer);
      this.ui.icon("\ue312", 23.0F, iconY + 13.0F, 15.0F, scheme.onPrimaryContainer);
      float titleX = 44.0F;
      this.ui.text(Typeface.HEADLINE, UiLanguage.text("Keybinds"), titleX, top + 15.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
      if (module.showCount()) {
         int enabled = 0;

         for (Keybinds.Entry entry : this.entries) {
            if (entry.wanted && entry.module.isEnabled()) {
               enabled++;
            }
         }

         String count = enabled + "/" + this.entries.size();
         float countWidth = Typeface.MICRO.width(count) + 14.0F;
         float countX = width - 10.0F - countWidth;
         float countY = top + 6.0F;
         this.ui.rounded(countX, countY, countWidth, 18.0F, 9.0F, scheme.secondaryContainer);
         this.ui.text(Typeface.MICRO, count, countX + countWidth / 2.0F, countY + 9.0F, scheme.onSecondaryContainer, 1);
      }

      this.ui.rect(10.0F, top + 30.0F + 3.0F, width - 20.0F, 1.0F, Material.withAlpha(scheme.outlineVariant, 0.6F));
   }

   private void drawRow(Scheme scheme, Keybinds.Entry entry, float width, float keycapWidth, int surface, float targetWidth) {
      float t = Material.clamp(entry.state.value(), 0.0F, 1.0F);
      float radius = 16.0F;
      int rowOff = Material.mix(surface, scheme.surfaceContainerLow, 0.7F);
      int rowOn = Material.mix(surface, scheme.primaryContainer, 0.85F);
      int rowFill = Material.mix(rowOff, rowOn, t);
      this.ui.rounded(0.0F, 0.0F, width, 32.0F, radius, rowFill);
      float flash = Material.clamp(entry.flash.value(), 0.0F, 1.0F);
      if (flash > 0.001F) {
         this.ui.rounded(0.0F, 0.0F, width, 32.0F, radius, Material.withAlpha(scheme.primary, 0.13F * flash));
         this.ui.outline(0.0F, 0.0F, width, 32.0F, radius, 1.0F, Material.withAlpha(scheme.primary, 0.55F * flash));
      }

      this.drawKeycap(scheme, entry, rowFill, t);
      this.drawName(scheme, entry, Math.max(width, targetWidth), keycapWidth, t);
      this.drawStateChip(scheme, entry, width, rowFill, t);
   }

   private void drawKeycap(Scheme scheme, Keybinds.Entry entry, int rowFill, float t) {
      float keycapWidth = this.keycapWidth();
      float keycapX = 5.0F;
      float keycapY = 4.0F;
      float pop = Math.max(0.7F, Math.min(1.15F, entry.pop.value()));
      float pressed = Material.clamp(entry.press.value(), 0.0F, 1.0F);
      pop *= 1.0F - 0.04F * pressed;
      this.ui.push();
      this.ui.translate(keycapX + keycapWidth / 2.0F, keycapY + 12.0F + pressed * 0.8F);
      this.ui.scale(pop, 0.0F, 0.0F);
      this.ui.translate(-keycapWidth / 2.0F, -12.0F);
      int off = Material.mix(rowFill, scheme.surfaceContainerHighest, 0.92F);
      int fill = Material.mix(off, scheme.primary, t);
      int border = Material.mix(scheme.outlineVariant, scheme.primary, t);
      int label = Material.mix(Theme.hudText(scheme.primary, scheme.onSurfaceVariant), scheme.onPrimary, t);
      this.ui.rounded(0.0F, 1.5F, keycapWidth, 24.0F, 9.0F, Material.mix(fill, scheme.shadow, 0.3F));
      this.ui.rounded(0.0F, 0.0F, keycapWidth, 22.5F, 9.0F, fill);
      this.ui.outline(0.0F, 0.0F, keycapWidth, 22.5F, 9.0F, 1.0F, Material.withAlpha(border, 1.0F - 0.65F * t));
      this.ui.text(Typeface.CAPTION, entry.label, keycapWidth / 2.0F, 11.25F, label, 1);
      this.ui.pop();
   }

   private void drawName(Scheme scheme, Keybinds.Entry entry, float width, float keycapWidth, float t) {
      float nameX = 5.0F + keycapWidth + 10.0F;
      float chipX = width - 5.0F - 34.0F;
      float available = Math.max(0.0F, chipX - 6.0F - nameX) + 1.0F;
      String name = this.ui.truncate(Typeface.BODY_MEDIUM, Text.strip(UiLanguage.moduleName(entry.module)), Math.min(110.0F, available));
      this.ui
         .text(
            Typeface.BODY_MEDIUM,
            name,
            nameX,
            16.0F,
            Material.mix(Theme.hudText(scheme.primary, scheme.onSurfaceVariant), Theme.hudText(scheme.onPrimaryContainer, scheme.onSurface), t),
            0
         );
   }

   private void drawStateChip(Scheme scheme, Keybinds.Entry entry, float width, int rowFill, float t) {
      float chipWidth = 30.0F + 4.0F * t;
      float chipX = width - 5.0F - chipWidth;
      float chipY = 8.0F;
      float radius = 8.0F;
      int offFill = Material.mix(rowFill, scheme.surfaceContainerHighest, 0.9F);
      int onFill = scheme.primary;
      this.ui.rounded(chipX, chipY, chipWidth, 16.0F, radius, Material.mix(offFill, onFill, t));
      int offText = Theme.hudText(scheme.primary, scheme.onSurfaceVariant);
      int onText = scheme.onPrimary;
      int textColor = Material.mix(offText, onText, t);
      if (t < 0.999F) {
         this.ui.alphaPush(1.0F - t);
         this.ui.text(Typeface.MICRO, UiLanguage.text("OFF"), chipX + chipWidth / 2.0F, chipY + 8.0F, textColor, 1);
         this.ui.alphaPop();
      }

      if (t > 0.001F) {
         this.ui.alphaPush(t);
         this.ui.text(Typeface.MICRO, UiLanguage.text("ON"), chipX + chipWidth / 2.0F, chipY + 8.0F, textColor, 1);
         this.ui.alphaPop();
      }
   }

   private boolean updateEntries(KeybindsModule module, boolean retro, boolean preview, boolean chatOpen, float delta) {
      List<Module> wanted = new ArrayList<>();

      for (Module candidate : ModuleManager.modules) {
         if (trackable(candidate)
            && (
               retro
                  ? candidate != ClickGuiModule.instance && (module.isEnabled() || preview) && (preview || candidate.isEnabled())
                  : !module.enabledOnly() || candidate.isEnabled()
            )) {
            wanted.add(candidate);
         }
      }

      for (Keybinds.Entry entry : this.cache.values()) {
         entry.wanted = false;
      }

      for (Module candidate : wanted) {
         Keybinds.Entry entry = this.cache.get(candidate);
         if (entry == null) {
            entry = new Keybinds.Entry(candidate);
            entry.state.set(candidate.isEnabled() ? 1.0F : 0.0F);
            this.cache.put(candidate, entry);
         }

         entry.wanted = true;
         entry.label = retro ? retroKeyLabel(candidate.getKeycode()) : Keybinds.Entry.label(candidate.getKeycode());
         entry.show.to(1.0F, retro ? 150.0F : 240.0F, retro ? Ease.EMPHASIZED : Ease.EMPHASIZED_DECELERATE);
      }

      this.cache.values().removeIf(entryx -> {
         if (!entryx.wanted) {
            entryx.show.to(0.0F, retro ? 100.0F : 180.0F, retro ? Ease.NOTIFICATION_EXIT : Ease.DECELERATE);
         }

         entryx.show.update(delta);
         if (!retro) {
            entryx.animateToggle(entryx.module.isEnabled());
            entryx.animatePress(entryx.module, chatOpen, delta);
            entryx.update(delta);
         }

         return !entryx.wanted && entryx.show.isDone();
      });
      this.entries.clear();
      if (retro) {
         for (Module candidate : ModuleManager.modules) {
            Keybinds.Entry entry = this.cache.get(candidate);
            if (entry != null) {
               this.entries.add(entry);
            }
         }
      } else {
         this.entries.addAll(this.cache.values());
         this.entries.sort(Comparator.comparing(e -> e.name.toLowerCase()));
      }

      return retro ? !wanted.isEmpty() : !this.entries.isEmpty();
   }

   private static String retroKeyLabel(int key) {
      if (key < 0) {
         switch (key + 100) {
            case 0:
               return "LMB";
            case 1:
               return "RMB";
            case 2:
               return "MMB";
            default:
               String label = "M" + (key + 101);
               return label.substring(0, Math.min(3, label.length()));
         }
      } else {
         String keyName = Keyboard.getKeyName(key);
         if (keyName == null) {
            return "NON";
         }

         String label = keyName.trim().toUpperCase(Locale.ROOT);
         return label.substring(0, Math.min(3, label.length()));
      }
   }

   private static String displayName(Module module) {
      return Text.strip(UiLanguage.moduleName(module));
   }

   private static boolean trackable(Module candidate) {
      if (candidate == null || candidate == KeybindsModule.instance) {
         return false;
      }

      if (candidate.isProfile() || candidate.noToggle || !candidate.canBeBound()) {
         return false;
      }

      if (KeybindsHidden.isHidden(candidate)) {
         return false;
      }

      int key = candidate.getKeycode();
      return key != 0 && key != -1;
   }

   private float keycapWidth() {
      float width = 26.0F;

      for (Keybinds.Entry entry : this.entries) {
         if (entry.measured()) {
            width = Math.max(width, Math.min(66.0F, Typeface.CAPTION.width(entry.label) + 12.0F));
         }
      }

      return width;
   }

   private float nameWidth(boolean retro) {
      float width = 0.0F;

      for (Keybinds.Entry entry : this.entries) {
         if (entry.measured()) {
            width = Math.max(width, Math.min(retro ? 100.0F : 110.0F, (retro ? Typeface.CAPTION : Typeface.BODY_MEDIUM).width(displayName(entry.module))));
         }
      }

      return retro ? width : width + 2.0F;
   }

   private float retroWidth(float nameWidth) {
      return Math.max(29.0F + Typeface.LABEL_TIGHT.width(UiLanguage.text("Keybinds")), 38.0F + nameWidth);
   }

   private float cardWidth(KeybindsModule module, float keycapWidth, float nameWidth) {
      float rows = 30.0F + keycapWidth + 10.0F + nameWidth + 6.0F + 30.0F + 4.0F;
      float title = Typeface.HEADLINE.width(UiLanguage.text("Keybinds"));
      float header = 54.0F + title;
      if (module.showCount()) {
         header += 10.0F + Typeface.MICRO.width(this.entries.size() + "/" + this.entries.size()) + 14.0F + 8.0F;
      }

      return Math.max(132.0F, Math.max(rows, header));
   }

   private float cardHeight() {
      float rows = 0.0F;
      float lastReveal = 0.0F;

      for (Keybinds.Entry entry : this.entries) {
         float reveal = entry.reveal();
         if (reveal > 0.0F) {
            rows += 38.0F * reveal;
            lastReveal = reveal;
         }
      }

      rows = Math.max(32.0F, rows - 6.0F * lastReveal);
      return 60.0F + rows;
   }

   private boolean hovered(Minecraft mc, ScaledResolution resolution) {
      float mouseX = (float)(Mouse.getX() * resolution.func_78326_a()) / mc.field_71443_c;
      float mouseY = resolution.func_78328_b() - (float)(Mouse.getY() * resolution.func_78328_b()) / mc.field_71440_d - 1.0F;
      return this.inside(mouseX, mouseY);
   }

   public void dragTo(KeybindsModule module, float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float maxX = Math.max(1.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(1.0F, resolution.func_78328_b() - this.h - 20.0F);
      float percentX = Material.clamp((desiredX - 10.0F) / maxX * 100.0F, 0.0F, 100.0F);
      float percentY = Material.clamp((desiredY - 10.0F) / maxY * 100.0F, 0.0F, 100.0F);
      module.setPosition(percentX, percentY);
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

   public int rows() {
      return this.entries.size();
   }

   public void reset() {
      this.cache.clear();
      this.entries.clear();
      this.visible.set(0.0F);
      this.cardWidth.set(this.retroStyle ? 38.0F : 132.0F);
      this.retroHeight.set(57.0F);
      this.retroHover.set(0.0F);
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

   private static final class Entry {
      private final Module module;
      private final String name;
      private final Anim state = new Anim(0.0F);
      private final Anim show = new Anim(0.0F);
      private final Anim flash = new Anim(0.0F);
      private final Spring pop = new Spring(1.0F);
      private final Spring press = new Spring(0.0F);
      private String label;
      private boolean wanted;
      private boolean lastEnabled;

      private Entry(Module module) {
         this.module = module;
         this.name = Text.strip(module.getName());
         this.lastEnabled = module.isEnabled();
      }

      private float reveal() {
         float progress = Material.clamp(this.show.value(), 0.0F, 1.0F);
         return progress > 0.002F ? progress : 0.0F;
      }

      private boolean measured() {
         return this.wanted || this.reveal() > 0.0F;
      }

      private void animateToggle(boolean enabled) {
         if (enabled != this.lastEnabled) {
            this.lastEnabled = enabled;
            this.state.to(enabled ? 1.0F : 0.0F, 300.0F, Ease.EMPHASIZED_DECELERATE);
            this.flash.set(1.0F);
            this.flash.to(0.0F, 520.0F, Ease.DECELERATE);
            this.pop.impulse(enabled ? 2.6F : -1.8F);
         }
      }

      private void animatePress(Module candidate, boolean chatOpen, float delta) {
         boolean down = !chatOpen && candidate.isEnabled() && isDown(candidate.getKeycode());
         this.press.target(down ? 1.0F : 0.0F);
         this.press.update(delta);
      }

      private void update(float delta) {
         this.state.update(delta);
         this.flash.update(delta);
         this.pop.update(delta);
      }

      private static boolean isDown(int key) {
         return key < 0 ? Mouse.isButtonDown(key + 100) : key > 0 && Keyboard.isKeyDown(key);
      }

      private static String label(int key) {
         if (key < 0) {
            return "MB" + (key + 100);
         }

         String name = BindComponent.keyName(key);
         if (name != null && !name.isEmpty()) {
            switch (name) {
               case "APOSTROPHE":
                  return "'";
               case "GRAVE":
                  return "`";
               case "BACKSLASH":
                  return "\\";
               case "SEMICOLON":
                  return ";";
               case "LBRACKET":
                  return "[";
               case "RBRACKET":
                  return "]";
               case "EQUALS":
                  return "=";
               case "MINUS":
                  return "-";
               case "COMMA":
                  return ",";
               case "PERIOD":
                  return ".";
               case "SLASH":
                  return "/";
               case "MULTIPLY":
                  return "*";
               case "DIVIDE":
                  return "/";
               case "DECIMAL":
                  return ".";
               case "SUBTRACT":
                  return "-";
               case "ADD":
                  return "+";
               case "LCONTROL":
                  return "LCTRL";
               case "RCONTROL":
                  return "RCTRL";
               case "LMENU":
                  return "LALT";
               case "RMENU":
                  return "RALT";
               case "CAPITAL":
                  return "CAPS";
               case "RETURN":
                  return "ENTER";
               case "BACK":
                  return "BKSP";
               case "ESCAPE":
                  return "ESC";
               case "PRIOR":
                  return "PGUP";
               case "NEXT":
                  return "PGDN";
               case "INSERT":
                  return "INS";
               case "DELETE":
                  return "DEL";
               default:
                  if (name.startsWith("NUMPAD") && name.length() == 7) {
                     return "NUM" + name.charAt(6);
                  } else {
                     return name.length() <= 8 ? name : name.substring(0, 8);
                  }
            }
         } else {
            return "?";
         }
      }
   }
}
