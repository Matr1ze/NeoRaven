package xyz.daikirai.gui;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.util.Animation;
import xyz.daikirai.util.RenderUtils;

public class CategoryComponent {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public Category categoryName;
   public float iconScale = 0.5F;
   public float titleHeight;
   public float x;
   public boolean dragging;
   public float width;
   public float iconInverse = 1.0F / this.iconScale;
   public boolean closing;
   public float yOffset;
   public ArrayList<Component> modules = new ArrayList<>();
   public boolean opened;
   public float moduleY;
   public float targetScroll;
   public Animation scrollAnimation;
   public float scroll;
   public float xOffset;
   public float bigSettingsHeight;
   public float maxHeightRatio = 0.8F;
   public float y;
   public boolean opening;
   public Animation openAnimation;
   public long animationDuration = 400L;
   public float dragY;

   public CategoryComponent(Category category) {
      this.categoryName = category;
      this.width = 92.0F;
      this.setX(5.0F);
      this.titleHeight = 13.0F;
      this.moduleY = this.titleHeight + 3.0F;
      this.xOffset = 0.0F;

      for (Module mod : ModuleManager.modules) {
         if (mod.moduleCategory() == category) {
            this.addModule(mod);
         }
      }
   }

   public void addModule(Module mod) {
      ModuleComponent c = new ModuleComponent(mod, this, this.moduleY);
      this.modules.add(c);
      if (mod.isProfile() || mod.isScript()) {
         ModuleManager.add(mod);
      }

      this.moduleY = this.moduleY + c.height;
      this.updateHeight();
   }

   public void removeModule(Module mod, ModuleComponent c) {
      this.modules.remove(c);
      ModuleManager.remove(mod);
      this.moduleY = this.moduleY - c.height;
      this.updateHeight();
   }

   public void setOpened(boolean on) {
      if (on != this.opened) {
         this.opened = on;
         if (on) {
            this.opening = true;
            this.closing = false;
         } else {
            this.opening = false;
            this.closing = true;
         }

         if (this.openAnimation == null) {
            this.openAnimation = new Animation((float)this.animationDuration);
         }

         this.openAnimation.start();
      }
   }

   public void mouseReleased() {
      this.overTitle(false);

      for (Component c : this.modules) {
         c.onGuiClosed();
      }
   }

   public float getY() {
      return this.y;
   }

