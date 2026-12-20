package xyz.daikirai.gui.onyx.hud;

import java.nio.Buffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.NametagsModule;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

public final class Nametags {
   private static final float PAD = 5.0F;
   private static final float GAP = 4.0F;
   private static final float PLATE_H = 18.0F;
   private static final float RADIUS = 9.0F;
   private static final float TILE = 20.0F;
   private static final float TILE_GAP = 2.0F;
   private static final float HEAD_GAP = 6.0F;
   private static final float MAX_NAME = 120.0F;
   private static final int HEALTHY = -10497185;
   private static final int WARN = -1522361;
   private static final int BAD = -2073765;
   private static final FloatBuffer MODELVIEW = BufferUtils.createFloatBuffer(16);
   private static final FloatBuffer PROJECTION = BufferUtils.createFloatBuffer(16);
   private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);
   private static final FloatBuffer SCREEN = BufferUtils.createFloatBuffer(3);
   private static final double[] CAMERA = new double[3];
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private long lastFrame;
   private int drawn;
   private int frames;

   public void render(NametagsModule module, float partialTicks) {
      if (module != null) {
         float delta = this.tick();
         this.drawn = 0;
         this.frames++;
         Minecraft mc = Minecraft.func_71410_x();
         boolean active = module.isEnabled() && mc.field_71441_e != null && mc.field_71439_g != null;
         this.visible.to(active ? 1.0F : 0.0F, active ? 200.0F : 160.0F, active ? Ease.EMPHASIZED : Ease.DECELERATE);
         this.visible.update(delta);
         float fade = this.visible.value();
         if (!(fade <= 0.002F) && active) {
            Scheme scheme = Theme.scheme();
            ScaledResolution resolution = new ScaledResolution(mc);
            List<EntityPlayer> players = new ArrayList<>(mc.field_71441_e.field_73010_i);
            players.sort(Comparator.comparingDouble(p -> -mc.field_71439_g.func_70068_e(p)));
            this.ui.begin();

            try {
               GlStateManager.func_179094_E();
               mc.field_71460_t.func_78478_c();
               if (Theme.frost() && module.background() && module.frosted() && module.backgroundOpacity() > 0.0F && HudBlur.texture() <= 0 && fade > 0.01F) {
                  Blur.prepare();
               }

               this.ui.alphaPush(fade);
               if (beginCamera(partialTicks)) {
                  for (EntityPlayer player : players) {
                     if (shows(module, player)) {
                        float[] head = project(player, partialTicks, resolution);
                        if (head != null) {
                           float distance = mc.field_71439_g.func_70032_d(player);
                           float scale = module.scale() * (module.autoScale() ? autoScale(distance) : 1.0F);
                           this.drawPlate(module, scheme, player, head[0], head[1], scale);
                           this.drawn++;
                        }
                     }
                  }
               }

               this.ui.alphaPop();
            } finally {
               GlStateManager.func_179121_F();
               this.ui.end();
               restoreHudState();
            }
         }
      }
   }

   private static boolean shows(NametagsModule module, EntityPlayer player) {
      Minecraft mc = Minecraft.func_71410_x();
      if (player == null) {
         return false;
      }

      if (player != mc.field_71439_g || module.renderSelf() && mc.field_71474_y.field_74320_O != 0) {
         if (player.field_70128_L || player.field_70725_aQ != 0 || player.func_175149_v() || player.func_70608_bn()) {
            return false;
         } else {
            return mc.field_71439_g.func_70068_e(player) > module.distance() * module.distance() ? false : RenderDispatcher.visible(player, module.showInvis());
         }
      } else {
         return false;
      }
   }

   private static float autoScale(float distance) {
      return Material.clamp(7.0F / Math.max(2.0F, distance), 0.55F, 1.1F);
   }

   private void drawPlate(NametagsModule module, Scheme scheme, EntityPlayer player, float headX, float headY, float scale) {
      List<Nametags.Piece> pieces = this.pieces(module, scheme, player);
      float textWidth = 0.0F;

      for (int i = 0; i < pieces.size(); i++) {
         textWidth += pieces.get(i).width();
         if (i > 0) {
            textWidth += 4.0F;
         }
      }

      float plateWidth = textWidth + 10.0F;
      float opacity = Material.clamp(module.backgroundOpacity() / 100.0F, 0.0F, 1.0F);
      boolean background = module.background() && opacity > 0.0F;
      int backgroundTint = Material.withAlpha(module.backgroundColor().color(), 1.0F);
      int backgroundFill = Material.withAlpha(module.backgroundColor().color(), opacity);
      List<ItemStack> equipment = module.showItems() ? equipment(player) : new ArrayList<>();
      float strip = equipment.isEmpty() ? 0.0F : equipment.size() * 20.0F + (equipment.size() - 1) * 2.0F;
      float tileTop = -40.0F;
      this.ui.push();
      this.ui.translate(headX, headY - 6.0F);
      this.ui.scale(scale, 0.0F, 0.0F);
      float left = -plateWidth / 2.0F;
      if (background) {
         boolean frosted = module.frosted() && (Theme.frost() || HudBlur.texture() > 0);
         if (!frosted || !this.ui.hudDispersion(left, -18.0F, plateWidth, 18.0F, 9.0F, backgroundFill)) {
            if (frosted) {
               this.ui.hudFrost(left, -18.0F, plateWidth, 18.0F, 9.0F, backgroundTint, 0.0F);
            }

            this.ui.rounded(left, -18.0F, plateWidth, 18.0F, 9.0F, backgroundFill);
         }

         for (int i = 0; i < equipment.size(); i++) {
            float tileX = -strip / 2.0F + i * 22.0F;
            if (!frosted || !this.ui.softHudBackdrop(tileX, tileTop, 20.0F, 20.0F, 5.0F, backgroundFill)) {
               this.ui.rounded(tileX, tileTop, 20.0F, 20.0F, 5.0F, backgroundFill);
            }
         }
      }

      float cursor = -textWidth / 2.0F;

      for (int i = 0; i < pieces.size(); i++) {
         Nametags.Piece piece = pieces.get(i);
         this.ui.text(piece.style, piece.text, cursor, -9.0F, piece.color, 0);
         cursor += piece.width() + 4.0F;
      }

      if (!equipment.isEmpty()) {
         float tileCursor = -strip / 2.0F;

         for (ItemStack stack : equipment) {
            GlStateManager.func_179098_w();
            RenderUtils.drawItem(stack, tileCursor + 2.0F, tileTop + 2.0F);
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 771);
            GlStateManager.func_179098_w();
            tileCursor += 22.0F;
         }
      }

      if (background && module.outline()) {
         this.ui.outline(-plateWidth / 2.0F, -18.0F, plateWidth, 18.0F, 9.0F, 1.0F, Material.withAlpha(module.backgroundColor().color(), opacity * 0.6F));
      }

      this.ui.pop();
   }

   private List<Nametags.Piece> pieces(NametagsModule module, Scheme scheme, EntityPlayer player) {
      Minecraft mc = Minecraft.func_71410_x();
      List<Nametags.Piece> pieces = new ArrayList<>(5);
      int textColor = Material.withAlpha(module.textColor().color(), 1.0F);
      if (module.showRank()) {
         String rank = rank(player);
         if (!rank.isEmpty()) {
            pieces.add(new Nametags.Piece(Typeface.CAPTION, rank, Material.withAlpha(textColor, 0.85F)));
         }
      }

      String name = player.func_70005_c_() == null ? "" : player.func_70005_c_();
      pieces.add(new Nametags.Piece(Typeface.BODY_MEDIUM, this.ui.truncate(Typeface.BODY_MEDIUM, name, 120.0F), textColor));
      if (module.showHealth()) {
         float shown = player.func_110143_aJ() + player.func_110139_bj();
         float max = Math.max(1.0F, player.func_110138_aP());
         float fraction = Material.clamp(player.func_110143_aJ() / max, 0.0F, 1.0F);
         pieces.add(new Nametags.Piece(Typeface.CAPTION, Math.round(shown) + "hp", mix(scheme.error, -10497185, fraction)));
      }

      if (module.showPing()) {
         int ping = ping(player);
         if (ping > 0) {
            pieces.add(new Nametags.Piece(Typeface.CAPTION, ping + "ms", ping < 120 ? -10497185 : (ping < 250 ? -1522361 : -2073765)));
         }
      }

      if (module.showDistance() && player != mc.field_71439_g) {
         pieces.add(new Nametags.Piece(Typeface.CAPTION, Math.round(mc.field_71439_g.func_70032_d(player)) + "m", Material.withAlpha(textColor, 0.65F)));
      }

      return pieces;
   }

   private static String rank(EntityPlayer player) {
      Team team = player.func_96124_cp();
      if (team instanceof ScorePlayerTeam) {
         String prefix = Chat.strip(((ScorePlayerTeam)team).func_96668_e()).trim();
         if (!prefix.isEmpty()) {
            return prefix;
         }
      }

      return "";
   }

   private static int ping(EntityPlayer player) {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.func_147114_u() == null) {
         return 0;
      }

      NetworkPlayerInfo info = mc.func_147114_u().func_175102_a(player.func_110124_au());
      return info == null ? 0 : Math.max(0, info.func_178853_c());
   }

   private static List<ItemStack> equipment(EntityPlayer player) {
      List<ItemStack> items = new ArrayList<>(5);

      for (int slot : new int[]{4, 3, 2, 1}) {
         ItemStack stack = player.func_71124_b(slot);
         if (stack != null) {
            items.add(stack);
         }
      }

      ItemStack held = player.func_70694_bm();
      if (held != null) {
         items.add(held);
      }

      return items;
   }

   private static boolean beginCamera(float partialTicks) {
      if (!Render3D.setupCamera(partialTicks)) {
         return false;
      }

      ((Buffer)MODELVIEW).clear();
      ((Buffer)PROJECTION).clear();
      ((Buffer)VIEWPORT).clear();
      GL11.glGetFloat(2982, MODELVIEW);
      GL11.glGetFloat(2983, PROJECTION);
      GL11.glGetInteger(2978, VIEWPORT);
      ((Buffer)MODELVIEW).rewind();
      ((Buffer)PROJECTION).rewind();
      ((Buffer)VIEWPORT).rewind();
      RenderManager manager = Minecraft.func_71410_x().func_175598_ae();
      CAMERA[0] = manager.field_78730_l;
      CAMERA[1] = manager.field_78731_m;
      CAMERA[2] = manager.field_78728_n;
      Render3D.setupOverlay();
      return true;
   }

   private static float[] project(EntityLivingBase target, float partialTicks, ScaledResolution resolution) {
      AxisAlignedBB box = target.func_174813_aQ();
      double px = target.field_70142_S + (target.field_70165_t - target.field_70142_S) * partialTicks;
      double py = target.field_70137_T + (target.field_70163_u - target.field_70137_T) * partialTicks;
      double pz = target.field_70136_U + (target.field_70161_v - target.field_70136_U) * partialTicks;
      double minX = px + (box.field_72340_a - target.field_70165_t);
      double maxX = px + (box.field_72336_d - target.field_70165_t);
      double minY = py + (box.field_72338_b - target.field_70163_u);
      double maxY = py + (box.field_72337_e - target.field_70163_u);
      double minZ = pz + (box.field_72339_c - target.field_70161_v);
      double maxZ = pz + (box.field_72334_f - target.field_70161_v);
      if (eyeDepth((minX + maxX) / 2.0, (minY + maxY) / 2.0, (minZ + maxZ) / 2.0) > -0.05) {
         return null;
      }

      float factor = resolution.func_78325_e();
      float left = Float.MAX_VALUE;
      float right = -Float.MAX_VALUE;
      float top = Float.MAX_VALUE;
      float bottom = -Float.MAX_VALUE;
      boolean any = false;

      for (int corner = 0; corner < 8; corner++) {
         double x = (corner & 1) == 0 ? minX : maxX;
         double y = (corner & 2) == 0 ? minY : maxY;
         double z = (corner & 4) == 0 ? minZ : maxZ;
         ((Buffer)SCREEN).clear();
         if (GLU.gluProject((float)(x - CAMERA[0]), (float)(y - CAMERA[1]), (float)(z - CAMERA[2]), MODELVIEW, PROJECTION, VIEWPORT, SCREEN)) {
            float depth = SCREEN.get(2);
            if (!(depth < 0.0F) && !(depth > 1.0F)) {
               any = true;
               float sx = SCREEN.get(0) / factor;
               float sy = (VIEWPORT.get(3) - SCREEN.get(1)) / factor;
               left = Math.min(left, sx);
               right = Math.max(right, sx);
               top = Math.min(top, sy);
               bottom = Math.max(bottom, sy);
            }
         }
      }

      if (!any) {
         return null;
      } else {
         return !(right < -40.0F) && !(left > resolution.func_78326_a() + 40.0F) && !(bottom < -40.0F) && !(top > resolution.func_78328_b() + 60.0F)
            ? new float[]{(left + right) / 2.0F, top}
            : null;
      }
   }

   private static double eyeDepth(double x, double y, double z) {
      double rx = x - CAMERA[0];
      double ry = y - CAMERA[1];
      double rz = z - CAMERA[2];
      return MODELVIEW.get(2) * rx + MODELVIEW.get(6) * ry + MODELVIEW.get(10) * rz + MODELVIEW.get(14);
   }

   private float tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      return delta;
   }

   public void reset() {
      this.visible.set(0.0F);
      this.lastFrame = 0L;
      this.drawn = 0;
   }

   public int drawn() {
      return this.drawn;
   }

   public int frames() {
      return this.frames;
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
      RenderHelper.func_74518_a();
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static final class Piece {
      private final Typeface.Style style;
      private final String text;
      private final int color;

      private Piece(Typeface.Style style, String text, int color) {
         this.style = style;
         this.text = text;
         this.color = color;
      }

      private float width() {
         return this.style.width(this.text);
      }
   }
}
