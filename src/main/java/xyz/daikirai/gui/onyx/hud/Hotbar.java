package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;

public final class Hotbar {
   private static final float W = 204.0F;
   private static final float H = 28.0F;
   private static final float SLOT = 22.0F;
   private static final float PAD = 3.0F;
   private static final float RADIUS = 7.0F;
   private static final float OFFHAND_LEFT = -34.0F;
   private static final int OFFHAND = 9;
   private static final float XP_LINE = 3.0F;
   private static final float BOTTOM = 2.0F;
   private static final float CHAT_LIFT = 14.0F;
   private static final float DURA_W = 12.0F;
   private static final float DURA_H = 2.0F;
   private static final float BLUR_COVERAGE = 0.62F;
   private static final long NAME_MS = 2000L;
   private static final int DURA_LOW = -2073765;
   private static final int DURA_HIGH = -10497185;
   private static final float VANILLA_TOP = 22.0F;
   private static final float VANILLA_ROW = 17.0F;
   private static final float STATUS_ROW = 11.0F;
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private final Anim selection = new Anim(0.0F);
   private final Anim lift = new Anim(0.0F);
   private final Anim[] pops = new Anim[10];
   private final ItemStack[] stacks = new ItemStack[10];
   private long lastFrame;
   private int frames;
   private int lastSlot = -1;
   private long nameUntil;
   private String heldName;
   private float top;
   private float bottom;
   private float lastScale = 1.0F;
   private final HudTransition transition = new HudTransition();

   public Hotbar() {
      for (int i = 0; i < this.pops.length; i++) {
         this.pops[i] = new Anim(1.0F);
      }
   }

   public void render(CustomGuiModule module) {
      if (module != null) {
         this.transition.render(module.hotbarEnabled(), () -> this.drawHud(module));
      }
   }

   private void drawHud(CustomGuiModule module) {
      float delta = this.tick();
      this.frames++;
      Minecraft mc = Minecraft.func_71410_x();
      EntityPlayerSP player = mc.field_71439_g;
      boolean active = player != null && mc.field_71442_b != null && !mc.field_71442_b.func_78747_a();
      this.visible.to(active ? 1.0F : 0.0F, active ? 180.0F : 140.0F, active ? Ease.EMPHASIZED : Ease.DECELERATE);
      this.visible.update(delta);
      float fade = this.visible.value();
      if (active && !(fade <= 0.002F)) {
         Scheme scheme = Theme.scheme();
         ScaledResolution resolution = new ScaledResolution(mc);
         float scale = module.hotbarScale();
         ItemStack offhand = offhandStack(true);
         this.animate(module, player, offhand, delta);
         Hotbar.Layout layout = layout(resolution.func_78326_a(), resolution.func_78328_b(), scale, this.lift.value());
         float x = layout.x;
         float y = layout.y;
         this.top = y;
         this.bottom = y + layout.height;
         this.lastScale = scale;

         try {
            GlStateManager.func_179094_E();
            mc.field_71460_t.func_78478_c();
            if (Theme.frost() && module.hotbarFrosted()) {
               Blur.prepare();
            }

            this.ui.begin();
            this.ui.alphaPush(fade);
            this.ui.push();
            this.ui.translate(x, y);
            this.ui.scale(scale, 0.0F, 0.0F);
            this.drawBar(module, scheme, player, offhand);
            this.ui.pop();
            this.ui.alphaPop();
         } finally {
            this.ui.end();
            GlStateManager.func_179121_F();
            restoreHudState();
         }
      }
   }

   private void animate(CustomGuiModule module, EntityPlayerSP player, ItemStack offhand, float delta) {
      int current = player.field_71071_by.field_70461_c;
      if (this.lastSlot < 0) {
         this.selection.set(current);
      }

      this.selection.to(current, 200.0F, Ease.EMPHASIZED_DECELERATE);
      this.selection.update(delta);
      boolean chat = Minecraft.func_71410_x().field_71462_r instanceof GuiChat;
      this.lift.to(chat ? 14.0F : 0.0F, 150.0F, Ease.DECELERATE);
      this.lift.update(delta);

      for (int i = 0; i < 9; i++) {
         this.animateItem(module, player.field_71071_by.field_70462_a[i], i, delta);
      }

      this.animateItem(module, offhand, 9, delta);
      if (current != this.lastSlot) {
         this.lastSlot = current;
         ItemStack held = player.func_70694_bm();
         this.heldName = held == null ? null : held.func_82833_r();
         this.nameUntil = System.currentTimeMillis() + 2000L;
      }
   }

