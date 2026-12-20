package xyz.daikirai.gui.onyx.menu;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.Session;
import xyz.daikirai.account.AccountManager;
import xyz.daikirai.account.AltAccount;
import xyz.daikirai.account.MicrosoftLogin;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Widgets;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Typeface;

public final class AccountsScreen extends MenuScreen {
   private final AccountManager manager = AccountManager.instance();
   private MenuScreen.MenuField search;
   private int offset;
   private AltAccount selected;
   private AltAccount deleting;
   private String query = "";
   private AltAccount context;
   private float contextX;
   private float contextY;
   private final List<String> menuLabels = new ArrayList<>();
   private final List<Runnable> menuActions = new ArrayList<>();

   public AccountsScreen(GuiScreen parent) {
      super(parent, 560.0F, 400.0F);
   }

   @Override
   void createFields() {
      this.search = new MenuScreen.MenuField("Search accounts", 20.0F, 76.0F, 408.0F, false, 64);
   }

   @Override
   public void func_73866_w_() {
      super.func_73866_w_();
      if (this.manager.loadError() != null) {
         this.message(this.manager.loadError(), true);
      }
   }

   @Override
   void drawContent(Scheme s) {
      this.title("Accounts");
      this.button(442.0F, 76.0F, 98.0F, 38.0F, "Add", "\ue145", 1, () -> this.field_146297_k.func_147108_a(new AddAccountScreen(this)));
      if (!this.query.equals(this.search.text())) {
         this.query = this.search.text();
         this.offset = 0;
      }

      List<AltAccount> list = this.filtered();
      this.offset = Math.max(0, Math.min(this.offset, Math.max(0, list.size() - 4)));
      if (list.isEmpty()) {
         this.ui.icon("\ue7fd", 280.0F, 189.0F, 30.0F, s.onSurfaceVariant);
         this.ui
            .text(
               Typeface.BODY,
               UiLanguage.text(this.manager.accounts().isEmpty() ? "No accounts yet" : "No matching accounts"),
               280.0F,
               226.0F,
               s.onSurfaceVariant,
               1
            );
      }

      for (int i = this.offset; i < Math.min(list.size(), this.offset + 4); i++) {
         AltAccount a = list.get(i);
         float y = 125 + (i - this.offset) * 43;
         boolean current = this.manager.active() == a;
         if (this.selected == a || current) {
            this.ui.rounded(16.0F, y, 528.0F, 40.0F, 8.0F, Material.withAlpha(s.primary, 0.12F));
         }

         this.ui.circle(36.0F, y + 20.0F, 13.0F, s.secondaryContainer);
         this.ui.text(Typeface.BODY_MEDIUM, a.name.substring(0, 1), 36.0F, y + 20.0F, s.onSecondaryContainer, 1);
         this.ui.text(Typeface.BODY_MEDIUM, a.name, 58.0F, y + 13.0F, s.onSurface, 0);
         String type = a.type == AltAccount.Type.OFFLINE ? "Offline" : (a.type == AltAccount.Type.ACCESS_TOKEN ? "Access token" : "Microsoft");
         type = UiLanguage.text(type);
         if (current) {
            type = type + "  /  " + UiLanguage.text("Active");
         }

         this.ui.text(Typeface.CAPTION, type, 58.0F, y + 29.0F, s.onSurfaceVariant, 0);
         this.button(364.0F, y + 5.0F, 30.0F, 30.0F, "", "\ue14d", 2, () -> {
            func_146275_d(a.name);
            this.message("Username copied", false);
         });
         this.button(400.0F, y + 5.0F, 30.0F, 30.0F, "", "\ue037", 2, () -> this.login(a));
         if (a.type != AltAccount.Type.OFFLINE) {
            this.button(436.0F, y + 5.0F, 30.0F, 30.0F, "", "\ue5d5", 2, () -> this.refresh(a));
         }

         this.button(472.0F, y + 5.0F, 30.0F, 30.0F, "", "\ue872", 2, () -> {
            this.selected = a;
            this.deleting = a;
         });
         this.button(16.0F, y, 330.0F, 40.0F, "", null, 3, () -> {
            if (this.selected == a) {
               this.login(a);
            } else {
               this.selected = a;
            }
         });
      }

      if (list.size() > 4) {
         float track = 168.0F;
         float thumb = Math.max(18.0F, track * 4.0F / list.size());
         this.ui.rounded(533.0F, 128.0F + this.offset * (track - thumb) / (list.size() - 4), 3.0F, thumb, 1.5F, s.outline);
      }

      this.ui.rect(20.0F, 305.0F, 520.0F, 1.0F, s.outlineVariant);
      this.ui.scissorPush(20.0F, 310.0F, 245.0F, 28.0F);
      this.ui.text(Typeface.LABEL, UiLanguage.format("Session: %s", this.field_146297_k.func_110432_I().func_111285_a()), 20.0F, 324.0F, s.onSurfaceVariant, 0);
      this.ui.scissorPop();
      this.button(285.0F, 310.0F, 145.0F, 28.0F, "Restore launcher", null, 2, () -> {
         try {
            this.manager.restoreLauncher();
            this.message("Restored launcher account", false);
         } catch (IOException e) {
            this.message(e.getMessage(), true);
         }
      });
      this.button(434.0F, 310.0F, 106.0F, 28.0F, "Proxy settings", null, 2, () -> {
         MenuScreen.enterFrom((this.mx + this.ox) * this.scale, (this.my + this.oy) * this.scale, this.lightBackdrop);
         this.field_146297_k.func_147108_a(new ProxyScreen(this));
      });
      this.ui.text(Typeface.CAPTION, UiLanguage.format("%d saved", this.manager.accounts().size()), 20.0F, 353.0F, s.onSurfaceVariant, 0);
      if (this.deleting != null) {
         AltAccount a = this.deleting;
         this.ui.rounded(16.0F, 342.0F, 528.0F, 28.0F, 8.0F, s.errorContainer);
         this.ui.text(Typeface.LABEL, this.ui.truncate(Typeface.LABEL, UiLanguage.format("Delete %s?", a.name), 310.0F), 26.0F, 356.0F, s.onErrorContainer, 0);
         this.button(348.0F, 342.0F, 84.0F, 28.0F, "Cancel", null, 2, () -> this.deleting = null);
         this.button(436.0F, 342.0F, 100.0F, 28.0F, "Delete", null, 2, () -> {
            try {
               this.manager.remove(a);
               this.deleting = null;
               this.selected = null;
               this.message("Account removed", false);
            } catch (IOException e) {
               this.message(e.getMessage(), true);
            }
         });
      }
   }