   public void render(FontRenderer renderer, int mouseX, int mouseY) {
      this.width = 92.0F;
      boolean active = false;
      boolean lite = ClickGuiModule.liteMode.isToggled();
      if ((this.opened || this.closing) && !this.modules.isEmpty()) {
         float animated = 0.0F;
         float target = 2.0F;
         float y = 2.0F;

         for (Component c : this.modules) {
            if (!lite || ((ModuleComponent)c).mod.lite) {
               target += c.getHeight();
            }
         }

         this.bigSettingsHeight = target;
         target = Math.min(target, RenderUtils.scaledHeight * this.maxHeightRatio);
         if (this.openAnimation != null) {
            if (this.opening) {
               float v = this.openAnimation.getValue(animated, target, 2);
               if (v == target) {
                  this.opening = false;
               }

               animated = v;
            } else if (this.closing) {
               float v = target - this.openAnimation.getValue(animated, target, 2);
               if (v == animated) {
                  this.closing = false;
               }

               animated = v;
            } else {
               animated = target;
            }
         }

         float top = this.y + this.titleHeight + 3.0F;
         int bottom = (int)(top + Math.floor(animated));
         RenderUtils.roundedRectOutlined(
            this.x - 2.0F,
            this.y,
            this.x + this.width + 2.0F,
            top + animated,
            10.0F,
            ClickGuiModule.categoryFill,
            ClickGuiModule.outlineLeft,
            ClickGuiModule.outlineRight
         );
         GL11.glPushMatrix();
         GL11.glEnable(3089);
         GL11.glScissor(
            (int)((this.x - 1.0F) * RenderUtils.scaleFactor),
            mc.field_71440_d - bottom * RenderUtils.scaleFactor,
            (int)((this.width + 2.0F) * RenderUtils.scaleFactor),
            (int)((bottom - top) * RenderUtils.scaleFactor)
         );

         for (Component c : this.modules) {
            ModuleComponent m = (ModuleComponent)c;
            if (!lite || m.mod.lite) {
               m.render(mouseX, mouseY, y + m.height);
               y += m.getHeight();
            }
         }

         GL11.glDisable(3089);
         GL11.glPopMatrix();
         float max = Math.min(this.bigSettingsHeight, RenderUtils.scaledHeight * this.maxHeightRatio);
         this.targetScroll = Math.max(max - this.bigSettingsHeight, Math.min(0.0F, this.targetScroll));
         if (this.scrollAnimation != null && this.scroll != this.targetScroll) {
            this.scroll = this.scroll > this.targetScroll
               ? (this.scroll = this.scroll - this.scrollAnimation.getValue(0.0F, this.scroll - this.targetScroll, 0))
               : (
                  this.targetScroll == 0.0F
                     ? (this.scroll = this.scroll + this.scrollAnimation.getValue(this.targetScroll, -this.scroll, 0))
                     : this.scrollAnimation.getValue(this.scroll, this.targetScroll, 0)
               );
         }

         this.updateHeight();
         active = true;
      } else if (this.overTitle(mouseX, mouseY)) {
         RenderUtils.roundedRectOutlined(
            this.x - 2.0F,
            this.y,
            this.x + this.width + 2.0F,
            this.y + this.titleHeight + 3.0F,
            10.0F,
            ClickGuiModule.categoryFill,
            ClickGuiModule.outlineLeft,
            ClickGuiModule.outlineRight
         );
         active = true;
      } else {
         RenderUtils.roundedRectOutlined(
            this.x - 2.0F,
            this.y,
            this.x + this.width + 2.0F,
            this.y + this.titleHeight + 3.0F,
            10.0F,
            ClickGuiModule.categoryFill,
            ClickGuiModule.closedOutlineLeft,
            ClickGuiModule.closedOutlineRight
         );
      }

      GL11.glPushMatrix();
      float nameX = 13.5F;
      if (this.openAnimation != null) {
         float center = this.getWidth() / 2.0F - mc.field_71466_p.func_78256_a(Icons.label(this.categoryName)) / 2.0F;
         if (this.opening) {
            nameX = this.openAnimation.getValue(nameX, center, 2);
         } else if (this.closing) {
            nameX = nameX + center - this.openAnimation.getValue(nameX, center, 2);
         } else if (this.opened) {
            nameX = center;
         }
      }

      renderer.func_175065_a(Icons.label(this.categoryName), this.x + nameX, this.y + 4.0F, ClickGuiModule.categoryNameColor.rgb, false);
      RenderUtils.resetColor();
      GlStateManager.func_179152_a(this.iconScale, this.iconScale, this.iconScale);
      ItemStack icon = active ? this.categoryName.activeIcon : this.categoryName.icon;
      RenderUtils.drawItem(icon, (this.x + 2.0F) * this.iconInverse, (this.y + 4.0F) * this.iconInverse);
      GL11.glPopMatrix();
   }

   public boolean overCategoryIcon(int x, int y) {
      return x >= this.x && x <= this.x + 11.0F && y >= this.y + 2.0F && y <= this.y + this.titleHeight + 1.0F;
   }

   public float getX() {
      return this.x;
   }

   public void overTitle(boolean d) {
      this.dragging = d;
   }

   public void updateHeight() {
      boolean lite = ClickGuiModule.liteMode != null && ClickGuiModule.liteMode.isToggled();
      float y = this.titleHeight + this.scroll + 3.0F;
      this.yOffset = 2.0F;

      for (Component c : this.modules) {
         if (!lite || ((ModuleComponent)c).mod.lite) {
            c.setOffset(y);
            y += c.getHeight();
            this.yOffset = this.yOffset + c.getHeight();
         }
      }
   }

   public void onScroll(int mouseX, int mouseY, int dir) {
      if (this.isHovered(mouseX, mouseY)) {
         if (this.scrollAnimation == null) {
            this.scrollAnimation = new Animation(1000.0F);
         }

         this.scrollAnimation.start();
         this.targetScroll = (float)(this.targetScroll + dir * ClickGuiModule.scrollSpeed.getInput());
      }
   }

   public void mousePosition(int mouseX, int mouseY) {
      if (this.dragging) {
         this.setX(mouseX - this.xOffset);
         this.setY(mouseY - this.dragY);
      }
   }

   public void setY(float y) {
      this.y = y;
   }

   public float getWidth() {
      return this.width;
   }

   public boolean isHovered(int x, int y) {
      return x >= this.x && x <= this.x + this.width && y >= this.y + this.titleHeight && y <= this.y + this.titleHeight + this.yOffset;
   }

   public void setX(float x) {
      this.x = x;
   }

   public boolean overTitle(int x, int y) {
      return x >= this.x && x <= this.x + this.width && y >= this.y && y <= this.y + this.titleHeight;
   }
}
