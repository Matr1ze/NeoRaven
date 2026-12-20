package xyz.daikirai.gui.onyx.menu;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.UI;

public enum SettingsStyle {
   ANDROID("Android"),
   MINECRAFT("Minecraft");

   private static final File FILE = new File(ClientConfig.DIR, "settings_style.txt");
   private static final float INSET = 14.0F;
   private static final float BUTTON = 42.0F;
   private static SettingsStyle value;
   private static GuiScreen returnTo;
   private static UI overlayUi;
   private static long lastFrame;
   private static final Spring press = new Spring(0.0F);
   private final String label;

   SettingsStyle(String label) {
      this.label = label;
   }

   public String label() {
      return this.label;
   }

   public static SettingsStyle current() {
      if (value == null) {
         value = read();
      }

      return value;
   }

   public static void select(SettingsStyle style) {
      if (style != null) {
         value = style;
         write(style);
      }
   }

   public static SettingsStyle other() {
      return current() == ANDROID ? MINECRAFT : ANDROID;
   }

   public static GuiScreen wrap(GuiScreen requested) {
      if (requested != null && requested.getClass() == GuiOptions.class) {
         GuiScreen previous = Minecraft.func_71410_x().field_71462_r;
         if (previous != null && previous.getClass() != GuiOptions.class && !(previous instanceof AndroidSettingsScreen)) {
            returnTo = previous;
         }

         return current() != ANDROID ? requested : new AndroidSettingsScreen(returnTo);
      } else {
         return requested;
      }
   }

   private static void toggle() {
      Minecraft mc = Minecraft.func_71410_x();
      GuiScreen parent = returnTo;
      if (parent == null && mc.field_71462_r != null && mc.field_71462_r.getClass() != GuiOptions.class && !(mc.field_71462_r instanceof AndroidSettingsScreen)
         )
       {
         parent = mc.field_71462_r;
      }

      if (parent == null || AndroidScreens.needsWorld(parent) && mc.field_71441_e == null) {
         parent = (GuiScreen)(mc.field_71441_e != null ? new GuiIngameMenu() : new GuiMainMenu());
         returnTo = parent;
      }

      select(other());
      mc.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
      mc.func_147108_a(new GuiOptions(parent, mc.field_71474_y));
   }

   private static float unit(int height) {
      return Material.clamp(height / 360.0F, 0.72F, 1.45F);
   }

   private static float[] bounds(int width, int height) {
      float u = unit(height);
      float size = 42.0F * u;
      float inset = 14.0F * u;
      return new float[]{width - inset - size, height - inset - size, size, size};
   }

   public static float[] buttonBounds(int width, int height) {
      return bounds(width, height);
   }

   public static boolean clickFab(float x, float y, int width, int height) {
      float[] button = bounds(width, height);
      if (x >= button[0] && y >= button[1] && x < button[0] + button[2] && y < button[1] + button[3]) {
         toggle();
         return true;
      } else {
         return false;
      }
   }

   public static void drawFab(UI ui, boolean light, int width, int height, float mx, float my, float dt) {
      float[] button = bounds(width, height);
      boolean hovered = mx >= button[0] && my >= button[1] && mx < button[0] + button[2] && my < button[1] + button[3];
      press.target(hovered ? 1.0F : 0.0F);
      press.update(dt);
      Scheme scheme = Theme.scheme();
      int accent = light ? AndroidWallpaper.primary() : scheme.primary;
      int onAccent = light ? AndroidWallpaper.onPrimary() : scheme.onPrimary;
      float cx = button[0] + button[2] / 2.0F;
      float cy = button[1] + button[3] / 2.0F;
      float radius = button[2] / 2.0F;
      ui.shadow(button[0], button[1], button[2], button[3], radius, 3);
      ui.circle(cx, cy, radius * (1.0F + 0.04F * press.value()), accent);
      if (press.value() > 0.01F) {
         ui.circle(cx, cy, radius * (1.0F + 0.04F * press.value()), Material.withAlpha(onAccent, 0.1F * press.value()));
      }

      ui.icon("\ue40a", cx, cy, button[2] * 0.48F, onAccent);
   }

   public static void drawOverVanilla(GuiScreen screen, int mouseX, int mouseY) {
      if (overlayUi == null) {
         overlayUi = new UI();
      }

      long now = System.nanoTime();
      float dt = lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - lastFrame) / 1000000.0F);
      lastFrame = now;
      overlayUi.begin();
      drawFab(overlayUi, false, screen.field_146294_l, screen.field_146295_m, mouseX, mouseY, dt);
      overlayUi.end();
   }

   public static boolean clickOverVanilla(GuiScreen screen, int mouseX, int mouseY, int button) {
      return button == 0 && clickFab(mouseX, mouseY, screen.field_146294_l, screen.field_146295_m);
   }

   private static SettingsStyle read() {
      try {
         if (FILE.isFile()) {
            BufferedReader reader = new BufferedReader(new FileReader(FILE));

            try {
               String line = reader.readLine();
               if (line != null) {
                  String text = line.trim().toLowerCase(Locale.ROOT);

                  for (SettingsStyle style : values()) {
                     if (style.label.toLowerCase(Locale.ROOT).equals(text)) {
                        return style;
                     }
                  }
               }
            } finally {
               reader.close();
            }
         }
      } catch (Exception var12) {
      }

      return ANDROID;
   }

   private static void write(SettingsStyle style) {
      try {
         File parent = FILE.getParentFile();
         if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            return;
         }

         FileWriter writer = new FileWriter(FILE, false);

         try {
            writer.write(style.label + "\n");
         } finally {
            writer.close();
         }
      } catch (Exception var7) {
      }
   }
}