   private List<AltAccount> filtered() {
      List<AltAccount> result = new ArrayList<>();

      for (AltAccount a : this.manager.accounts()) {
         if (a.name.toLowerCase(Locale.ROOT).contains(this.search.text().toLowerCase(Locale.ROOT))) {
            result.add(a);
         }
      }

      return result;
   }

   private void login(AltAccount a) {
      this.message("Logging in...", false);
      this.task(() -> {
         Session session = a.session();
         this.manager.save();
         return session;
      }, session -> {
         try {
            this.manager.activate(a, session);
            this.selected = a;
            this.message(UiLanguage.format("Logged in as %s", a.name), false);
         } catch (IOException e) {
            this.message(e.getMessage(), true);
         }
      });
   }

   private void refresh(AltAccount a) {
      this.message("Refreshing account...", false);
      this.task(() -> {
         if (a.type == AltAccount.Type.MICROSOFT) {
            MicrosoftLogin.refresh(a);
         } else {
            a.refreshProfile();
         }

         this.manager.save();
         return a;
      }, account -> this.message(UiLanguage.format("Refreshed %s", account.name), false));
   }

   private void copy(String label, String value) {
      if (value != null && !value.isEmpty()) {
         func_146275_d(value);
         this.message(UiLanguage.format("%s copied", UiLanguage.text(label)), false);
      } else {
         this.message("Nothing to copy", true);
      }
   }

   private void menu(String label, Runnable action) {
      this.menuLabels.add(label);
      this.menuActions.add(action);
   }

   @Override
   void drawOverlay(Scheme s) {
      if (this.context != null) {
         int hovered = (int)((this.my - this.contextY - 4.0F) / 32.0F);
         if (this.mx < this.contextX
            || this.mx >= this.contextX + 218.0F
            || this.my < this.contextY + 4.0F
            || this.my >= this.contextY + 4.0F + this.menuLabels.size() * 32) {
            hovered = -1;
         }

         Widgets.menu(this.ui, s, this.contextX, this.contextY, 218.0F, this.menuLabels.toArray(new String[0]), -1, hovered, 1.0F);
      }
   }

   @Override
   protected void func_73864_a(int x, int y, int button) throws IOException {
      float px = x / this.scale - this.ox;
      float py = y / this.scale - this.oy;
      if (this.context != null) {
         int row = (int)((py - this.contextY - 4.0F) / 32.0F);
         boolean inside = px >= this.contextX && px < this.contextX + 218.0F && py >= this.contextY + 4.0F && row >= 0 && row < this.menuActions.size();
         this.context = null;
         if (button == 0 && inside) {
            this.menuActions.get(row).run();
            return;
         }
      }

      if (button == 1 && !this.busy && py >= 125.0F && py < 297.0F) {
         List<AltAccount> list = this.filtered();
         int row = this.offset + (int)((py - 125.0F) / 43.0F);
         if (row < list.size() && px >= 16.0F && px < 530.0F) {
            AltAccount a = list.get(row);
            this.context = a;
            this.menuLabels.clear();
            this.menuActions.clear();
            this.menu("Copy username", () -> this.copy("Username", a.name));
            this.menu("Copy UUID", () -> this.copy("UUID", a.uuid));
            if (a.type != AltAccount.Type.OFFLINE) {
               this.menu("Copy access token", () -> this.copy("Access token", a.accessToken));
               if (a.type == AltAccount.Type.MICROSOFT) {
                  this.menu("Copy refresh token", () -> this.copy("Refresh token", a.refreshToken));
               }

               this.menu("Refresh tokens", () -> this.refresh(a));
            }

            this.menu("Delete", () -> {
               this.selected = a;
               this.deleting = a;
            });
            this.contextX = Math.max(8.0F, Math.min(px, this.panelWidth - 226.0F));
            this.contextY = Math.max(8.0F, Math.min(py, this.panelHeight - 12.0F - this.menuLabels.size() * 32));
            return;
         }
      }

      super.func_73864_a(x, y, button);
   }

   @Override
   protected void func_73869_a(char c, int key) throws IOException {
      if (this.context != null && key == 1) {
         this.context = null;
      } else {
         super.func_73869_a(c, key);
      }
   }

   @Override
   void submit() {
      if (this.selected != null) {
         this.login(this.selected);
      }
   }

   @Override
   void scroll(int direction) {
      this.offset += direction;
   }
}
