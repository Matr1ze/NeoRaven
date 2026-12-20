package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.IScoreObjectiveCriteria.EnumRenderType;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldSettings.GameType;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.LegacyText;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.WatermarkModule;

public final class TabList {
   private static final float ROW = 24.0F;
   private static final float SERVER_SCALE = 0.85F;
   private static final Comparator<NetworkPlayerInfo> ORDER = new Comparator<NetworkPlayerInfo>() {
      public int compare(NetworkPlayerInfo a, NetworkPlayerInfo b) {
         int spectator = Boolean.compare(TabList.isSpectator(a), TabList.isSpectator(b));
         if (spectator != 0) {
            return spectator;
         }

         ScorePlayerTeam at = a.func_178850_i();
         ScorePlayerTeam bt = b.func_178850_i();
         int team = (at == null ? "" : at.func_96661_b()).compareTo(bt == null ? "" : bt.func_96661_b());
         return team != 0 ? team : a.func_178845_a().getName().compareTo(b.func_178845_a().getName());
      }
   };
   private final List<NetworkPlayerInfo> players = new ArrayList<>();
   private List<String> header = Collections.emptyList();
   private List<String> footer = Collections.emptyList();
   private ScoreObjective objective;
   private float width = 200.0F;
   private float height = 60.0F;
   private float columnWidth;
   private float rowsY;
   private int rows;
   private long lastLayout;
   private float lastAvailableHeight;
   private boolean lastServerText;

   public void layout(float availableHeight) {
      long now = System.nanoTime();
      boolean serverText = WatermarkModule.tablistShowsServerText();
      if (now - this.lastLayout >= 100000000L || availableHeight != this.lastAvailableHeight || serverText != this.lastServerText) {
         this.lastLayout = now;
         this.lastAvailableHeight = availableHeight;
         this.lastServerText = serverText;
         Minecraft mc = Minecraft.func_71410_x();
         this.players.clear();
         if (mc.func_147114_u() != null) {
            this.players.addAll(mc.func_147114_u().func_175106_d());
         }

         Collections.sort(this.players, ORDER);
         if (this.players.size() > 80) {
            this.players.subList(80, this.players.size()).clear();
         }

         this.objective = mc.field_71441_e.func_96441_U().func_96539_a(0);
         float nameWidth = 70.0F;

         for (NetworkPlayerInfo player : this.players) {
            nameWidth = Math.max(nameWidth, LegacyText.width(Typeface.LABEL_TIGHT, name(player)));
         }

         this.columnWidth = Math.min(250.0F, Math.max(186.0F, nameWidth + 84.0F + (this.objective == null ? 0.0F : 42.0F)));
         int preferredRows = Math.max(8, Math.min(20, (int)((availableHeight - 100.0F) / 24.0F)));
         int columns = Math.max(1, Math.min(4, (this.players.size() + preferredRows - 1) / preferredRows));
         this.rows = Math.max(1, (this.players.size() + columns - 1) / columns);
         this.width = 20.0F + columns * this.columnWidth + (columns - 1) * 6.0F;
         GuiPlayerTabOverlay overlay = mc.field_71456_v.func_175181_h();
         TabListData data = overlay instanceof TabListData ? (TabListData)overlay : null;
         this.header = this.wrap(data == null ? null : data.onyx$header());
         this.footer = this.wrap(data == null ? null : data.onyx$footer());
         this.rowsY = 36.0F + (this.header.isEmpty() ? 0.0F : this.header.size() * 10.0F + 9.0F);
         this.height = this.rowsY + this.rows * 24.0F + 10.0F + (this.footer.isEmpty() ? 0.0F : this.footer.size() * 10.0F + 12.0F);
      }
   }

   private List<String> wrap(IChatComponent component) {
      return WatermarkModule.tablistShowsServerText() && component != null && !component.func_150254_d().isEmpty()
         ? Minecraft.func_71410_x().field_71466_p.func_78271_c(component.func_150254_d(), Math.max(1, (int)((this.width - 28.0F) / 0.85F)))
         : Collections.emptyList();
   }

   public float width() {
      return this.width;
   }

   public float height() {
      return this.height;
   }

