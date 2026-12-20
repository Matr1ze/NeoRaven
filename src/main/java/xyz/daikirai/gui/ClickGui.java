package xyz.daikirai.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Timer;
import java.util.TimerTask;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.ClickGuiBlur;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.CommandLineModule;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.util.Animation;
import xyz.daikirai.util.Blur;
import xyz.daikirai.util.RenderUtils;

public class ClickGui extends GuiScreen implements VisualPreview.Owner {
   public static ClickGui instance;
   public static long openedAt;
   public static ArrayList<CategoryComponent> categories;
   private final VisualPreview preview = new VisualPreview();
   private final UI previewUi = new UI();
   private ModuleComponent previewRow;
   private long previewFrame;
   public Timer timer;
   public Animation watermarkAnimation;
   public Animation backgroundAnimation;
   public Animation unusedAnimation;
   public Animation delayedAnimation;
   public ScaledResolution sr;
   public GuiButtonExt commandSend;
   public GuiTextField commandLineInput;

   public ClickGui() {
      categories = new ArrayList<>();
      float y = 5.0F;

      for (Category c : Category.values()) {
         CategoryComponent f = new CategoryComponent(c);
         f.setY(y);
         c.setManager(f);
         categories.add(f);
         y += 20.0F;
      }
   }

   public void initMain() {
      openedAt = System.currentTimeMillis();
      (this.backgroundAnimation = new Animation(500.0F)).start();
      (this.unusedAnimation = new Animation(1000.0F)).start();
      (this.watermarkAnimation = new Animation(500.0F)).start();
      this.timer = new Timer();
      this.timer.schedule(new TimerTask() {
         @Override
         public void run() {
            ClickGui.this.delayedAnimation = new Animation(650.0F);
            ClickGui.this.delayedAnimation.start();
            ClickGui.this.timer.cancel();
            ClickGui.this.timer.purge();
            ClickGui.this.timer = null;
         }
      }, 650L);
   }

   public void func_73866_w_() {
      super.func_73866_w_();
      this.sr = new ScaledResolution(this.field_146297_k);
      (this.commandLineInput = new GuiTextField(1, this.field_146297_k.field_71466_p, 22, this.field_146295_m - 100, 150, 20)).func_146203_f(256);
      this.field_146292_n.add(this.commandSend = new GuiButtonExt(2, 22, this.field_146295_m - 70, 150, 20, "Send"));
      this.commandSend.field_146125_m = CommandLineModule.open;
      if (this.backgroundAnimation == null) {
         this.initMain();
      }
   }

   public void func_73863_a(int x, int y, float p) {
      if (!ClickGuiBlur.finishClosing(this)) {
         HudModule.renderHud();
         int alpha = (int)(this.backgroundAnimation.getValue(0.0F, 0.75F, 2) * 255.0F);
         alpha = Math.round(alpha * ClickGuiBlur.visibility(this));
         if (ClickGuiModule.darkBackground.isToggled()) {
            int bg = 1052688 | alpha << 24;
            func_73734_a(0, 0, this.field_146294_l, this.field_146295_m, bg);
         }

         if (ClickGuiModule.backgroundBlur.getInput() > 0.0) {
            Blur.get().startStencil();
            Gui.func_73734_a(0, 0, RenderUtils.scaledWidth, RenderUtils.scaledHeight, -1);
            Blur.get().render(2, ClickGuiModule.blurStrength * (alpha / 191.0F));
         }

         ClickGuiBlur.draw(this, () -> this.drawPanels(x, y, p));
      }
   }

