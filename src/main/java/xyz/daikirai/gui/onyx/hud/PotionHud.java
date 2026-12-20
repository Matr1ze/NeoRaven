package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.PotionHudModule;

public final class PotionHud {
   private static final ResourceLocation INVENTORY = new ResourceLocation("textures/gui/container/inventory.png");
   private static final float PAD = 6.0F;
   private static final float HEADER = 31.0F;
   private static final float DIVIDER_Y = 25.0F;
   private static final float ROW_H = 24.0F;
   private static final float ICON = 18.0F;
   private static final float ICON_X = 6.0F;
   private static final float TEXT_X_ICON = 30.0F;
   private static final float TEXT_X = 8.0F;
   private static final float DURATION_RIGHT = 8.0F;
   private static final float BOTTOM_PAD = 6.0F;
   private static final float RADIUS = 14.0F;
   private static final float MIN_WIDTH = 96.0F;
   private static final float MAX_WIDTH = 240.0F;
   private static final float NAME_MAX = 110.0F;
   private static final float MARGIN = 10.0F;
   private static final float EDGE = 20.0F;
   private static final float BLUR_COVERAGE = 0.55F;
   private static final float ROW_ENTER_MS = 150.0F;
   private static final float ROW_LEAVE_MS = 100.0F;
   private static final int LOW_TIME_TICKS = 200;
   private static final float WAVE_HEIGHT = 32.0F;
   private static final float WAVE_GAP = 5.0F;
   private static final String[] ROMAN = new String[]{"", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
   private static final String TITLE = "Potions";
   private static final String HEADER_ICON = "\uea4b";
   private static final String NO_EFFECTS = "No effects";
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private final Anim cardWidth = new Anim(96.0F);
   private final Anim cardHeight = new Anim(60.0F);
   private final Map<Integer, Anim> rowAnims = new HashMap<>();
   private final Map<Integer, PotionHud.WaveTimer> waveTimers = new HashMap<>();
   private EntityPlayerSP wavePlayer;
   private long lastFrame;
   private float x;
   private float y;
   private float w = 96.0F;
   private float h = 60.0F;
   private final HudTransition transition = new HudTransition();

   public void render(PotionHudModule module, boolean preview) {
      if (module != null) {
         if (preview) {
            this.drawHud(module, true);
         } else {
            this.transition.render(module.isEnabled(), () -> this.drawHud(module, false));
         }
      }
   }

   private void drawHud(PotionHudModule module, boolean preview) {
      float delta = this.tick();
      Minecraft mc = Minecraft.func_71410_x();
      boolean chatOpen = mc.field_71462_r instanceof GuiChat;
      List<PotionHud.Row> rows = this.collect(module, preview, chatOpen);
      this.animateRows(rows, delta);
      if (!preview) {
         this.updateWaveTimers(mc.field_71439_g, rows, delta);
      }

      boolean active = !rows.isEmpty();
      this.visible.to(active ? 1.0F : 0.0F, active ? 240.0F : 180.0F, active ? Ease.EMPHASIZED : Ease.DECELERATE);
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
      boolean wave = module.liquidWave();
      if (wave) {
         float width = 128.0F;

         for (PotionHud.Row row : rows) {
            width = Math.max(width, (module.showIcons() ? 46.0F : 26.0F) + Typeface.BODY_MEDIUM.width(row.name));
         }

         this.cardWidth.set(Math.min(width, 240.0F));
         this.cardHeight.set(Math.max(1, rows.size()) * 37.0F - 5.0F);
      } else {
         this.cardWidth.to(contentWidth(module, rows), 240.0F, Ease.EMPHASIZED_DECELERATE);
         this.cardHeight.to(31.0F + rows.size() * 24.0F + 6.0F, 240.0F, Ease.EMPHASIZED_DECELERATE);
         this.cardWidth.update(delta);
         this.cardHeight.update(delta);
      }

      float base = module.scale();
      float layoutWidth = this.cardWidth.value();
      float layoutHeight = this.cardHeight.value();
      if (wave) {
         base = Math.min(
            base, Math.min(Math.max(1.0F, resolution.func_78326_a() - 20.0F) / layoutWidth, Math.max(1.0F, resolution.func_78328_b() - 20.0F) / layoutHeight)
         );
      }

      float scale = base * (0.94F + 0.06F * fade);
      this.w = layoutWidth * base;
      this.h = layoutHeight * base;
      float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F);
      this.x = 10.0F + maxX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
      this.y = 10.0F + maxY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);
      if (!preview) {
         ChatHudDrag.update(this, resolution, this.x, this.y, this.w, this.h, (left, top) -> this.dragTo(module, left, top));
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
         this.ui.translate(this.x + this.w / 2.0F, this.y + this.h / 2.0F);
         this.ui.scale(scale, 0.0F, 0.0F);
         this.ui.translate(-layoutWidth / 2.0F, -layoutHeight / 2.0F);
         if (wave) {
            this.drawWave(module, scheme, rows, layoutWidth, preview);
         } else {
            this.drawCard(module, scheme, rows, layoutWidth, layoutHeight);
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

   private List<PotionHud.Row> collect(PotionHudModule module, boolean preview, boolean chatOpen) {
      List<PotionHud.Row> rows = new ArrayList<>();
      if (preview) {
         rows.add(sample(module, Potion.field_76424_c, 1, "1:23", false));
         rows.add(sample(module, Potion.field_76426_n, 0, "4:56", false));
         rows.add(sample(module, Potion.field_76428_l, 0, "0:08", true));
         return rows;
      }

      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71439_g != null && mc.field_71441_e != null) {
         for (PotionEffect effect : new ArrayList<PotionEffect>(mc.field_71439_g.func_70651_bq())) {
            if (effect != null && (!module.hideAmbient() || !effect.func_82720_e())) {
               Potion potion = effect.func_76456_a() >= 0 && effect.func_76456_a() < Potion.field_76425_a.length
                  ? Potion.field_76425_a[effect.func_76456_a()]
                  : null;
               if (potion != null) {
                  String name = name(module, potion, effect.func_76458_c());
                  rows.add(
                     new PotionHud.Row(
                        potion.func_76396_c(),
                        name,
                        duration(effect),
                        potion.func_76400_d() ? potion.func_76392_e() : -1,
                        potion.func_76401_j(),
                        low(effect),
                        ticks(effect),
                        effect.func_76458_c()
                     )
                  );
               }
            }
         }

         sort(module, rows);
         if (rows.isEmpty() && chatOpen) {
            rows.add(new PotionHud.Row(-1, "No effects", null, -1, Theme.scheme().primary, false, Integer.MAX_VALUE, 0));
         }

         return rows;
      } else {
         return rows;
      }
   }

   private static PotionHud.Row sample(PotionHudModule module, Potion potion, int amplifier, String duration, boolean low) {
      String name = I18n.func_135052_a(potion.func_76393_a(), new Object[0]);
      if (module.showAmplifier() && amplifier > 0) {
         name = name + " " + ROMAN[Math.min(amplifier, ROMAN.length - 1)];
      }

      return new PotionHud.Row(
         potion.func_76396_c(), name, duration, potion.func_76400_d() ? potion.func_76392_e() : -1, potion.func_76401_j(), low, Integer.MAX_VALUE, amplifier
      );
   }

   private static String name(PotionHudModule module, Potion potion, int amplifier) {
      String base = I18n.func_135052_a(potion.func_76393_a(), new Object[0]);
      return module.showAmplifier() && amplifier > 0 ? base + " " + ROMAN[Math.min(amplifier, ROMAN.length - 1)] : base;
   }

   private static String duration(PotionEffect effect) {
      return effect.func_100011_g() ? "**:**" : Potion.func_76389_a(effect);
   }

   private static int ticks(PotionEffect effect) {
      return effect.func_100011_g() ? Integer.MAX_VALUE : effect.func_76459_b();
   }

   private static boolean low(PotionEffect effect) {
      return !effect.func_100011_g() && effect.func_76459_b() < 200;
   }

   private static void sort(PotionHudModule module, List<PotionHud.Row> rows) {
      int mode = module.sortMode();
      if (mode == 1) {
         rows.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
      } else if (mode == 2) {
         rows.sort((a, b) -> {
            int level = Integer.compare(b.level, a.level);
            return level != 0 ? level : a.name.compareToIgnoreCase(b.name);
         });
      } else {
         rows.sort((a, b) -> Integer.compare(a.ticks, b.ticks));
      }
   }

   private static float contentWidth(PotionHudModule module, List<PotionHud.Row> rows) {
      float width = 29.0F + Typeface.HEADLINE.width(UiLanguage.text("Potions"));

      for (PotionHud.Row row : rows) {
         float nameWidth = Math.min(Typeface.BODY_MEDIUM.width(row.name), 110.0F);
         float rowWidth = 18.0F + nameWidth;
         if (module.showIcons()) {
            rowWidth += 18.0F;
         }

         if (module.showDuration() && row.durationText != null) {
            rowWidth += 10.0F + Typeface.CAPTION.width(row.durationText);
         }

         width = Math.max(width, rowWidth);
      }

      return Material.clamp(width, 96.0F, 240.0F);
   }

   private void animateRows(List<PotionHud.Row> rows, float delta) {
      for (PotionHud.Row row : rows) {
         Anim anim = this.rowAnims.get(row.id);
         if (anim == null) {
            anim = new Anim(0.0F);
            this.rowAnims.put(row.id, anim);
         }

         anim.to(1.0F, 150.0F, Ease.DECELERATE);
      }

      Iterator<Entry<Integer, Anim>> it = this.rowAnims.entrySet().iterator();

      while (it.hasNext()) {
         Entry<Integer, Anim> entry = it.next();
         if (!contains(rows, entry.getKey())) {
            entry.getValue().to(0.0F, 100.0F, Ease.DECELERATE);
         }

         Anim anim = entry.getValue();
         anim.update(delta);
         if (anim.target() <= 0.0F && anim.value() <= 0.002F) {
            it.remove();
         }
      }
   }

   private static boolean contains(List<PotionHud.Row> rows, int id) {
      for (PotionHud.Row row : rows) {
         if (row.id == id) {
            return true;
         }
      }

      return false;
   }

   private static float rowAlpha(List<PotionHud.Row> rows, Map<Integer, Anim> anims, PotionHud.Row row) {
      Anim anim = anims.get(row.id);
      return anim == null ? 1.0F : Material.clamp(anim.value(), 0.0F, 1.0F);
   }

   private void updateWaveTimers(EntityPlayerSP player, List<PotionHud.Row> rows, float delta) {
      if (player != this.wavePlayer) {
         this.waveTimers.clear();
         this.wavePlayer = player;
      }

      this.waveTimers.keySet().removeIf(id -> !contains(rows, id));
      float blend = 1.0F - (float)Math.exp(-delta / 105.0F);

      for (PotionHud.Row row : rows) {
         if (row.id >= 0) {
            PotionHud.WaveTimer timer = this.waveTimers.computeIfAbsent(row.id, id -> new PotionHud.WaveTimer(row));
            if (row.level != timer.level || row.ticks > timer.ticks || timer.ticks == Integer.MAX_VALUE) {
               timer.total = row.ticks;
            }

            timer.level = row.level;
            timer.ticks = row.ticks;
            float target = Material.clamp((float)row.ticks / Math.max(1, timer.total), 0.0F, 1.0F);
            PotionHud.WaveTimer var9 = timer;
            var9.fraction = var9.fraction + (target - timer.fraction) * blend;
         }
      }
   }

   private void drawWave(PotionHudModule module, Scheme scheme, List<PotionHud.Row> rows, float width, boolean preview) {
      float phase = (float)(this.lastFrame % 2700000000L) * 2.3271056E-9F;
      int waveColor = module.waveColor().color();
      boolean tintByPotion = module.potionColor() && module.waveColor().followsTheme();

      for (int i = 0; i < rows.size(); i++) {
         PotionHud.Row row = rows.get(i);
         float alpha = preview ? 1.0F : rowAlpha(rows, this.rowAnims, row);
         if (!(alpha <= 0.004F)) {
            PotionHud.WaveTimer timer = this.waveTimers.get(row.id);
            float fraction = preview ? 0.92F - i * 0.31F : (timer == null ? 1.0F : timer.fraction);
            float centerY = 16.0F;
            boolean icon = module.showIcons() && row.icon >= 0;
            boolean duration = module.showDuration() && row.durationText != null;
            float textX = icon ? 34.0F : 13.0F;
            String title = row.id < 0 ? UiLanguage.text(row.name) : row.name;
            float textWidth = width - textX - 13.0F;
            this.ui.alphaPush(alpha);
            this.ui.push();
            this.ui.translate(0.0F, i * 37.0F + (1.0F - alpha) * 3.0F);
            int accent = tintByPotion && row.id >= 0 ? Material.mix(waveColor, row.color, 0.25F) : waveColor;
            this.ui.liquidWave(0.0F, 0.0F, width, 32.0F, fraction, phase + row.id * 0.68F, scheme, accent, false, module.frosted());
            if (icon) {
               this.drawIcon(row.icon, 9.0F, centerY - 9.0F);
            }

            this.ui
               .text(Typeface.BODY_MEDIUM, this.ui.truncate(Typeface.BODY_MEDIUM, title, textWidth), textX, duration ? 10.5F : centerY, scheme.onSurface, 0);
            if (duration) {
               String time = "**:**".equals(row.durationText) ? "∞" : row.durationText;
               int ink = row.low && module.lowTimeWarning() ? scheme.error : scheme.onSurfaceVariant;
               this.ui.text(Typeface.CAPTION, time, textX, 22.5F, ink, 0);
            }

            this.ui.pop();
            this.ui.alphaPop();
         }
      }
   }

   private void drawCard(PotionHudModule module, Scheme scheme, List<PotionHud.Row> rows, float width, float height) {
      int surface = Material.withAlpha(scheme.surfaceContainerHigh, 1.0F);
      this.ui.shadow(0.0F, 0.0F, width, height, 14.0F, 3);
      this.ui.hudBackground(0.0F, 0.0F, width, height, 14.0F, surface, module.frosted(), 0.55F);
      this.ui.scissorPush(0.0F, 0.0F, width, height);
      this.ui.icon("\uea4b", 12.0F, 15.0F, 12.0F, scheme.primary);
      this.ui.text(Typeface.HEADLINE, UiLanguage.text("Potions"), 23.0F, 15.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
      this.ui.rect(6.0F, 25.0F, Math.max(0.0F, width - 12.0F), 1.0F, Material.withAlpha(scheme.outlineVariant, 0.6F));
      boolean icons = module.showIcons();
      boolean duration = module.showDuration();
      boolean tinted = module.potionColor();
      boolean warn = module.lowTimeWarning();

      for (int i = 0; i < rows.size(); i++) {
         PotionHud.Row row = rows.get(i);
         float alpha = rowAlpha(rows, this.rowAnims, row);
         if (!(alpha <= 0.004F)) {
            float top = 31.0F + i * 24.0F;
            float centerY = top + 12.0F;
            float iconY = top + 3.0F;
            this.ui.alphaPush(alpha);
            this.ui.push();
            this.ui.translate((1.0F - alpha) * 4.0F, 0.0F);
            if (icons) {
               if (tinted) {
                  this.ui.rounded(6.0F, iconY, 18.0F, 18.0F, 4.0F, Material.withAlpha(opaque(row.color), 0.22F));
               }

               if (row.icon >= 0) {
                  this.drawIcon(row.icon, 6.0F, iconY);
               }
            }

            int nameColor = tinted ? lift(row.color, Theme.hudText(scheme.primary, scheme.onSurface)) : Theme.hudText(scheme.primary, scheme.onSurface);
            this.ui.text(Typeface.BODY_MEDIUM, this.ui.truncate(Typeface.BODY_MEDIUM, row.name, 110.0F), icons ? 30.0F : 8.0F, centerY, nameColor, 0);
            if (duration && row.durationText != null) {
               this.ui
                  .text(
                     Typeface.CAPTION,
                     row.durationText,
                     width - 8.0F,
                     centerY,
                     row.low && warn ? scheme.error : Material.withAlpha(Theme.hudText(scheme.primary, scheme.onSurfaceVariant), 0.78F),
                     2
                  );
            }

            this.ui.pop();
            this.ui.alphaPop();
         }
      }

      this.ui.scissorPop();
   }

   private void drawIcon(int index, float iconX, float iconY) {
      float u = index % 8 * 18.0F / 256.0F;
      float v = (198.0F + index / 8 * 18.0F) / 256.0F;
      float size = 0.0703125F;
      this.ui.image(INVENTORY, iconX, iconY, 18.0F, 18.0F, u, v, u + size, v + size, -1);
   }

   public void dragTo(PotionHudModule module, float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float maxX = Math.max(1.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(1.0F, resolution.func_78328_b() - this.h - 20.0F);
      float percentX = Material.clamp((desiredX - 10.0F) / maxX * 100.0F, 0.0F, 100.0F);
      float percentY = Material.clamp((desiredY - 10.0F) / maxY * 100.0F, 0.0F, 100.0F);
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
      this.rowAnims.clear();
      this.waveTimers.clear();
      this.wavePlayer = null;
      this.visible.set(0.0F);
      this.cardWidth.set(96.0F);
      this.cardHeight.set(60.0F);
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

   private static int opaque(int rgb) {
      return 0xFF000000 | rgb & 16777215;
   }

   private static int lift(int rgb, int onSurface) {
      int from = opaque(rgb);
      int luminance = (299 * Material.red(from) + 587 * Material.green(from) + 114 * Material.blue(from)) / 1000;
      float t = luminance < 70 ? 0.55F : (luminance < 130 ? 0.38F : 0.2F);
      return mixSrgb(from, onSurface, t);
   }

   private static int mixSrgb(int from, int to, float t) {
      return Material.argb(
         255,
         Math.round(Material.red(from) + (Material.red(to) - Material.red(from)) * t),
         Math.round(Material.green(from) + (Material.green(to) - Material.green(from)) * t),
         Math.round(Material.blue(from) + (Material.blue(to) - Material.blue(from)) * t)
      );
   }

   private static final class Row {
      private final int id;
      private final String name;
      private final String durationText;
      private final int icon;
      private final int color;
      private final boolean low;
      private final int ticks;
      private final int level;

      private Row(int id, String name, String durationText, int icon, int color, boolean low, int ticks, int level) {
         this.id = id;
         this.name = name;
         this.durationText = durationText;
         this.icon = icon;
         this.color = color;
         this.low = low;
         this.ticks = ticks;
         this.level = level;
      }
   }

   private static final class WaveTimer {
      private int level;
      private int ticks;
      private int total;
      private float fraction = 1.0F;

      private WaveTimer(PotionHud.Row row) {
         this.level = row.level;
         this.ticks = this.total = row.ticks;
      }
   }
}
