package xyz.daikirai.music;

import java.nio.Buffer;
import java.nio.DoubleBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.hud.ChatHudDrag;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.MusicLyricsModule;

public final class LyricHud {
   private static final int SCROLL = 0;
   private static final int FADE = 1;
   private static final int SLIDE = 2;
   private static final int AURORA = 3;
   private static final int LEFT = 0;
   private static final int CENTER = 1;
   private static final int RIGHT = 2;
   private static final int KARAOKE = 3;
   private static final float PAD = 8.0F;
   private final DoubleBuffer clipEquation = BufferUtils.createDoubleBuffer(4);
   private UI ui;
   private List<LyricLine> sheet;
   private Song song;
   private float scroll;
   private int lastIndex = -1;
   private long lastPosition;
   private long lastDraw;
   private float boxX;
   private float boxY;
   private float boxW;
   private float boxH;

   public void reset() {
      ChatHudDrag.release(this);
      this.sheet = null;
      this.song = null;
      this.lastIndex = -1;
      this.lastDraw = 0L;
   }

   public void render(MusicLyricsModule module) {
      MusicManager player = MusicManager.get();
      Song track = player.current();
      List<LyricLine> lines = player.lyrics();
      long position = player.positionMs();
      Minecraft mc = Minecraft.func_71410_x();
      if (track != null
         && !player.isLoadingTrack()
         && player.engine().hasTrack()
         && !lines.isEmpty()
         && (player.isPlaying() || player.durationMs() <= 0L || position < player.durationMs())) {
         ScaledResolution screen = new ScaledResolution(mc);
         this.layout(module, screen);
         ChatHudDrag.update(this, screen, this.boxX, this.boxY, this.boxW, this.boxH, (left, top) -> this.dragTo(module, screen, left, top));
         this.layout(module, screen);
         float width = this.boxW;
         float height = this.boxH;
         float x = this.boxX;
         float y = this.boxY;
         int index = LyricPanel.indexAt(lines, position);
         long now = System.nanoTime();
         float elapsed = Math.min(100.0F, (float)(now - this.lastDraw) / 1000000.0F);
         if (lines == this.sheet
            && track == this.song
            && Math.abs(index - this.lastIndex) <= 1
            && position >= this.lastPosition
            && position - this.lastPosition <= 500L) {
            this.scroll = this.scroll + (index - this.scroll) * (1.0F - (float)Math.exp(-elapsed / 110.0F));
         } else {
            this.scroll = index;
         }

         this.sheet = lines;
         this.song = track;
         this.lastIndex = index;
         this.lastPosition = position;
         this.lastDraw = now;
         float scale = player.lyricScale();
         int effect = (int)module.effect.getInput();
         float beat = effect == 3 && module.audioReactive.isToggled() && player.isPlaying() ? Material.clamp(player.engine().level() * 3.0F, 0.0F, 1.0F) : 0.0F;
         float pitch = (module.translation.isToggled() ? 30.0F : 23.0F) * scale;
         if (this.ui == null) {
            this.ui = new UI();
         }

         GlStateManager.func_179094_E();
         mc.field_71460_t.func_78478_c();
         this.ui.begin();

         try {
            HudViewMotion.orientElement(x + width / 2.0F);
            this.ui.translate(x, y);
            this.drawLines(module, lines, index, position, effect, width, height, pitch, scale, beat);
         } finally {
            this.ui.end();
            GlStateManager.func_179121_F();
         }
      } else {
         this.reset();
      }
   }

   private void layout(MusicLyricsModule module, ScaledResolution screen) {
      float scale = MusicManager.get().lyricScale();
      float pitch = (module.translation.isToggled() ? 30.0F : 23.0F) * scale;
      this.boxW = Math.min((float)module.width.getInput(), screen.func_78326_a());
      this.boxH = Math.min(screen.func_78328_b(), Math.max((float)module.height.getInput(), pitch * 2.1F));
      this.boxX = (screen.func_78326_a() - this.boxW) * (float)module.positionX.getInput() / 100.0F;
      this.boxY = (screen.func_78328_b() - this.boxH) * (float)module.positionY.getInput() / 100.0F;
   }

