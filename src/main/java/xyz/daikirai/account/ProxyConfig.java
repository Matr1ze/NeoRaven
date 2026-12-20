package xyz.daikirai.account;

import com.google.gson.JsonObject;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class ProxyConfig {
   public final ProxyConfig.Protocol protocol;
   public final boolean enabled;
   public final boolean useForAuth;
   public final String address;
   public final String username;
   public final String password;
   public final String host;
   public final int port;
   public final String apiToken;
   public final String serviceId;
   public final String target;

   public ProxyConfig(ProxyConfig.Protocol protocol, boolean enabled, boolean useForAuth, String address, String username, String password) {
      this(protocol, enabled, useForAuth, address, username, password, "", "", "");
   }

   public ProxyConfig(
      ProxyConfig.Protocol protocol,
      boolean enabled,
      boolean useForAuth,
      String address,
      String username,
      String password,
      String apiToken,
      String serviceId,
      String target
   ) {
      this.protocol = protocol == null ? ProxyConfig.Protocol.SOCKS5 : protocol;
      this.enabled = enabled;
      this.useForAuth = useForAuth && this.protocol != ProxyConfig.Protocol.FISPROXY;
      this.address = address == null ? "" : address.trim();
      this.username = username == null ? "" : username.trim();
      this.password = password == null ? "" : password;
      this.apiToken = apiToken == null ? "" : apiToken.trim();
      this.serviceId = serviceId == null ? "" : serviceId.trim();
      this.target = target == null ? "" : target.trim();
      String h = "";
      int p = 0;
      if (this.protocol != ProxyConfig.Protocol.FISPROXY && (enabled || !this.address.isEmpty())) {
         int colon = this.address.lastIndexOf(58);
         if (colon <= 0) {
            throw new IllegalArgumentException("Enter proxy address as host:port");
         }

         h = this.address.substring(0, colon).trim();
         if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
         }

         if (h.isEmpty() || h.indexOf(47) >= 0 || h.indexOf(13) >= 0 || h.indexOf(10) >= 0) {
            throw new IllegalArgumentException("Enter a valid proxy host");
         }

         try {
            p = Integer.parseInt(this.address.substring(colon + 1));
         } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a valid proxy port");
         }

         if (p < 1 || p > 65535) {
            throw new IllegalArgumentException("Enter a valid proxy port");
         }
      }

      if (this.protocol != ProxyConfig.Protocol.SOCKS5
         || this.username.getBytes(StandardCharsets.UTF_8).length <= 255 && this.password.getBytes(StandardCharsets.UTF_8).length <= 255) {
         this.host = h;
         this.port = p;
      } else {
         throw new IllegalArgumentException("SOCKS5 credentials must be at most 255 bytes");
      }
   }

   public static ProxyConfig direct() {
      return new ProxyConfig(ProxyConfig.Protocol.SOCKS5, false, false, "", "", "");
   }

   public InetSocketAddress endpoint() {
      return new InetSocketAddress(this.host, this.port);
   }

   public boolean fisproxy() {
      return this.protocol == ProxyConfig.Protocol.FISPROXY;
   }

   public JsonObject toJson() {
      JsonObject j = new JsonObject();
      j.addProperty("protocol", this.protocol.name());
      j.addProperty("enabled", this.enabled);
      j.addProperty("auth", this.useForAuth);
      j.addProperty("address", this.address);
      j.addProperty("username", this.username);
      j.addProperty("password", this.password);
      j.addProperty("apiToken", this.apiToken);
      j.addProperty("serviceId", this.serviceId);
      j.addProperty("target", this.target);
      return j;
   }

   public static ProxyConfig fromJson(JsonObject j) {
      return new ProxyConfig(
         ProxyConfig.Protocol.valueOf(AccountManager.string(j, "protocol", "SOCKS5").toUpperCase(Locale.ROOT)),
         j.has("enabled") && j.get("enabled").getAsBoolean(),
         j.has("auth") && j.get("auth").getAsBoolean(),
         AccountManager.string(j, "address", ""),
         AccountManager.string(j, "username", ""),
         AccountManager.string(j, "password", ""),
         AccountManager.string(j, "apiToken", ""),
         AccountManager.string(j, "serviceId", ""),
         AccountManager.string(j, "target", "")
      );
   }

   public enum Protocol {
      SOCKS5,
      HTTP,
      FISPROXY;
   }
}
