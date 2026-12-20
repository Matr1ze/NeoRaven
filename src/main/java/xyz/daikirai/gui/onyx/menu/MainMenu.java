package xyz.daikirai.gui.onyx.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.GuiModList;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;

public final class MainMenu extends GuiMainMenu {
   private UI ui;
   private float scale = 1.0F;
   private float top;
   private long last;
   private final List<MenuButton> buttons = new ArrayList<>();

   public void func_73866_w_() {
      if (this.ui == null) {
         this.ui = new UI();
      }

      this.layout();
      this.last = 0L;
   }

   private void layout() {
      ClickGuiModule.sync();
      this.scale = Theme.screenScale(Math.min(this.field_146294_l * 0.8F / 560.0F, this.field_146295_m * 0.92F / 468.4F));
      float logicalHeight = this.field_146295_m / this.scale;
      float logicalWidth = this.field_146294_l / this.scale;
      this.top = Math.max(logicalHeight / 4.0F + 56.0F, logicalHeight / 2.0F - 151.0F + 30.0F);
      this.top = Math.min(this.top, logicalHeight - 322.0F);
      this.buttons.clear();
      Runnable[] actions = new Runnable[]{
         () -> this.field_146297_k.func_147108_a(new GuiSelectWorld(this)),
         () -> this.field_146297_k.func_147108_a(new GuiMultiplayer(this)),
         () -> this.field_146297_k.func_147108_a(new AccountsScreen(this)),
         () -> this.field_146297_k.func_147108_a(new ProxyScreen(this)),
         () -> this.field_146297_k.func_147108_a(new GuiOptions(this, this.field_146297_k.field_71474_y)),
         () -> this.field_146297_k.func_71400_g()
      };
      String[] labels = new String[]{"Singleplayer", "Multiplayer", "Alt Manager", "Proxy", "Options", "Quit Game"};

      for (int i = 0; i < labels.length; i++) {
         this.buttons.add(new MenuButton(logicalWidth / 2.0F - 110.0F, this.top + i * 52, 220.0F, 42.0F, labels[i], null, 0, actions[i]));
      }

      this.buttons
         .add(new MenuButton(14.0F, logicalHeight - 44.0F, 64.0F, 30.0F, "Mods", null, 2, () -> this.field_146297_k.func_147108_a(new GuiModList(this))));
      this.buttons
         .add(
            new MenuButton(
               86.0F, logicalHeight - 44.0F, 104.0F, 30.0F, "Background", null, 2, () -> this.field_146297_k.func_147108_a(new BackgroundScreen(this))
            )
         );
   }

   public void func_73863_a(int mx, int my, float ticks) {
      ClickGuiModule.sync();
      float next = Theme.screenScale(Math.min(this.field_146294_l * 0.8F / 560.0F, this.field_146295_m * 0.92F / 468.4F));
      if (next != this.scale) {
         this.layout();
      }

      long now = System.nanoTime();
      float dt = this.last == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.last) / 1000000.0F);
      this.last = now;
      this.ui.begin();
      MenuBackground.draw(this.ui, this.field_146294_l, this.field_146295_m);
      this.ui.end();
      if (Theme.frost()) {
         Blur.prepare();
      }

      this.ui.begin();
      this.ui.push();
      this.ui.scale(this.scale, 0.0F, 0.0F);
      Scheme s = Theme.scheme();
      this.ui.push();
      float cx = this.field_146294_l / this.scale / 2.0F;
      float cy = Math.min(this.field_146295_m / this.scale / 5.0F, this.top - 66.0F);
      this.ui.translate(cx, cy);
      this.ui.scale(5.2F, 0.0F, 0.0F);
      this.ui.text(Typeface.HEADLINE, "NeoRaven", 0.0F, 0.0F, s.onSurface, 1);
      this.ui.pop();

      for (MenuButton b : this.buttons) {
         b.draw(this.ui, s, mx / this.scale, my / this.scale, dt);
      }

      this.ui.text(Typeface.CAPTION, "Minecraft 1.8.9", 200.0F, this.field_146295_m / this.scale - 29.0F, Material.withAlpha(s.onSurface, 0.7F), 0);
      this.ui.pop();
      MenuStyleSwitch.draw(this.ui, false, this.field_146294_l, this.field_146295_m, mx, my, dt);
      this.ui.end();
   }

   protected void func_73864_a(int x, int y, int button) {
      if (button == 0) {
         if (!MenuStyleSwitch.click(x, y, this.field_146294_l, this.field_146295_m)) {
            for (MenuButton b : this.buttons) {
               if (b.hit(x / this.scale, y / this.scale)) {
                  this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
                  MenuScreen.enterFrom(x, y);
                  b.action.run();
                  return;
               }
            }
         }
      }
   }

   protected void func_146286_b(int x, int y, int b) {
   }

   protected void func_73869_a(char c, int key) {
      if (!MenuStyleSwitch.keyTyped(key)) {
         if (ClickGuiModule.instance != null && key != 0 && key == ClickGuiModule.instance.getKeycode()) {
            ClickGuiModule.instance.enable();
         }
      }
   }

   public void func_73876_c() {
   }
}
