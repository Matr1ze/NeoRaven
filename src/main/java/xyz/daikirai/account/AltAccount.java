package xyz.daikirai.account;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.util.Session;

public final class AltAccount {
   public final AltAccount.Type type;
   public String name;
   public String uuid;
   public String accessToken = "";
   public String refreshToken = "";
   public String flavour = "azure";
   public long expiresAt;
   public final long addedAt;

   public AltAccount(AltAccount.Type type, String name) {
      this(type, name, System.currentTimeMillis());
   }

   private AltAccount(AltAccount.Type type, String name, long addedAt) {
      this.type = type;
      this.name = name;
      this.addedAt = addedAt;
      this.uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)).toString();
   }

   public static AltAccount offline(String name, boolean premiumUuid) throws IOException {
      name = name.trim();
      if (!name.matches("[A-Za-z0-9_]{1,16}")) {
         throw new IOException("Username must be 1-16 letters, digits or underscores");
      }

      AltAccount account = new AltAccount(AltAccount.Type.OFFLINE, name);
      if (premiumUuid) {
         JsonObject profile = AuthHttp.request("https://api.mojang.com/users/profiles/minecraft/" + name, "GET", null, null, null);
         account.name = profile.get("name").getAsString();
         account.uuid = parseUuid(profile.get("id").getAsString());
      }

      return account;
   }

   public static AltAccount access(String token) throws IOException {
      AltAccount account = new AltAccount(AltAccount.Type.ACCESS_TOKEN, "Account");
      account.accessToken = token.trim();
      account.refreshProfile();
      return account;
   }

   public void refreshProfile() throws IOException {
      if (this.accessToken.isEmpty()) {
         throw new IOException("Paste a Minecraft access token");
      }

      JsonObject profile = AuthHttp.request("https://api.minecraftservices.com/minecraft/profile", "GET", null, null, this.accessToken);
      if (profile.has("id") && profile.has("name")) {
         this.name = profile.get("name").getAsString();
         this.uuid = parseUuid(profile.get("id").getAsString());
      } else {
         throw new IOException("Minecraft returned an incomplete profile");
      }
   }

   public Session session() throws IOException {
      if (this.type != AltAccount.Type.MICROSOFT || !this.accessToken.isEmpty() && System.currentTimeMillis() < this.expiresAt - 60000L) {
         if (this.type == AltAccount.Type.ACCESS_TOKEN) {
            this.refreshProfile();
         }
      } else {
         MicrosoftLogin.refresh(this);
      }

      return new Session(
         this.name,
         this.uuid.replace("-", ""),
         this.type == AltAccount.Type.OFFLINE ? "0" : this.accessToken,
         this.type == AltAccount.Type.OFFLINE ? "legacy" : "mojang"
      );
   }

   public static String parseUuid(String value) throws IOException {
      String u = value.replace("-", "");
      if (!u.matches("[0-9a-fA-F]{32}")) {
         throw new IOException("Malformed Minecraft UUID");
      } else {
         return u.substring(0, 8) + "-" + u.substring(8, 12) + "-" + u.substring(12, 16) + "-" + u.substring(16, 20) + "-" + u.substring(20);
      }
   }

   public JsonObject toJson() {
      JsonObject j = new JsonObject();
      j.addProperty("type", this.type.name());
      j.addProperty("name", this.name);
      j.addProperty("uuid", this.uuid);
      j.addProperty("addedAt", this.addedAt);
      if (this.type != AltAccount.Type.OFFLINE) {
         j.addProperty("accessToken", this.accessToken);
         j.addProperty("expiresAt", this.expiresAt);
      }

      if (this.type == AltAccount.Type.MICROSOFT) {
         j.addProperty("refreshToken", this.refreshToken);
         j.addProperty("flavour", this.flavour);
      }

      return j;
   }

   public static AltAccount fromJson(JsonObject j) throws IOException {
      AltAccount.Type type = AltAccount.Type.valueOf(AccountManager.string(j, "type", "").toUpperCase(Locale.ROOT));
      String name = AccountManager.string(j, "name", "");
      if (!name.matches("[A-Za-z0-9_]{1,16}")) {
         throw new IOException("Invalid account name");
      }

      AltAccount a = new AltAccount(type, name, j.has("addedAt") ? j.get("addedAt").getAsLong() : 0L);
      a.uuid = parseUuid(AccountManager.string(j, "uuid", a.uuid));
      a.accessToken = AccountManager.string(j, "accessToken", "");
      a.refreshToken = AccountManager.string(j, "refreshToken", "");
      a.flavour = AccountManager.string(j, "flavour", "azure");
      a.expiresAt = j.has("expiresAt") ? j.get("expiresAt").getAsLong() : 0L;
      return a;
   }

   public enum Type {
      OFFLINE,
      ACCESS_TOKEN,
      MICROSOFT;
   }
}