   private void animateItem(CustomGuiModule module, ItemStack stack, int index, float delta) {
      if (changed(this.stacks[index], stack)) {
         this.stacks[index] = stack;
         if (module.hotbarItemPop() && stack != null) {
            this.pops[index].set(0.55F);
            this.pops[index].to(1.0F, 250.0F, Ease.EMPHASIZED_DECELERATE);
         }
      }

      this.pops[index].update(delta);
   }

   private static boolean changed(ItemStack previous, ItemStack current) {
      if (previous != null && current != null) {
         return previous.func_77973_b() != current.func_77973_b() ? true : !current.func_77984_f() && previous.func_77960_j() != current.func_77960_j();
      } else {
         return previous != current;
      }
   }

   private void drawBar(CustomGuiModule module, Scheme scheme, EntityPlayerSP player, ItemStack offhand) {
      this.drawSurface(module, scheme, 0.0F, 204.0F);
      float selected = 3.0F + this.selection.value() * 22.0F;
      this.ui.rounded(selected, 3.0F, 22.0F, 22.0F, 7.0F, Material.withAlpha(scheme.primary, 0.28F));
      this.ui.outline(selected, 3.0F, 22.0F, 22.0F, 7.0F, 1.5F, scheme.primary);
      this.drawExperience(scheme, player);

      for (int i = 0; i < 9; i++) {
         this.drawItem(scheme, player.field_71071_by.field_70462_a[i], i);
      }

      this.drawOffhand(module, scheme, offhand);
      if (this.heldName != null && System.currentTimeMillis() < this.nameUntil) {
         this.ui
            .text(
               Typeface.CAPTION, this.ui.truncate(Typeface.CAPTION, this.heldName, 184.0F), 102.0F, -35.0F, Theme.hudText(scheme.primary, scheme.onSurface), 1
            );
      }
   }

   private void drawSurface(CustomGuiModule module, Scheme scheme, float x, float width) {
      int surface = Material.withAlpha(scheme.surfaceContainerHigh, 1.0F);
      if (!this.ui.softHudBackdrop(x, 0.0F, width, 28.0F, 7.0F, surface)) {
         if (!module.hotbarFrosted()
            || !this.ui.hudDispersion(x, 0.0F, width, 28.0F, 7.0F, surface) && !this.ui.hudFrost(x, 0.0F, width, 28.0F, 7.0F, surface, 0.62F)) {
            this.ui.rounded(x, 0.0F, width, 28.0F, 7.0F, surface);
         }
      }
   }

   private void drawOffhand(CustomGuiModule module, Scheme scheme, ItemStack stack) {
      if (stack != null) {
         this.drawSurface(module, scheme, -34.0F, 28.0F);
         this.drawItem(scheme, stack, -20.0F, 14.0F, this.pops[9].value());
      }
   }

   private void drawExperience(Scheme scheme, EntityPlayerSP player) {
      float inset = 11.0F;
      float track = 204.0F - inset * 2.0F;
      this.ui.rounded(inset, 1.5F, track, 3.0F, 1.5F, Material.withAlpha(scheme.surfaceContainerHighest, 0.55F));
      float fill = Material.clamp(player.field_71106_cc, 0.0F, 1.0F);
      if (fill > 0.002F) {
         this.ui.rounded(inset, 1.5F, track * fill, 3.0F, 1.5F, scheme.tertiary);
      }

      if (player.field_71068_ca > 0) {
         this.ui.text(Typeface.CAPTION, String.valueOf(player.field_71068_ca), 102.0F, -6.5F, scheme.tertiary, 1);
      }
   }

   private void drawItem(Scheme scheme, ItemStack stack, int index) {
      if (stack != null) {
         float centerX = 3.0F + index * 22.0F + 11.0F;
         float centerY = 14.0F;
         float pop = this.pops[index].value();
         this.drawItem(scheme, stack, centerX, centerY, pop);
      }
   }

