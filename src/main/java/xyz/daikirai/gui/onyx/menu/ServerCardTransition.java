package xyz.daikirai.gui.onyx.menu;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.UI;

final class ServerCardTransition {
   private static final float DURATION_MS = 280.0F;
   private static final float ROW_CONTENT_INSET = 16.0F;
   final ServerData server;
   private final String address;
   private final int originalRow;
   private final float originalScroll;
   private final Anim playhead = new Anim(0.0F);
   private final ServerCardFrame frame = new ServerCardFrame();
   private boolean firstFrame = true;
   private boolean returningFromConnection;

   ServerCardTransition(ServerData server, int row, float scroll) {
      this.server = server;
      this.address = Text.strip(server.field_78845_b == null ? server.field_78847_a : server.field_78845_b);
      this.originalRow = row;
      this.originalScroll = scroll;
      this.playhead.to(1.0F, 280.0F, Ease.LINEAR);
   }

   int findRow(List<ServerData> entries) {
      if (this.originalRow < entries.size() && this.matches(entries.get(this.originalRow))) {
         return this.originalRow;
      }

      for (int i = 0; i < entries.size(); i++) {
         if (this.matches(entries.get(i))) {
            return i;
         }
      }

      return -1;
   }

   private boolean matches(ServerData entry) {
      return Objects.equals(this.server.field_78845_b, entry.field_78845_b) && Objects.equals(this.server.field_78847_a, entry.field_78847_a);
   }

   float scrollFor(int row, float rowHeight) {
      return this.originalScroll + (row - this.originalRow) * rowHeight;
   }

   boolean opening() {
      return this.playhead.target() == 1.0F;
   }

   boolean finished() {
      return this.playhead.isDone();
   }

   void reverse() {
      this.playhead.to(0.0F, 280.0F * this.playhead.value(), Ease.LINEAR);
      this.firstFrame = true;
   }

   void returnFromConnection(Minecraft mc) {
      this.returningFromConnection = true;
      this.frame.capturePrevious(mc);
      this.reverse();
   }

   void releaseFrame() {
      this.frame.release();
   }

   void advance(float deltaMs) {
      if (this.firstFrame) {
         this.firstFrame = false;
      } else {
         this.playhead.update(Math.min(deltaMs, 65.0F));
      }
   }

   void draw(AndroidMultiplayerScreen list, int row) {
      float t = this.playhead.value();
      float expand = Ease.STANDARD.get(t);
      float frameOpacity = Ease.STANDARD.get(t / 0.55F);
      float scale = list.scale;
      float rowY = list.rowTop(row);
      float visibleTop = Math.max(rowY + 2.0F, list.cardY());
      float visibleBottom = Math.min(rowY + list.rowHeight() - 2.0F, list.cardY() + list.cardHeight());
      float startLeft = (list.ox + list.cardX() + 4.0F) * scale;
      float startRight = (list.ox + list.cardX() + list.cardWidth() - 4.0F) * scale;
      float startTop = (list.oy + visibleTop) * scale;
      float startBottom = (list.oy + visibleBottom) * scale;
      float left = lerp(startLeft, 0.0F, expand);
      float top = lerp(startTop, 0.0F, expand);
      float width = lerp(startRight, list.field_146294_l, expand) - left;
      float height = lerp(startBottom, list.field_146295_m, expand) - top;
      float radius = 18.0F * scale * (1.0F - expand);
      String title = null;
      if (!this.returningFromConnection) {
         title = I18n.func_135052_a("connect.connecting", new Object[0]);
         this.frame.renderConnection(Minecraft.func_71410_x(), list.field_146294_l, list.field_146295_m, title, this.address);
      }

      UI ui = list.ui;
      ui.begin();

      try {
         ui.rect(0.0F, 0.0F, list.field_146294_l, list.field_146295_m, Theme.scrim(0.28F * expand));
         ui.rounded(left, top, width, height, radius, AndroidWallpaper.primaryContainer());
         if (frameOpacity < 1.0F) {
            float zoom = scale * lerp(1.0F, 1.13F, expand);
            ui.scissorPush(left, top, width, height);
            ui.push();
            ui.translate(left + 16.0F * zoom, top + (rowY - visibleTop) * zoom);
            ui.scale(zoom, 0.0F, 0.0F);
            list.drawRow(row, 0.0F, 0.0F, width / zoom - 32.0F, list.rowHeight());
            ui.pop();
            ui.scissorPop();
         }

         if (frameOpacity > 0.0F) {
            ui.alphaPush(frameOpacity);
            if (!this.frame.draw(ui, left, top, width, height, radius) && title != null) {
               this.drawConnectionDirectly(list, left, top, width, height, title);
            }

            ui.alphaPop();
         }

         ui.outline(left, top, width, height, radius, 0.75F, Material.withAlpha(AndroidWallpaper.primary(), 1.2F * expand * (1.0F - expand)));
      } finally {
         ui.end();
      }
   }

   private void drawConnectionDirectly(AndroidMultiplayerScreen list, float x, float y, float width, float height, String title) {
      UI ui = list.ui;
      float scale = Math.min(width / list.field_146294_l, height / list.field_146295_m);
      ui.scissorPush(x, y, width, height);
      ui.push();
      ui.translate(x + (width - list.field_146294_l * scale) / 2.0F, y + (height - list.field_146295_m * scale) / 2.0F);
      ui.scale(scale, 0.0F, 0.0F);
      LoadingOverlay.drawConnecting(ui, list.field_146294_l, list.field_146295_m, title, this.address, -1, -1);
      ui.pop();
      ui.scissorPop();
   }

   private static float lerp(float start, float end, float amount) {
      return start + (end - start) * amount;
   }
}
