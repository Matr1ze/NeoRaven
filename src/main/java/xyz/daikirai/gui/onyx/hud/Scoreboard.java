package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import xyz.daikirai.gui.onyx.LegacyText;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.CustomGuiModule;

public final class Scoreboard {
   private static final float PAD = 7.0F;
   private static final float TITLE_Y = 13.0F;
   private static final float DIVIDER_Y = 22.0F;
   private static final float ROWS_TOP = 26.0F;
   private static final float ROWS_TOP_NO_TITLE = 8.0F;
   private static final float ROW_HEIGHT = 12.0F;
   private static final float BOTTOM_PAD = 6.0F;
   private static final float RADIUS = 14.0F;
   private static final float MIN_WIDTH = 64.0F;
   private static final float MAX_WIDTH = 260.0F;
   private static final float SCORE_GAP = 6.0F;
   private static final float MARGIN = 10.0F;
   private static final float EDGE = 20.0F;
   private static final float BLUR_COVERAGE = 0.55F;
   private static final int MAX_ROWS = 15;
   private static final long POLL_MS = 100L;
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private final Anim cardWidth = new Anim(64.0F);
   private final Anim cardHeight = new Anim(40.0F);
   private final List<Scoreboard.Row> rows = new ArrayList<>();
   private String title = "";
   private long lastPoll;
   private long lastFrame;
   private float x;
   private float y;
   private float w;
   private float h;
   private final HudTransition transition = new HudTransition();

   public void render(CustomGuiModule module, boolean preview) {
      if (module != null) {
         if (preview) {
            this.drawHud(module, true);
         } else {
            this.transition.render(module.scoreboardEnabled(), () -> this.drawHud(module, false));
         }
      }
   }

   private void drawHud(CustomGuiModule module, boolean preview) {
      float delta = this.tick();
      this.poll();
      boolean active = !this.rows.isEmpty();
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
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      boolean hasTitle = !this.title.isEmpty();
      float rowsTop = hasTitle ? 26.0F : 8.0F;
      boolean scores = module.scoreboardShowScores();
      float rowTextWidth = 0.0F;
      float scoreWidth = 0.0F;

      for (Scoreboard.Row row : this.rows) {
         rowTextWidth = Math.max(rowTextWidth, LegacyText.width(Typeface.CAPTION, row.text));
         scoreWidth = Math.max(scoreWidth, Typeface.CAPTION.width(row.scoreText()));
      }

      float titleWidth = hasTitle ? LegacyText.width(Typeface.HEADLINE, this.title) : 0.0F;
      float scoreColumn = scores ? 6.0F + scoreWidth : 0.0F;
      float contentWidth = Math.max(titleWidth, rowTextWidth + scoreColumn);
      float targetWidth = Material.clamp(contentWidth + 14.0F, 64.0F, 260.0F);
      float targetHeight = rowsTop + this.rows.size() * 12.0F + 6.0F;
      this.cardWidth.to(targetWidth, 240.0F, Ease.EMPHASIZED_DECELERATE);
      this.cardHeight.to(targetHeight, 240.0F, Ease.EMPHASIZED_DECELERATE);
      this.cardWidth.update(delta);
      this.cardHeight.update(delta);
      float base = module.scoreboardScale();
      float entrance = 0.94F + 0.06F * fade;
      float scale = base * entrance;
      float layoutWidth = this.cardWidth.value();
      float layoutHeight = this.cardHeight.value();
      this.w = layoutWidth * base;
      this.h = layoutHeight * base;
      float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F);
      this.x = 10.0F + maxX * (Material.clamp(module.scoreboardPositionX(), 0.0F, 100.0F) / 100.0F);
      this.y = 10.0F + maxY * (Material.clamp(module.scoreboardPositionY(), 0.0F, 100.0F) / 100.0F);
      if (!preview) {
         ChatHudDrag.update(this, resolution, this.x, this.y, this.w, this.h, (left, top) -> this.dragTo(module, left, top));
      }

      float rowMax = Math.max(layoutWidth, targetWidth) - 14.0F - scoreColumn + 1.0F;

