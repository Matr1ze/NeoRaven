package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.onyx.render.WavyProgressIndicator;
import xyz.daikirai.module.player.ChestStealerModule;
import xyz.daikirai.render.HandState;

public final class ChestLoot {
   public static final float WIDTH = 256.0F;
   public static final float HEIGHT = 152.0F;
   private static final float GRID_Y = 36.0F;
   private static final float CELL = 24.0F;
   private static final float PITCH = 26.0F;
   private static final float RIPPLE_MS = 460.0F;
   private final Anim pageReveal = new Anim(1.0F);
   private final Anim progress = new Anim(0.0F);
   private ChestStealerModule.LootSession session;
   private int page;
   private int lastProcessed;
   private long lastProgressAt;

   public boolean update(ChestStealerModule.LootSession current, float delta) {
      if (current != null && current != this.session) {
         this.session = current;
         this.page = current.nextSlot / 27;
         this.pageReveal.set(1.0F);
         this.progress.set(0.0F);
         this.lastProcessed = 0;
         this.lastProgressAt = 0L;
      }

      if (this.session == null) {
         return false;
      }

      if (current != null) {
         int target = this.session.nextSlot / 27;
         if (!this.session.transfers.isEmpty()) {
            ChestStealerModule.LootTransfer latest = this.session.transfers.get(this.session.transfers.size() - 1);
            if ((float)(System.currentTimeMillis() - latest.time) < 460.0F) {
               target = latest.slot / 27;
            }
         }

         if (target != this.page) {
            this.page = target;
            this.pageReveal.set(0.0F);
            this.pageReveal.to(1.0F, 250.0F, Ease.EMPHASIZED_DECELERATE);
         }
      }

      this.pageReveal.update(delta);
      if (this.session.processed != this.lastProcessed) {
         long now = System.currentTimeMillis();
         float duration = this.lastProgressAt == 0L ? 300.0F : Material.clamp((float)(now - this.lastProgressAt) * 0.9F, 180.0F, 600.0F);
         this.progress.to((float)this.session.processed / Math.max(1, this.session.total), duration, Ease.STANDARD);
         this.lastProcessed = this.session.processed;
         this.lastProgressAt = now;
      }

      this.progress.update(delta);
      return current != null || this.session.completed && ((float)(System.currentTimeMillis() - this.session.endedAt) < 460.0F || !this.progress.isDone());
   }

   public void clear() {
      this.session = null;
      this.pageReveal.set(1.0F);
      this.progress.set(0.0F);
      this.lastProcessed = 0;
      this.lastProgressAt = 0L;
   }