   private void drawPanels(int x, int y, float p) {
      if (!ClickGuiModule.hideWatermark.isToggled()) {
         this.drawTitle(this.field_146294_l / 2.0F, this.field_146295_m / 4.0F);
      }

      for (CategoryComponent c : categories) {
         c.render(this.field_146289_q, x, y);
         c.mousePosition(x, y);

         for (Component m : c.modules) {
            m.updatePosition(x, y);
         }
      }

      this.drawVisualPreview();
      GL11.glColor3f(1.0F, 1.0F, 1.0F);
      if (!ClickGuiModule.hidePlayerModel.isToggled() && this.field_146297_k.field_71439_g != null) {
         GuiInventory.func_147046_a(
            this.field_146294_l + 15 - this.backgroundAnimation.getValueInt(0, 40, 2),
            this.field_146295_m - 10,
            40,
            this.field_146294_l - 25 - x,
            this.field_146295_m - 50 - y,
            this.field_146297_k.field_71439_g
         );
      }

      if (CommandLineModule.open) {
         if (!this.commandSend.field_146125_m) {
            this.commandSend.field_146125_m = true;
         }

         int w = CommandLineModule.animate.isToggled() && CommandLineModule.animation != null ? CommandLineModule.animation.getValueInt(0, 200, 2) : 200;
         if (CommandLineModule.closing && (w = 200 - w) == 0) {
            this.commandSend.field_146125_m = false;
            CommandLineModule.open = false;
            CommandLineModule.closing = false;
         }

         func_73734_a(0, 0, w, this.field_146295_m, 2097152000);
         this.func_73730_a(0, w - 1, this.field_146295_m - 360, -1);
         this.func_73730_a(0, w - 1, this.field_146295_m - 115, -1);
         func_73734_a(w - 1, 0, w, this.field_146295_m, -1);
         Console.render(this.field_146295_m, w, this.sr.func_78325_e(), this.field_146289_q);
         int fx = w - 178;
         this.commandLineInput.field_146209_f = fx;
         this.commandSend.field_146128_h = fx;
         this.commandLineInput.func_146194_f();
         super.func_73863_a(x, y, p);
      } else if (CommandLineModule.closing) {
         CommandLineModule.closing = false;
      }

      int wy = this.field_146295_m + 18 - this.watermarkAnimation.getValueInt(0, 30, 2);
      Watermark.render(4, wy, true);
   }

   @Override
   public Module previewModule() {
      return this.previewRow != null && this.previewRow.opened && this.previewRow.categoryComponent.opened ? this.previewRow.mod : null;
   }

   private void drawVisualPreview() {
      Module module = this.previewModule();
      if (!VisualPreview.supports(module)) {
         this.preview.close();
      } else {
         long now = System.nanoTime();
         float dt = this.previewFrame == 0L ? 16.0F : Math.min(75.0F, (float)(now - this.previewFrame) / 1000000.0F);
         this.previewFrame = now;
         CategoryComponent category = this.previewRow.categoryComponent;
         this.previewUi.begin();

         try {
            this.preview
               .draw(
                  this.previewUi,
                  Theme.scheme(),
                  module,
                  category.getX(),
                  category.getY(),
                  category.getWidth(),
                  Math.max(32.0F, this.field_146295_m * 0.65F),
                  this.field_146294_l,
                  this.field_146295_m,
                  dt
               );
         } finally {
            this.previewUi.end();
         }
      }
   }

   public void drawTitle(float cx, float cy) {
      long now = System.currentTimeMillis();
      float since = (float)(now - openedAt);
      String title = "neoraven";
      String tag = "neo";
      float intro = this.clamp(since / 950.0F);
      float base = 2.5F;
      float pulse = 1.0F + (float)Math.sin(now * 0.0017) * 0.012F;
      float scale = base * pulse;
      float spacing = 0.8F;
      float width = 0.0F;

      for (int i = 0; i < title.length(); i++) {
         width += (this.field_146289_q.func_78263_a(title.charAt(i)) + spacing) * scale;
      }

      float var31;
      float startX = cx - (var31 = width - spacing * scale) / 2.0F;
      float bob = (float)Math.sin(now * 0.0021) * 1.2F;
      GL11.glEnable(3042);
      GlStateManager.func_179120_a(770, 771, 1, 0);
      this.drawSparkles(cx, cy + 3.0F, var31 * 0.58F, 20.0F, intro, now);
      float px = startX;

      for (int i = 0; i < title.length(); i++) {
         char c = title.charAt(i);
         float cw = this.field_146289_q.func_78263_a(c);
         float t = this.clamp((since - i * 70.0F) / 760.0F);
         if (t <= 0.0F) {
            px += (cw + spacing) * scale;
         } else {
            float e = this.easeOutBack(t);
            float ang = -1.3F + i * 0.48F;
            float dist = (1.0F - e) * (36.0F + i * 3.5F);
            float bx = px + cw * scale / 2.0F;
            float by = cy + bob;
            float lx = bx + (float)Math.cos(ang) * dist;
            float ly = by + (float)Math.sin(ang) * dist * 0.55F + (1.0F - e) * 14.0F;
            float rot = (1.0F - e) * ((i & 1) == 0 ? -86.0F : 86.0F);
            float s = scale * (0.72F + 0.28F * e);
            int color = RenderUtils.rainbow(2L, -i * 320L);
            this.drawGlowText(String.valueOf(c), lx, ly, s, rot, color, (int)(255.0F * t));
            px += (cw + spacing) * scale;
         }
      }

      float tagT = this.clamp((since - 420.0F) / 850.0F);
      if (tagT > 0.0F) {
         float e = this.easeOutCubic(tagT);
         float s = 1.05F * (0.82F + 0.18F * e);
         float tw = this.field_146289_q.func_78256_a(tag) * s;
         float sway = (float)Math.sin(now * 0.00115) * 2.2F;
         float tbob = (float)Math.sin(now * 0.0021) * 0.9F;
         float phase = (float)(now % 4200L) / 4200.0F;
         float rock = (float)Math.sin(phase * Math.PI * 2.0) * 7.0F;
         float tx = cx + var31 * 0.28F + sway + 6.0F;
         float ty = cy + 17.0F + (1.0F - e) * 10.0F + tbob;
         float rot = (1.0F - e) * 8.0F + rock;
         this.drawGlowText(tag, tx + tw / 2.0F, ty, s, rot, RenderUtils.rainbow(2L, -1700L), (int)(235.0F * tagT));
      }

      RenderUtils.resetColor();
      GL11.glDisable(3042);
   }