      try {
         if (!preview) {
            GlStateManager.func_179094_E();
            mc.field_71460_t.func_78478_c();
         }

         if (Theme.frost() && module.scoreboardFrosted() && fade > 0.01F) {
            Blur.prepare();
         }

         this.ui.begin();
         this.ui.alphaPush(fade);
         this.ui.push();
         this.ui.translate(this.x + this.w / 2.0F, this.y + this.h / 2.0F);
         this.ui.scale(scale, 0.0F, 0.0F);
         this.ui.translate(-layoutWidth / 2.0F, -layoutHeight / 2.0F);
         this.drawCard(module, scheme, layoutWidth, layoutHeight, hasTitle, rowsTop, scores, rowMax);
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

   private void drawCard(CustomGuiModule module, Scheme scheme, float width, float height, boolean hasTitle, float rowsTop, boolean scores, float rowMax) {
      int surface = Material.withAlpha(scheme.surfaceContainerHigh, 1.0F);
      this.ui.shadow(0.0F, 0.0F, width, height, 14.0F, 3);
      this.ui.hudBackground(0.0F, 0.0F, width, height, 14.0F, surface, module.scoreboardFrosted(), 0.55F);
      this.ui.scissorPush(0.0F, 0.0F, width, height);
      if (hasTitle) {
         LegacyText.draw(this.ui, Typeface.HEADLINE, this.title, width / 2.0F, 13.0F, 1, Theme.hudText(scheme.primary, scheme.onSurface));
         this.ui.rect(7.0F, 22.0F, Math.max(0.0F, width - 14.0F), 1.0F, Material.withAlpha(scheme.outlineVariant, 0.6F));
      }

      for (int i = 0; i < this.rows.size(); i++) {
         Scoreboard.Row row = this.rows.get(i);
         float centerY = rowsTop + i * 12.0F + 6.0F;
         String text = LegacyText.truncate(Typeface.CAPTION, row.text, rowMax);
         LegacyText.draw(this.ui, Typeface.CAPTION, text, 7.0F, centerY, 0, Theme.hudText(scheme.primary, scheme.onSurfaceVariant));
         if (scores) {
            this.ui
               .text(
                  Typeface.CAPTION,
                  row.scoreText(),
                  width - 7.0F,
                  centerY,
                  Material.withAlpha(Theme.hudText(scheme.primary, scheme.onSurfaceVariant), 0.78F),
                  2
               );
         }
      }

      this.ui.scissorPop();
   }

   private void poll() {
      long now = System.currentTimeMillis();
      if (now - this.lastPoll >= 100L) {
         this.lastPoll = now;
         this.rows.clear();
         this.title = "";
         Minecraft mc = Minecraft.func_71410_x();
         if (mc.field_71441_e != null && mc.field_71439_g != null) {
            net.minecraft.scoreboard.Scoreboard board = mc.field_71441_e.func_96441_U();
            ScoreObjective objective = sidebar(board, mc.field_71439_g);
            if (objective != null) {
               this.title = objective.func_96678_d() == null ? "" : objective.func_96678_d();
               List<Score> scores = new ArrayList<>();

               for (Score score : board.func_96534_i(objective)) {
                  if (score.func_96653_e() != null && !score.func_96653_e().startsWith("#")) {
                     scores.add(score);
                  }
               }

               if (scores.size() > 15) {
                  scores = scores.subList(scores.size() - 15, scores.size());
               }

               for (int i = scores.size() - 1; i >= 0; i--) {
                  Score score = scores.get(i);
                  Team team = board.func_96509_i(score.func_96653_e());
                  this.rows.add(new Scoreboard.Row(ScorePlayerTeam.func_96667_a(team, score.func_96653_e()), score.func_96652_c()));
               }
            }
         }
      }
   }

   private static ScoreObjective sidebar(net.minecraft.scoreboard.Scoreboard board, EntityPlayer player) {
      ScorePlayerTeam team = board.func_96509_i(player.func_70005_c_());
      if (team != null) {
         int index = team.func_178775_l().func_175746_b();
         if (index >= 0) {
            ScoreObjective objective = board.func_96539_a(3 + index);
            if (objective != null) {
               return objective;
            }
         }
      }

      return board.func_96539_a(1);
   }

   public void dragTo(CustomGuiModule module, float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float maxX = Math.max(1.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(1.0F, resolution.func_78328_b() - this.h - 20.0F);
      float percentX = Material.clamp((desiredX - 10.0F) / maxX * 100.0F, 0.0F, 100.0F);
      float percentY = Material.clamp((desiredY - 10.0F) / maxY * 100.0F, 0.0F, 100.0F);
      module.setScoreboardPosition(percentX, percentY);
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
      this.title = "";
      this.visible.set(0.0F);
      this.cardWidth.set(64.0F);
      this.cardHeight.set(40.0F);
      ChatHudDrag.release(this);
      this.lastPoll = 0L;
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
      private final String text;
      private final int score;

      private Row(String text, int score) {
         this.text = text;
         this.score = score;
      }

      private String scoreText() {
         return String.valueOf(this.score);
      }
   }
}
