package xyz.daikirai.gui.onyx.hud;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.RollingNumber;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.onyx.render.WavyProgressIndicator;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.AutoGappleModule;
import xyz.daikirai.module.combat.Velocity2Module;
import xyz.daikirai.module.movement.FlyModule;
import xyz.daikirai.module.network.BlinkModule;
import xyz.daikirai.module.other.CountdownModule;
import xyz.daikirai.module.player.AutoBlockinModule;
import xyz.daikirai.module.player.AutoSwapModule;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.player.ChestStealerModule;
import xyz.daikirai.module.player.Scaffold2Module;
import xyz.daikirai.module.render.LowHealthModule;
import xyz.daikirai.module.render.SilenceFixModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.music.MusicIsland;
import xyz.daikirai.music.MusicManager;
import xyz.daikirai.music.MusicTypeface;
import xyz.daikirai.music.Song;

public final class Island {
   private static final ResourceLocation LOGO = new ResourceLocation("clickgui", "island_raven");
   private static boolean logoLoaded;
   private static final float LOGO_WIDTH = 16.695652F;
   private static final float LOGO_HEIGHT = 14.0F;
   private static final float TEXT_X = 29.695652F;
   private static final float TEXT_PAD = 7.0F;
   private static final float FIXED_WIDTH = 36.695652F;
   private static final float IDLE_TEXT_WIDTH = 190.0F;
   private static final float EDITOR_WIDTH = 224.0F;
   private static final float EDITOR_HEIGHT = 26.0F;
   private static final float MIN_CONTENT = 22.0F;
   private static final float MAX_TEXT = 90.0F;
   private static final float HEIGHT = 22.0F;
   private static final float GAUGE_HEIGHT = 30.0F;
   private static final long MUSIC_PAUSE_TIMEOUT_MS = 10000L;
   private static final float MARGIN = 10.0F;
   private static final float EDGE = 20.0F;
   private static final float FROST_COVERAGE = 0.58F;
   private static final int IDLE = 0;
   private static final int TOGGLE = 1;
   private static final int GAUGE = 2;
   private static final int MUSIC = 3;
   private static final int VELOCITY = 4;
   private static final int DEBUG = 5;
   private static final int ALERT = 6;
   private static final int FLY = 7;
   private static final int BLINK = 8;
   private static final int COUNTDOWN = 9;
   private static final int COUNTDOWN_COMPACT = 10;
   private static final String MUSIC_ICON = "\ue405";
   private static final String WARN_ICON = "\ue002";
   private final UI ui = new UI();
   private final RollingNumber numberBadge = new RollingNumber();
   private final CountdownIsland countdownCard = new CountdownIsland();
   private CountdownIsland.Button countdownHover = CountdownIsland.Button.NONE;
   private boolean countdownPress;
   private final SamsaraIsland samsara = new SamsaraIsland();
   private final Anim visible = new Anim(0.0F);
   private final Anim contentWidth = new Anim(22.0F);
   private final Anim contentHeight = new Anim(22.0F);
   private final Anim morph = new Anim(1.0F);
   private final Anim flash = new Anim(0.0F);
   private final Anim gaugeFillAnim = new Anim(0.0F);
   private final Anim musicProgressAnim = new Anim(0.0F);
   private final Anim miniOpen = new Anim(0.0F);
   private final Anim tabOpen = new Anim(0.0F);
   private final TabList tabList = new TabList();
   private final Anim chestOpen = new Anim(0.0F);
   private final ChestLoot chestLoot = new ChestLoot();
   private final Map<Module, Boolean> states = new IdentityHashMap<>();
   private long lastFrame;
   private float phase;
   private int kind = 0;
   private int previousKind = 0;
   private String text = "NeoRaven";
   private String previousText = "";
   private String badge = "";
   private String previousBadge = "";
   private String arrow = "";
   private String previousArrow = "";
   private boolean positive = true;
   private boolean previousPositive = true;
   private float previousGaugeFill;
   private String notifyText = "";
   private String notifyBadge = "";
   private boolean notifyPositive = true;
   private float hold;
   private boolean gaugeActive;
   private int gaugeCount;
   private int gaugeMax = 64;
   private boolean gaugeAlert;
   private int flashColor = -1;
   private boolean bedActive;
   private String bedLabel = "Bed";
   private float bedPercent;
   private boolean gappleActive;
   private int gappleCount;
   private float gapplePercent;
   private boolean blockinActive;
   private float blockinPercent;
   private String blockinLabel = "Blockin";
   private boolean musicActive;
   private boolean musicInternal;
   private String musicTitle = "";
   private boolean musicPlaying;
   private boolean velocityActive;
   private int velocityTicks;
   private int velocityPackets;
   private boolean blinkActive;
   private int blinkTicks;
   private boolean blinkAutoDisable;
   private float blinkPercent;
   private final IslandDebug debug = new IslandDebug();
   private boolean debugActive;
   private IslandDebug.Snapshot debugSnapshot;
   private boolean flyActive;
   private double flySpeed;
   private boolean alertActive;
   private boolean alertRed;
   private boolean alertContainer;
   private float x;
   private float y;
   private float w;
   private float h;
   private final HudTransition transition = new HudTransition();

   public void render(WatermarkModule module, boolean preview) {
      if (module != null) {
         if (preview) {
            this.drawHud(module, true);
         } else {
            this.transition.render(module.isEnabled() || !WatermarkModule.samsaraMode() && MusicIsland.hasTrack(), () -> this.drawHud(module, false));
         }
      }
   }

