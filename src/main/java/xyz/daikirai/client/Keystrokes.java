package xyz.daikirai.client;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.util.ClickUtils;

public class Keystrokes {
   public static int x = 0;
   public static int y = 0;
   public static int color = 0;
   public static boolean showMouseButtons = false;
   public static boolean enabled = false;
   public static boolean outline = false;
   public static Keystrokes instance;
   private static final int[] COLORS = new int[]{16777215, 16711680, 65280, 255, 16776960, 11141290};
   private final Minecraft mc = Minecraft.func_71410_x();
   private final Keystrokes.Key[] keys = new Keystrokes.Key[4];
   private final Keystrokes.MouseButton[] buttons = new Keystrokes.MouseButton[2];
   private final HudTransition transition = new HudTransition();
   private UI backdrop;

   private static File dir() {
      return new File(Minecraft.func_71410_x().field_71412_D + File.separator + "keystrokesmod");
   }

   public static void load() {
      try {
         File file = new File(dir(), "config");
         if (!file.exists()) {
            return;
         }

         BufferedReader reader = new BufferedReader(new FileReader(file));
         int n = 0;

         String line;
         while ((line = reader.readLine()) != null) {
            n++;
            switch (n) {
               case 1:
                  x = Integer.parseInt(line);
                  break;
               case 2:
                  y = Integer.parseInt(line);
                  break;
               case 3:
                  color = Integer.parseInt(line);
                  break;
               case 4:
                  showMouseButtons = Boolean.parseBoolean(line);
                  break;
               case 5:
                  enabled = Boolean.parseBoolean(line);
                  break;
               case 6:
                  outline = Boolean.parseBoolean(line);
            }
         }

         reader.close();
      } catch (Exception var4) {
      }
   }

   public static void save() {
      try {
         File file = new File(dir(), "config");
         if (!file.exists()) {
            file.getParentFile().mkdirs();
            file.createNewFile();
         }

         FileWriter writer = new FileWriter(file, false);
         writer.write(x + "\n" + y + "\n" + color + "\n" + showMouseButtons + "\n" + enabled + "\n" + outline);
         writer.close();
      } catch (Exception var2) {
      }
   }

   public Keystrokes() {
      this.keys[0] = new Keystrokes.Key(this.mc.field_71474_y.field_74351_w, 26, 2);
      this.keys[1] = new Keystrokes.Key(this.mc.field_71474_y.field_74368_y, 26, 26);
      this.keys[2] = new Keystrokes.Key(this.mc.field_71474_y.field_74370_x, 2, 26);
      this.keys[3] = new Keystrokes.Key(this.mc.field_71474_y.field_74366_z, 50, 26);
      this.buttons[0] = new Keystrokes.MouseButton(0, 2, 50);
      this.buttons[1] = new Keystrokes.MouseButton(1, 38, 50);
   }

   private int color(int n) {
      return n == 6 ? Color.getHSBColor((float)(System.currentTimeMillis() % 3750L) / 3750.0F, 1.0F, 1.0F).getRGB() : COLORS[n];
   }

   private void drawButtons(int x, int y, int c) {
      for (Keystrokes.MouseButton b : this.buttons) {
         b.draw(x, y, c);
      }
   }

   private void drawKeys(int x, int y, int c) {
      for (Keystrokes.Key k : this.keys) {
         k.draw(x, y, c);
      }
   }

   @SubscribeEvent
   public void onRenderTick(RenderTickEvent e) {
      if (e.phase == Phase.END) {
         boolean islandChest = WatermarkModule.replacesChestScreen();
         if (this.mc.field_71462_r != null && !islandChest) {
            if (this.mc.field_71462_r instanceof KeystrokesGui) {
               try {
                  this.mc.field_71462_r.func_146269_k();
               } catch (IOException var4) {
               }
            }
         } else if ((this.mc.field_71415_G || islandChest) && !this.mc.field_71474_y.field_74330_P) {
            this.transition.render(enabled, this::drawHud);
         }
      }
   }

   public void render() {
      if (enabled) {
         this.drawHud();
      }
   }

   private void drawHud() {
      int px = x;
      int py = y;
      int c = this.color(color);
      boolean mouse = showMouseButtons;
      ScaledResolution sr = new ScaledResolution(this.mc);
      int h = mouse ? 74 : 50;
      if (px < 0) {
         x = 0;
         px = 0;
      } else if (px > sr.func_78326_a() - 74) {
         px = x = sr.func_78326_a() - 74;
      }

      if (py < 0) {
         y = 0;
         py = 0;
      } else if (py > sr.func_78328_b() - h) {
         py = y = sr.func_78328_b() - h;
      }

      ClickGuiModule.sync();
      if (HudBlur.texture() > 0 || Theme.hudDispersion()) {
         if (Theme.hudDispersion()) {
            Blur.prepare();
         }

         this.drawBackdrop(px, py, h);
      }

      this.drawKeys(px, py, c);
      if (mouse) {
         this.drawButtons(px, py, c);
      }
   }

   private void drawBackdrop(int x, int y, int height) {
      if (this.backdrop == null) {
         this.backdrop = new UI();
      }

      this.backdrop.begin();

      try {
         this.backdrop.hudDispersion(x - 2.0F, y - 2.0F, 74.0F, height + 2.0F, 6.0F, -15263970);
      } finally {
         this.backdrop.end();
      }
   }

