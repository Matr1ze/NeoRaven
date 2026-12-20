package xyz.daikirai.module.render;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityWitherSkull;
import net.minecraft.init.Items;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WorldRenderState;

public final class FireballPredictModule extends VisualModule {
   private static final double DEFAULT_WARN_RANGE = 2.5;
   private static final long WARN_INTERVAL_MS = 500L;
   private final ButtonSetting fireballs = this.toggle("Fireballs", true);
   private final ButtonSetting heldCharge = this.toggle("Held fire charge", true);
   private final ButtonSetting trajectory = this.toggle("Trajectory", true);
   private final ButtonSetting eta = this.toggle("ETA", true);
   private final ButtonSetting warning = this.toggle("Chat warning", false);
   private final SliderSetting warnRange = this.slider("Warn range", 2.5, 1.0, 6.0, 0.5, " m");
   private final ColorSetting color = this.color("Color", 16777215);
   private final SliderSetting blastRadius = this.slider("Blast radius", 2.0, 0.0, 3.0, 1.0, " b");
   private final SliderSetting fillOpacity = this.slider("Fill opacity", 22.0, 1.0, 80.0, 1.0, "%");
   private final SliderSetting outlineOpacity = this.slider("Outline opacity", 90.0, 5.0, 100.0, 5.0, "%");
   private final SliderSetting lineWidth = this.slider("Line width", 1.5, 0.5, 5.0, 0.5, " px");
   private final SliderSetting padding = this.slider("Padding", 0.6, 0.0, 5.0, 0.1, "%");
   private final ButtonSetting throughWalls = this.toggle("Through walls", true);
   private final Anim alpha = new Anim(0.0F);
   private BlockPos hit;
   private EntityFireball tracked;
   private Vec3 origin;
   private double travelSeconds = -1.0;
   private int ticks;
   private long lastFrame;
   private long lastWarn;

   public FireballPredictModule(int key) {
      super("Fireball Predict", key);
   }

   @Override
   public void onEnable() {
      this.reset();
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   private void reset() {
      this.hit = null;
      this.tracked = null;
      this.origin = null;
      this.travelSeconds = -1.0;
      this.ticks = 0;
      this.lastFrame = 0L;
      this.alpha.set(0.0F);
   }

   @Override
   public void onUpdate() {
      if (++this.ticks % 2 == 0) {
         Minecraft mc = Minecraft.func_71410_x();
         World world = mc.field_71441_e;
         if (world != null && mc.field_71439_g != null) {
            BlockPos best = null;
            EntityFireball bestFireball = null;
            double bestDistance = Double.MAX_VALUE;
            double seconds = -1.0;
            Vec3 playerPos = new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v);
            if (this.fireballs.isToggled()) {
               for (Entity entity : world.field_72996_f) {
                  if (entity instanceof EntityFireball && !(entity instanceof EntityWitherSkull)) {
                     EntityFireball fireball = (EntityFireball)entity;
                     double speedSq = fireball.field_70159_w * fireball.field_70159_w
                        + fireball.field_70181_x * fireball.field_70181_x
                        + fireball.field_70179_y * fireball.field_70179_y;
                     if (!(speedSq < 1.0E-4)) {
                        Vec3 start = new Vec3(fireball.field_70165_t, fireball.field_70163_u, fireball.field_70161_v);
                        Vec3 dir = new Vec3(fireball.field_70159_w, fireball.field_70181_x, fireball.field_70179_y).func_72432_b();
                        MovingObjectPosition trace = world.func_72933_a(
                           start, start.func_72441_c(dir.field_72450_a * 500.0, dir.field_72448_b * 500.0, dir.field_72449_c * 500.0)
                        );
                        if (trace != null && trace.field_72313_a == MovingObjectType.BLOCK) {
                           BlockPos pos = trace.func_178782_a();
                           Vec3 center = new Vec3(pos.func_177958_n() + 0.5, pos.func_177956_o() + 0.5, pos.func_177952_p() + 0.5);
                           double distance = playerPos.func_72436_e(center);
                           if (!(distance >= bestDistance)) {
                              bestDistance = distance;
                              best = pos;
                              bestFireball = fireball;
                              seconds = start.func_72438_d(center) / (Math.sqrt(speedSq) * 20.0);
                           }
                        }
                     }
                  }
               }
            }

            if (best == null && this.heldCharge.isToggled()) {
               for (EntityPlayer player : world.field_73010_i) {
                  if (player.func_70694_bm() != null && player.func_70694_bm().func_77973_b() == Items.field_151059_bz) {
                     Vec3 eye = player.func_174824_e(1.0F);
                     Vec3 look = player.func_70676_i(1.0F);
                     MovingObjectPosition trace = world.func_72933_a(
                        eye, eye.func_72441_c(look.field_72450_a * 500.0, look.field_72448_b * 500.0, look.field_72449_c * 500.0)
                     );
                     if (trace != null && trace.field_72313_a == MovingObjectType.BLOCK) {
                        best = trace.func_178782_a();
                        break;
                     }
                  }
               }
            }

            if (bestFireball == null) {
               this.origin = null;
            } else if (bestFireball != this.tracked) {
               this.origin = new Vec3(bestFireball.field_70165_t, bestFireball.field_70163_u, bestFireball.field_70161_v);
            }

            this.tracked = bestFireball;
            this.hit = best;
            this.travelSeconds = bestFireball == null ? -1.0 : seconds;
            if (this.warning.isToggled() && best != null && bestFireball != null) {
               this.warn(mc, best);
            }
         } else {
            this.hit = null;
            this.tracked = null;
            this.origin = null;
            this.travelSeconds = -1.0;
         }
      }
   }