   private void drawHud(WatermarkModule module, boolean preview) {
      this.countdownCard.clearHitArea();
      if (this.countdownPress && !Mouse.isButtonDown(0)) {
         this.countdownPress = false;
      }

      if (module != null) {
         if (WatermarkModule.samsaraMode()) {
            this.samsara.render(module, preview, this.countdownCard, this.countdownPress);
         } else {
            float delta = this.tick();
            boolean chestScreen = !preview && WatermarkModule.replacesChestScreen();
            boolean looting = this.chestLoot.update(chestScreen ? ChestStealerModule.instance.visualSession() : null, delta);
            if (preview || !WatermarkModule.chestStealerEnabled()) {
               looting = false;
               this.chestLoot.clear();
            }

            this.chestOpen.to(looting ? 1.0F : 0.0F, looting ? 420.0F : 280.0F, looting ? Ease.EMPHASIZED : Ease.STANDARD);
            this.chestOpen.update(delta);
            boolean held = !preview && this.chestOpen.value() < 0.001F && WatermarkModule.tablistHeld();
            if (looting) {
               this.tabOpen.set(0.0F);
            }

            if (preview || !WatermarkModule.replacesTablist()) {
               this.tabOpen.set(0.0F);
            }

            this.tabOpen.to(held ? 1.0F : 0.0F, held ? 420.0F : 280.0F, held ? Ease.EMPHASIZED : Ease.STANDARD);
            this.tabOpen.update(delta);
            this.update(module, delta, preview);
            MusicIsland.tick(delta);
            boolean mini = !preview && !looting && !held && !isCountdown(this.kind) && MusicIsland.miniVisible();
            this.miniOpen.to(mini ? 1.0F : 0.0F, mini ? 460.0F : 420.0F, Ease.EMPHASIZED_DECELERATE);
            this.miniOpen.update(delta);
            float fade = preview ? 1.0F : this.visible.value();
            if (fade <= 0.002F) {
               if (!preview) {
                  return;
               }

               fade = 1.0F;
            }

            Scheme scheme = Theme.scheme();
            Minecraft mc = Minecraft.func_71410_x();
            ScaledResolution resolution = new ScaledResolution(mc);
            float chestExpansion = this.chestOpen.value();
            float tabExpansion = this.tabOpen.value() * (1.0F - chestExpansion);
            float musicExpansion = this.miniOpen.value() * (1.0F - tabExpansion - chestExpansion);
            float expansion = tabExpansion + chestExpansion + musicExpansion;
            float scale = module.islandScale() * (0.94F + 0.06F * fade);
            float content = this.contentWidth.value();
            float pillWidth = 36.695652F + content;
            float pillHeight = this.contentHeight.value();
            float tabScale = scale * WatermarkModule.tablistScaleFactor();
            if (held) {
               this.tabList.layout((resolution.func_78328_b() - 20.0F) / scale);
            }

            float fit = Math.min(
               1.0F,
               Math.min(
                  (resolution.func_78326_a() - 20.0F) / (this.tabList.width() * tabScale),
                  (resolution.func_78328_b() - 20.0F) / (this.tabList.height() * tabScale)
               )
            );
            float lootScale = scale * WatermarkModule.chestStealerScaleFactor();
            float lootFit = Math.min(
               1.0F, Math.min((resolution.func_78326_a() - 20.0F) / (256.0F * lootScale), (resolution.func_78328_b() - 20.0F) / (152.0F * lootScale))
            );
            scale += (tabScale * fit - scale) * tabExpansion + (lootScale * lootFit - scale) * chestExpansion;
            float islandWidth = pillWidth
               + (this.tabList.width() - pillWidth) * tabExpansion
               + (256.0F - pillWidth) * chestExpansion
               + (MusicIsland.miniWidth() - pillWidth) * musicExpansion;
            float islandHeight = pillHeight
               + (this.tabList.height() - pillHeight) * tabExpansion
               + (152.0F - pillHeight) * chestExpansion
               + (MusicIsland.miniHeight() - pillHeight) * musicExpansion;
            scale = Math.min(scale, Math.min((resolution.func_78326_a() - 20.0F) / islandWidth, (resolution.func_78328_b() - 20.0F) / islandHeight));
            this.w = islandWidth * scale;
            this.h = islandHeight * scale;
            float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F);
            float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F);
            this.x = 10.0F + maxX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
            this.y = 10.0F + maxY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);
            float slide = (1.0F - fade) * 5.0F;
            if (!preview && !this.countdownPress) {
               float dragHeight = MusicIsland.hasTrack() && this.miniOpen.value() > 0.5F ? this.h * 0.44F : this.h;
               ChatHudDrag.update(this, resolution, this.x, this.y, this.w, dragHeight, (left, top) -> this.dragTo(module, left, top));
            }

            this.countdownHover = CountdownIsland.Button.NONE;
            if (!preview && this.kind == 9 && expansion < 0.01F && this.morph.value() > 0.95F && module.isEnabled()) {
               this.countdownCard.setHitArea(this.x, this.y + slide, this.w, this.h);
               this.countdownHover = this.countdownCard.hovered(mc, resolution);
            }

            boolean logo = module.logo();
            boolean drawLogo = logo && !hasStatusIcon(this.kind) && ensureLogo();
            boolean frosted = tabExpansion > 0.001F ? WatermarkModule.tablistFrosted() : module.frosted();
            this.alertContainer = this.alertActive && this.alertRed && this.kind == 6;
            int containerColor = this.alertContainer ? scheme.errorContainer : scheme.surfaceContainerHigh;
            float countdownBlend = (this.kind == 9 ? this.morph.value() : (this.previousKind == 9 ? 1.0F - this.morph.value() : 0.0F)) * (1.0F - expansion);
            GlStateManager.func_179094_E();
            mc.field_71460_t.func_78478_c();
            if (Theme.frost() && frosted && fade > 0.01F) {
               Blur.prepare();
            }

            this.ui.begin();
            this.ui.push();