   static class Key {
      private final int ox;
      private final int oy;
      private long changed;
      private boolean down = true;
      private int shade = 25;
      private double textFade = 1.0;
      private final KeyBinding key;

      Key(KeyBinding key, int ox, int oy) {
         this.key = key;
         this.ox = ox;
         this.oy = oy;
      }

      void draw(int x, int y, int c) {
         boolean pressed = this.key.func_151470_d();
         String name = Keyboard.getKeyName(this.key.func_151463_i());
         if (pressed != this.down) {
            this.down = pressed;
            this.changed = System.currentTimeMillis();
         }

         long l = System.currentTimeMillis() - this.changed;
         if (pressed) {
            this.shade = Math.min(255, (int)(2L * l));
            this.textFade = Math.max(0.0, 1.0 - l / 20.0);
         } else {
            this.shade = Math.max(0, 255 - (int)(2L * l));
            this.textFade = Math.min(1.0, l / 20.0);
         }

         int r = c >> 16 & 0xFF;
         int g = c >> 8 & 0xFF;
         int b = c & 0xFF;
         int line = 0xFF000000 | r << 16 | g << 8 | b;
         Gui.func_73734_a(x + this.ox, y + this.oy, x + this.ox + 22, y + this.oy + 22, 2013265920 + (this.shade << 16) + (this.shade << 8) + this.shade);
         if (Keystrokes.outline) {
            Gui.func_73734_a(x + this.ox, y + this.oy, x + this.ox + 22, y + this.oy + 1, line);
            Gui.func_73734_a(x + this.ox, y + this.oy + 21, x + this.ox + 22, y + this.oy + 22, line);
            Gui.func_73734_a(x + this.ox, y + this.oy, x + this.ox + 1, y + this.oy + 22, line);
            Gui.func_73734_a(x + this.ox + 21, y + this.oy, x + this.ox + 22, y + this.oy + 22, line);
         }

         int var10002 = x + this.ox + 8;
         int var10003 = y + this.oy + 8;
         int var10004 = -16777216 + ((int)(g * this.textFade) << 16) + ((int)(g * this.textFade) << 8);
         Minecraft.func_71410_x().field_71466_p.func_78276_b(name, var10002, var10003, var10004 + (int)(b * this.textFade));
      }
   }

   static class MouseButton {
      private static final String[] NAMES = new String[]{"LMB", "RMB"};
      private final int oy;
      private final int ox;
      private final int button;
      private double textFade = 1.0;
      private final List<Long> clicks = new ArrayList<>();
      private long changed;
      private boolean down = true;
      private int shade = 255;

      MouseButton(int button, int ox, int oy) {
         this.button = button;
         this.ox = ox;
         this.oy = oy;
      }

      void draw(int x, int y, int c) {
         Minecraft mc = Minecraft.func_71410_x();
         boolean pressed = this.button == 0 ? ClickUtils.leftDown() : ClickUtils.rightDown();
         String name = NAMES[this.button];
         if (pressed != this.down) {
            this.down = pressed;
            this.changed = System.currentTimeMillis();
            if (pressed) {
               this.clicks.add(this.changed);
            }
         }

         long l = System.currentTimeMillis() - this.changed;
         if (pressed) {
            this.shade = Math.min(255, (int)(2L * l));
            this.textFade = Math.max(0.0, 1.0 - l / 20.0);
         } else {
            this.shade = Math.max(0, 255 - (int)(2L * l));
            this.textFade = Math.min(1.0, l / 20.0);
         }

         int r = c >> 16 & 0xFF;
         int g = c >> 8 & 0xFF;
         int b = c & 0xFF;
         int line = 0xFF000000 | r << 16 | g << 8 | b;
         Gui.func_73734_a(x + this.ox, y + this.oy, x + this.ox + 34, y + this.oy + 22, 2013265920 + (this.shade << 16) + (this.shade << 8) + this.shade);
         if (Keystrokes.outline) {
            Gui.func_73734_a(x + this.ox, y + this.oy, x + this.ox + 34, y + this.oy + 1, line);
            Gui.func_73734_a(x + this.ox, y + this.oy + 21, x + this.ox + 34, y + this.oy + 22, line);
            Gui.func_73734_a(x + this.ox, y + this.oy, x + this.ox + 1, y + this.oy + 22, line);
            Gui.func_73734_a(x + this.ox + 33, y + this.oy, x + this.ox + 34, y + this.oy + 22, line);
         }

         mc.field_71466_p
            .func_78276_b(
               name,
               x + this.ox + 8,
               y + this.oy + 4,
               -16777216 + ((int)(r * this.textFade) << 16) + ((int)(g * this.textFade) << 8) + (int)(b * this.textFade)
            );
         String left = ClickUtils.totalLeftCps() + " CPS";
         String right = ClickUtils.totalRightCps() + " CPS";
         int lw = mc.field_71466_p.func_78256_a(left);
         int rw = mc.field_71466_p.func_78256_a(right);
         boolean isLeft = this.button == 0;
         int w = isLeft ? lw : rw;
         GL11.glScalef(0.5F, 0.5F, 0.5F);
         mc.field_71466_p
            .func_78276_b(
               isLeft ? left : right,
               (x + this.ox + 17) * 2 - w / 2,
               (y + this.oy + 14) * 2,
               -16777216 + ((int)(255.0 * this.textFade) << 16) + ((int)(255.0 * this.textFade) << 8) + (int)(255.0 * this.textFade)
            );
         GL11.glScalef(2.0F, 2.0F, 20.0F);
      }
   }
}