   public void draw(UI ui, Scheme scheme, float progress) {
      ui.icon("\ue7ef", 18.0F, 18.0F, 15.0F, scheme.primary);
      ui.text(Typeface.LABEL, UiLanguage.text("Players"), 32.0F, 18.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
      String count = String.valueOf(this.players.size());
      float countWidth = Math.max(24.0F, Typeface.CAPTION.width(count) + 14.0F);
      ui.rounded(this.width - countWidth - 12.0F, 9.0F, countWidth, 18.0F, 9.0F, scheme.primaryContainer);
      ui.text(Typeface.CAPTION, count, this.width - 12.0F - countWidth / 2.0F, 18.0F, scheme.onPrimaryContainer, 1);
      this.drawServerText(ui, this.header, 39.0F, scheme.primary);
      if (!this.header.isEmpty()) {
         ui.rect(14.0F, this.rowsY - 5.0F, this.width - 28.0F, 0.5F, Material.withAlpha(scheme.outlineVariant, 0.45F));
      }

      if (this.players.isEmpty()) {
         ui.text(Typeface.CAPTION, UiLanguage.text("No players"), this.width / 2.0F, this.rowsY + 12.0F, scheme.primary, 1);
      }

      for (int i = 0; i < this.players.size(); i++) {
         int row = i % this.rows;
         int column = i / this.rows;
         float entry = Material.clamp((progress - row * 0.012F) / 0.65F, 0.0F, 1.0F);
         ui.alphaPush(entry);
         this.drawPlayer(ui, scheme, this.players.get(i), 10.0F + column * (this.columnWidth + 6.0F), this.rowsY + row * 24.0F + (1.0F - entry) * 5.0F);
         ui.alphaPop();
      }

      if (!this.footer.isEmpty()) {
         float separator = this.rowsY + this.rows * 24.0F + 5.0F;
         ui.rect(14.0F, separator, this.width - 28.0F, 0.5F, Material.withAlpha(scheme.outlineVariant, 0.45F));
         this.drawServerText(ui, this.footer, separator + 11.0F, scheme.primary);
      }
   }

   private void drawPlayer(UI ui, Scheme scheme, NetworkPlayerInfo player, float x, float y) {
      Minecraft mc = Minecraft.func_71410_x();
      boolean self = mc.field_71439_g.func_110124_au().equals(player.func_178845_a().getId());
      int surface = self
         ? Material.mix(scheme.surfaceContainerHigh, scheme.primaryContainer, 0.65F)
         : Material.mix(scheme.surfaceContainerHigh, scheme.onSurface, 0.045F);
      ui.rounded(x, y, this.columnWidth, 22.0F, 6.0F, Material.withAlpha(surface, self ? 0.88F : 0.38F));
      ui.imageNearest(player.func_178837_g(), x + 4.0F, y + 3.0F, 16.0F, 16.0F, 0.125F, 0.125F, 0.25F, 0.25F, -1);
      ui.imageNearest(player.func_178837_g(), x + 4.0F, y + 3.0F, 16.0F, 16.0F, 0.625F, 0.125F, 0.75F, 0.25F, -1);
      if (self) {
         ui.circle(x + 19.0F, y + 18.0F, 2.0F, scheme.primary);
      }

      float right = x + this.columnWidth - 7.0F;
      if (WatermarkModule.tablistShowsPing()) {
         int ping = player.func_178853_c();
         String latency = ping < 0 ? "--" : Math.min(ping, 9999) + "ms";
         int color = ping < 0 ? Material.withAlpha(scheme.primary, 0.72F) : (ping < 100 ? scheme.primary : (ping < 200 ? scheme.tertiary : scheme.error));
         ui.text(Typeface.MICRO, latency, right, y + 11.0F, color, 2);
         right -= 43.0F;
      }

      if (this.objective != null && !isSpectator(player)) {
         net.minecraft.scoreboard.Scoreboard board = mc.field_71441_e.func_96441_U();
         String key = player.func_178845_a().getName();
         if (board.func_178819_b(key, this.objective)) {
            int points = board.func_96529_a(key, this.objective).func_96652_c();
            boolean hearts = this.objective.func_178766_e() == EnumRenderType.HEARTS;
            String value = hearts ? String.format(Locale.ROOT, "%.1f", points / 2.0F) : String.valueOf(points);
            value = ui.truncate(Typeface.MICRO, value, 26.0F);
            ui.text(Typeface.MICRO, value, right, y + 11.0F, Material.withAlpha(scheme.primary, 0.78F), 2);
            if (hearts) {
               ui.icon("\ue87d", right - Typeface.MICRO.width(value) - 6.0F, y + 11.0F, 8.0F, scheme.error);
            }
         }

         right -= 40.0F;
      }

      String label = LegacyText.truncate(Typeface.LABEL_TIGHT, name(player), Math.max(8.0F, right - x - 29.0F));
      LegacyText.draw(
         ui, Typeface.LABEL_TIGHT, label, x + 27.0F, y + 11.0F, 0, isSpectator(player) ? Material.withAlpha(scheme.primary, 0.72F) : scheme.primary
      );
   }

   private void drawServerText(UI ui, List<String> lines, float y, int color) {
      Minecraft mc = Minecraft.func_71410_x();

      for (String line : lines) {
         ui.push();
         ui.translate((this.width - mc.field_71466_p.func_78256_a(line) * 0.85F) / 2.0F, y - 4.0F);
         ui.scale(0.85F, 0.0F, 0.0F);
         GlStateManager.func_179098_w();
         int alpha = Math.round(ui.alpha() * 255.0F);
         if (alpha > 3) {
            mc.field_71466_p.func_175065_a(line, 0.0F, 0.0F, color & 16777215 | alpha << 24, false);
         }

         ui.pop();
         y += 10.0F;
      }

      GlStateManager.func_179118_c();
      GlStateManager.func_179090_x();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 771);
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static String name(NetworkPlayerInfo player) {
      return Minecraft.func_71410_x().field_71456_v.func_175181_h().func_175243_a(player);
   }

   private static boolean isSpectator(NetworkPlayerInfo player) {
      return player.func_178848_b() == GameType.SPECTATOR;
   }
}
