package xyz.daikirai.gui.onyx.menu;

import java.net.Socket;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import xyz.daikirai.account.AccountManager;
import xyz.daikirai.account.ProxyConfig;
import xyz.daikirai.account.ProxyTunnel;
import xyz.daikirai.account.fisproxy.FisProxySession;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Widgets;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Typeface;

public final class ProxyScreen extends MenuScreen {
   private MenuScreen.MenuField address;
   private MenuScreen.MenuField user;
   private MenuScreen.MenuField password;
   private MenuScreen.MenuField token;
   private MenuScreen.MenuField service;
   private MenuScreen.MenuField target;
   private boolean enabled;
   private boolean auth;
   private ProxyConfig.Protocol protocol;
   private String sessionLine = "";
   private String balanceLine = "";

   public ProxyScreen(GuiScreen parent) {
      super(parent, 470.0F, 438.0F);
   }

   @Override
   void createFields() {
      ProxyConfig c = AccountManager.instance().proxy();
      this.enabled = c.enabled;
      this.auth = c.useForAuth;
      this.protocol = c.protocol;
      this.address = new MenuScreen.MenuField("Address (host:port)", 24.0F, 180.0F, 422.0F, false, 512);
      this.address.text(c.address);
      this.user = new MenuScreen.MenuField("Username", 24.0F, 240.0F, 422.0F, false, 255);
      this.user.text(c.username);
      this.password = new MenuScreen.MenuField("Password", 24.0F, 300.0F, 422.0F, true, 255);
      this.password.text(c.password);
      this.token = new MenuScreen.MenuField("FisProxy API token", 24.0F, 180.0F, 422.0F, true, 512);
      this.token.text(c.apiToken);
      this.service = new MenuScreen.MenuField("Service (optional, e.g. us.hypixel)", 24.0F, 240.0F, 422.0F, false, 128);
      this.service.text(c.serviceId);
      this.target = new MenuScreen.MenuField("Target (optional, e.g. mc.hypixel.net)", 24.0F, 300.0F, 422.0F, false, 255);
      this.target.text(c.target);
      FisProxySession.configure(c);
      this.sessionLine = FisProxySession.summary();
      this.balanceLine = FisProxySession.balanceLine();
      if (c.protocol == ProxyConfig.Protocol.FISPROXY && !c.apiToken.trim().isEmpty()) {
         this.refreshSession();
      }
   }

   private void syncMode() {
      boolean fisproxy = this.protocol == ProxyConfig.Protocol.FISPROXY;
      this.address.visible = this.user.visible = this.password.visible = !fisproxy;
      this.token.visible = this.service.visible = this.target.visible = fisproxy;

      for (MenuScreen.MenuField f : this.fields) {
         if (!f.visible) {
            f.input.func_146195_b(false);
         }
      }
   }

   private ProxyConfig draft(boolean force) {
      return new ProxyConfig(
         this.protocol,
         force || this.enabled,
         this.auth,
         this.address.text(),
         this.user.text(),
         this.password.text(),
         this.token.text(),
         this.service.text(),
         this.target.text()
      );
   }

   private boolean fisproxy() {
      return this.protocol == ProxyConfig.Protocol.FISPROXY;
   }