   private void dragTo(MusicLyricsModule module, ScaledResolution screen, float x, float y) {
      float travelX = Math.max(1.0F, screen.func_78326_a() - this.boxW);
      float travelY = Math.max(1.0F, screen.func_78328_b() - this.boxH);
      module.positionX.setValue(Material.clamp(x / travelX * 100.0F, 0.0F, 100.0F));
      module.positionY.setValue(Material.clamp(y / travelY * 100.0F, 0.0F, 100.0F));
   }

   private void drawLines(
      MusicLyricsModule module, List<LyricLine> lines, int index, long position, int effect, float width, float height, float pitch, float scale, float beat
   ) {
      int alignment = (int)module.alignment.getInput();
      if (module.singleLine.isToggled()) {
         this.drawLine(module, lines.get(index), position, effect, true, alignment == 3 ? 1 : alignment, width, height / 2.0F, 1.0F, scale, beat);
      } else if (alignment == 3) {
         int side = index % 2 == 0 ? 0 : 2;
         this.drawLine(module, lines.get(index), position, effect, true, side, width, side == 0 ? pitch / 2.0F : height - pitch / 2.0F, 1.0F, scale, beat);
         if (index + 1 < lines.size()) {
            this.drawLine(
               module,
               lines.get(index + 1),
               position,
               effect,
               false,
               side == 0 ? 2 : 0,
               width,
               side == 0 ? height - pitch / 2.0F : pitch / 2.0F,
               0.52F,
               scale,
               beat
            );
         }
      } else {
         float room = (height - pitch) * 0.5F;
         int radius = (int)Math.ceil(height / (2.0F * pitch)) + 1;

         for (int i = Math.max(0, index - radius); i <= Math.min(lines.size() - 1, index + radius); i++) {
            float offset = (i - this.scroll) * pitch;
            float fade = Material.clamp((room - Math.abs(offset)) / (pitch * 0.65F), 0.0F, 1.0F);
            if (i == index) {
               fade = Math.max(0.8F, fade);
            }

            if (fade > 0.0F) {
               this.drawLine(
                  module,
                  lines.get(i),
                  position,
                  effect,
                  i == index,
                  alignment,
                  width,
                  height / 2.0F + Material.clamp(offset, -room, room),
                  fade * (i == index ? 1.0F : 0.46F),
                  scale,
                  beat
               );
            }
         }
      }
   }

   private void drawLine(
      MusicLyricsModule module,
      LyricLine line,
      long position,
      int effect,
      boolean current,
      int align,
      float width,
      float centerY,
      float alpha,
      float scale,
      float beat
   ) {
      String secondary = module.translation.isToggled()
         ? (
            module.romanisation.isToggled() && !line.romanisation.isEmpty()
               ? line.romanisation
               : (line.translation.isEmpty() ? line.romanisation : line.translation)
         )
         : "";
      float lineY = centerY - (secondary.isEmpty() ? 0.0F : 6.0F * scale);
      int glow = module.glow.color();
      Typeface.Style font = MusicTypeface.CARD_HEADLINE;
      float textWidth = font.width(line.text);
      float textScale = Math.min((current ? 1.04F : 0.91F) * scale, (width - 16.0F) / Math.max(1.0F, textWidth));
      float left = left(align, width, textWidth * textScale);
      Typeface.Style sub = MusicTypeface.CARD_SUB;
      String shown = secondary.isEmpty() ? "" : this.ui.truncate(sub, secondary, (width - 16.0F) / scale);
      float secondaryWidth = shown.isEmpty() ? 0.0F : sub.width(shown) * scale;
      float subX = left(align, width, secondaryWidth);
      float subY = centerY + 9.0F * scale;
      float panelLeft = shown.isEmpty() ? left : Math.min(left, subX);
      float panelRight = shown.isEmpty() ? left + textWidth * textScale : Math.max(left + textWidth * textScale, subX + secondaryWidth);
      float panelTop = lineY - 9.0F * scale;
      float panelBottom = shown.isEmpty() ? lineY + 9.0F * scale : subY + 6.0F * scale;
      this.ui.softHudBackdrop(panelLeft - 4.0F, panelTop, panelRight - panelLeft + 8.0F, panelBottom - panelTop, 5.0F, ink(1381661, alpha));
      this.ui.push();

      try {
         this.ui.scale(textScale, left, lineY);
         this.drawTimedText(line, font, left, lineY, textWidth, current, effect, position, alpha, glow, beat);
      } finally {
         this.ui.pop();
      }

      if (!secondary.isEmpty()) {
         this.ui.push();

         try {
            this.ui.scale(scale, subX, subY);
            this.ui.text(sub, shown, subX, subY, ink(16777215, alpha * 0.74F), 0);
         } finally {
            this.ui.pop();
         }
      }
   }