   public void draw(UI ui, Scheme scheme, float expansion) {
      if (this.session != null) {
         long now = System.currentTimeMillis();
         int pages = Math.max(1, (this.session.container.func_85151_d().func_70302_i_() + 26) / 27);
         ui.icon("\ue8b1", 20.0F, 19.0F, 16.0F, scheme.primary);
         String count = this.session.transfers.size() + " / " + this.session.total;
         float badgeWidth = Math.max(44.0F, Typeface.CAPTION.width(count) + 18.0F);
         String title = Text.strip(this.session.container.func_85151_d().func_145748_c_().func_150260_c());
         ui.text(Typeface.LABEL, ui.truncate(Typeface.LABEL, title, 256.0F - badgeWidth - 59.0F), 35.0F, 19.0F, scheme.onSurface, 0);
         ui.rounded(256.0F - badgeWidth - 12.0F, 10.0F, badgeWidth, 18.0F, 9.0F, scheme.primaryContainer);
         ui.text(Typeface.CAPTION, count, 244.0F - badgeWidth / 2.0F, 19.0F, scheme.onPrimaryContainer, 1);

         for (int i = 0; i < 27; i++) {
            int slot = this.page * 27 + i;
            float x = 12.0F + i % 9 * 26.0F;
            float entry = Material.clamp((expansion - i / 9 * 0.035F) / 0.72F, 0.0F, 1.0F);
            float y = 36.0F + i / 9 * 26.0F + (1.0F - this.pageReveal.value()) * 7.0F;
            boolean next = !this.session.finished && slot == this.session.nextSlot;
            ui.alphaPush(entry * this.pageReveal.value());
            int surface = Material.mix(scheme.surfaceContainerHigh, scheme.onSurface, 0.045F);
            ui.rounded(x, y, 24.0F, 24.0F, next ? 9.0F : 6.0F, Material.withAlpha(next ? scheme.primaryContainer : surface, next ? 0.85F : 0.38F));
            if (next) {
               ui.outline(x, y, 24.0F, 24.0F, 9.0F, 1.0F, Material.withAlpha(scheme.primary, 0.55F));
            }

            if (slot < this.session.container.func_85151_d().func_70302_i_()) {
               ItemStack stack = this.session.container.func_85151_d().func_70301_a(slot);
               float pop = Ease.EMPHASIZED_DECELERATE.get(entry) * this.pageReveal.value();
               if (stack != null && pop > 0.05F) {
                  drawItem(ui, scheme, stack, x + 12.0F, y + 12.0F, pop, true);
               }
            }

            ui.alphaPop();
         }

         for (ChestStealerModule.LootTransfer transfer : this.session.transfers) {
            float age = (float)(now - transfer.time);
            float t = age / 460.0F;
            if (transfer.slot / 27 == this.page && !(t < 0.0F) && !(t >= 1.0F)) {
               int cell = transfer.slot % 27;
               float x = 24.0F + cell % 9 * 26.0F;
               float y = 48.0F + cell / 9 * 26.0F + (1.0F - this.pageReveal.value()) * 7.0F;
               float itemFade = Material.clamp(1.0F - age / 180.0F, 0.0F, 1.0F);
               if (itemFade > 0.01F && this.session.container.func_85151_d().func_70301_a(transfer.slot) == null) {
                  ui.alphaPush(itemFade * this.pageReveal.value());
                  drawItem(ui, scheme, transfer.stack, x, y, 1.0F, false);
                  ui.alphaPop();
               }

               float radius = 3.0F + 8.0F * Ease.DECELERATE.get(t);
               float opacity = (1.0F - t) * (1.0F - t) * this.pageReveal.value();
               ui.circle(x, y, radius, Material.withAlpha(scheme.primary, opacity * 0.12F));
               ui.outline(x - radius, y - radius, radius * 2.0F, radius * 2.0F, radius, 1.4F - t * 0.6F, Material.withAlpha(scheme.primary, opacity * 0.95F));
            }
         }

         boolean done = this.session.finished && this.session.completed;
         ui.text(Typeface.CAPTION, done ? "Finished" : "Taking items", 14.0F, 128.0F, scheme.onSurfaceVariant, 0);
         String hint = pages > 1 ? this.page + 1 + " / " + pages : "ChestStealer";
         ui.text(Typeface.MICRO, hint, 242.0F, 128.0F, scheme.onSurfaceVariant, 2);
         WavyProgressIndicator.Style style = new WavyProgressIndicator.Style(16.0F, 0.65F, 22.0F, scheme.primary, scheme.surfaceContainerHighest);
         WavyProgressIndicator.drawLinear(ui, 14.0F, 138.0F, 228.0F, 5.0F, this.progress.value(), style);
      }
   }

   static void drawItem(UI ui, Scheme scheme, ItemStack stack, float x, float y, float scale, boolean count) {
      scale *= (float)Math.sqrt(ui.alpha());
      if (!(scale <= 0.02F)) {
         Minecraft mc = Minecraft.func_71410_x();
         RenderItem renderer = mc.func_175599_af();
         float oldZ = renderer.field_77023_b;
         HandState state = stack.func_77962_s() ? new HandState() : null;
         Shader.unbind();
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179098_w();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 771);
         GlStateManager.func_179141_d();
         GlStateManager.func_179092_a(516, 0.1F);
         GlStateManager.func_179126_j();
         GlStateManager.func_179132_a(true);
         GlStateManager.func_179143_c(515);
         GlStateManager.func_179128_n(5888);
         ui.push();

         try {
            ui.translate(x, y);
            ui.scale(scale, 0.0F, 0.0F);
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            RenderHelper.func_74520_c();
            renderer.field_77023_b = 100.0F;
            renderer.func_180450_b(stack, -8, -8);
         } finally {
            renderer.field_77023_b = oldZ;
            RenderHelper.func_74518_a();
            GlStateManager.func_179097_i();
            GlStateManager.func_179118_c();
            GlStateManager.func_179090_x();
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 771);
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            ui.pop();
            if (state != null) {
               state.close();
            }
         }

         if (count && stack.field_77994_a > 1) {
            ui.text(Typeface.MICRO, String.valueOf(stack.field_77994_a), x + 9.0F, y + 7.0F, scheme.onSurface, 2);
         }
      }
   }
}