   private void drawItem(Scheme scheme, ItemStack stack, float centerX, float centerY, float pop) {
      pop = Material.clamp(pop, 0.0F, 1.0F);
      this.ui.push();
      this.ui.scale(pop, centerX, centerY);
      GlStateManager.func_179098_w();
      RenderUtils.drawItem(stack, centerX - 8.0F, centerY - 8.0F);
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 771);
      GlStateManager.func_179098_w();
      this.ui.pop();
      if (stack.field_77994_a > 1) {
         String count = String.valueOf(stack.field_77994_a);
         this.ui.text(Typeface.MICRO, count, centerX + 8.0F - Typeface.MICRO.width(count), centerY + 6.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
      }

      if (stack.func_77951_h() && stack.func_77958_k() > 0) {
         float fraction = Material.clamp(1.0F - (float)stack.func_77952_i() / stack.func_77958_k(), 0.0F, 1.0F);
         float barY = centerY + 4.0F;
         this.ui.rect(centerX - 6.0F, barY, 12.0F, 2.0F, Integer.MIN_VALUE);
         if (12.0F * fraction > 0.5F) {
            this.ui.rect(centerX - 6.0F, barY, 12.0F * fraction, 2.0F, mix(-2073765, -10497185, fraction));
         }
      }
   }

   public boolean pushStatusTransform(CustomGuiModule module) {
      if (module != null && module.hotbarEnabled() && !(this.visible.value() <= 0.002F)) {
         Minecraft mc = Minecraft.func_71410_x();
         if (mc.field_71439_g != null && mc.field_71442_b != null) {
            ScaledResolution resolution = new ScaledResolution(mc);
            float scale = module.hotbarScale();
            float centerX = resolution.func_78326_a() / 2.0F;
            float y = resolution.func_78328_b() - 2.0F - this.lift.value() - 28.0F * scale;
            float anchor = resolution.func_78328_b() - 22.0F - 6.0F;
            GlStateManager.func_179094_E();
            GlStateManager.func_179109_b(centerX, y, 0.0F);
            GlStateManager.func_179152_a(scale, scale, 1.0F);
            GlStateManager.func_179109_b(-centerX, -anchor, 0.0F);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public void popStatusTransform() {
      GlStateManager.func_179121_F();
   }

   public float statusRowTop() {
      return this.top - 11.0F * this.lastScale;
   }

   public float statusRowHeight() {
      return 10.0F * this.lastScale;
   }

   public int frames() {
      return this.frames;
   }

   public float top() {
      return this.top;
   }

   public float bottom() {
      return this.bottom;
   }

   public static ItemStack offhandStack(boolean customPass) {
      if (CustomGuiModule.replacesHotbar() != customPass) {
         return null;
      } else {
         Minecraft mc = Minecraft.func_71410_x();
         if (ViaOffhandBridge.active()
            && mc.field_71439_g != null
            && !mc.field_71474_y.field_74319_N
            && !mc.field_71439_g.func_175149_v()
            && mc.func_175606_aa() == mc.field_71439_g) {
            ItemStack stack = ViaOffhandState.get(mc.field_71439_g);
            return stack != null && stack.field_77994_a > 0 ? stack : null;
         } else {
            return null;
         }
      }
   }

   public static Hotbar.Layout layout(float screenWidth, float screenHeight, float scale, float chatLift) {
      return new Hotbar.Layout((screenWidth - 204.0F * scale) / 2.0F, screenHeight - 2.0F - chatLift - 28.0F * scale, scale);
   }

   public void reset() {
      this.visible.set(0.0F);
      this.selection.set(0.0F);
      this.lift.set(0.0F);
      this.lastFrame = 0L;
      this.lastSlot = -1;
      this.heldName = null;
      this.nameUntil = 0L;
      this.top = 0.0F;
      this.bottom = 0.0F;

      for (int i = 0; i < this.pops.length; i++) {
         this.pops[i].set(1.0F);
         this.stacks[i] = null;
      }
   }

   private float tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      return delta;
   }

   private static int mix(int from, int to, float t) {
      t = Material.clamp(t, 0.0F, 1.0F);
      return Material.argb(
         255,
         Math.round(Material.red(from) + (Material.red(to) - Material.red(from)) * t),
         Math.round(Material.green(from) + (Material.green(to) - Material.green(from)) * t),
         Math.round(Material.blue(from) + (Material.blue(to) - Material.blue(from)) * t)
      );
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   public static final class Layout {
      public final float x;
      public final float y;
      public final float width;
      public final float height;
      public final float offhandX;
      public final float offhandY;
      public final float offhandSize;

      private Layout(float x, float y, float scale) {
         this.x = x;
         this.y = y;
         this.width = 204.0F * scale;
         this.height = 28.0F * scale;
         this.offhandX = x + -34.0F * scale;
         this.offhandY = y;
         this.offhandSize = 28.0F * scale;
      }
   }
}