   @Override
   void drawContent(Scheme s) {
      this.syncMode();
      this.title("Proxy");
      Widgets.toggle(this.ui, s, 24.0F, 57.0F, this.enabled ? 1.0F : 0.0F, this.mx >= 24.0F && this.mx < 62.0F && this.my >= 57.0F && this.my < 79.0F, false);
      this.ui.text(Typeface.BODY, UiLanguage.text(this.fisproxy() ? "Use FisProxy for game connections" : "Use proxy"), 76.0F, 68.0F, s.onSurface, 0);
      this.button(24.0F, 54.0F, 422.0F, 28.0F, "", null, 3, () -> this.enabled = !this.enabled);
      if (this.fisproxy()) {
         String sessionAddress = FisProxySession.address();
         boolean joinable = sessionAddress != null && !sessionAddress.trim().isEmpty();
         float lineWidth = joinable ? 338.0F : 422.0F;
         this.ui.scissorPush(24.0F, 90.0F, lineWidth, 14.0F);
         this.ui.text(Typeface.LABEL, UiLanguage.text(this.sessionLine.isEmpty() ? "No session" : this.sessionLine), 24.0F, 96.0F, s.onSurfaceVariant, 0);
         this.ui.scissorPop();
         if (joinable) {
            this.button(362.0F, 86.0F, 84.0F, 24.0F, "Join", "\ue037", 1, this::joinSession);
         }

         if (!this.balanceLine.isEmpty()) {
            this.ui.scissorPush(24.0F, 106.0F, 422.0F, 14.0F);
            this.ui.text(Typeface.CAPTION, this.balanceLine, 24.0F, 112.0F, s.onSurfaceVariant, 0);
            this.ui.scissorPop();
         }
      } else {
         Widgets.toggle(this.ui, s, 24.0F, 92.0F, this.auth ? 1.0F : 0.0F, this.mx >= 24.0F && this.mx < 62.0F && this.my >= 92.0F && this.my < 114.0F, false);
         this.ui.text(Typeface.BODY, UiLanguage.text("Use for account authentication"), 76.0F, 103.0F, s.onSurface, 0);
         this.button(24.0F, 89.0F, 422.0F, 28.0F, "", null, 3, () -> this.auth = !this.auth);
      }

      float segment = 134.0F;
      this.ui.rounded(24.0F, 128.0F, 422.0F, 30.0F, 15.0F, s.surfaceContainerHighest);
      int selected = this.fisproxy() ? 0 : (this.protocol == ProxyConfig.Protocol.SOCKS5 ? 1 : 2);
      this.ui.rounded(24.0F + selected * (segment + 8.0F), 128.0F, selected == 2 ? 138.0F : segment, 30.0F, 15.0F, s.secondaryContainer);
      this.button(24.0F, 128.0F, segment, 30.0F, "FisProxy", null, 2, () -> this.protocol = ProxyConfig.Protocol.FISPROXY);
      this.button(24.0F + segment + 8.0F, 128.0F, segment, 30.0F, "SOCKS5", null, 2, () -> this.protocol = ProxyConfig.Protocol.SOCKS5);
      this.button(24.0F + (segment + 8.0F) * 2.0F, 128.0F, 138.0F, 30.0F, "HTTP/HTTPS", null, 2, () -> this.protocol = ProxyConfig.Protocol.HTTP);
      if (this.fisproxy()) {
         this.button(
            24.0F,
            358.0F,
            140.0F,
            38.0F,
            FisProxySession.running() ? "Stop session" : "Start session",
            FisProxySession.running() ? "\ue5cd" : "\ue037",
            FisProxySession.running() ? 0 : 1,
            this::toggleSession
         );
         this.button(174.0F, 358.0F, 120.0F, 38.0F, "Change IP", "\ue5d5", 2, this::changeIp);
         this.button(304.0F, 358.0F, 142.0F, 38.0F, "Apply", "\ue161", 1, this::submit);
      } else {
         this.button(226.0F, 358.0F, 100.0F, 38.0F, "Test", "\ue86f", 2, this::test);
         this.button(338.0F, 358.0F, 108.0F, 38.0F, "Apply", "\ue161", 1, this::submit);
      }
   }

   @Override
   void submit() {
      try {
         ProxyConfig c = this.draft(false);
         AccountManager.instance().proxy(c);
         FisProxySession.configure(c);
         if (c.fisproxy()) {
            if (!c.enabled) {
               this.message("FisProxy disabled", false);
            } else if (FisProxySession.running()) {
               this.message(UiLanguage.format("FisProxy applied · %s", FisProxySession.summary()), false);
            } else {
               this.message("FisProxy saved - press Start session", false);
            }
         } else {
            this.message(c.enabled ? "Proxy settings applied" : "Proxy disabled", false);
         }

         this.sessionLine = FisProxySession.summary();
         this.balanceLine = FisProxySession.balanceLine();
      } catch (Exception e) {
         this.message(failure(e), true);
      }
   }

