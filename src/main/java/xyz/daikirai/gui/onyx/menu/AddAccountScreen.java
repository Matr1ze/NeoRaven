package xyz.daikirai.gui.onyx.menu;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.account.AccountManager;
import xyz.daikirai.account.AltAccount;
import xyz.daikirai.account.MicrosoftLogin;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Widgets;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Typeface;

public final class AddAccountScreen extends MenuScreen {
   private int mode;
   private boolean resolve;
   private MenuScreen.MenuField username;
   private MenuScreen.MenuField access;
   private MenuScreen.MenuField refresh;
   private MicrosoftLogin browser;

   public AddAccountScreen(GuiScreen parent) {
      super(parent, 560.0F, 360.0F);
   }

   @Override
   void createFields() {
      this.username = new MenuScreen.MenuField("Username", 24.0F, 142.0F, 512.0F, false, 16);
      this.access = new MenuScreen.MenuField("Minecraft access token", 24.0F, 142.0F, 512.0F, true, 16384);
      this.refresh = new MenuScreen.MenuField("Microsoft OAuth refresh token", 24.0F, 142.0F, 512.0F, true, 16384);
      this.username.input.func_146195_b(true);
   }

   @Override
   void drawContent(Scheme s) {
      this.title("Add account");
      String[] modes = new String[]{"Offline", "Access", "Refresh token", "Microsoft"};
      this.ui.rounded(24.0F, 65.0F, 512.0F, 34.0F, 17.0F, s.surfaceContainerHighest);

      for (int i = 0; i < 4; i++) {
         int index = i;
         if (this.mode == i) {
            this.ui.rounded(24 + i * 128, 65.0F, 128.0F, 34.0F, 17.0F, s.secondaryContainer);
         }

         this.button(24 + i * 128, 65.0F, 128.0F, 34.0F, modes[i], null, 2, () -> this.changeMode(index));
      }

      this.username.visible = this.mode == 0;
      this.access.visible = this.mode == 1;
      this.refresh.visible = this.mode == 2;
      if (this.mode == 0) {
         Widgets.toggle(
            this.ui, s, 24.0F, 204.0F, this.resolve ? 1.0F : 0.0F, this.mx >= 24.0F && this.mx < 62.0F && this.my >= 204.0F && this.my < 226.0F, false
         );
         this.button(24.0F, 199.0F, 300.0F, 32.0F, "", null, 3, () -> this.resolve = !this.resolve);
         this.ui.text(Typeface.BODY, UiLanguage.text("Resolve premium UUID"), 74.0F, 215.0F, s.onSurface, 0);
      }

      if (this.mode == 3) {
         this.ui.icon("\ue7fd", 280.0F, 154.0F, 32.0F, s.primary);
         this.button(
            130.0F,
            202.0F,
            300.0F,
            40.0F,
            this.browser == null ? "Sign in with Microsoft" : "Cancel sign-in",
            this.browser == null ? "\ue89e" : "\ue5cd",
            1,
            () -> {
               if (this.browser != null) {
                  this.cancelBrowser();
               } else {
                  this.startBrowser();
               }
            }
         );
         if (this.browser != null) {
            this.button(226.0F, 256.0F, 108.0F, 30.0F, "Copy link", "\ue14d", 2, () -> {
               func_146275_d(this.browser.url);
               this.message("Sign-in link copied", false);
            });
         }
      } else {
         this.button(430.0F, 270.0F, 106.0F, 38.0F, "Add", "\ue145", 1, this::submit);
      }
   }

   private void changeMode(int index) {
      if (this.mode != index) {
         this.cancelBrowser();
         this.mode = index;
         this.status = "";
         this.username.input.func_146195_b(index == 0);
         this.access.input.func_146195_b(index == 1);
         this.refresh.input.func_146195_b(index == 2);
      }
   }

   @Override
   void submit() {
      if (this.mode == 3) {
         if (this.browser == null) {
            this.startBrowser();
         }
      } else {
         int type = this.mode;
         String value = type == 0 ? this.username.text() : (type == 1 ? this.access.text() : this.refresh.text());
         boolean premium = this.resolve;
         this.message("Adding account...", false);
         this.task(
            () -> type == 0 ? AltAccount.offline(value, premium) : (type == 1 ? AltAccount.access(value) : MicrosoftLogin.fromRefresh(value)), this::added
         );
      }
   }

   private void added(AltAccount account) {
      try {
         AccountManager.instance().add(account);
         ((AccountsScreen)this.parent).message(UiLanguage.format("Added %s", account.name), false);
         this.field_146297_k.func_147108_a(this.parent);
      } catch (IOException e) {
         this.message(e.getMessage(), true);
      }
   }

   private void startBrowser() {
      try {
         MicrosoftLogin login = new MicrosoftLogin();
         this.browser = login;
         this.message("Waiting for Microsoft sign-in...", false);
         login.result.whenComplete((account, ex) -> this.field_146297_k.func_152344_a(() -> {
            if (this.browser == login) {
               this.browser = null;
               if (ex != null) {
                  this.message(failure(ex), true);
               } else {
                  this.added(account);
               }
            }
         }));
         AccountManager.WORKER.execute(() -> {
            try {
               Desktop.getDesktop().browse(URI.create(login.url));
            } catch (Exception ex) {
               this.field_146297_k.func_152344_a(() -> {
                  if (this.browser == login) {
                     this.message("Browser unavailable. Use Copy link.", true);
                  }
               });
            }
         });
      } catch (IOException e) {
         this.message("Could not start sign-in on localhost:1337", true);
      }
   }

   private void cancelBrowser() {
      MicrosoftLogin old = this.browser;
      this.browser = null;
      if (old != null) {
         old.close();
      }

      this.message("Sign-in cancelled", false);
   }

   @Override
   public void func_146281_b() {
      this.cancelBrowser();
      super.func_146281_b();
   }
}