   public void drawSparkles(float cx, float cy, float rx, float ry, float intro, long now) {
      char[] chars = new char[]{'.', '+', 'x', '*', '.', '+'};

      for (int i = 0; i < chars.length; i++) {
         boolean even = (i & 1) == 0;
         double ang = i * ((Math.PI * 2) / chars.length) + (even ? 0.0 : Math.PI / chars.length);
         double speed = even ? 4.2E-4 : -3.1E-4;
         double a = ang + now * speed;
         float ex = rx * (even ? 1.02F : 0.78F);
         float ey = ry * (even ? 1.0F : 0.72F);
         float sx = cx + (float)Math.cos(a) * ex;
         float sy = cy + (float)Math.sin(a) * ey;
         float twinkle = 0.65F + 0.35F * (float)Math.sin(now * 0.0042 + i * 1.37);
         int alpha = (int)(120.0F * intro * twinkle);
         if (alpha > 3) {
            alpha = RenderUtils.clampAlpha(alpha);
            int color = RenderUtils.withAlpha(RenderUtils.rainbow(2L, i * 430L), alpha);
            char c = chars[i];
            float rot = 0.0F;
            float scale;
            switch (c) {
               case '+':
                  scale = 0.72F;
                  rot = (float)((now * 0.045 + i * 37) % 360.0);
                  break;
               case '.':
                  scale = 0.85F;
                  break;
               case 'x':
                  scale = 0.72F;
                  rot = (float)((now * 0.04 + i * 53) % 360.0);
                  break;
               default:
                  scale = 0.78F;
                  rot = (float)((now * 0.03 + i * 29) % 360.0);
            }

            GlStateManager.func_179094_E();
            GlStateManager.func_179109_b(sx, sy, 0.0F);
            if (rot != 0.0F) {
               GlStateManager.func_179114_b(rot, 0.0F, 0.0F, 1.0F);
            }

            GlStateManager.func_179152_a(scale, scale, 1.0F);
            String s = String.valueOf(c);
            this.field_146289_q.func_175065_a(s, -this.field_146289_q.func_78256_a(s) / 2.0F, -this.field_146289_q.field_78288_b / 2.0F, color, true);
            GlStateManager.func_179121_F();
         }
      }
   }

   public void drawGlowText(String s, float x, float y, float scale, float rot, int color, int alpha) {
      if (alpha > 3) {
         alpha = RenderUtils.clampAlpha(alpha);
         int w = this.field_146289_q.func_78256_a(s);
         int h = this.field_146289_q.field_78288_b;
         float ox = -w / 2.0F;
         float oy = -h / 2.0F;
         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b(x, y, 0.0F);
         GlStateManager.func_179114_b(rot, 0.0F, 0.0F, 1.0F);
         GlStateManager.func_179152_a(scale, scale, 1.0F);

         for (int i = 2; i >= 1; i--) {
            float gs = 1.0F + i * 0.055F;
            int ga = (int)(alpha * (0.1F + i * 0.035F));
            if (ga >= 4) {
               ga = RenderUtils.clampAlpha(ga);
               GlStateManager.func_179094_E();
               GlStateManager.func_179152_a(gs, gs, 1.0F);
               this.field_146289_q.func_175065_a(s, ox, oy, RenderUtils.withAlpha(color, ga), false);
               GlStateManager.func_179121_F();
            }
         }

         this.field_146289_q.func_175065_a(s, ox, oy, RenderUtils.withAlpha(color, alpha), true);
         GlStateManager.func_179121_F();
      }
   }