            try {
               this.ui.alphaPush(fade);
               this.ui.translate(this.x, this.y + slide);
               this.ui.scale(scale, 0.0F, 0.0F);
               float radius = pillHeight / 2.0F + (24.0F - pillHeight / 2.0F) * expansion;
               radius += (18.0F - radius) * countdownBlend;
               this.ui.shadow(0.0F, 0.0F, islandWidth, islandHeight, radius, 3);
               this.ui.hudBackground(0.0F, 0.0F, islandWidth, islandHeight, radius, containerColor, frosted, 0.58F);
               float border = Material.clamp(this.flash.value(), 0.0F, 1.0F);
               if (border > 0.01F && expansion < 0.01F && !isCountdown(this.kind)) {
                  this.ui.outline(0.0F, 0.0F, islandWidth, islandHeight, radius, 1.0F, Material.withAlpha(this.borderColor(scheme), border));
               }

               this.ui.alphaPush(1.0F - Material.clamp(expansion * 3.0F, 0.0F, 1.0F));
               if (drawLogo) {
                  drawLogo(this.ui, scheme, islandHeight);
               }

               this.ui.scissorPush(0.0F, 0.0F, islandWidth, islandHeight);
               float t = this.morph.value();
               if (t < 0.999F) {
                  this.ui.alphaPush(1.0F - t);
                  this.drawContent(
                     this.ui,
                     scheme,
                     this.previousKind,
                     this.previousText,
                     this.previousBadge,
                     this.previousArrow,
                     this.previousPositive,
                     islandWidth,
                     islandHeight,
                     -6.0F * t,
                     this.previousGaugeFill,
                     logo
                  );
                  this.ui.alphaPop();
               }

               if (t > 0.001F) {
                  this.ui.alphaPush(t);
                  this.drawContent(
                     this.ui,
                     scheme,
                     this.kind,
                     this.text,
                     this.badge,
                     this.arrow,
                     this.positive,
                     islandWidth,
                     islandHeight,
                     6.0F * (1.0F - t),
                     this.gaugeFillAnim.value(),
                     logo
                  );
                  this.ui.alphaPop();
               }

               if (this.kind == 3) {
                  this.drawMusicProgress(this.ui, scheme, islandWidth, islandHeight, radius);
               }

               this.ui.scissorPop();
               this.ui.alphaPop();
               if (musicExpansion > 0.001F) {
                  this.ui.scissorPush(3.0F, 3.0F, islandWidth - 6.0F, islandHeight - 6.0F);
                  MusicIsland.draw(this.ui, scheme, islandWidth, islandHeight, musicExpansion);
                  this.ui.scissorPop();
               }

               if (tabExpansion > 0.01F) {
                  this.ui.scissorPush(6.0F, 6.0F, islandWidth - 12.0F, islandHeight - 12.0F);
                  this.ui.alphaPush(Material.clamp((tabExpansion - 0.15F) / 0.65F, 0.0F, 1.0F));
                  this.ui.push();
                  this.ui.translate((islandWidth - this.tabList.width()) / 2.0F, (1.0F - tabExpansion) * -8.0F);
                  this.tabList.draw(this.ui, scheme, tabExpansion);
                  this.ui.pop();
                  this.ui.alphaPop();
                  this.ui.scissorPop();
               }

               if (chestExpansion > 0.01F) {
                  this.ui.scissorPush(6.0F, 6.0F, islandWidth - 12.0F, islandHeight - 12.0F);
                  this.ui.alphaPush(Material.clamp((chestExpansion - 0.15F) / 0.65F, 0.0F, 1.0F));
                  this.ui.push();
                  this.ui.translate((islandWidth - 256.0F) / 2.0F, (1.0F - chestExpansion) * -8.0F);
                  this.chestLoot.draw(this.ui, scheme, chestExpansion);
                  this.ui.pop();
                  this.ui.alphaPop();
                  this.ui.scissorPop();
               }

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

   private void drawMusicProgress(UI ui, Scheme scheme, float islandWidth, float islandHeight, float radius) {
      float progress = Material.clamp(this.musicProgressAnim.value(), 0.0F, 1.0F);
      float stripY = islandHeight - 6.0F;
      ui.scissorPush(0.0F, stripY, islandWidth, 6.0F);
      ui.outline(0.0F, 0.0F, islandWidth, islandHeight, radius, 2.5F, scheme.surfaceContainerHighest);
      if (progress > 0.01F) {
         ui.scissorPush(0.0F, stripY, islandWidth * progress, 6.0F);
         ui.outline(0.0F, 0.0F, islandWidth, islandHeight, radius, 2.5F, scheme.primary);
         ui.scissorPop();
      }

      ui.scissorPop();
   }

   private int borderColor(Scheme scheme) {
      return Material.mix(scheme.outlineVariant, this.flashColor, Material.clamp(this.flash.value(), 0.0F, 1.0F));
   }

   private static boolean hasStatusIcon(int contentKind) {
      return contentKind == 3 || contentKind == 6 || isCountdown(contentKind);
   }

   private static boolean isCountdown(int contentKind) {
      return contentKind == 9 || contentKind == 10;
   }

   private static float textInset(int contentKind, boolean logo) {
      return !logo && !hasStatusIcon(contentKind) ? 7.0F : 29.695652F;
   }

   private static void drawLogo(UI target, Scheme scheme, float height) {
      target.image(LOGO, 8.347826F, (height - 14.0F) / 2.0F, 14.0F, 14.0F, 0.0F, 0.0F, 1.0F, 1.0F, scheme.primary);
   }

   private void drawContent(
      UI ui,
      Scheme scheme,
      int contentKind,
      String contentText,
      String contentBadge,
      String contentArrow,
      boolean contentPositive,
      float islandWidth,
      float islandHeight,
      float offsetX,
      float fill,
      boolean logo
   ) {
      String shownText = displayText(contentKind, contentText);
      String shownBadge = contentKind == 1 ? UiLanguage.text(contentBadge) : contentBadge;
      float textX = textInset(contentKind, logo) + offsetX;
      switch (contentKind) {
         case 1: {
            String label = ui.truncate(Typeface.LABEL_TIGHT, shownText, 90.0F);
            ui.text(Typeface.LABEL_TIGHT, label, textX, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
            if (contentBadge != null && !contentBadge.isEmpty()) {
               float badgeWidth = 10.0F + Typeface.CAPTION.width(shownBadge);
               float badgeX = textX + Typeface.LABEL_TIGHT.width(label) + 6.0F;
               ui.rounded(
                  badgeX, islandHeight / 2.0F - 6.0F, badgeWidth, 12.0F, 6.0F, contentPositive ? scheme.primaryContainer : scheme.surfaceContainerHighest
               );
               this.numberText(
                  ui,
                  Typeface.CAPTION,
                  shownBadge,
                  badgeX + badgeWidth / 2.0F,
                  islandHeight / 2.0F,
                  contentPositive ? scheme.onPrimaryContainer : Theme.hudText(scheme.primary, scheme.onSurfaceVariant),
                  1,
                  contentKind,
                  contentText
               );
            }
            break;
         }
         case 2: {
            float left = textX + 2.0F;
            float right = islandWidth - 9.0F + offsetX;
            ui.text(Typeface.CAPTION, shownText, left, 11.0F, Theme.hudText(scheme.primary, scheme.onSurfaceVariant), 0);
            this.numberText(
               ui,
               Typeface.LABEL_TIGHT,
               contentBadge,
               right,
               11.0F,
               contentPositive ? Theme.hudText(scheme.primary, scheme.onSurface) : scheme.error,
               2,
               contentKind,
               contentText
            );
            float barY = islandHeight - 11.0F;
            float barWidth = Math.max(0.0F, right - left);
            WavyProgressIndicator.Style style = new WavyProgressIndicator.Style(
               16.0F, 0.72F, 22.0F, contentPositive ? scheme.primary : scheme.error, scheme.surfaceContainerHighest
            );
            WavyProgressIndicator.drawLinear(ui, left, barY - 1.0F, barWidth, 6.0F, Material.clamp(fill, 0.0F, 1.0F), style);
            break;
         }
         case 3: {
            Typeface.Style style = musicStyle();
            float maxText = musicTextMax();
            ui.icon("\ue405", 15.35F + offsetX, islandHeight / 2.0F, 14.0F, scheme.primary);
            String label = ui.truncate(style, shownText, maxText);
            ui.text(style, label, textX, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
            float barsX = textX + style.width(label) + 6.0F;

            for (int i = 0; i < 3; i++) {
               float level = this.musicPlaying ? 0.5F + 0.5F * (float)Math.sin(this.phase * 0.007F + i * 2.1F) : 0.1F;
               float barHeight = 3.0F + 6.0F * level;
               ui.rounded(barsX + i * 4.0F, islandHeight / 2.0F - barHeight / 2.0F, 2.0F, barHeight, 1.0F, scheme.primary);
            }
            break;
         }
         case 4: {
            String label = ui.truncate(Typeface.LABEL_TIGHT, shownText, 90.0F);
            ui.text(Typeface.LABEL_TIGHT, label, textX, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
            if (contentBadge != null && !contentBadge.isEmpty()) {
               float badgeWidth = 10.0F + Typeface.CAPTION.width(shownBadge);
               float badgeX = textX + Typeface.LABEL_TIGHT.width(label) + 6.0F;
               ui.rounded(badgeX, islandHeight / 2.0F - 6.0F, badgeWidth, 12.0F, 6.0F, scheme.primaryContainer);
               this.numberText(
                  ui, Typeface.CAPTION, shownBadge, badgeX + badgeWidth / 2.0F, islandHeight / 2.0F, scheme.onPrimaryContainer, 1, contentKind, contentText
               );
            }
            break;
         }
         case 5:
            float left = textX;
            ui.text(Typeface.LABEL_TIGHT, shownText, left, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
            float arrowWidth = Typeface.LABEL_TIGHT.width(this.arrow);
            if (arrowWidth > 0.0F) {
               float arrowX = left + Typeface.LABEL_TIGHT.width(shownText) + 6.0F;
               ui.text(Typeface.LABEL_TIGHT, contentArrow, arrowX + arrowWidth / 2.0F, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), 1);
            }

            if (!contentBadge.isEmpty()) {
               float badgeWidth = 10.0F + Typeface.CAPTION.width(shownBadge);
               float badgeX = islandWidth - 7.0F - badgeWidth + offsetX;
               ui.rounded(badgeX, islandHeight / 2.0F - 6.0F, badgeWidth, 12.0F, 6.0F, scheme.primaryContainer);
               this.numberText(
                  ui, Typeface.CAPTION, shownBadge, badgeX + badgeWidth / 2.0F, islandHeight / 2.0F, scheme.onPrimaryContainer, 1, contentKind, contentText
               );
            }
            break;
         case 6:
            int tint = this.alertContainer ? scheme.onErrorContainer : scheme.error;
            ui.icon("\ue002", 15.35F + offsetX, islandHeight / 2.0F, 14.0F, tint);
            ui.text(Typeface.LABEL_TIGHT, shownText, textX, islandHeight / 2.0F, tint, 0);
            break;
         case 7: {
            String label = ui.truncate(Typeface.LABEL_TIGHT, shownText, 90.0F);
            ui.text(Typeface.LABEL_TIGHT, label, textX, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
            if (contentBadge != null && !contentBadge.isEmpty()) {
               float badgeWidth = 10.0F + Typeface.CAPTION.width(shownBadge);
               float badgeX = textX + Typeface.LABEL_TIGHT.width(label) + 6.0F;
               ui.rounded(badgeX, islandHeight / 2.0F - 6.0F, badgeWidth, 12.0F, 6.0F, scheme.primaryContainer);
               this.numberText(
                  ui, Typeface.CAPTION, shownBadge, badgeX + badgeWidth / 2.0F, islandHeight / 2.0F, scheme.onPrimaryContainer, 1, contentKind, contentText
               );
            }
            break;
         }
         case 8: {
            String label = ui.truncate(Typeface.LABEL_TIGHT, shownText, 90.0F);
            ui.text(Typeface.LABEL_TIGHT, label, textX, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
            if (contentBadge != null && !contentBadge.isEmpty()) {
               float diameter = Math.max(14.0F, Typeface.CAPTION.width(shownBadge) + 4.0F);
               float badgeX = textX + Typeface.LABEL_TIGHT.width(label) + 6.0F;
               ui.rounded(badgeX, islandHeight / 2.0F - diameter / 2.0F, diameter, diameter, diameter / 2.0F, scheme.primaryContainer);
               this.numberText(
                  ui, Typeface.CAPTION, shownBadge, badgeX + diameter / 2.0F, islandHeight / 2.0F, scheme.onPrimaryContainer, 1, contentKind, contentText
               );
            }
            break;
         }
         case 9:
            CountdownIsland.draw(
               ui,
               scheme,
               islandWidth,
               islandHeight,
               contentText,
               !contentPositive,
               contentKind == this.kind ? this.countdownHover : CountdownIsland.Button.NONE
            );
            break;
         case 10:
            CountdownIsland.drawCompact(ui, scheme, islandWidth, islandHeight, contentText);
            break;
         default: {
            float maxWidth = Math.max(0.0F, islandWidth - textInset(contentKind, logo) - 7.0F);
            String label = ui.truncate(Typeface.LABEL_TIGHT, shownText, Math.min(190.0F, maxWidth) + 0.5F);
            float anchor = logo ? textX : islandWidth / 2.0F + offsetX;
            ui.text(Typeface.LABEL_TIGHT, label, anchor, islandHeight / 2.0F, Theme.hudText(scheme.primary, scheme.onSurface), logo ? 0 : 1);
         }
      }
   }

   private void numberText(UI surface, Typeface.Style style, String value, float x, float y, int color, int align, int contentKind, String label) {
      if (contentKind == this.kind && label.equals(this.text) && value.equals(this.badge)) {
         this.numberBadge.draw(surface, contentKind + ":" + label, style, value, x, y, color, align);
      } else {
         surface.text(style, value, x, y, color, align);
      }
   }

   private void update(WatermarkModule module, float delta, boolean preview) {
      this.phase = (this.phase + delta) % 100000.0F;
      boolean active = preview || this.transition.reveal() > 0.0F;
      this.visible.to(active ? 1.0F : 0.0F, active ? 300.0F : 200.0F, active ? Ease.EMPHASIZED : Ease.DECELERATE);
      this.visible.update(delta);
      this.flash.update(delta);
      if (active) {
         this.detectToggles(module, delta);
         this.updateSources(module);
         this.chooseContent(module.isEnabled() ? CountdownModule.active() : null);
      } else {
         this.hold = 0.0F;
         this.gaugeActive = false;
         this.bedActive = false;
         this.gappleActive = false;
         this.blockinActive = false;
         this.musicActive = false;
         this.velocityActive = false;
         this.flyActive = false;
         this.debugActive = false;
         this.debugSnapshot = null;
         this.debug.reset();
         this.alertActive = false;
         this.alertRed = false;
         this.states.clear();
      }

      this.contentWidth.to(this.targetWidthOffset(module.logo()), 200.0F, Ease.EMPHASIZED_DECELERATE);
      this.contentWidth.update(delta);
      this.contentHeight.to(this.targetHeight(), 200.0F, Ease.EMPHASIZED_DECELERATE);
      this.contentHeight.update(delta);
      this.morph.to(1.0F, 250.0F, Ease.EMPHASIZED_DECELERATE);
      this.morph.update(delta);
      this.gaugeFillAnim.to(this.gaugeFillTarget(), 250.0F, Ease.DECELERATE);
      this.gaugeFillAnim.update(delta);
      this.musicProgressAnim.to(this.musicActive ? (this.musicInternal ? MusicIsland.progress() : NowPlaying.progress()) : 0.0F, 250.0F, Ease.DECELERATE);
      this.musicProgressAnim.update(delta);
   }

   private void detectToggles(WatermarkModule module, float delta) {
      if (this.hold > 0.0F) {
         this.hold -= delta;
         if (this.hold < 0.0F) {
            this.hold = 0.0F;
         }
      }

      for (Module candidate : ModuleManager.modules) {
         if (trackable(candidate, module)) {
            boolean enabled = candidate.isEnabled();
            Boolean before = this.states.put(candidate, enabled);
            if (before != null && before != enabled && module.announceToggles()) {
               this.notifyText = Text.strip(UiLanguage.moduleName(candidate));
               this.notifyBadge = enabled ? "ON" : "OFF";
               this.notifyPositive = enabled;
               this.hold = Math.max(0.1F, module.holdSeconds()) * 1000.0F;
               this.flashColor = enabled ? Theme.scheme().primary : Theme.scheme().error;
               this.flash.set(1.0F);
               this.flash.to(0.0F, 450.0F, Ease.DECELERATE);
            }
         }
      }
   }

   static boolean trackable(Module candidate, WatermarkModule self) {
      if (candidate == null
         || candidate == self
         || candidate instanceof SilenceFixModule
         || candidate instanceof CountdownModule
         || candidate.noToggle
         || candidate.isProfile()) {
         return false;
      } else if (!candidate.hidden && !KeybindsHidden.isHidden(candidate)) {
         String name = candidate.getName();
         return candidate != ModuleManager.gui && !"Command Line".equals(name);
      } else {
         return false;
      }
   }

   private void updateSources(WatermarkModule module) {
      Minecraft mc = Minecraft.func_71410_x();
      this.bedActive = false;
      if (module.bedProgress()) {
         Module bedAura = ModuleManager.get("BedAura");
         BlockPos target = BedAuraModule.target;
         if (bedAura != null && bedAura.isEnabled() && target != null && mc.field_71441_e != null) {
            Block block = mc.field_71441_e.func_180495_p(target).func_177230_c();
            String label = block == null ? "Block" : block.func_149732_F();
            if (label == null || label.isEmpty()) {
               label = "Block";
            }

            this.bedLabel = label;
            this.bedPercent = Material.clamp(BedAuraModule.progress, 0.0F, 1.0F);
            this.bedActive = this.bedPercent > 0.01F;
         }
      }

      this.gaugeActive = false;
      if (module.scaffoldGauge()) {
         Module scaffold = ModuleManager.get("Scaffold");
         if (mc.field_71439_g != null && scaffold != null && scaffold.isEnabled()) {
            int count = AutoSwapModule.countBlocks();
            this.gaugeCount = count;
            this.gaugeMax = Math.max(this.gaugeMax, count);
            this.gaugeActive = true;
            this.gaugeAlert = count <= module.lowBlockCount();
         } else if (mc.field_71439_g != null
            && Scaffold2Module.instance != null
            && Scaffold2Module.instance.isEnabled()
            && !Scaffold2Module.instance.usesStandaloneCount()) {
            int count = Scaffold2Module.blockCount();
            this.gaugeCount = count;
            this.gaugeMax = Math.max(this.gaugeMax, count);
            this.gaugeActive = true;
            this.gaugeAlert = count <= module.lowBlockCount();
         }
      }

      this.gappleActive = false;
      if (module.gappleProgress()) {
         Module gapple = ModuleManager.get("AutoGapple");
         if (gapple != null && gapple.isEnabled() && AutoGappleModule.isEating()) {
            this.gappleCount = AutoGappleModule.moving();
            this.gapplePercent = Material.clamp(AutoGappleModule.progress(), 0.0F, 1.0F);
            this.gappleActive = true;
         }
      }

      this.blockinActive = false;
      Module blockin = ModuleManager.get("AutoBlockin");
      if (blockin != null && blockin.isEnabled() && AutoBlockinModule.active) {
         this.blockinPercent = Material.clamp(AutoBlockinModule.progress(), 0.0F, 1.0F);
         this.blockinActive = true;
      }

      this.refreshMusicSource();
      this.velocityActive = false;
      if (module.velocityDelay()) {
         Module velocity = ModuleManager.get("Velocity2");
         Velocity2Module impl = Velocity2Module.instance;
         if (velocity != null && velocity.isEnabled() && impl != null && impl.delaying()) {
            this.velocityTicks = impl.delayTicks();
            this.velocityPackets = impl.delayPackets();
            this.velocityActive = true;
         }
      }

      this.blinkActive = false;
      this.blinkAutoDisable = false;
      this.blinkPercent = 0.0F;
      Module blink = ModuleManager.get("Blink");
      if (BlinkModule.displayEnabled() && blink != null && blink.isEnabled() && BlinkModule.instance != null && BlinkModule.instance.isBlinking()) {
         this.blinkTicks = BlinkModule.displayTicks();
         this.blinkAutoDisable = BlinkModule.hasAutoDisable();
         this.blinkPercent = BlinkModule.autoDisableProgress();
         this.blinkActive = true;
      }

      this.debugSnapshot = null;
      this.debugActive = module.debug() && mc.field_71439_g != null && mc.field_71441_e != null;
      if (this.debugActive) {
         this.debugSnapshot = this.debug.update(mc.field_71439_g, module.debugMove(), module.debugLanding(), module.debugAttack(), module.debugHurt());
         this.debugActive = this.debugSnapshot != null;
      }

      if (!this.debugActive) {
         this.debug.reset();
      }

      this.flyActive = false;
      if (module.flyBps()) {
         FlyModule fly = FlyModule.instance;
         if (fly != null && fly.isEnabled() && mc.field_71439_g != null) {
            this.flySpeed = RenderDispatcher.bps(mc.field_71439_g, 2);
            this.flyActive = true;
         }
      }

      this.alertActive = false;
      this.alertRed = false;
      LowHealthModule lowHealth = LowHealthModule.instance;
      if (lowHealth != null
         && lowHealth.isEnabled()
         && mc.field_71439_g != null
         && mc.field_71441_e != null
         && lowHealth.triggered(mc.field_71439_g.func_110143_aJ())) {
         this.alertActive = true;
         this.alertRed = lowHealth.redIsland();
      }
   }

   private String velocityTickLabel() {
      String label = this.velocityTicks + "t";
      return this.velocityPackets > 1 ? label + " ×" + this.velocityPackets : label;
   }

   private void refreshMusicSource() {
      this.musicActive = false;
      this.musicInternal = false;
      WatermarkModule module = WatermarkModule.instance;
      if (module == null || module.nowPlaying()) {
         MusicManager manager = MusicManager.get();
         manager.observePlayback();
         Song song = manager.current();
         if (song == null) {
            if (NowPlaying.hasSession()) {
               this.musicTitle = musicLabel(Text.strip(NowPlaying.title()), Text.strip(NowPlaying.artist()));
               this.musicPlaying = NowPlaying.playing();
               this.musicActive = true;
            }
         } else if (!manager.pausedFor(10000L)) {
            this.musicInternal = true;
            this.musicPlaying = manager.isPlaying();
            String lyric = WatermarkModule.musicShowsLyric() ? MusicIsland.currentLyric() : "";
            this.musicTitle = lyric != null && !lyric.trim().isEmpty()
               ? musicLabel(lyric.trim(), Text.strip(song.artist))
               : musicLabel(Text.strip(song.name), Text.strip(song.artist));
            this.musicActive = true;
         }
      }
   }

   private static Typeface.Style musicStyle() {
      return MusicTypeface.ISLAND_ROW;
   }

   private static float musicTextMax() {
      return WatermarkModule.musicShowsLyric() ? 175.0F : 130.0F;
   }

   private static String musicLabel(String title, String artist) {
      if (!title.isEmpty() && musicStyle().supports(title)) {
         return title;
      } else {
         return !artist.isEmpty() && musicStyle().supports(artist) ? artist : UiLanguage.text("Now playing");
      }
   }

   private void chooseContent(CountdownModule countdown) {
      String nextBadge = "";
      boolean nextPositive = true;
      boolean musicCard = this.musicActive && this.miniOpen.value() > 0.5F;
      boolean debugEvent = this.debugActive && this.debugSnapshot.state == 4;
      int nextKind;
      String nextText;
      if (countdown != null) {
         nextKind = countdown.isIslandExpanded() ? 9 : 10;
         nextText = countdown.islandTime();
         nextPositive = !countdown.isPaused();
      } else if (this.hold > 0.0F) {
         nextKind = 1;
         nextText = this.notifyText;
         nextBadge = this.notifyBadge;
         nextPositive = this.notifyPositive;
      } else if (debugEvent) {
         nextKind = 5;
         nextText = this.debugSnapshot.label();
         nextBadge = this.debugSnapshot.badge();
      } else if (this.alertActive) {
         nextKind = 6;
         nextText = "Low Health";
      } else if (musicCard) {
         nextKind = 3;
         nextText = this.musicTitle;
      } else if (this.velocityActive) {
         nextKind = 4;
         nextText = "Velocity";
         nextBadge = this.velocityTickLabel();
      } else if (this.blinkActive && this.blinkAutoDisable) {
         nextKind = 2;
         nextText = "Blink";
         nextBadge = Math.round(this.blinkPercent * 100.0F) + "%";
      } else if (this.blinkActive) {
         nextKind = 8;
         nextText = "Blink";
         nextBadge = String.valueOf(this.blinkTicks);
      } else if (this.flyActive) {
         nextKind = 7;
         nextText = "Fly";
         nextBadge = this.flySpeed + " bps";
      } else if (this.debugActive) {
         nextKind = 5;
         nextText = this.debugSnapshot.label();
         nextBadge = this.debugSnapshot.badge();
      } else if (this.gappleActive) {
         nextKind = 2;
         nextText = "Gapple";
         nextBadge = Math.min(this.gappleCount, AutoGappleModule.targetPackets()) + "/" + AutoGappleModule.targetPackets();
      } else if (this.bedActive) {
         nextKind = 2;
         nextText = this.bedLabel;
         nextBadge = Math.round(this.bedPercent * 100.0F) + "%";
      } else if (this.blockinActive) {
         nextKind = 2;
         nextText = this.blockinLabel;
         nextBadge = Math.round(this.blockinPercent * 100.0F) + "%";
      } else if (this.gaugeActive) {
         nextKind = 2;
         nextText = "Blocks";
         nextBadge = String.valueOf(this.gaugeCount);
         nextPositive = !this.gaugeAlert;
      } else if (this.musicActive) {
         nextKind = 3;
         nextText = this.musicTitle;
      } else {
         nextKind = 0;
         nextText = idleLabel();
      }

      boolean changed;
      if (nextKind != this.kind) {
         changed = true;
      } else if (nextKind == 1) {
         changed = !nextText.equals(this.text) || !nextBadge.equals(this.badge) || nextPositive != this.positive;
      } else if (nextKind == 3 || nextKind == 0) {
         changed = !nextText.equals(this.text);
      } else if (nextKind == 5) {
         changed = !nextText.equals(this.text) || !this.debugSnapshot.arrow().equals(this.arrow);
      } else {
         changed = false;
      }

      if (changed) {
         this.previousKind = this.kind;
         this.previousText = this.text;
         this.previousBadge = this.badge;
         this.previousArrow = this.arrow;
         this.previousPositive = this.positive;
         this.previousGaugeFill = this.gaugeFillAnim.value();
         this.kind = nextKind;
         this.text = nextText;
         this.badge = nextBadge;
         this.arrow = this.debugActive ? this.debugSnapshot.arrow() : "";
         this.positive = nextPositive;
         this.morph.set(0.0F);
         this.morph.to(1.0F, 250.0F, Ease.EMPHASIZED_DECELERATE);
      } else {
         this.kind = nextKind;
         this.text = nextText;
         this.badge = nextBadge;
         this.arrow = this.debugActive ? this.debugSnapshot.arrow() : "";
         this.positive = nextPositive;
      }
   }

   private static String idleLabel() {
      WatermarkModule module = WatermarkModule.instance;
      return SilenceFixModule.islandText(module == null ? "NeoRaven" : module.islandText());
   }

   public void refreshIdleLabel() {
      if (this.kind == 0 && !WatermarkModule.samsaraMode()) {
         this.text = idleLabel();
         this.morph.set(1.0F);
         this.contentWidth.set(this.targetWidthOffset(WatermarkModule.instance.logo()));
      }
   }

   private float targetWidthOffset(boolean logo) {
      if (this.kind == 9) {
         return 155.30435F;
      } else {
         return this.kind == 10 ? 54.304348F : Math.max(22.0F, this.targetContentWidth()) + textInset(this.kind, logo) - 29.695652F;
      }
   }

   private float targetHeight() {
      if (this.kind == 9) {
         return 52.0F;
      } else if (this.kind == 10) {
         return 24.0F;
      } else {
         return this.kind == 2 ? 30.0F : 22.0F;
      }
   }

   private static String displayText(int contentKind, String value) {
      return contentKind != 3 && contentKind != 0 && contentKind != 1 ? UiLanguage.text(value) : value;
   }

   private float targetContentWidth() {
      String shownText = displayText(this.kind, this.text);
      String shownBadge = this.kind == 1 ? UiLanguage.text(this.badge) : this.badge;
      switch (this.kind) {
         case 1: {
            float textWidth = Math.min(Typeface.LABEL_TIGHT.width(shownText), 90.0F);
            if (this.badge.isEmpty()) {
               return textWidth;
            }

            return textWidth + 6.0F + 10.0F + Typeface.CAPTION.width(shownBadge);
         }
         case 2:
            return Math.max(54.0F, Typeface.CAPTION.width(shownText) + 8.0F + Typeface.LABEL_TIGHT.width(shownBadge)) + 4.0F;
         case 3:
            return Math.min(musicStyle().width(shownText), musicTextMax()) + 6.0F + 10.0F;
         case 4:
         case 7: {
            float textWidth = Math.min(Typeface.LABEL_TIGHT.width(shownText), 90.0F);
            return textWidth + 6.0F + 10.0F + Typeface.CAPTION.width(shownBadge);
         }
         case 5:
            float arrowWidth = Typeface.LABEL_TIGHT.width(this.arrow);
            return Typeface.LABEL_TIGHT.width(shownText) + (arrowWidth > 0.0F ? arrowWidth + 6.0F : 0.0F) + 6.0F + 10.0F + Typeface.CAPTION.width(shownBadge);
         case 6:
            return Typeface.LABEL_TIGHT.width(shownText) + 4.0F;
         case 8:
            return Math.min(Typeface.LABEL_TIGHT.width(shownText), 90.0F) + 6.0F + Math.max(14.0F, Typeface.CAPTION.width(shownBadge) + 4.0F);
         default:
            return Math.min(190.0F, Typeface.LABEL_TIGHT.width(shownText));
      }
   }

   private float gaugeFillTarget() {
      if (this.kind == 2 && this.blinkActive && this.blinkAutoDisable && "Blink".equals(this.text)) {
         return this.blinkPercent;
      } else if (this.gappleActive) {
         return this.gapplePercent;
      } else if (this.bedActive) {
         return this.bedPercent;
      } else if (this.blockinActive) {
         return this.blockinPercent;
      } else {
         return this.gaugeActive ? Material.clamp((float)this.gaugeCount / Math.max(1, this.gaugeMax), 0.0F, 1.0F) : 0.0F;
      }
   }

   private float tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      return delta;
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

   public boolean inside(float mouseX, float mouseY) {
      return WatermarkModule.samsaraMode()
         ? this.samsara.inside(mouseX, mouseY)
         : mouseX >= this.x && mouseX < this.x + this.w && mouseY >= this.y && mouseY < this.y + this.h;
   }

   public float left() {
      return WatermarkModule.samsaraMode() ? this.samsara.left() : this.x;
   }

   public float top() {
      return WatermarkModule.samsaraMode() ? this.samsara.top() : this.y;
   }

   public float width() {
      return WatermarkModule.samsaraMode() ? this.samsara.width() : this.w;
   }

   public float height() {
      return WatermarkModule.samsaraMode() ? this.samsara.height() : this.h;
   }

   public void reset() {
      this.samsara.reset();
      this.numberBadge.reset();
      this.states.clear();
      this.hold = 0.0F;
      this.gaugeActive = false;
      this.gaugeAlert = false;
      this.bedActive = false;
      this.gappleActive = false;
      this.blockinActive = false;
      this.musicActive = false;
      this.musicInternal = false;
      this.velocityActive = false;
      this.blinkActive = false;
      this.blinkAutoDisable = false;
      this.blinkPercent = 0.0F;
      this.flyActive = false;
      this.debugActive = false;
      this.debugSnapshot = null;
      this.debug.reset();
      this.alertActive = false;
      this.alertRed = false;
      this.kind = 0;
      this.previousKind = 0;
      this.text = idleLabel();
      this.previousText = "";
      this.badge = "";
      this.previousBadge = "";
      this.positive = true;
      this.previousPositive = true;
      this.morph.set(1.0F);
      this.flash.set(0.0F);
      this.contentWidth.set(22.0F);
      this.contentHeight.set(22.0F);
      this.gaugeFillAnim.set(0.0F);
      this.musicProgressAnim.set(0.0F);
      this.tabOpen.set(0.0F);
      this.chestOpen.set(0.0F);
      this.miniOpen.set(0.0F);
      this.countdownCard.clearHitArea();
      this.countdownHover = CountdownIsland.Button.NONE;
      this.countdownPress = false;
      this.chestLoot.clear();
      ChatHudDrag.release(this);
      this.lastFrame = 0L;
   }

   public void returnFromMusic(boolean mini) {
      WatermarkModule module = WatermarkModule.instance;
      CountdownModule countdown = module != null && module.isEnabled() ? CountdownModule.active() : null;
      if (WatermarkModule.samsaraMode()) {
         this.samsara.reset();
         if (countdown != null) {
            this.samsara.prepareCountdownEndpoint(module, countdown);
         }
      } else {
         this.hold = 0.0F;
         this.refreshMusicSource();
         this.kind = countdown != null ? (countdown.isIslandExpanded() ? 9 : 10) : (this.musicActive ? 3 : 0);
         this.previousKind = this.kind;
         this.text = countdown != null ? countdown.islandTime() : (this.musicActive ? this.musicTitle : idleLabel());
         this.previousText = this.text;
         this.badge = "";
         this.previousBadge = "";
         this.positive = countdown == null || !countdown.isPaused();
         this.previousPositive = this.positive;
         this.visible.set(1.0F);
         this.morph.set(1.0F);
         this.contentWidth.set(this.targetWidthOffset(module == null || module.logo()));
         this.contentHeight.set(this.targetHeight());
         this.miniOpen.set(!isCountdown(this.kind) && mini && this.musicActive ? 1.0F : 0.0F);
         this.tabOpen.set(0.0F);
         this.chestOpen.set(0.0F);
         ChatHudDrag.release(this);
         this.lastFrame = 0L;
      }
   }

   public float designWidth() {
      if (WatermarkModule.samsaraMode()) {
         return this.samsara.designWidth();
      }

      float pill = 36.695652F + this.contentWidth.value();
      float expansion = Material.clamp(this.miniOpen.value(), 0.0F, 1.0F);
      return pill + (MusicIsland.miniWidth() - pill) * expansion;
   }

   public float designHeight() {
      if (WatermarkModule.samsaraMode()) {
         return this.samsara.designHeight();
      }

      float pill = this.contentHeight.value();
      float expansion = Material.clamp(this.miniOpen.value(), 0.0F, 1.0F);
      return pill + (MusicIsland.miniHeight() - pill) * expansion;
   }

   public float[] measure() {
      return WatermarkModule.samsaraMode() ? this.samsara.measure() : measure(this.designWidth(), this.designHeight());
   }

   public float[] textEditorBounds() {
      return measure(224.0F, 26.0F);
   }

   public float textEditorInset(float height, boolean logo) {
      return logo ? Math.max(8.0F, 29.695652F * height / 26.0F) : 8.0F;
   }

   public void drawTextEditor(UI target, Scheme scheme, WatermarkModule module, float[] bounds) {
      float scale = bounds[3] / 26.0F;
      target.push();
      target.translate(bounds[0], bounds[1]);
      target.scale(scale, 0.0F, 0.0F);
      float radius = 13.0F;
      int surface = scheme.surfaceContainerHigh;
      target.shadow(0.0F, 0.0F, 224.0F, 26.0F, radius, 3);
      target.hudFrostOverBacking(0.0F, 0.0F, 224.0F, 26.0F, radius, surface, surface, module.frosted(), 0.58F);
      target.outline(0.0F, 0.0F, 224.0F, 26.0F, radius, 1.0F, scheme.primary);
      if (module.logo() && ensureLogo()) {
         drawLogo(target, scheme, 26.0F);
      }

      target.pop();
   }

   private static float[] measure(float designWidth, float designHeight) {
      ScaledResolution resolution = new ScaledResolution(Minecraft.func_71410_x());
      WatermarkModule module = WatermarkModule.instance;
      float scale = module == null ? 1.0F : module.islandScale();
      scale = Math.min(scale, Math.min((resolution.func_78326_a() - 20.0F) / designWidth, (resolution.func_78328_b() - 20.0F) / designHeight));
      float width = designWidth * scale;
      float height = designHeight * scale;
      float maxX = Math.max(0.0F, resolution.func_78326_a() - width - 20.0F);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - height - 20.0F);
      boolean samsara = WatermarkModule.samsaraMode();
      float px = module == null ? 50.0F : (samsara ? module.samsaraPositionX() : module.positionX());
      float py = module == null ? 0.0F : (samsara ? module.samsaraPositionY() : module.positionY());
      px = Material.clamp(px, 0.0F, 100.0F);
      py = Material.clamp(py, 0.0F, 100.0F);
      return new float[]{10.0F + maxX * px / 100.0F, 10.0F + maxY * py / 100.0F, width, height};
   }

   public void snapshot(UI target, Scheme scheme, boolean logo) {
      if (WatermarkModule.samsaraMode()) {
         this.samsara.snapshot(target);
      } else {
         float designWidth = this.designWidth();
         float designHeight = this.designHeight();
         if (logo && !hasStatusIcon(this.kind) && ensureLogo()) {
            drawLogo(target, scheme, designHeight);
         }

         this.drawContent(
            target, scheme, this.kind, this.text, this.badge, this.arrow, this.positive, designWidth, designHeight, 0.0F, this.gaugeFillAnim.value(), logo
         );
         if (this.kind == 3) {
            this.drawMusicProgress(target, scheme, designWidth, designHeight, designHeight / 2.0F);
         }
      }
   }

   public boolean musicClick(float mouseX, float mouseY) {
      if (WatermarkModule.samsaraMode()) {
         return false;
      } else if (!isCountdown(this.kind) && MusicIsland.hasTrack() && !(this.miniOpen.value() < 0.98F) && this.inside(mouseX, mouseY)) {
         float localX = (mouseX - this.x) * 296.0F / this.w;
         float localY = (mouseY - this.y) * 130.0F / this.h;
         return MusicIsland.click(localX, localY);
      } else {
         return false;
      }
   }

   public boolean countdownClick(float mouseX, float mouseY) {
      CountdownModule countdown = CountdownModule.active();
      if (countdown != null && countdown.isIslandExpanded()) {
         CountdownIsland.Button button = this.countdownCard.buttonAt(mouseX, mouseY);
         if (button == CountdownIsland.Button.NONE) {
            return false;
         }

         this.countdownPress = true;
         ChatHudDrag.release(this);
         if (button == CountdownIsland.Button.TOGGLE) {
            countdown.togglePause();
         } else {
            countdown.disable();
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean releaseCountdownClick() {
      boolean wasPressed = this.countdownPress;
      this.countdownPress = false;
      return wasPressed;
   }

   public void hideTabList() {
      this.countdownCard.clearHitArea();
      this.tabOpen.set(0.0F);
      this.chestOpen.set(0.0F);
      this.chestLoot.clear();
   }

   public static ResourceLocation logoResource() {
      return LOGO;
   }

   static boolean prepareLogo() {
      return ensureLogo();
   }

   private static boolean ensureLogo() {
      if (logoLoaded) {
         return true;
      }

      logoLoaded = true;

      try (InputStream in = Island.class.getResourceAsStream("/assets/clickgui/textures/raven.png")) {
         if (in == null) {
            throw new IllegalStateException("missing raven icon");
         }

         BufferedImage image = ImageIO.read(in);
         if (image == null) {
            throw new IllegalStateException("unreadable raven icon");
         }

         Minecraft.func_71410_x().func_110434_K().func_110579_a(LOGO, new DynamicTexture(image));
         return true;
      } catch (Throwable t) {
         System.err.println("[island] raven icon unavailable: " + t);
         return false;
      }
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }
}