   private void toggleSession() {
      try {
         if (FisProxySession.running()) {
            this.message("Stopping FisProxy session...", false);
            this.task(() -> {
               FisProxySession.stop();
               return true;
            }, ok -> {
               this.enabled = false;

               try {
                  AccountManager.instance().proxy(this.draft(false));
               } catch (Exception var3) {
               }

               this.sessionLine = FisProxySession.summary();
               this.balanceLine = FisProxySession.balanceLine();
               this.message("FisProxy session stopped", false);
            });
            return;
         }

         ProxyConfig c = this.draft(false);
         if (c.apiToken.trim().isEmpty()) {
            this.message("Enter your FisProxy API token", true);
            return;
         }

         this.message("Starting FisProxy session...", false);
         this.task(() -> {
            FisProxySession.configure(c);
            FisProxySession.start();
            return true;
         }, ok -> {
            this.enabled = true;

            try {
               AccountManager.instance().proxy(this.draft(false));
            } catch (Exception e) {
               this.message(failure(e), true);
            }

            this.sessionLine = FisProxySession.summary();
            this.balanceLine = FisProxySession.balanceLine();
            this.message("FisProxy running - proxy applied", false);
         });
      } catch (Exception e) {
         this.message(failure(e), true);
      }
   }

   private void joinSession() {
      String address = FisProxySession.address();
      if (address != null && !address.trim().isEmpty()) {
         this.field_146297_k.func_147108_a(new GuiConnecting(this, this.field_146297_k, new ServerData("FisProxy", address.trim(), false)));
      } else {
         this.message("No FisProxy session to join", true);
      }
   }

   private void changeIp() {
      if (!FisProxySession.running()) {
         this.message("Start a FisProxy session first", true);
      } else {
         this.message("Changing FisProxy exit...", false);
         this.task(() -> {
            FisProxySession.changeIp();
            return true;
         }, ok -> {
            this.sessionLine = FisProxySession.summary();
            this.balanceLine = FisProxySession.balanceLine();
            this.message("FisProxy exit changed", false);
         });
      }
   }

   private void refreshSession() {
      ProxyConfig c = this.draft(false);
      this.message("Loading FisProxy session...", false);
      Thread worker = new Thread(() -> {
         try {
            FisProxySession.configure(c);
            FisProxySession.refresh();
            String line = FisProxySession.summary();
            String balance = FisProxySession.balanceLine();
            boolean running = FisProxySession.running();
            this.field_146297_k.func_152344_a(() -> {
               this.sessionLine = line;
               this.balanceLine = balance;
               this.message(running ? "FisProxy session is running" : "FisProxy ready", false);
            });
         } catch (Exception e) {
            this.field_146297_k.func_152344_a(() -> this.message(failure(e), true));
         }
      }, "Raven fisproxy refresh");
      worker.setDaemon(true);
      worker.start();
   }

   private void test() {
      try {
         ProxyConfig c = this.draft(true);
         this.message("Testing proxy...", false);
         this.task(() -> {
            String host = "sessionserver.mojang.com";

            try (
               Socket tunnel = ProxyTunnel.open(c, host, 443);
               SSLSocket ssl = (SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket(tunnel, host, 443, true);
            ) {
               ssl.setSoTimeout(15000);
               SSLParameters params = ssl.getSSLParameters();
               params.setEndpointIdentificationAlgorithm("HTTPS");
               ssl.setSSLParameters(params);
               ssl.startHandshake();
            }

            return true;
         }, ok -> this.message("Proxy connection verified", false));
      } catch (Exception e) {
         this.message(failure(e), true);
      }
   }
}
