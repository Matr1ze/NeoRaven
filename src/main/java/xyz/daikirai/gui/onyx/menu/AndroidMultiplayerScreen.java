package xyz.daikirai.gui.onyx.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.network.OldServerPinger;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.via.ViaCompatibility;

public final class AndroidMultiplayerScreen extends AndroidListScreen {
   private static final float SERVER_ICON_RADIUS = 19.0F;
   private static final ExecutorService PING_THREAD = Executors.newSingleThreadExecutor(new ThreadFactory() {
      @Override
      public Thread newThread(Runnable runnable) {
         Thread thread = new Thread(runnable, "neoraven-server-ping");
         thread.setDaemon(true);
         return thread;
      }
   });
   private ServerList servers;
   private OldServerPinger pinger;
   private final List<ServerData> entries = new ArrayList<>();
   private volatile int pingGeneration;
   private ServerCardTransition transition;
   private ServerCardTransition returnCard;

   public AndroidMultiplayerScreen(GuiScreen parent) {
      super(parent);
   }

   @Override
   protected void onShown() {
      if (this.servers == null) {
         this.servers = new ServerList(this.field_146297_k);
      }

      if (this.pinger == null) {
         this.pinger = new OldServerPinger();
      }

      this.reload();
      if (this.transition != null) {
         int row = this.transition.findRow(this.entries);
         if (row >= 0) {
            this.selectForTransition(row, this.transition.scrollFor(row, this.rowHeight()));
            this.busy = true;
         } else {
            this.transition.releaseFrame();
            this.transition = null;
         }
      }

      this.pingAll();
   }

   private void reload() {
      this.entries.clear();

      try {
         this.servers.func_78853_a();

         for (int i = 0; i < this.servers.func_78856_c(); i++) {
            ServerData data = this.servers.func_78850_a(i);
            if (data != null) {
               this.entries.add(data);
            }
         }
      } catch (Exception var3) {
      }

      this.selected = -1;
      this.scrollTarget = 0.0F;
   }

   private void pingAll() {
      if (this.pinger != null) {
         final List<ServerData> batch = new ArrayList<>(this.entries);
         final int generation = ++this.pingGeneration;

         for (ServerData entry : batch) {
            entry.field_78844_e = -1L;
         }

         if (batch.isEmpty()) {
            this.pingPendingNow();
         } else {
            final OldServerPinger target = this.pinger;
            PING_THREAD.execute(new Runnable() {
               @Override
               public void run() {
                  for (ServerData entry : batch) {
                     if (generation != AndroidMultiplayerScreen.this.pingGeneration) {
                        return;
                     }

                     try {
                        target.func_147224_a(entry);
                     } catch (Throwable ignored) {
                        entry.field_78844_e = -1L;
                     }
                  }
               }
            });
         }
      }
   }

   private void pingPendingNow() {
      if (this.pinger != null) {
         this.pinger.func_147223_a();
      }
   }

   public void func_73876_c() {
      this.pingPendingNow();
      if (this.transition != null && this.transition.finished()) {
         ServerCardTransition finished = this.transition;
         finished.releaseFrame();
         GuiConnecting connecting = finished.opening() ? new GuiConnecting(this, this.field_146297_k, finished.server) : null;
         this.transition = null;
         this.busy = false;
         if (connecting != null) {
            this.field_146297_k.func_147108_a(connecting);
            if (this.field_146297_k.field_71462_r == connecting) {
               this.returnCard = finished;
               AndroidScreens.rememberServerList(this);
            }
         }
      }
   }

   public void func_146281_b() {
      if (this.transition != null) {
         this.transition.releaseFrame();
         this.transition = null;
      }

      this.pingGeneration++;
      if (this.pinger != null) {
         this.pinger.func_147226_b();
      }
   }

   void prepareServerReturn() {
      if (this.returnCard != null) {
         this.transition = this.returnCard;
         this.returnCard = null;
         this.transition.returnFromConnection(this.field_146297_k);
      }
   }

   boolean handingOffToConnection() {
      return this.transition != null && this.transition.opening() && this.transition.finished();
   }

   boolean ownsConnection(ServerData server) {
      return this.returnCard != null && this.returnCard.server == server;
   }

   @Override
   protected int animatedRow() {
      return this.transition == null ? -1 : this.selected;
   }

