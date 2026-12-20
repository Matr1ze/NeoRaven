package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.BlockPos;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.RollingNumber;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.other.CountdownModule;
import xyz.daikirai.module.player.AutoSwapModule;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.player.Scaffold2Module;
import xyz.daikirai.module.render.SilenceFixModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class SamsaraIsland {
   private static final float IDLE_HEIGHT = 23.0F;
   private static final float ROW_HEIGHT = 36.0F;
   private static final float SCAFFOLD_HEIGHT = 50.0F;
   private static final float BREAKING_HEIGHT = 48.0F;
   private static final float SCAFFOLD_TEXT_X = 36.0F;
   private static final float SCAFFOLD_RIGHT_PADDING = 8.0F;
   private static final float RADIUS = 8.5F;
   private static final float NOTICE_TEXT_X = 36.0F;
   private static final float NOTICE_RIGHT_PADDING = 5.5F;
   private static final int MAX_NOTICES = 3;
   private static final long FADE_MS = 200L;
   private static final long TOGGLE_MS = 800L;
   private static final long NOTICE_LIVE_MS = 500L;
   private static final double MORPH_DECAY = 8.7;
   private static final double MORPH_FREQUENCY = 8.0;
   private static final float SHADOW_EXTENT = 8.0F;
   private static final float SHADOW_STEP = 0.5F;
   private static final float INSET = 9.0F;
   private static final float RIGHT_INSET = 12.5F;
   private static final float ICON_SIZE = 10.5F;
   private static final float ICON_GAP = 3.5F;
   private static final int FOREGROUND = -1777178;
   private static final int ONLINE = -8337392;
   private static final int PING_ORANGE = -3637976;
   private static final int PING_RED = -3523026;
   private static final int BODY = -1744830464;
   private static final int BODY_FROST = -16777216;
   private static final float FROST_COVERAGE = 0.596F;
   private static final String USER_ICON = "\ue7fd";
   private static final String LINK_ICON = "\ue157";
   private static final String REFRESH_ICON = "\ue5d5";
   private static final String BED_ICON = "\ue53a";
   private static final String CUBE_ICON = "\ue1bd";
   private static final String CHECK_ICON = "\ue86c";
   private static final String WARN_ICON = "\ue002";
   private static final String INFO_ICON = "\ue88e";
   private static final Typeface.Style STATUS_FONT = Typeface.TINY;
   private static final Typeface.Style DETAIL_FONT = Typeface.MICRO;
   private static final Typeface.Style TITLE_FONT = Typeface.CAPTION;
   private static final float MARGIN = 10.0F;
   private static final float EDGE = 20.0F;
   private static final float ISLAND_SCALE = 1.0F;
   private static final float SCAFFOLD_LIFT = 6.0F;
   private final UI ui = new UI();
   private final RollingNumber pingNumber = new RollingNumber();
   private final RollingNumber fpsNumber = new RollingNumber();
   private final Anim visible = new Anim(0.0F);
   private final List<SamsaraIsland.Notice> notices = new ArrayList<>();
   private final List<SamsaraIsland.Row> rows = new ArrayList<>();
   private final List<SamsaraIsland.Part> idleParts = new ArrayList<>();
   private final SamsaraIsland.Morph width = new SamsaraIsland.Morph();
   private final SamsaraIsland.Morph height = new SamsaraIsland.Morph();
   private final SamsaraIsland.Morph position = new SamsaraIsland.Morph();
   private final Map<Module, Boolean> states = new IdentityHashMap<>();
   private long lastFrame;
   private long now;
   private boolean wasIdle = true;
   private String username = "Player";
   private String server;
   private int ping = -1;
   private int fps;
   private float idleWidth = 60.0F;
   private boolean idleVisible = true;
   private CountdownModule countdown;
   private boolean countdownExpanded;
   private final Anim countdownOpen = new Anim(0.0F);
   private float designWidth = 60.0F;
   private float designHeight = 23.0F;
   private float designRadius = 11.5F;
   private float renderScale = 1.0F;
   private float x;
   private float y;
   private float w;
   private float h;

   private void sampleStatus() {
      Minecraft mc = Minecraft.func_71410_x();
      this.username = mc.func_110432_I() != null && mc.func_110432_I().func_111285_a() != null ? mc.func_110432_I().func_111285_a() : "Player";
      this.fps = Minecraft.func_175610_ah();
      this.ping = -1;
      if (mc.field_71439_g != null && mc.func_147114_u() != null) {
         NetworkPlayerInfo info = mc.func_147114_u().func_175102_a(mc.field_71439_g.func_110124_au());
         if (info != null) {
            this.ping = Math.max(0, info.func_178853_c());
         }
      }

      if (!mc.func_71356_B() && mc.func_147104_D() != null) {
         this.server = Hypixel.isHypixelServer() ? "mc.hypixel.net" : mc.func_147104_D().field_78845_b;
         if (this.server == null || this.server.isEmpty()) {
            this.server = "server";
         }
      } else {
         this.server = null;
      }
   }

   private void sampleScaffold() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71439_g == null) {
         this.remove("scaffold");
      } else {
         int blocks = -1;
         Module scaffold = ModuleManager.get("Scaffold");
         if (scaffold != null && scaffold.isEnabled()) {
            blocks = AutoSwapModule.countBlocks();
         } else if (Scaffold2Module.instance != null && Scaffold2Module.instance.isEnabled() && !Scaffold2Module.instance.usesStandaloneCount()) {
            blocks = Scaffold2Module.blockCount();
         }

         if (blocks < 0) {
            this.remove("scaffold");
         } else {
            double speed = RenderDispatcher.bps(mc.field_71439_g, 2);
            String detail = blocks + " blocks left - " + round1(speed) + " block/s";
            this.postScaffold(detail, Math.min(1.0F, blocks / 100.0F));
         }
      }
   }

   private void sampleBedAura() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e == null) {
         this.remove("bed-aura");
      } else {
         Module bed = ModuleManager.get("BedAura");
         BlockPos target = BedAuraModule.target;
         if (bed != null && bed.isEnabled() && target != null) {
            Block block = mc.field_71441_e.func_180495_p(target).func_177230_c();
            String name = block == null ? "Block" : block.func_149732_F();
            if (name == null || name.isEmpty()) {
               name = "Block";
            }

            this.postBreaking(name, Material.clamp(BedAuraModule.progress, 0.0F, 1.0F));
         } else {
            this.remove("bed-aura");
         }
      }
   }

   private static String round1(double value) {
      return String.valueOf(Math.round(value * 10.0) / 10.0);
   }

   private void detectToggles(WatermarkModule module) {
      long duration = 800L;

      for (Module candidate : ModuleManager.modules) {
         if (Island.trackable(candidate, module)) {
            boolean enabled = candidate.isEnabled();
            Boolean before = this.states.put(candidate, enabled);
            if (before != null && before != enabled) {
               String label = Text.strip(UiLanguage.moduleName(candidate)).replaceAll("(?<=[a-z])(?=[A-Z])", " ");
               this.post(
                  "module:" + candidate.getName(),
                  UiLanguage.text("Module Toggled"),
                  UiLanguage.format("%s has been ", label),
                  UiLanguage.text(enabled ? "Enabled" : "Disabled"),
                  SamsaraIsland.Icon.TOGGLE,
                  enabled,
                  0.0F,
                  duration
               );
            }
         }
      }
   }

   private void postScaffold(String detail, float progress) {
      Iterator<SamsaraIsland.Notice> it = this.notices.iterator();

      while (it.hasNext()) {
         if (!"scaffold".equals(it.next().key)) {
            it.remove();
         }
      }

      this.post("scaffold", UiLanguage.text("Scaffold Toggled"), detail, "", SamsaraIsland.Icon.SCAFFOLD, true, progress, 500L);
   }

   private void postBreaking(String blockName, float progress) {
      String title = UiLanguage.format("Breaking %s", blockName);
      Iterator<SamsaraIsland.Notice> it = this.notices.iterator();

      while (it.hasNext()) {
         SamsaraIsland.Notice notice = it.next();
         if (!"bed-aura".equals(notice.key) || !title.equals(notice.title)) {
            it.remove();
         }
      }

      this.post(
         "bed-aura", title, UiLanguage.format("Break Progress: %d%%", Math.round(progress * 100.0F)), "", SamsaraIsland.Icon.BREAKING, true, progress, 500L
      );
   }

   private void remove(String key) {
      Iterator<SamsaraIsland.Notice> it = this.notices.iterator();

      while (it.hasNext()) {
         if (key.equals(it.next().key)) {
            it.remove();
         }
      }
   }

   private void post(String key, String title, String detail, String status, SamsaraIsland.Icon icon, boolean enabled, float progress, long duration) {
      this.notices.removeIf(noticex -> this.now >= noticex.expiresAt);
      SamsaraIsland.Notice notice = null;

      for (SamsaraIsland.Notice candidate : this.notices) {
         if (candidate.key.equals(key) && candidate.title.equals(title)) {
            notice = candidate;
            break;
         }
      }

      if (notice == null) {
         notice = new SamsaraIsland.Notice(key, this.now);
         this.notices.add(notice);
      }

      notice.title = title;
      notice.detail = detail;
      notice.status = status;
      notice.icon = icon;
      notice.enabled = enabled;
      notice.progress = progress;
      notice.expiresAt = this.now + duration;
      notice.toggle.target(enabled ? 1.0F : 0.0F, this.now);

      while (this.notices.size() > 3) {
         this.notices.remove(0);
      }
   }

   private void layout(WatermarkModule module) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float scale = 1.0F;
      float available = Math.max(1.0F, resolution.func_78326_a() / scale - 16.0F);
      this.layoutIdle(available);
      this.rows.clear();
      this.notices.removeIf(notice -> this.now >= notice.expiresAt);
      float occupied = 0.0F;
      float largestWidth = 0.0F;

      for (SamsaraIsland.Notice notice : this.notices) {
         boolean progressPanel = notice.icon == SamsaraIsland.Icon.SCAFFOLD || notice.icon == SamsaraIsland.Icon.BREAKING;
         float fullHeight = notice.icon == SamsaraIsland.Icon.BREAKING ? 48.0F : (progressPanel ? 50.0F : 36.0F);
         this.rows.add(new SamsaraIsland.Row(notice, occupied, fullHeight, notice.toggle.value(this.now)));
         float textWidth = notice.icon == SamsaraIsland.Icon.BREAKING
            ? Math.max(DETAIL_FONT.width(notice.title), STATUS_FONT.width(UiLanguage.format("Break Progress: %d%%", 100)))
            : Math.max(
               TITLE_FONT.width(notice.title),
               DETAIL_FONT.width(notice.detail) + DETAIL_FONT.width(notice.status) + (notice.status.isEmpty() ? 0.0F : DETAIL_FONT.width("!"))
            );
         float contentWidth = progressPanel ? 36.0F + textWidth + 8.0F : 36.0F + textWidth + 5.5F;
         notice.contentWidth = Math.max(notice.contentWidth, contentWidth);
         largestWidth = Math.max(largestWidth, Math.min(available, notice.contentWidth));
         occupied += fullHeight;
      }

      this.idleVisible = this.rows.isEmpty() && this.countdown == null;
      float countdownWidth = this.countdownExpanded ? 192.0F : 91.0F;
      float countdownHeight = this.countdownExpanded ? 52.0F : 24.0F;
      float targetWidth = Math.min(available, this.countdown != null ? countdownWidth : (this.idleVisible ? this.idleWidth : largestWidth));
      float targetHeight = this.countdown != null ? countdownHeight : Material.clamp(occupied, 23.0F, 108.0F);
      double impulse = this.idleVisible != this.wasIdle ? (this.idleVisible ? 5.5 : 7.25) : 0.0;
      float animatedWidth = Material.clamp(this.width.value(targetWidth, this.now, impulse), 1.0F, available);
      float animatedHeight = Math.max(1.0F, this.height.value(targetHeight, this.now, impulse));
      boolean scaffold = false;

      for (SamsaraIsland.Row row : this.rows) {
         if (row.notice.icon == SamsaraIsland.Icon.SCAFFOLD) {
            scaffold = true;
            break;
         }
      }

      this.designWidth = animatedWidth;
      this.designHeight = animatedHeight;
      this.designRadius = this.countdown != null
         ? animatedHeight / 2.0F + (18.0F - animatedHeight / 2.0F) * this.countdownOpen.value()
         : (this.idleVisible ? animatedHeight / 2.0F : 8.5F);
      this.wasIdle = this.idleVisible;
      this.renderScale = Math.min(scale, Math.min((resolution.func_78326_a() - 20.0F) / animatedWidth, (resolution.func_78328_b() - 20.0F) / animatedHeight));
      this.w = animatedWidth * this.renderScale;
      this.h = animatedHeight * this.renderScale;
      float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F);
      float percentX = Material.clamp(module.samsaraPositionX(), 0.0F, 100.0F) / 100.0F;
      float percentY = Material.clamp(module.samsaraPositionY(), 0.0F, 100.0F) / 100.0F;
      float baseY = 10.0F + maxY * percentY;
      this.x = 10.0F + maxX * percentX;
      this.y = this.position.value(baseY + (!scaffold && this.countdown == null ? 6.0F : 0.0F), this.now, impulse);
   }

   private void layoutIdle(float available) {
      this.idleParts.clear();
      int accent = accent();
      String clientName = SilenceFixModule.islandText("NeoRaven");
      float x = 9.0F;
      x = this.mark(x, accent);
      x = this.label(x, clientName, accent);
      boolean singleplayer = this.server == null;
      String connection = singleplayer ? UiLanguage.text("Singleplayer") : this.server;
      float fixed = 77.5F
         + 3.0F * (2.0F + STATUS_FONT.width("  ·  "))
         + STATUS_FONT.width(clientName)
         + STATUS_FONT.width(Math.max(0, this.fps) + " fps")
         + (singleplayer ? 0.0F : STATUS_FONT.width(this.pingText() + UiLanguage.text(" to ")));
      float remaining = Math.max(0.0F, available - fixed);
      float userWidth = STATUS_FONT.width(this.username);
      float connectionWidth = STATUS_FONT.width(connection);
      float userBudget = userWidth + connectionWidth <= remaining ? userWidth : Math.min(userWidth, Math.max(remaining - connectionWidth, remaining * 0.4F));
      String user = fit(STATUS_FONT, this.username, userBudget);
      connection = fit(STATUS_FONT, connection, Math.max(0.0F, remaining - STATUS_FONT.width(user)));
      x = this.separator(x);
      x = this.icon(x, "\ue7fd", -1777178);
      x = this.label(x, user, -1777178);
      x = this.separator(x);
      x = this.icon(x, "\ue157", singleplayer ? -1777178 : this.pingColor());
      if (!singleplayer) {
         x = this.numberLabel(x, this.pingText(), this.pingColor(), "ping");
         x = this.label(x, UiLanguage.text(" to "), -1777178);
      }

      x = this.label(x, connection, -1777178);
      x = this.separator(x);
      x = this.icon(x, "\ue5d5", -1777178);
      x = this.numberLabel(x, Math.max(0, this.fps) + " fps", -1777178, "fps");
      this.idleWidth = x + 12.5F;
   }

   private String pingText() {
      return this.ping < 0 ? "...ms" : this.ping + "ms";
   }

   private int pingColor() {
      return this.ping < 0 ? -1777178 : (this.ping < 100 ? -8337392 : (this.ping <= 400 ? -3637976 : -3523026));
   }

   private float mark(float x, int color) {
      this.idleParts.add(SamsaraIsland.Part.mark(x, color));
      return x + 10.5F + 3.5F;
   }

   private float icon(float x, String glyph, int color) {
      this.idleParts.add(SamsaraIsland.Part.icon(glyph, color, x));
      return x + 10.5F + 3.5F;
   }

   private float numberLabel(float x, String text, int color, String key) {
      float width = STATUS_FONT.width(text);
      this.idleParts.add(SamsaraIsland.Part.number(text, color, x, width, key));
      return x + width;
   }

   private float label(float x, String text, int color) {
      float width = STATUS_FONT.width(text);
      this.idleParts.add(SamsaraIsland.Part.text(text, color, x, width));
      return x + width;
   }

   private float separator(float x) {
      return this.label(x + 1.25F, "  ·  ", -1777178) + 0.75F;
   }

   void render(WatermarkModule module, boolean preview, CountdownIsland countdownCard, boolean countdownPress) {
      if (module != null) {
         float delta = this.tick();
         boolean hadCountdown = this.countdown != null;
         if (module.isEnabled() || preview) {
            this.countdown = CountdownModule.active();
         }

         this.countdownExpanded = this.countdown != null && this.countdown.isIslandExpanded();
         if (!hadCountdown) {
            this.countdownOpen.set(this.countdownExpanded ? 1.0F : 0.0F);
         }

         this.countdownOpen.to(this.countdownExpanded ? 1.0F : 0.0F, 220.0F, Ease.EMPHASIZED_DECELERATE);
         this.countdownOpen.update(delta);
         this.visible.to(1.0F, 180.0F, Ease.STANDARD);
         this.visible.update(delta);
         if (module.isEnabled() || preview) {
            this.now = System.nanoTime() / 1000000L;
            this.sampleStatus();
            this.detectToggles(module);
            this.sampleScaffold();
            this.sampleBedAura();
            this.layout(module);
         }

         float fade = preview ? 1.0F : this.visible.value();
         if (!(fade <= 0.002F)) {
            Minecraft mc = Minecraft.func_71410_x();
            if (!preview && !countdownPress) {
               ChatHudDrag.update(this, new ScaledResolution(mc), this.x, this.y, this.w, this.h, (left, top) -> this.dragTo(module, left, top));
            }

            float slide = (1.0F - fade) * 4.0F;
            CountdownIsland.Button hover = CountdownIsland.Button.NONE;
            if (this.countdownExpanded && !preview && Math.abs(this.designWidth - 192.0F) < 3.0F && Math.abs(this.designHeight - 52.0F) < 3.0F) {
               countdownCard.setHitArea(this.x, this.y + slide, this.w, this.h);
               hover = countdownCard.hovered(mc, new ScaledResolution(mc));
            }

            GlStateManager.func_179094_E();
            mc.field_71460_t.func_78478_c();
            if (Theme.frost() && fade > 0.01F) {
               Blur.prepare();
            }

            this.ui.begin();
            this.ui.push();

            try {
               this.ui.alphaPush(fade);
               this.ui.translate(this.x, this.y + slide);
               this.ui.scale(this.renderScale, 0.0F, 0.0F);
               if (!HudBlur.layered()) {
                  this.drawShadow(this.designWidth, this.designHeight, this.designRadius);
               }

               if (this.countdown != null) {
                  this.ui
                     .hudBackground(
                        0.0F, 0.0F, this.designWidth, this.designHeight, this.designRadius, Theme.scheme().surfaceContainerHigh, module.frosted(), 0.596F
                     );
               } else if (!this.ui.hudDispersion(0.0F, 0.0F, this.designWidth, this.designHeight, this.designRadius, -16777216)
                  && !this.ui.hudFrost(0.0F, 0.0F, this.designWidth, this.designHeight, this.designRadius, -16777216, 0.596F)) {
                  this.ui.rounded(0.0F, 0.0F, this.designWidth, this.designHeight, this.designRadius, -1744830464);
               }

               this.ui.scissorPush(2.0F, 1.0F, Math.max(0.0F, this.designWidth - 4.0F), this.designHeight - 2.0F);
               this.drawContent(this.ui, hover);
               this.ui.scissorPop();
               this.ui.alphaPop();
            } finally {
               this.ui.pop();
               this.ui.end();
               GlStateManager.func_179121_F();
               restoreHudState();
            }
         }
      }
   }

   public void snapshot(UI target) {
      float dw = Math.max(1.0F, this.designWidth);
      float dh = Math.max(1.0F, this.designHeight);
      target.rounded(0.0F, 0.0F, dw, dh, this.designRadius, this.countdown != null ? Theme.scheme().surfaceContainerHigh : -1744830464);
      this.drawContent(target, CountdownIsland.Button.NONE);
   }

   private void drawContent(UI surface, CountdownIsland.Button hover) {
      if (this.countdown != null && this.countdown.islandTime() != null) {
         float expanded = this.countdownOpen.value();
         if (expanded < 0.999F) {
            surface.alphaPush(1.0F - expanded);
            CountdownIsland.drawCompact(surface, Theme.scheme(), this.designWidth, this.designHeight, this.countdown.islandTime());
            surface.alphaPop();
         }

         if (expanded > 0.001F) {
            surface.alphaPush(expanded);
            CountdownIsland.draw(surface, Theme.scheme(), this.designWidth, this.designHeight, this.countdown.islandTime(), this.countdown.isPaused(), hover);
            surface.alphaPop();
         }
      } else {
         int accent = accent();
         if (this.idleVisible) {
            this.drawIdle(surface, accent);
         }

         for (SamsaraIsland.Row row : this.rows) {
            surface.scissorPush(3.0F, row.y, Math.max(0.0F, this.designWidth - 6.0F), row.height);
            this.drawRow(surface, row, accent);
            surface.scissorPop();
         }
      }
   }

   private void drawIdle(UI surface, int accent) {
      float centerY = 11.5F;
      boolean accentNext = false;

      for (SamsaraIsland.Part part : this.idleParts) {
         boolean accentPart = part.mark || accentNext;
         accentNext = part.mark;
         int color = accentPart ? accent : part.color;
         if (part.mark) {
            if (Island.prepareLogo()) {
               surface.image(Island.logoResource(), part.x, centerY - 5.25F, 10.5F, 8.82F, 0.0F, 0.0F, 1.0F, 1.0F, color);
            }
         } else if (part.glyph != null) {
            surface.icon(part.glyph, part.x + part.width / 2.0F, centerY, part.width, color);
         } else if (part.numberKey != null) {
            RollingNumber number = part.numberKey.equals("ping") ? this.pingNumber : this.fpsNumber;
            number.draw(surface, part.numberKey, STATUS_FONT, part.text, part.x, centerY, color, 0);
         } else {
            surface.text(STATUS_FONT, part.text, part.x, centerY, color, 0);
         }
      }
   }

   private void drawRow(UI surface, SamsaraIsland.Row row, int accent) {
      SamsaraIsland.Notice notice = row.notice;
      if (notice.icon != SamsaraIsland.Icon.SCAFFOLD && notice.icon != SamsaraIsland.Icon.BREAKING) {
         this.drawIcon(surface, row, accent);
         float textWidth = Math.max(0.0F, notice.contentWidth - 36.0F - 5.5F);
         surface.text(TITLE_FONT, fit(TITLE_FONT, notice.title, textWidth), 36.0F, row.y + 13.5F, -1, 0);
         float punctuation = notice.status.isEmpty() ? 0.0F : DETAIL_FONT.width("!");
         float lineWidth = Math.max(0.0F, textWidth - punctuation);
         String status = fit(DETAIL_FONT, notice.status, lineWidth);
         float remaining = Math.max(0.0F, lineWidth - DETAIL_FONT.width(status));
         boolean truncated = DETAIL_FONT.width(notice.detail) > remaining + 0.01F;
         float gap = truncated && !status.isEmpty() ? DETAIL_FONT.width(" ") : 0.0F;
         String prefix = fit(DETAIL_FONT, notice.detail, Math.max(0.0F, remaining - gap));
         if (!prefix.isEmpty() && gap > 0.0F) {
            prefix = prefix + " ";
         }

         surface.text(DETAIL_FONT, prefix, 36.0F, row.y + 24.75F, -1, 0);
         float statusX = 36.0F + DETAIL_FONT.width(prefix);
         surface.text(DETAIL_FONT, status, statusX, row.y + 24.75F, notice.enabled ? -8337392 : -3523026, 0);
         if (!status.isEmpty()) {
            surface.text(DETAIL_FONT, "!", statusX + DETAIL_FONT.width(status), row.y + 24.75F, -1, 0);
         }
      } else {
         this.drawProgressPanel(surface, row, accent);
      }
   }

   private void drawProgressPanel(UI surface, SamsaraIsland.Row row, int accent) {
      SamsaraIsland.Notice notice = row.notice;
      boolean breaking = notice.icon == SamsaraIsland.Icon.BREAKING;
      int ink = accent;
      float tileSize = breaking ? 27.0F : 28.0F;
      surface.rounded(4.0F, row.y + 5.0F, tileSize, tileSize, 7.0F, -938207722);
      surface.icon(breaking ? "\ue53a" : "\ue1bd", 4.0F + tileSize / 2.0F, row.y + 5.0F + tileSize / 2.0F, breaking ? 17.0F : 18.0F, ink);
      float textWidth = Math.max(0.0F, notice.contentWidth - 36.0F - 8.0F);
      if (breaking) {
         surface.text(DETAIL_FONT, fit(DETAIL_FONT, notice.title, textWidth), 36.0F, row.y + 12.0F, ink, 0);
         notice.numbers.draw(surface, notice.key + ":" + notice.title, STATUS_FONT, fit(STATUS_FONT, notice.detail, textWidth), 36.0F, row.y + 24.0F, -1, 0);
      } else {
         surface.text(TITLE_FONT, fit(TITLE_FONT, notice.title, textWidth), 36.0F, row.y + 13.0F, ink, 0);
         notice.numbers.draw(surface, notice.key + ":" + notice.title, DETAIL_FONT, fit(DETAIL_FONT, notice.detail, textWidth), 36.0F, row.y + 25.0F, -1, 0);
      }

      float barWidth = Math.max(0.0F, this.designWidth - 8.0F);
      float barY = row.y + (breaking ? 35.0F : 37.0F);
      float barHeight = breaking ? 7.5F : 8.0F;
      surface.rounded(4.0F, barY, barWidth, barHeight, barHeight / 2.0F, breaking ? 1882469437 : -13355466);
      float filled = barWidth * Material.clamp(notice.progress, 0.0F, 1.0F);
      if (filled > 0.0F) {
         surface.rounded(4.0F, barY, filled, barHeight, Math.min(barHeight / 2.0F, filled / 2.0F), progressInk(accent));
      }
   }

   private void drawIcon(UI surface, SamsaraIsland.Row row, int accent) {
      SamsaraIsland.Notice notice = row.notice;
      float y = row.y;
      if (notice.icon == SamsaraIsland.Icon.TOGGLE) {
         float t = row.toggle;
         surface.rounded(5.0F, y + 10.0F, 26.0F, 16.0F, 8.0F, Material.mix(-7106663, accent, t));
         surface.rounded(6.0F, y + 11.0F, 24.0F, 14.0F, 7.0F, Material.mix(-13224901, accent, t));
         float knob = 8.0F + 3.5F * t;
         surface.rounded(8.5F + 8.5F * t, y + 13.5F - 1.25F * t, knob, knob, knob / 2.0F, Material.mix(-8027000, -10788996, t));
      } else {
         int tile = notice.icon == SamsaraIsland.Icon.SUCCESS ? -933261488 : (notice.icon == SamsaraIsland.Icon.WARNING ? -930131888 : -936348269);
         surface.rounded(7.0F, y + 8.0F, 24.0F, 24.0F, 7.0F, tile);
         String glyph = notice.icon == SamsaraIsland.Icon.SUCCESS ? "\ue86c" : (notice.icon == SamsaraIsland.Icon.WARNING ? "\ue002" : "\ue88e");
         surface.icon(glyph, 19.0F, y + 20.0F, 15.0F, -1);
      }
   }

   private void drawShadow(float w, float h, float radius) {
      for (float spread = 8.0F; spread > 0.0F; spread -= 0.5F) {
         int layer = shadowLayer(spread);
         if (layer >>> 24 != 0) {
            this.ui.outline(-spread, -spread, w + spread * 2.0F, h + spread * 2.0F, radius + spread, 0.5F, layer);
         }
      }
   }

   private static float shadowCoverage(float distance) {
      float normalized = Math.max(0.0F, distance) / 2.8F;
      return 0.5F * (float)Math.exp(-0.78F * normalized - 0.5F * normalized * normalized);
   }

   private static int shadowLayer(float spread) {
      float previous = shadowCoverage(spread + 0.5F);
      float desired = shadowCoverage(spread);
      float alpha = (desired - previous) / (1.0F - previous);
      return Math.round(255.0F * Material.clamp(alpha, 0.0F, 1.0F)) << 24;
   }

   private static int accent() {
      return Material.mix(Theme.scheme().primary, -1, 0.4F);
   }

   private static int progressInk(int accent) {
      return Material.mix(accent, -1, 0.12F);
   }

   public float[] measure() {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      WatermarkModule module = WatermarkModule.instance;
      float scale = 1.0F;
      scale = Math.min(
         scale,
         Math.min(
            (resolution.func_78326_a() - 20.0F) / Math.max(1.0F, this.designWidth), (resolution.func_78328_b() - 20.0F) / Math.max(1.0F, this.designHeight)
         )
      );
      float screenW = this.designWidth * scale;
      float screenH = this.designHeight * scale;
      float maxX = Math.max(0.0F, resolution.func_78326_a() - screenW - 20.0F);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - screenH - 20.0F);
      float px = module == null ? 50.0F : Material.clamp(module.samsaraPositionX(), 0.0F, 100.0F) / 100.0F;
      float py = module == null ? 0.0F : Material.clamp(module.samsaraPositionY(), 0.0F, 100.0F) / 100.0F;
      return new float[]{10.0F + maxX * px, 10.0F + maxY * py + (this.idleVisible ? 6.0F : 0.0F), screenW, screenH};
   }

   public float designWidth() {
      return this.designWidth;
   }

   public float designHeight() {
      return this.designHeight;
   }

   public boolean inside(float mouseX, float mouseY) {
      return mouseX >= this.x && mouseX < this.x + this.w && mouseY >= this.y && mouseY < this.y + this.h;
   }

   public float left() {
      return this.x;
   }

   public float top() {
      return this.y;
   }

   public float width() {
      return this.w;
   }

   public float height() {
      return this.h;
   }

   public void reset() {
      this.notices.clear();
      this.pingNumber.reset();
      this.fpsNumber.reset();
      this.rows.clear();
      this.idleParts.clear();
      this.states.clear();
      this.wasIdle = true;
      this.countdown = null;
      this.countdownExpanded = false;
      this.countdownOpen.set(0.0F);
      this.visible.set(0.0F);
      this.width.clear();
      this.height.clear();
      this.position.clear();
      this.designWidth = 60.0F;
      this.designHeight = 23.0F;
      this.designRadius = 11.5F;
      ChatHudDrag.release(this);
      this.lastFrame = 0L;
   }

   void prepareCountdownEndpoint(WatermarkModule module, CountdownModule countdown) {
      this.countdown = countdown;
      this.countdownExpanded = countdown.isIslandExpanded();
      this.countdownOpen.set(this.countdownExpanded ? 1.0F : 0.0F);
      this.now = System.nanoTime() / 1000000L;
      this.layout(module);
      this.visible.set(1.0F);
   }

   public void dragTo(WatermarkModule module, float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float maxX = Math.max(1.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(1.0F, resolution.func_78328_b() - this.h - 20.0F);
      float percentX = Material.clamp((desiredX - 10.0F) / maxX * 100.0F, 0.0F, 100.0F);
      float percentY = Material.clamp((desiredY - 10.0F) / maxY * 100.0F, 0.0F, 100.0F);
      module.setPosition(percentX, percentY);
   }

   private float tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      return delta;
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static String fit(Typeface.Style style, String text, float width) {
      if (text != null && !text.isEmpty() && !(width <= 0.0F)) {
         if (style.width(text) <= width + 0.01F) {
            return text;
         }

         if (style.width("...") > width) {
            return "";
         }

         int end = text.length();

         while (end > 0 && style.width(text.substring(0, end) + "...") > width) {
            end = text.offsetByCodePoints(end, -1);
         }

         return text.substring(0, end) + "...";
      } else {
         return "";
      }
   }

   private enum Icon {
      TOGGLE,
      SUCCESS,
      WARNING,
      INFO,
      SCAFFOLD,
      BREAKING;
   }

   private static final class Morph {
      private double current;
      private double target;
      private double velocity;
      private long sampled = -1L;

      private Morph() {
      }

      float value(float destination, long now, double impulse) {
         if (this.sampled < 0L) {
            this.current = this.target = destination;
            this.velocity = 0.0;
         } else {
            double seconds = Math.max(0L, now - this.sampled) / 1000.0;
            double displacement = this.current - this.target;
            double sineCoefficient = (this.velocity + 8.7 * displacement) / 8.0;
            double cosine = Math.cos(8.0 * seconds);
            double sine = Math.sin(8.0 * seconds);
            double decay = Math.exp(-8.7 * seconds);
            double offset = displacement * cosine + sineCoefficient * sine;
            this.current = this.target + decay * offset;
            this.velocity = decay * (-8.7 * offset + 8.0 * (-displacement * sine + sineCoefficient * cosine));
            if (destination != this.target) {
               this.target = destination;
               if (Math.abs(this.velocity) < Math.max(0.1, Math.abs(destination - this.current) * 0.1)) {
                  this.velocity = (destination - this.current) * impulse;
               }
            }

            if (Math.abs(this.current - this.target) < 0.01 && Math.abs(this.velocity) < 0.1) {
               this.current = this.target;
               this.velocity = 0.0;
            }
         }

         this.sampled = now;
         return (float)this.current;
      }

      void clear() {
         this.sampled = -1L;
         this.current = this.target = this.velocity = 0.0;
      }
   }

   private static final class Notice {
      final String key;
      final RollingNumber numbers = new RollingNumber();
      final SamsaraIsland.Transition toggle = new SamsaraIsland.Transition();
      String title = "";
      String detail = "";
      String status = "";
      SamsaraIsland.Icon icon = SamsaraIsland.Icon.INFO;
      boolean enabled;
      float progress;
      float contentWidth;
      long expiresAt;

      Notice(String key, long now) {
         this.key = key;
         this.toggle.started = now;
      }
   }

   private static final class Part {
      final String text;
      final String glyph;
      final String numberKey;
      final boolean mark;
      final int color;
      final float x;
      final float width;

      private Part(String text, String glyph, boolean mark, int color, float x, float width, String numberKey) {
         this.text = text;
         this.numberKey = numberKey;
         this.glyph = glyph;
         this.mark = mark;
         this.color = color;
         this.x = x;
         this.width = width;
      }

      static SamsaraIsland.Part mark(float x, int color) {
         return new SamsaraIsland.Part(null, null, true, color, x, 10.5F, null);
      }

      static SamsaraIsland.Part icon(String glyph, int color, float x) {
         return new SamsaraIsland.Part(null, glyph, false, color, x, 10.5F, null);
      }

      static SamsaraIsland.Part number(String text, int color, float x, float width, String key) {
         return new SamsaraIsland.Part(text, null, false, color, x, width, key);
      }

      static SamsaraIsland.Part text(String text, int color, float x, float width) {
         return new SamsaraIsland.Part(text, null, false, color, x, width, null);
      }
   }

   private static final class Row {
      final SamsaraIsland.Notice notice;
      final float y;
      final float height;
      final float toggle;

      Row(SamsaraIsland.Notice notice, float y, float height, float toggle) {
         this.notice = notice;
         this.y = y;
         this.height = height;
         this.toggle = toggle;
      }
   }

   private static final class Transition {
      float from;
      float to;
      long started;

      private Transition() {
      }

      void target(float destination, long now) {
         if (destination != this.to) {
            this.from = this.value(now);
            this.to = destination;
            this.started = now;
         }
      }

      float value(long now) {
         float progress = Material.clamp((float)(now - this.started) / 200.0F, 0.0F, 1.0F);
         float eased = this.to < this.from ? progress : (progress >= 1.0F ? 1.0F : 1.0F - (float)Math.pow(2.0, -10.0 * progress));
         return this.from + (this.to - this.from) * eased;
      }
   }
}