   private void warn(Minecraft mc, BlockPos pos) {
      long now = System.currentTimeMillis();
      if (now - this.lastWarn >= 500L) {
         double range = this.warnRange.getInput();
         double dx = Math.abs(mc.field_71439_g.field_70165_t - (pos.func_177958_n() + 0.5));
         double dy = Math.abs(mc.field_71439_g.field_70163_u - (pos.func_177956_o() + 0.5));
         double dz = Math.abs(mc.field_71439_g.field_70161_v - (pos.func_177952_p() + 0.5));
         if (!(dx > range) && !(dy > range) && !(dz > range)) {
            this.lastWarn = now;
            mc.field_71439_g.func_145747_a(new ChatComponentText("§cFireball impact nearby!"));
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e != null && mc.field_71439_g != null && mc.func_175606_aa() != null) {
         long now = System.nanoTime();
         float delta = this.lastFrame == 0L ? 0.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
         this.lastFrame = now;
         boolean active = this.hit != null;
         this.alpha.to(active ? 1.0F : 0.0F, active ? 90.0F : 140.0F, active ? Ease.EMPHASIZED : Ease.LINEAR);
         this.alpha.update(delta);
         if (this.hit != null && !(this.alpha.value() <= 0.004F)) {
            BlockPos target = this.hit;
            Vec3 camera = WorldRenderState.camera(event.partialTicks);
            float fade = this.alpha.value();
            List<AxisAlignedBB> overlays = this.blastArea(mc, target, camera);

            try (WorldRenderState state = new WorldRenderState(this.throughWalls.isToggled())) {
               if (!overlays.isEmpty()) {
                  WorldRenderState.color(this.color.color(), fade * this.fillOpacity.getInput() / 100.0);
                  GL11.glBegin(7);

                  for (AxisAlignedBB box : overlays) {
                     quad(box.field_72340_a, box.field_72338_b, box.field_72339_c, box.field_72336_d, box.field_72337_e, box.field_72334_f);
                  }

                  GL11.glEnd();
                  WorldRenderState.color(this.color.color(), fade * this.outlineOpacity.getInput() / 100.0);
                  GL11.glLineWidth((float)this.lineWidth.getInput());
                  GL11.glBegin(1);

                  for (AxisAlignedBB box : overlays) {
                     edges(box.field_72340_a, box.field_72338_b, box.field_72339_c, box.field_72336_d, box.field_72337_e, box.field_72334_f);
                  }

                  GL11.glEnd();
               }

               if (this.trajectory.isToggled() && this.origin != null) {
                  WorldRenderState.color(16777215, fade * 0.75);
                  GL11.glLineWidth(2.5F);
                  GL11.glBegin(1);
                  GL11.glVertex3d(
                     this.origin.field_72450_a - camera.field_72450_a,
                     this.origin.field_72448_b - camera.field_72448_b,
                     this.origin.field_72449_c - camera.field_72449_c
                  );
                  GL11.glVertex3d(
                     target.func_177958_n() + 0.5 - camera.field_72450_a,
                     target.func_177956_o() + 0.5 - camera.field_72448_b,
                     target.func_177952_p() + 0.5 - camera.field_72449_c
                  );
                  GL11.glEnd();
               }
            }

            if (this.eta.isToggled() && this.travelSeconds >= 0.0) {
               this.drawEta(mc, event.partialTicks, target, camera, fade);
            }
         }
      }
   }

   private List<AxisAlignedBB> blastArea(Minecraft mc, BlockPos target, Vec3 camera) {
      List<AxisAlignedBB> boxes = new ArrayList<>();
      int radius = (int)Math.round(this.blastRadius.getInput());
      double pad = this.padding.getInput() / 100.0;

      for (int dx = -radius; dx <= radius; dx++) {
         for (int dy = -radius; dy <= radius; dy++) {
            for (int dz = -radius; dz <= radius; dz++) {
               BlockPos pos = target.func_177982_a(dx, dy, dz);
               if (!mc.field_71441_e.func_175623_d(pos)) {
                  IBlockState state = mc.field_71441_e.func_180495_p(pos);
                  Block block = state.func_177230_c();
                  if (block.func_149686_d() && !buried(mc, pos)) {
                     boxes.add(
                        new AxisAlignedBB(
                              pos.func_177958_n(),
                              pos.func_177956_o(),
                              pos.func_177952_p(),
                              pos.func_177958_n() + 1.0,
                              pos.func_177956_o() + 1.0,
                              pos.func_177952_p() + 1.0
                           )
                           .func_72314_b(pad, pad, pad)
                           .func_72317_d(-camera.field_72450_a, -camera.field_72448_b, -camera.field_72449_c)
                     );
                  }
               }
            }
         }
      }

      return boxes;
   }

   private static boolean buried(Minecraft mc, BlockPos pos) {
      for (EnumFacing facing : EnumFacing.values()) {
         BlockPos neighbour = pos.func_177972_a(facing);
         if (mc.field_71441_e.func_175623_d(neighbour)) {
            return false;
         }

         Block block = mc.field_71441_e.func_180495_p(neighbour).func_177230_c();
         if (!block.func_149662_c() && !block.func_149686_d()) {
            return false;
         }
      }

      return true;
   }

   private static void quad(double x0, double y0, double z0, double x1, double y1, double z1) {
      GL11.glVertex3d(x0, y0, z0);
      GL11.glVertex3d(x0, y0, z1);
      GL11.glVertex3d(x1, y0, z1);
      GL11.glVertex3d(x1, y0, z0);
      GL11.glVertex3d(x0, y1, z0);
      GL11.glVertex3d(x1, y1, z0);
      GL11.glVertex3d(x1, y1, z1);
      GL11.glVertex3d(x0, y1, z1);
      GL11.glVertex3d(x0, y0, z0);
      GL11.glVertex3d(x1, y0, z0);
      GL11.glVertex3d(x1, y1, z0);
      GL11.glVertex3d(x0, y1, z0);
      GL11.glVertex3d(x0, y0, z1);
      GL11.glVertex3d(x0, y1, z1);
      GL11.glVertex3d(x1, y1, z1);
      GL11.glVertex3d(x1, y0, z1);
      GL11.glVertex3d(x0, y0, z0);
      GL11.glVertex3d(x0, y1, z0);
      GL11.glVertex3d(x0, y1, z1);
      GL11.glVertex3d(x0, y0, z1);
      GL11.glVertex3d(x1, y0, z0);
      GL11.glVertex3d(x1, y0, z1);
      GL11.glVertex3d(x1, y1, z1);
      GL11.glVertex3d(x1, y1, z0);
   }

   private static void edges(double x0, double y0, double z0, double x1, double y1, double z1) {
      line(x0, y0, z0, x1, y0, z0);
      line(x1, y0, z0, x1, y0, z1);
      line(x1, y0, z1, x0, y0, z1);
      line(x0, y0, z1, x0, y0, z0);
      line(x0, y1, z0, x1, y1, z0);
      line(x1, y1, z0, x1, y1, z1);
      line(x1, y1, z1, x0, y1, z1);
      line(x0, y1, z1, x0, y1, z0);
      line(x0, y0, z0, x0, y1, z0);
      line(x1, y0, z0, x1, y1, z0);
      line(x1, y0, z1, x1, y1, z1);
      line(x0, y0, z1, x0, y1, z1);
   }

   private static void line(double x0, double y0, double z0, double x1, double y1, double z1) {
      GL11.glVertex3d(x0, y0, z0);
      GL11.glVertex3d(x1, y1, z1);
   }

   private void drawEta(Minecraft mc, float partialTicks, BlockPos target, Vec3 camera, float fade) {
      ScaledResolution resolution = new ScaledResolution(mc);
      int factor = resolution.func_78325_e();
      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();

      float screenX;
      float screenY;
      try {
         GlStateManager.func_179137_b(-camera.field_72450_a, -camera.field_72448_b, -camera.field_72449_c);
         FloatBuffer modelview = BufferUtils.createFloatBuffer(16);
         FloatBuffer projection = BufferUtils.createFloatBuffer(16);
         IntBuffer viewport = BufferUtils.createIntBuffer(16);
         FloatBuffer screen = BufferUtils.createFloatBuffer(3);
         GL11.glGetFloat(2982, modelview);
         GL11.glGetFloat(2983, projection);
         GL11.glGetInteger(2978, viewport);
         if (!GLU.gluProject(
            (float)(target.func_177958_n() + 0.5),
            (float)(target.func_177956_o() + 1.4),
            (float)(target.func_177952_p() + 0.5),
            modelview,
            projection,
            viewport,
            screen
         )) {
            return;
         }

         if (screen.get(2) < 0.0F || screen.get(2) > 1.0F) {
            return;
         }

         screenX = screen.get(0) / factor;
         screenY = (viewport.get(3) - screen.get(1)) / factor - 6.0F;
      } finally {
         GL11.glMatrixMode(5889);
         GL11.glPopMatrix();
         GL11.glMatrixMode(5888);
         GL11.glPopMatrix();
      }

      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glOrtho(0.0, resolution.func_78326_a(), resolution.func_78328_b(), 0.0, -1.0, 1.0);
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();

      try {
         GlStateManager.func_179140_f();
         GlStateManager.func_179097_i();
         GlStateManager.func_179106_n();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         GlStateManager.func_179098_w();
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         String text = String.format(Locale.ROOT, "%.1fs", this.travelSeconds);
         Typeface.Style style = Typeface.CAPTION;
         float width = style.width(text);
         int alphaByte = Math.round(Math.max(0.0F, Math.min(1.0F, fade)) * 255.0F) << 24;
         int shadow = alphaByte;
         int ink = this.color.color() & 16777215 | alphaByte;
         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b(screenX, screenY, 0.0F);
         GlStateManager.func_179152_a(1.35F, 1.35F, 1.0F);

         for (int ox = -1; ox <= 1; ox += 2) {
            for (int oy = -1; oy <= 1; oy += 2) {
               GlStateManager.func_179094_E();
               GlStateManager.func_179109_b(-width / 2.0F + ox, oy, 0.0F);
               style.draw(text, shadow);
               GlStateManager.func_179121_F();
            }
         }

         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b(-width / 2.0F, 0.0F, 0.0F);
         style.draw(text, ink);
         GlStateManager.func_179121_F();
         GlStateManager.func_179121_F();
      } finally {
         GL11.glMatrixMode(5889);
         GL11.glPopMatrix();
         GL11.glMatrixMode(5888);
         GL11.glPopMatrix();
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      }
   }
}