   @Override
   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      super.func_73863_a(mouseX, mouseY, partialTicks);
      if (this.transition != null) {
         this.transition.advance(this.dt);
         this.transition.draw(this, this.selected);
      }
   }

   @Override
   protected void func_73869_a(char typedChar, int keyCode) {
      if (this.transition != null) {
         if (this.transition.opening() && keyCode == 1) {
            this.transition.reverse();
         }
      } else {
         super.func_73869_a(typedChar, keyCode);
      }
   }

   @Override
   protected String title() {
      return "Multiplayer";
   }

   @Override
   protected String caption() {
      return UiLanguage.format(this.entries.size() == 1 ? "%d server" : "%d servers", this.entries.size());
   }

   @Override
   protected int rowCount() {
      return this.entries.size();
   }

   @Override
   protected String emptyText() {
      return "No servers yet - add one to join";
   }

   @Override
   protected float rowHeight() {
      return 74.0F;
   }

   @Override
   protected void drawRow(int index, float x, float y, float width, float height) {
      ServerData data = this.entries.get(index);
      boolean active = index == this.selected;
      int ink = active ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.ink();
      int soft = active ? Material.withAlpha(AndroidWallpaper.onPrimaryContainer(), 0.7F) : AndroidWallpaper.faintInk();
      this.ui
         .circle(
            x + 24.0F, y + height / 2.0F, 19.0F, active ? Material.withAlpha(AndroidWallpaper.onPrimaryContainer(), 0.14F) : AndroidWallpaper.surfaceHigh()
         );
      this.ui.icon("\ue1db", x + 24.0F, y + height / 2.0F, 18.0F, active ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.onSurfaceVariant());
      this.ui.text(Typeface.BODY_MEDIUM, data.field_78847_a == null ? "" : data.field_78847_a, x + 56.0F, y + 22.0F, ink, 0);
      String address = data.field_78845_b == null ? "" : data.field_78845_b;
      this.ui.text(Typeface.CAPTION, address, x + 56.0F, y + 39.0F, soft, 0);
      String motd = data.field_78843_d == null ? "" : stripColors(data.field_78843_d).trim();
      if (!motd.isEmpty()) {
         this.ui.text(Typeface.CAPTION, this.ui.truncate(Typeface.CAPTION, motd, width - 130.0F), x + 56.0F, y + 56.0F, soft, 0);
      }

      this.drawPing(x + width - 24.0F, y + height / 2.0F, data);
   }

   private static String stripColors(String text) {
      return text.replaceAll("§[0-9a-fk-orA-FK-OR]", "").replaceAll("§x(§[0-9a-fA-F]){6}", "").replaceAll("§.", "");
   }

   private void drawPing(float right, float cy, ServerData data) {
      long ping = data.field_78844_e;
      int bars = 0;
      int color = -6643546;
      if (ping >= 0L) {
         if (ping < 150L) {
            bars = 4;
            color = -13730510;
         } else if (ping < 350L) {
            bars = 3;
            color = -9920712;
         } else if (ping < 700L) {
            bars = 2;
            color = -415707;
         } else {
            bars = 1;
            color = -3790808;
         }
      }

      for (int i = 0; i < 4; i++) {
         float h = 5.0F + i * 3.0F;
         float x = right - 30.0F + i * 6.0F;
         this.ui.rounded(x, cy + 8.0F - h, 4.0F, h, 1.5F, i < bars ? color : Material.withAlpha(color, 0.22F));
      }

      String label = data.field_78846_c == null ? "" : stripColors(data.field_78846_c);
      if (label.isEmpty()) {
         label = ping < 0L ? UiLanguage.text("Pinging…") : ping + " ms";
      }

      this.ui.text(Typeface.CAPTION, this.ui.truncate(Typeface.CAPTION, label, 74.0F), right - 52.0F, cy - 12.0F, AndroidWallpaper.faintInk(), 2);
   }

   @Override
   protected void activate(int index) {
      this.join(index);
   }

   private void join(int index) {
      if (index >= 0 && index < this.entries.size() && !this.busy) {
         this.selectForTransition(index, this.scroll());
         this.busy = true;
         this.transition = new ServerCardTransition(this.entries.get(index), index, this.scroll());
      }
   }

   private void selectForTransition(int index, float scroll) {
      this.selected = index;
      this.settleList(scroll);
      float centerY = this.rowTop(index) + this.rowHeight() / 2.0F;
      float visibleY = Material.clamp(centerY, this.cardY() + 19.0F, this.cardY() + this.cardHeight() - 19.0F);
      if (centerY != visibleY) {
         this.settleList(this.scroll() + centerY - visibleY);
      }
   }

   @Override
   protected void buildActions(List<AndroidListScreen.Action> actions) {
      actions.add(new AndroidListScreen.Action("Add server", 1, () -> this.field_146297_k.func_147108_a(new AndroidServerScreen(this, -1))));
      actions.add(new AndroidListScreen.Action("Direct connect", 1, this::directConnect));
      if (ViaCompatibility.available()) {
         actions.add(
            new AndroidListScreen.Action(
               UiLanguage.text("Protocol") + " " + ViaCompatibility.name(ViaCompatibility.target()), 1, () -> ViaCompatibility.openSelector(this)
            )
         );
      }

      actions.add(new AndroidListScreen.Action("Refresh", 2, () -> this.pingAll()));
      actions.add(
         new AndroidListScreen.Action("Edit", 2, () -> this.field_146297_k.func_147108_a(new AndroidServerScreen(this, this.selected)), this.selected >= 0)
      );
      actions.add(new AndroidListScreen.Action("Delete", 3, this::askDelete, this.selected >= 0));
      actions.add(new AndroidListScreen.Action("Join", 0, () -> this.join(this.selected), this.selected >= 0));
   }

   private void directConnect() {
      String initial = "";
      if (this.selected >= 0 && this.selected < this.entries.size()) {
         ServerData data = this.entries.get(this.selected);
         if (data.field_78845_b != null) {
            initial = data.field_78845_b;
         }
      }

      this.field_146297_k.func_147108_a(new AndroidDirectConnectScreen(this, initial));
   }

   private void askDelete() {
      if (this.selected >= 0 && this.selected < this.entries.size()) {
         int index = this.selected;
         ServerData data = this.entries.get(index);
         this.confirm("Remove server?", UiLanguage.format("\"%s\" will be removed from your list.", data.field_78847_a), "Remove", () -> this.remove(index));
      }
   }

   private void remove(int index) {
      try {
         this.servers.func_78851_b(index);
         this.servers.func_78855_b();
      } catch (Exception var3) {
      }

      this.reload();
      this.selected = Math.min(index, this.entries.size() - 1);
   }

   void store(int index, String name, String address) {
      try {
         if (index >= 0 && index < this.servers.func_78856_c()) {
            this.servers.func_78851_b(index);
         }

         ServerData data = new ServerData(name, address, false);
         this.servers.func_78849_a(data);
         this.servers.func_78855_b();
      } catch (Exception var5) {
      }

      this.reload();
      this.pingAll();
   }

   ServerData entry(int index) {
      return index >= 0 && index < this.entries.size() ? this.entries.get(index) : null;
   }
}
