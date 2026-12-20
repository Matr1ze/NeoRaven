package xyz.daikirai.account;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;
import xyz.daikirai.account.fisproxy.FisProxySession;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.mixin.IMinecraft;

public final class AccountManager {
   private static final AccountManager INSTANCE = new AccountManager(new File(ClientConfig.DIR, "accounts.json").toPath());
   public static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Raven accounts");
      t.setDaemon(true);
      return t;
   });
   private final Path file;
   private final List<AltAccount> accounts = new ArrayList<>();
   private volatile ProxyConfig proxy = ProxyConfig.direct();
   private Session launcher;
   private AltAccount active;
   private boolean loaded;
   private boolean writable = true;
   private String loadError;

   public AccountManager(Path file) {
      this.file = file;
   }

   public static AccountManager instance() {
      return INSTANCE;
   }

   public ProxyConfig proxy() {
      return this.proxy;
   }

   public synchronized ProxyConfig connectionProxy() {
      if (!this.writable) {
         throw new IllegalStateException(this.loadError);
      } else {
         return this.proxy;
      }
   }

   public synchronized AltAccount active() {
      return this.active;
   }

   public synchronized List<AltAccount> accounts() {
      return new ArrayList<>(this.accounts);
   }

   public synchronized String loadError() {
      return this.loadError;
   }

   public synchronized void load() {
      if (!this.loaded) {
         this.loaded = true;
         if (Files.exists(this.file)) {
            try {
               JsonObject root = new JsonParser().parse(new String(Files.readAllBytes(this.file), StandardCharsets.UTF_8)).getAsJsonObject();
               ProxyConfig loadedProxy = root.has("proxy") ? ProxyConfig.fromJson(root.getAsJsonObject("proxy")) : ProxyConfig.direct();
               List<AltAccount> loadedAccounts = new ArrayList<>();
               if (root.has("accounts")) {
                  for (JsonElement e : root.getAsJsonArray("accounts")) {
                     loadedAccounts.add(AltAccount.fromJson(e.getAsJsonObject()));
                  }
               }

               this.proxy = loadedProxy;
               this.accounts.addAll(loadedAccounts);
               FisProxySession.configure(this.proxy);
            } catch (IOException | RuntimeException e) {
               this.writable = false;
               this.loadError = "Could not read accounts.json; existing file has been preserved";
            }
         }
      }
   }

   public synchronized void save() throws IOException {
      if (!this.writable) {
         throw new IOException(this.loadError);
      }

      JsonObject root = new JsonObject();
      root.addProperty("version", 1);
      JsonArray list = new JsonArray();

      for (AltAccount a : this.accounts) {
         list.add(a.toJson());
      }

      root.add("accounts", list);
      root.add("proxy", this.proxy.toJson());
      Files.createDirectories(this.file.toAbsolutePath().getParent());
      Path tmp = this.file.resolveSibling(this.file.getFileName() + ".tmp");
      Files.write(tmp, new GsonBuilder().setPrettyPrinting().create().toJson(root).getBytes(StandardCharsets.UTF_8));

      try {
         Files.move(tmp, this.file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException e) {
         Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   public synchronized void add(AltAccount account) throws IOException {
      for (AltAccount a : this.accounts) {
         if (a.type == account.type && a.uuid.equals(account.uuid)) {
            throw new IOException("This account is already saved");
         }
      }

      this.accounts.add(account);

      try {
         this.save();
      } catch (IOException e) {
         this.accounts.remove(account);
         throw e;
      }
   }

   public synchronized void remove(AltAccount account) throws IOException {
      int index = this.accounts.indexOf(account);
      if (index >= 0) {
         this.accounts.remove(index);

         try {
            this.save();
         } catch (IOException e) {
            this.accounts.add(index, account);
            throw e;
         }

         if (this.active == account) {
            this.active = null;
         }
      }
   }

   public synchronized void proxy(ProxyConfig value) throws IOException {
      ProxyConfig previous = this.proxy;
      this.proxy = value;
      FisProxySession.configure(value);

      try {
         this.save();
      } catch (IOException e) {
         this.proxy = previous;
         throw e;
      }
   }

   public synchronized void activate(AltAccount a, Session session) throws IOException {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e != null) {
         throw new IOException("Disconnect before switching accounts");
      }

      if (!this.accounts.contains(a)) {
         throw new IOException("Account has been removed");
      }

      this.save();
      if (this.launcher == null) {
         this.launcher = mc.func_110432_I();
      }

      ((IMinecraft)mc).setSession(session);
      this.active = a;
   }

   public synchronized void restoreLauncher() throws IOException {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e != null) {
         throw new IOException("Disconnect before switching accounts");
      }

      if (this.launcher != null) {
         ((IMinecraft)mc).setSession(this.launcher);
      }

      this.active = null;
   }

   public static String string(JsonObject j, String key, String fallback) {
      JsonElement e = j.get(key);
      return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : fallback;
   }
}