   public float easeOutCubic(float f) {
      float t = 1.0F - f;
      return 1.0F - t * t * t;
   }

   public float clamp(float f) {
      return f < 0.0F ? 0.0F : (f > 1.0F ? 1.0F : f);
   }

   public float easeOutBack(float f) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      float t = f - 1.0F;
      return 1.0F + c3 * t * t * t + c1 * t * t;
   }

   public void func_73864_a(int x, int y, int m) throws IOException {
      for (CategoryComponent c : categories) {
         if (m == 0) {
            if (c.overCategoryIcon(x, y)) {
               c.setOpened(!c.opened);
               return;
            }

            if (c.overTitle(x, y)) {
               c.overTitle(true);
               c.xOffset = x - c.getX();
               c.dragY = y - c.getY();
               return;
            }
         } else if ((m == 1 || m == 2) && c.overTitle(x, y)) {
            c.setOpened(!c.opened);
            return;
         }

         if (c.opened && !c.modules.isEmpty()) {
            for (Component comp : c.modules) {
               ModuleComponent previousPreview = this.previewRow;
               if (comp instanceof ModuleComponent) {
                  ModuleComponent row = (ModuleComponent)comp;
                  if (m == 1 && row.isHovered(x, y)
                     || m == 0 && row.opened && x > row.left() && x < row.right() && y >= row.bottom() && y < row.top() + row.getHeight()) {
                     this.previewRow = row;
                  }
               }

               if (comp.mouseClicked(x, y, m)) {
                  return;
               }

               this.previewRow = previousPreview;
            }
         }
      }

      if (CommandLineModule.open) {
         this.commandLineInput.func_146192_a(x, y, m);
         super.func_73864_a(x, y, m);
      }
   }

   public void func_146286_b(int x, int y, int s) {
      if (s == 0) {
         for (CategoryComponent c : categories) {
            c.overTitle(false);
         }

         for (CategoryComponent c : categories) {
            if (c.opened && !c.modules.isEmpty()) {
               for (Component comp : c.modules) {
                  comp.mouseReleased(x, y, s);
               }
            }
         }
      }
   }

   public void func_73869_a(char t, int k) {
      if ((k != ModuleManager.gui.getKeycode() || ModuleManager.commandLine.isEnabled()) && (k != 1 || BindComponent.binding)) {
         for (CategoryComponent c : categories) {
            if (c.opened && !c.modules.isEmpty()) {
               for (Component comp : c.modules) {
                  comp.keyTyped(t, k);
               }
            }
         }

         if (CommandLineModule.open) {
            String cm = this.commandLineInput.func_146179_b();
            if (k == 28 && !cm.isEmpty()) {
               Console.handle(cm);
               this.commandLineInput.func_146180_a("");
            } else {
               this.commandLineInput.func_146201_a(t, k);
            }
         }
      } else {
         this.field_146297_k.func_147108_a(null);
      }
   }

   public void func_146284_a(GuiButton b) {
      if (b == this.commandSend) {
         Console.handle(this.commandLineInput.func_146179_b());
         this.commandLineInput.func_146180_a("");
      }
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      int dWheel = Mouse.getEventDWheel();
      if (dWheel != 0) {
         dWheel = dWheel >> 31 | -dWheel >>> 31;
         boolean computed = false;
         int mx = 0;
         int my = 0;

         for (CategoryComponent c : categories) {
            if (c.opened && !c.opening) {
               if (!computed) {
                  mx = Mouse.getEventX() * this.field_146294_l / this.field_146297_k.field_71443_c;
                  my = this.field_146295_m - Mouse.getEventY() * this.field_146295_m / this.field_146297_k.field_71440_d - 1;
                  computed = true;
               }

               c.onScroll(mx, my, dWheel);
            }
         }
      }
   }

   public void func_146281_b() {
      this.preview.close();
      this.previewFrame = 0L;
      ClickGuiModule.restoreScale();
      if (this.timer != null) {
         this.timer.cancel();
         this.timer.purge();
         this.timer = null;
      }

      for (CategoryComponent c : categories) {
         if (c.opened && !c.opening) {
            c.mouseReleased();
         }
      }

      for (Module m : ModuleManager.modules) {
         m.guiUpdate();
      }

      if (ClickGuiModule.saveCategoryPositions.isToggled()) {
         ClientConfig.save();
      }
   }

   public void func_73876_c() {
      ClickGuiModule.instance.updateScreenStyle(this);
   }

   public boolean func_73868_f() {
      return false;
   }
}