   private void drawTimedText(
      LyricLine line, Typeface.Style font, float x, float y, float width, boolean current, int effect, long position, float alpha, int glow, float beat
   ) {
      boolean timed = current && line.hasWords();
      this.ui.text(font, line.text, x, y, ink(16777215, timed ? alpha * 0.35F : alpha), 0);
      if (timed) {
         float complete = 0.0F;
         float progress = 0.0F;
         String fragment = "";
         boolean leading = true;

         for (LyricWord word : line.words) {
            String part = word.text;
            if (leading) {
               int start = 0;

               while (start < part.length() && part.charAt(start) <= ' ') {
                  start++;
               }

               part = part.substring(start);
               leading = part.isEmpty();
            }

            if (position < word.endMs) {
               fragment = part;
               progress = word.progress(position);
               break;
            }

            complete += font.width(part);
         }

         float head = Math.min(width, complete + font.width(fragment) * progress);
         if (!(head <= 0.0F)) {
            int sung = ink(effect == 3 ? Material.mix(-1, glow, 0.22F) : 16777215, alpha);
            if (effect == 1 || effect == 2) {
               this.sweep(font, line.text, x, y, width, complete, sung);
               float offset = effect == 2 ? (1.0F - progress) * 6.0F : 0.0F;
               this.ui.text(font, fragment, x + complete + offset, y, ink(16777215, alpha * Math.min(1.0F, progress * 1.25F)), 0);
            } else if (effect == 0) {
               this.sweep(font, line.text, x, y, width, head, sung);
            } else {
               float intensity = alpha * (0.25F + beat * 0.3F);
               this.sweep(font, line.text, x - 0.65F, y - 0.55F, width, head, ink(glow, intensity));
               this.sweep(font, line.text, x + 0.65F, y + 0.65F, width, head, ink(glow, intensity));
               this.sweep(font, line.text, x, y, width, head, sung);
               if (progress > 0.0F && progress < 1.0F) {
                  this.ui.circle(x + head, y, 2.5F + beat, ink(glow, intensity));
                  this.ui.circle(x + head, y, 0.85F, ink(16777215, alpha * 0.88F));
               }
            }
         }
      }
   }

   private void sweep(Typeface.Style font, String text, float x, float y, float width, float reveal, int color) {
      if (!(reveal <= 0.0F)) {
         if (reveal >= width - 0.01F) {
            this.ui.text(font, text, x, y, color, 0);
         } else {
            ((Buffer)this.clipEquation).clear();
            ((Buffer)this.clipEquation.put(-1.0).put(0.0).put(0.0).put(x + reveal)).flip();
            GL11.glPushAttrib(4096);

            try {
               GL11.glClipPlane(12288, this.clipEquation);
               GL11.glEnable(12288);
               this.ui.text(font, text, x, y, color, 0);
            } finally {
               GL11.glPopAttrib();
            }
         }
      }
   }

   private static float left(int align, float width, float textWidth) {
      if (align == 0) {
         return 8.0F;
      } else {
         return align == 2 ? width - 8.0F - textWidth : (width - textWidth) / 2.0F;
      }
   }

   private static int ink(int rgb, float opacity) {
      return Material.withAlpha(rgb, opacity);
   }
}
