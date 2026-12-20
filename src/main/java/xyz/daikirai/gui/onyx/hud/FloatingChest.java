package xyz.daikirai.gui.onyx.hud;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.player.ChestStealerModule;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.RainGlassModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class FloatingChest {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final float WIDTH = 240.0F;
   private static final float STEP = 24.0F;
   private static final float CELL = 21.0F;
   private static BlockPos pending;
   private static long pendingAt;
   private final FloatBuffer model = BufferUtils.createFloatBuffer(16);
   private final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
   private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
   private final FloatBuffer point = BufferUtils.createFloatBuffer(4);
   private Vec3 lid;
   private UI ui;
   private ChestStealerModule.LootSession shown;
   private long started;
   private float anchorX;
   private float anchorY;

   private static ChestStealerModule.LootSession session() {
      return mc.field_71462_r instanceof GuiChest
            && CustomGuiModule.floatingChestEnabled()
            && mc.field_71441_e != null
            && mc.field_71439_g != null
            && !mc.field_71474_y.field_74319_N
            && !mc.field_71474_y.field_74330_P
            && ChestStealerModule.instance != null
            && ((GuiChest)mc.field_71462_r).field_147002_h == mc.field_71439_g.field_71070_bA
            && !WatermarkModule.replacesChestScreen()
         ? ChestStealerModule.instance.visualSession()
         : null;
   }

   public static boolean replacesScreen() {
      return session() != null;
   }

   public static void interacted(BlockPos pos) {
      if (pos != null
         && pos.func_177956_o() >= 0
         && CustomGuiModule.floatingChestEnabled()
         && ChestStealerModule.instance != null
         && ChestStealerModule.instance.isEnabled()) {
         World world = mc.field_71441_e;
         if (world != null) {
            if (!mc.func_152345_ab()) {
               BlockPos copy = new BlockPos(pos);
               mc.func_152344_a(() -> {
                  if (mc.field_71441_e == world) {
                     interacted(copy);
                  }
               });
            } else {
               Block block = world.func_180495_p(pos).func_177230_c();
               pending = !(block instanceof BlockChest) && !(block instanceof BlockEnderChest) ? null : new BlockPos(pos);
               pendingAt = System.nanoTime();
            }
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void open(GuiOpenEvent event) {
      BlockPos pos = pending;
      pending = null;
      this.shown = null;
      this.lid = null;
      this.anchorX = 0.5F;
      this.anchorY = 0.58F;
      if (event.gui instanceof GuiChest && mc.field_71441_e != null && CustomGuiModule.floatingChestEnabled()) {
         if (pos == null || System.nanoTime() - pendingAt > 3000000000L) {
            MovingObjectPosition hit = mc.field_71476_x;
            if (hit == null || hit.field_72313_a != MovingObjectType.BLOCK) {
               return;
            }

            pos = hit.func_178782_a();
         }

         Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
         if (block instanceof BlockChest || block instanceof BlockEnderChest) {
            this.lid = new Vec3(pos.func_177958_n() + 0.5, pos.func_177956_o() + 0.91, pos.func_177952_p() + 0.5);
            GuiChest chest = (GuiChest)event.gui;
            if (block instanceof BlockChest
               && chest.field_147002_h instanceof ContainerChest
               && ((ContainerChest)chest.field_147002_h).func_85151_d().func_70302_i_() == 54) {
               for (EnumFacing side : EnumFacing.field_176754_o) {
                  if (mc.field_71441_e.func_180495_p(pos.func_177972_a(side)).func_177230_c() == block) {
                     this.lid = this.lid.func_72441_c(0.5 * side.func_82601_c(), 0.0, 0.5 * side.func_82599_e());
                     break;
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public void project(RenderWorldLastEvent event) {
      if (this.lid != null && replacesScreen()) {
         RenderManager rm = mc.func_175598_ae();
         GL11.glGetFloat(2982, this.model);
         GL11.glGetFloat(2983, this.projection);
         GL11.glGetInteger(2978, this.viewport);
         if (Project.gluProject(
               (float)(this.lid.field_72450_a - rm.field_78730_l),
               (float)(this.lid.field_72448_b - rm.field_78731_m),
               (float)(this.lid.field_72449_c - rm.field_78728_n),
               this.model,
               this.projection,
               this.viewport,
               this.point
            )
            && this.point.get(2) >= 0.0F
            && this.point.get(2) < 1.0F) {
            this.anchorX = Material.clamp(this.point.get(0) / mc.field_71443_c, 0.0F, 1.0F);
            this.anchorY = Material.clamp(1.0F - this.point.get(1) / mc.field_71440_d, 0.0F, 1.0F);
         }
      }
   }

   @SubscribeEvent
   public void mouse(Pre event) {
      if (event.gui == mc.field_71462_r && replacesScreen()) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public void keyboard(net.minecraftforge.client.event.GuiScreenEvent.KeyboardInputEvent.Pre event) {
      if (event.gui == mc.field_71462_r && replacesScreen()) {
         int key = Keyboard.getEventKey();
         if (key != 1 && key != mc.field_71474_y.field_151445_Q.func_151463_i()) {
            event.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public void draw(net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Pre event) {
      if (event.gui == mc.field_71462_r && event.gui instanceof GuiChest) {
         ChestStealerModule.LootSession current = session();
         if (current == null) {
            this.shown = null;
         } else {
            long now = System.nanoTime();
            if (this.shown != current) {
               this.shown = current;
               this.started = now;
            }

            ClickGuiModule.sync();
            if (Theme.frost() && (HudBlur.texture() <= 0 || RainGlassModule.active() != null)) {
               Blur.prepare();
            }

            if (this.ui == null) {
               this.ui = new UI();
            }

            this.ui.begin();
            this.ui.push();

            try {
               this.card(event.gui, current, (float)(now - this.started) / 1000000.0F);
            } finally {
               this.ui.pop();
               this.ui.end();
            }

            event.setCanceled(true);
         }
      }
   }

   private void card(GuiScreen screen, ChestStealerModule.LootSession loot, float elapsed) {
      IInventory inventory = loot.container.func_85151_d();
      int size = inventory.func_70302_i_();
      float height = 46.0F + 24.0F * ((size + 8) / 9);
      float scale = Math.min(0.87F, Math.min((screen.field_146294_l - 20.0F) / 240.0F, (screen.field_146295_m - 24.0F) / height));
      float t = Material.clamp((elapsed + 12.0F) / 260.0F, 0.0F, 1.0F);
      float tail = 1.0F - t;
      float rise = 1.0F - tail * tail * tail;
      float pop = 1.0F + tail * tail * (1.4F - 2.4F * tail);
      float x = this.anchorX * screen.field_146294_l;
      float y = this.anchorY * screen.field_146295_m;
      float zoom = Math.min(scale * (0.12F + 0.88F * pop), Math.min((screen.field_146294_l - 18.0F) / 240.0F, (screen.field_146295_m - 20.0F) / height));
      float half = 240.0F * zoom * 0.5F;
      float cx = Material.clamp(x, half + 9.0F, screen.field_146294_l - half - 9.0F);
      float bottom = Material.clamp(y - 10.0F * rise, height * zoom + 10.0F, screen.field_146295_m - 10.0F);
      this.ui.translate(cx, bottom);
      this.ui.scale(zoom, 0.0F, 0.0F);
      this.ui.translate(-120.0F, -height);
      this.ui.alphaPush(Math.min(1.0F, t * 3.0F));
      Scheme s = Theme.scheme();
      boolean rain = Theme.frost() && RainGlassModule.active() != null;
      if (rain || !HudBlur.layered()) {
         this.ui.softShadow(0.0F, 0.0F, 240.0F, height, 14.0F, 8.0F, 1426063360);
      }

      if (!rain || !this.ui.rainLayer(0.0F, 0.0F, 240.0F, height, 14.0F, s.surfaceContainerHigh, 0.68F)) {
         this.ui.hudBackground(0.0F, 0.0F, 240.0F, height, 14.0F, s.surfaceContainerHigh, true, 0.68F);
      }

      this.ui.icon("\ue8b1", 20.0F, 17.0F, 15.0F, s.primary);
      String name = Text.strip(inventory.func_145748_c_().func_150260_c());
      this.ui.text(Typeface.LABEL, this.ui.truncate(Typeface.LABEL, name, 130.0F), 34.0F, 17.0F, s.onSurface, 0);
      String count = loot.transfers.size() + " / " + loot.total;
      float badge = Typeface.CAPTION.width(count) + 16.0F;
      this.ui.rounded(228.0F - badge, 8.0F, badge, 18.0F, 9.0F, Material.withAlpha(s.primary, 0.16F));
      this.ui.text(Typeface.CAPTION, count, 228.0F - badge / 2.0F, 17.0F, s.primary, 1);
      long now = System.currentTimeMillis();

      for (int slot = 0; slot < size; slot++) {
         float left = 13.5F + slot % 9 * 24.0F;
         float top = 33.0F + slot / 9 * 24.0F;
         boolean next = loot.processed < loot.total && slot == loot.nextSlot;
         int fill = next ? Material.withAlpha(s.primary, 0.27F) : Material.withAlpha(s.onSurface, 0.1F);
         this.ui.rounded(left, top, 21.0F, 21.0F, 5.0F, fill);
         if (next) {
            this.ui.outline(left, top, 21.0F, 21.0F, 5.0F, 1.0F, Material.withAlpha(s.primary, 0.85F));
         }

         ItemStack stack = inventory.func_70301_a(slot);
         if (stack != null) {
            ChestLoot.drawItem(this.ui, s, stack, left + 10.5F, top + 10.5F, 1.0F, true);
         }
      }

      for (int i = loot.transfers.size() - 1; i >= 0; i--) {
         ChestStealerModule.LootTransfer transfer = loot.transfers.get(i);
         float fade = 1.0F - (float)(now - transfer.time) / 220.0F;
         if (fade <= 0.0F) {
            break;
         }

         this.ui.rounded(13.5F + transfer.slot % 9 * 24.0F, 33.0F + transfer.slot / 9 * 24.0F, 21.0F, 21.0F, 5.0F, Material.withAlpha(s.primary, 0.4F * fade));
      }

      float track = 213.0F;
      this.ui.rounded(13.5F, height - 10.0F, track, 3.0F, 1.5F, Material.withAlpha(s.onSurface, 0.13F));
      if (loot.processed > 0) {
         this.ui.rounded(13.5F, height - 10.0F, track * loot.processed / loot.total, 3.0F, 1.5F, s.primary);
      }

      this.ui.alphaPop();
   }
}
