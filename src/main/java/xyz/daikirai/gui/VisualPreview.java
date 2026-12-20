package xyz.daikirai.gui;

import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Module;

public final class VisualPreview {
   private final VisualPreviewScene scene = new VisualPreviewScene();
   private Module module;
   private float entrance;

   public static boolean supports(Module module) {
      if (module == null) {
         return false;
      }

      switch (module.getName()) {
         case "ESP":
         case "PlayerESP":
         case "MobESP":
         case "Glow ESP":
         case "Target ESP":
         case "ItemESP":
         case "BedESP":
         case "ChestESP":
         case "Trails":
         case "JumpCircles":
         case "Hit Effect":
         case "Hit Afterimage":
         case "Wings":
            return true;
         default:
            return false;
      }
   }

   public static Module editing(GuiScreen parent) {
      return parent instanceof VisualPreview.Owner ? ((VisualPreview.Owner)parent).previewModule() : null;
   }

   public void draw(UI ui, Scheme scheme, Module selected, float x, float y, float width, float height, float screenW, float screenH, float delta) {
      if (!supports(selected)) {
         if (this.module != null) {
            this.close();
         }
      } else {
         float gap = 8.0F;
         float right = screenW - (x + width) - gap * 2.0F;
         float left = x - gap * 2.0F;
         boolean useRight = right >= 158.0F || right >= left;
         float cardWidth = Math.min(180.0F, useRight ? right : left);
         if (!(cardWidth < 70.0F)) {
            float cardHeight = Math.min(screenH - 2.0F * gap, cardWidth * 1.24F + 31.0F);
            float cardX = useRight ? x + width + gap : x - gap - cardWidth;
            float cardY = Math.max(gap, Math.min(y + (height - cardHeight) * 0.5F, screenH - gap - cardHeight));
            this.drawCard(ui, scheme, selected, cardX, cardY, cardWidth, cardHeight, delta, useRight ? -7.0F : 7.0F);
         }
      }
   }

   public void drawCard(UI ui, Scheme scheme, Module selected, float cardX, float cardY, float cardWidth, float cardHeight, float delta) {
      this.drawCard(ui, scheme, selected, cardX, cardY, cardWidth, cardHeight, delta, 0.0F);
   }

   private void drawCard(UI ui, Scheme scheme, Module selected, float cardX, float cardY, float cardWidth, float cardHeight, float delta, float entranceOffset) {
      if (this.module != selected) {
         this.module = selected;
         this.entrance = 0.0F;
      }

      this.entrance = Math.min(1.0F, this.entrance + delta / 180.0F);
      float fade = 1.0F - (1.0F - this.entrance) * (1.0F - this.entrance);
      cardX += entranceOffset * (1.0F - fade);
      int texture = this.scene.render(selected, scheme, delta / 1000.0F);
      ui.alphaPush(fade);

      try {
         ui.shadow(cardX, cardY, cardWidth, cardHeight, 16.0F, 3);
         ui.rounded(cardX, cardY, cardWidth, cardHeight, 16.0F, scheme.surfaceContainer);
         ui.outline(cardX, cardY, cardWidth, cardHeight, 16.0F, 1.0F, scheme.outlineVariant);
         ui.text(Typeface.LABEL, label(), cardX + 11.0F, cardY + 14.0F, scheme.onSurface, 0);
         float sceneX = cardX + 7.0F;
         float sceneY = cardY + 26.0F;
         float sceneW = cardWidth - 14.0F;
         float sceneH = cardHeight - 33.0F;
         if (texture != 0) {
            ui.scissorPush(sceneX, sceneY, sceneW, sceneH);

            try {
               float drawW = Math.min(sceneW, sceneH * 0.8F);
               float drawH = drawW / 0.8F;
               float drawX = sceneX + (sceneW - drawW) * 0.5F;
               float drawY = sceneY + (sceneH - drawH) * 0.5F;
               ui.rounded(sceneX, sceneY, sceneW, sceneH, 8.0F, scheme.surfaceContainerLow);
               VisualPreviewScene.blit(texture, drawX, drawY, drawW, drawH, ui.alpha());
            } finally {
               ui.scissorPop();
            }
         } else {
            ui.text(Typeface.LABEL, unavailable(), sceneX + sceneW / 2.0F, sceneY + sceneH / 2.0F, scheme.onSurfaceVariant, 1);
         }
      } finally {
         ui.alphaPop();
      }
   }

   public void close() {
      if (this.module != null) {
         this.module = null;
         this.entrance = 0.0F;
         this.scene.close();
      }
   }

   private static String label() {
      return UiLanguage.text("Preview");
   }

   private static String unavailable() {
      return UiLanguage.text("Preview unavailable");
   }

   public interface Owner {
      Module previewModule();
   }
}
