package xyz.daikirai.gui.onyx.menu;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.storage.SaveFormatComparator;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;

public final class AndroidSelectWorldScreen extends AndroidListScreen {
   private final List<SaveFormatComparator> worlds = new ArrayList<>();
   private String loadError;

   public AndroidSelectWorldScreen(GuiScreen parent) {
      super(parent);
   }

   @Override
   protected void onShown() {
      this.reload();
   }

   private void reload() {
      this.worlds.clear();

      try {
         this.worlds.addAll(this.field_146297_k.func_71359_d().func_75799_b());
         this.loadError = null;
      } catch (Exception error) {
         this.loadError = error.getMessage() == null ? "Could not read the world list" : error.getMessage();
      }

      this.selected = -1;
      this.scrollTarget = 0.0F;
   }

   @Override
   protected String title() {
      return "Singleplayer";
   }

   @Override
   protected String caption() {
      return this.loadError != null
         ? UiLanguage.text(this.loadError)
         : UiLanguage.format(this.worlds.size() == 1 ? "%d world" : "%d worlds", this.worlds.size());
   }

   @Override
   protected int rowCount() {
      return this.worlds.size();
   }

   @Override
   protected String emptyText() {
      return "No worlds yet - create one to start";
   }

   @Override
   protected float rowHeight() {
      return 68.0F;
   }

   @Override
   protected void drawRow(int index, float x, float y, float width, float height) {
      SaveFormatComparator world = this.worlds.get(index);
      boolean active = index == this.selected;
      float cy = y + height / 2.0F;
      this.ui.circle(x + 24.0F, cy, 19.0F, active ? Material.withAlpha(AndroidWallpaper.onPrimaryContainer(), 0.14F) : AndroidWallpaper.surfaceHigh());
      this.ui.icon("\ue80b", x + 24.0F, cy, 19.0F, active ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.onSurfaceVariant());
      this.ui
         .text(Typeface.BODY_MEDIUM, world.func_75788_b(), x + 56.0F, y + 24.0F, active ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.ink(), 0);
      this.ui
         .text(
            Typeface.CAPTION,
            this.meta(world),
            x + 56.0F,
            y + 42.0F,
            active ? Material.withAlpha(AndroidWallpaper.onPrimaryContainer(), 0.7F) : AndroidWallpaper.faintInk(),
            0
         );
      this.ui
         .icon(
            "\ue5cc", x + width - 6.0F, cy, 16.0F, active ? Material.withAlpha(AndroidWallpaper.onPrimaryContainer(), 0.6F) : AndroidWallpaper.outlineVariant()
         );
   }

   private String meta(SaveFormatComparator world) {
      StringBuilder text = new StringBuilder(world.func_75786_a());
      DateFormat format = DateFormat.getDateInstance(2, UiLanguage.isChinese() ? Locale.SIMPLIFIED_CHINESE : Locale.US);
      text.append("  ·  ").append(format.format(new Date(world.func_75784_e())));
      String mode = world.func_75790_f().func_77149_b();
      if (!mode.isEmpty()) {
         text.append("  ·  ").append(UiLanguage.text(Character.toUpperCase(mode.charAt(0)) + mode.substring(1)));
      }

      if (world.func_75789_g()) {
         text.append("  ·  ").append(UiLanguage.text("Hardcore"));
      }

      if (world.func_75783_h()) {
         text.append("  ·  ").append(UiLanguage.text("Cheats"));
      }

      return this.ui.truncate(Typeface.CAPTION, text.toString(), this.cardWidth() - 130.0F);
   }

   @Override
   protected void activate(int index) {
      this.play(index);
   }

   private void play(int index) {
      if (index >= 0 && index < this.worlds.size() && !this.busy) {
         SaveFormatComparator world = this.worlds.get(index);
         this.busy = true;
         this.field_146297_k.func_147108_a(null);
         this.field_146297_k.func_71381_h();
         this.field_146297_k.func_71371_a(world.func_75786_a(), world.func_75788_b(), (WorldSettings)null);
      }
   }

   @Override
   protected void buildActions(List<AndroidListScreen.Action> actions) {
      actions.add(new AndroidListScreen.Action("Create New World", 0, () -> this.field_146297_k.func_147108_a(new GuiCreateWorld(this))));
      actions.add(new AndroidListScreen.Action("Re-Create", 2, this::recreate, this.selected >= 0));
      actions.add(new AndroidListScreen.Action("Delete", 3, this::askDelete, this.selected >= 0));
      actions.add(new AndroidListScreen.Action("Play", 1, () -> this.play(this.selected), this.selected >= 0));
   }

   private void recreate() {
      if (this.selected >= 0 && this.selected < this.worlds.size()) {
         SaveFormatComparator world = this.worlds.get(this.selected);
         GuiCreateWorld screen = new GuiCreateWorld(this);
         if (this.field_146297_k.func_71359_d().func_75803_c(world.func_75786_a()) != null) {
            screen.func_146318_a(this.field_146297_k.func_71359_d().func_75803_c(world.func_75786_a()));
         }

         this.field_146297_k.func_147108_a(screen);
      }
   }

   private void askDelete() {
      if (this.selected >= 0 && this.selected < this.worlds.size()) {
         SaveFormatComparator world = this.worlds.get(this.selected);
         this.confirm(
            "Delete world?", UiLanguage.format("\"%s\" and its folder will be deleted permanently.", world.func_75788_b()), "Delete", () -> this.delete(world)
         );
      }
   }

   private void delete(SaveFormatComparator world) {
      this.field_146297_k.func_71359_d().func_75802_e(world.func_75786_a());
      int keep = this.selected;
      this.reload();
      if (keep < this.worlds.size()) {
         this.selected = Math.max(0, keep);
      }
   }
}
