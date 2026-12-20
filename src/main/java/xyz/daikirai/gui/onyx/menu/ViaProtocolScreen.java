package xyz.daikirai.gui.onyx.menu;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.via.ViaCompatibility;

public final class ViaProtocolScreen extends AndroidListScreen {
   private final List<ProtocolVersion> versions = new ArrayList<>();
   private String error;

   public ViaProtocolScreen(GuiScreen parent) {
      super(parent);
   }

   @Override
   public void func_73866_w_() {
      ProtocolVersion pending = this.selectedVersion();
      String pendingError = this.error;
      super.func_73866_w_();
      if (pending != null && this.versions.contains(pending)) {
         this.selected = this.versions.indexOf(pending);
      }

      this.error = pendingError;
      this.showRow(this.selected);
   }

   @Override
   protected void onShown() {
      this.versions.clear();
      this.versions.addAll(ViaCompatibility.versions());
      this.selected = this.versions.indexOf(ViaCompatibility.target());
   }

   @Override
   protected String title() {
      return "Server protocol";
   }

   @Override
   protected String doneLabel() {
      return "Cancel";
   }

   @Override
   protected GuiScreen parentOrTitle() {
      return this.parent instanceof GuiMultiplayer && this.field_146297_k.field_71441_e == null ? this.parent : super.parentOrTitle();
   }

   @Override
   protected String caption() {
      String caption = this.error != null
         ? UiLanguage.text(this.error)
         : UiLanguage.text("Current")
            + ": "
            + ViaCompatibility.name(ViaCompatibility.target())
            + "  ·  "
            + UiLanguage.format("%d versions - pick one, then Apply", this.versions.size());
      return this.ui.truncate(Typeface.CAPTION, caption, 612.0F);
   }

   @Override
   public int rowCount() {
      return this.versions.size();
   }

   @Override
   protected float rowHeight() {
      return 48.0F;
   }

   @Override
   protected void drawRow(int index, float x, float y, float width, float height) {
      ProtocolVersion version = this.versions.get(index);
      boolean active = this.selected == index;
      boolean current = version.equalTo(ViaCompatibility.target());
      int ink = active ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.ink();
      int softInk = active ? Material.withAlpha(ink, 0.7F) : AndroidWallpaper.faintInk();
      float cy = y + height / 2.0F;
      this.ui.circle(x + 18.0F, cy, 16.0F, active ? Material.withAlpha(ink, 0.14F) : AndroidWallpaper.surfaceHigh());
      this.ui.icon(active ? "\ue5ca" : "\ue640", x + 18.0F, cy, 18.0F, active ? ink : AndroidWallpaper.onSurfaceVariant());
      this.ui.text(Typeface.BODY_MEDIUM, ViaCompatibility.name(version), x + 48.0F, y + 17.0F, ink, 0);
      this.ui
         .text(
            Typeface.CAPTION,
            UiLanguage.text(version.equalTo(ProtocolVersion.v1_8) ? "Native - no translation" : "Connect using this version"),
            x + 48.0F,
            y + 33.0F,
            softInk,
            0
         );
      if (current) {
         String label = UiLanguage.text("Current");
         float badgeWidth = Typeface.CAPTION.width(label) + 20.0F;
         float badgeX = x + width - badgeWidth;
         this.ui.rounded(badgeX, cy - 10.0F, badgeWidth, 20.0F, 10.0F, active ? Material.withAlpha(ink, 0.12F) : AndroidWallpaper.primaryContainer());
         this.ui.text(Typeface.CAPTION, label, badgeX + badgeWidth / 2.0F, cy, active ? ink : AndroidWallpaper.onPrimaryContainer(), 1);
      }
   }

   @Override
   protected void buildActions(List<AndroidListScreen.Action> actions) {
      actions.add(new AndroidListScreen.Action("Apply", 0, this::apply, this.canApply()));
   }

   @Override
   protected void activate(int index) {
      if (index >= 0 && index < this.versions.size()) {
         this.selected = index;
         this.apply();
      }
   }

   private ProtocolVersion selectedVersion() {
      return this.selected >= 0 && this.selected < this.versions.size() ? this.versions.get(this.selected) : null;
   }

   private boolean canApply() {
      ProtocolVersion version = this.selectedVersion();
      return version != null && !version.equalTo(ViaCompatibility.target());
   }

   private void apply() {
      if (this.canApply()) {
         try {
            ViaCompatibility.select(this.selectedVersion());
            this.close();
         } catch (IOException failure) {
            this.error = "Couldn't save the protocol selection";
         }
      }
   }

   public String selectedName() {
      ProtocolVersion version = this.selectedVersion();
      return version == null ? null : ViaCompatibility.name(version);
   }

   public String targetName() {
      return ViaCompatibility.name(ViaCompatibility.target());
   }

   public boolean canApplyPublic() {
      return this.canApply();
   }

   public String rowName(int index) {
      return index >= 0 && index < this.versions.size() ? ViaCompatibility.name(this.versions.get(index)) : null;
   }

   public float[] applyCenter() {
      return this.actionCenter("Apply");
   }

   public float scale() {
      return this.scale;
   }

   public float originX() {
      return this.ox;
   }

   public float originY() {
      return this.oy;
   }

   public void clickDesign(int screenX, int screenY) {
      this.func_73864_a(screenX, screenY, 0);
   }

   public void pressKey(int keyCode) {
      this.func_73869_a('\u0000', keyCode);
   }
}
