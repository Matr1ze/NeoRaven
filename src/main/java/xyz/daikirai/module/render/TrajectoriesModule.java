package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockFire;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Strings;

public class TrajectoriesModule extends Module {
   public static ButtonSetting autoScaleTarget;
   public static ButtonSetting disableUnchargedBow;
   public static ButtonSetting highlightOnEntity;
   public static ButtonSetting drawBlockOutline;
   public static ButtonSetting shortenLine;
   public static ButtonSetting bow;
   public static ButtonSetting egg;
   public static ButtonSetting enderPearl;
   public static ButtonSetting enderPearlThrown;
   public static ButtonSetting fireballEnemy;
   public static ButtonSetting fireballThrown;
   public static ButtonSetting snowball;
   private static int held;
   private final int reach = 75;
   private BlockPos hitBlock;
   private final List<Entity> thrown = new ArrayList<>();
   private final List<EntityLivingBase> aiming = new ArrayList<>();

   public TrajectoriesModule(int key) {
      super("Trajectories", Category.render, key);
   }

   @Override
   public void link() {
      autoScaleTarget = (ButtonSetting)ModuleManager.setting(this, "Auto-scale target");
      disableUnchargedBow = (ButtonSetting)ModuleManager.setting(this, "Disable uncharged bow");
      highlightOnEntity = (ButtonSetting)ModuleManager.setting(this, "Highlight on entity");
      drawBlockOutline = (ButtonSetting)ModuleManager.setting(this, "Draw block outline");
      shortenLine = (ButtonSetting)ModuleManager.setting(this, "Shorten line");
      bow = (ButtonSetting)ModuleManager.setting(this, "Bow");
      egg = (ButtonSetting)ModuleManager.setting(this, "Egg");
      enderPearl = (ButtonSetting)ModuleManager.setting(this, "Ender pearl");
      enderPearlThrown = (ButtonSetting)ModuleManager.setting(this, "Ender pearl (thrown)");
      fireballEnemy = (ButtonSetting)ModuleManager.setting(this, "Fireball (enemy)");
      fireballThrown = (ButtonSetting)ModuleManager.setting(this, "Fireball (thrown)");
      snowball = (ButtonSetting)ModuleManager.setting(this, "Snowball");
   }

   @Override
   public void onUpdate() {
      held = heldType();
      if (!this.thrown.isEmpty()) {
         this.thrown.removeIf(e -> e == null || mc.field_71441_e.func_73045_a(e.func_145782_y()) == null);
      }

      if (fireballEnemy.isToggled()) {
         this.aiming.clear();

         for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
            if (p != mc.field_71439_g && p.field_70725_aQ == 0) {
               ItemStack s = p.func_70694_bm();
               if (s != null && s.func_77973_b() == Items.field_151059_bz && !BotCheck.isBot(p, false)) {
                  this.aiming.add(p);
               }
            }
         }
      }
   }

   public static int heldType() {
      ItemStack s = mc.field_71439_g.func_70694_bm();
      if (s != null) {
         Item item = s.func_77973_b();
         if (item != Items.field_151031_f) {
            if (item == Items.field_151110_aK) {
               return !egg.isToggled() ? 0 : 1;
            }

            if (item == Items.field_151079_bi) {
               return !enderPearl.isToggled() ? 0 : 1;
            }

            if (item == Items.field_151126_ay) {
               return !snowball.isToggled() ? 0 : 1;
            }
         } else if (bow.isToggled()) {
            return disableUnchargedBow.isToggled() && !mc.field_71439_g.func_71039_bw() ? 0 : 2;
         }
      }

      return 0;
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.world.field_72995_K) {
         if (e.entity == mc.field_71439_g) {
            this.thrown.clear();
         } else if (Chat.inWorld()) {
            if (e.entity instanceof EntityEnderPearl) {
               if (enderPearlThrown.isToggled() && !this.thrown.contains(e.entity)) {
                  this.thrown.add(e.entity);
               }
            } else if (e.entity instanceof EntityLargeFireball && fireballThrown.isToggled() && !this.thrown.contains(e.entity)) {
               this.thrown.add(e.entity);
            }
         }
      }
   }

   private void timeLabel(BlockPos pos, double seconds, float pitch, float yaw, double cx, double cy, double cz) {
      String s = Strings.round(seconds, 1) + "s";
      double x = pos.func_177958_n() + 0.5 - cx;
      double y = pos.func_177956_o() + 0.5 - cy;
      double z = pos.func_177952_p() + 0.5 - cz;
      GlStateManager.func_179094_E();
      GlStateManager.func_179137_b(x, y, z);
      GlStateManager.func_179114_b(-yaw, 0.0F, 1.0F, 0.0F);
      GlStateManager.func_179114_b(pitch, 1.0F, 0.0F, 0.0F);
      double d = mc.field_71439_g.func_174818_b(pos);
      float sc = (float)Math.min(0.025 * (1.0 + d / 500.0), 0.1);
      GlStateManager.func_179152_a(-sc, -sc, sc);
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179112_b(770, 771);
      int w = mc.field_71466_p.func_78256_a(s);
      mc.field_71466_p.func_175065_a(s, -w / 2, -4.0F, -1, true);
      GlStateManager.func_179084_k();
      GlStateManager.func_179090_x();
      GlStateManager.func_179121_F();
   }

   private void pearlPath(Entity e, double cx, double cy, double cz, float pitch, float yaw) {
      double mx = e.field_70159_w;
      if (!Double.isNaN(mx)) {
         float r = 0.45F;
         float g = 0.15F;
         float b = 1.0F;
         GlStateManager.func_179131_c(r, g, b, 0.8F);
         GL11.glLineWidth(2.0F);
         double my = e.field_70181_x;
         double mz = e.field_70179_y;
         Vec3 pos = new Vec3(e.field_70165_t, e.field_70163_u, e.field_70161_v);
         Vec3 hit = null;
         BlockPos block = null;
         GL11.glBegin(3);
         GL11.glVertex3d(pos.field_72450_a - cx, pos.field_72448_b - cy, pos.field_72449_c - cz);
         int ticks = 0;

         for (int i = 0; i < 100; i++) {
            ticks++;
            Vec3 next = new Vec3(pos.field_72450_a + mx, pos.field_72448_b + my, pos.field_72449_c + mz);
            MovingObjectPosition mop = mc.field_71441_e.func_147447_a(pos, next, false, true, false);
            if (mop != null && mop.field_72307_f != null) {
               hit = mop.field_72307_f;
               next = mop.field_72307_f;
               if (mop.func_178782_a() != null) {
                  block = mop.func_178782_a();
               }

               GL11.glVertex3d(next.field_72450_a - cx, next.field_72448_b - cy, next.field_72449_c - cz);
               break;
            }

            GL11.glVertex3d(next.field_72450_a - cx, next.field_72448_b - cy, next.field_72449_c - cz);
            pos = next;
            mx *= 0.99;
            my *= 0.99;
            mz *= 0.99;
            my -= 0.03;
            if (pos.field_72448_b < 0.0) {
               break;
            }
         }

         GL11.glEnd();
         if (hit != null) {
            GL11.glDisable(2929);
            GL11.glDepthMask(false);
            if (block != null) {
               this.outline(block, cx, cy, cz, r, g, b, true);
               this.timeLabel(block, ticks / 20.0, pitch, yaw, cx, cy, cz);
            }

            GL11.glEnable(2929);
            GL11.glDepthMask(true);
         }
      }
   }

   private void outline(BlockPos pos, double cx, double cy, double cz, float r, float g, float b, boolean fill) {
      AxisAlignedBB bb = new AxisAlignedBB(
         pos.func_177958_n() - cx,
         pos.func_177956_o() - cy,
         pos.func_177952_p() - cz,
         pos.func_177958_n() + 1 - cx,
         pos.func_177956_o() + 1 - cy,
         pos.func_177952_p() + 1 - cz
      );
      if (fill) {
         GlStateManager.func_179131_c(r, g, b, 0.5F);
         GL11.glLineWidth(2.0F);
         GL11.glBegin(7);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72338_b, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72338_b, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72337_e, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72337_e, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72338_b, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72337_e, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72337_e, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72338_b, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72338_b, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72338_b, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72338_b, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72338_b, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72337_e, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72337_e, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72337_e, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72337_e, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72338_b, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72337_e, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72337_e, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72340_a, bb.field_72338_b, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72338_b, bb.field_72339_c);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72338_b, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72337_e, bb.field_72334_f);
         GL11.glVertex3d(bb.field_72336_d, bb.field_72337_e, bb.field_72339_c);
         GL11.glEnd();
         GlStateManager.func_179131_c(r, g, b, 0.8F);
      }

      RenderGlobal.func_181561_a(bb);
   }

   private void aimLine(EntityLivingBase e, double cx, double cy, double cz, float pt) {
      double x = e.field_70142_S + (e.field_70165_t - e.field_70142_S) * pt;
      double y = e.field_70137_T + (e.field_70163_u - e.field_70137_T) * pt + e.func_70047_e();
      double z = e.field_70136_U + (e.field_70161_v - e.field_70136_U) * pt;
      float yaw = e.field_70126_B + (e.field_70177_z - e.field_70126_B) * pt;
      float pitch = e.field_70127_C + (e.field_70125_A - e.field_70127_C) * pt;
      double ry = Math.toRadians(yaw);
      double rp = Math.toRadians(pitch);
      double dx = -Math.sin(ry) * Math.cos(rp);
      double dy = -Math.sin(rp);
      double dz = Math.cos(ry) * Math.cos(rp);
      Vec3 from = new Vec3(x, y, z);
      Vec3 to = new Vec3(x + dx * 75.0, y + dy * 75.0, z + dz * 75.0);
      this.hitBlock = null;
      Vec3 end = this.trace(e, from, to);
      float r = 1.0F;
      float g = 0.45F;
      float b = 0.0F;
      GlStateManager.func_179131_c(r, g, b, 0.8F);
      GL11.glLineWidth(2.0F);
      GL11.glBegin(1);
      GL11.glVertex3d(from.field_72450_a - cx, from.field_72448_b - cy, from.field_72449_c - cz);
      GL11.glVertex3d(end.field_72450_a - cx, end.field_72448_b - cy, end.field_72449_c - cz);
      GL11.glEnd();
      if (this.hitBlock != null) {
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         this.outline(this.hitBlock, cx, cy, cz, r, g, b, false);
         GL11.glEnable(2929);
         GL11.glDepthMask(true);
      }
   }

   private Vec3 trace(Entity entity, Vec3 from, Vec3 to) {
      BlockPos start = new BlockPos(
         MathHelper.func_76128_c(from.field_72450_a), MathHelper.func_76128_c(from.field_72448_b), MathHelper.func_76128_c(from.field_72449_c)
      );
      Block block = mc.field_71441_e.func_180495_p(start).func_177230_c();
      if (!(block instanceof BlockAir) && !(block instanceof BlockLiquid) && !(block instanceof BlockFire)) {
         this.hitBlock = start;
         return from;
      }

      MovingObjectPosition mop = mc.field_71441_e.func_147447_a(from, to, false, true, false);
      Vec3 end;
      double best;
      if (mop != null && mop.field_72307_f != null) {
         end = mop.field_72307_f;
         this.hitBlock = mop.func_178782_a();
         best = from.func_72436_e(end);
      } else {
         end = to;
         best = from.func_72436_e(to);
      }

      double dx = to.field_72450_a - from.field_72450_a;
      double dy = to.field_72448_b - from.field_72448_b;
      double dz = to.field_72449_c - from.field_72449_c;
      double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (len != 0.0) {
         dx /= len;
         dy /= len;
         dz /= len;
      }

      AxisAlignedBB area = entity.func_174813_aQ()
         .func_72321_a(to.field_72450_a - from.field_72450_a, to.field_72448_b - from.field_72448_b, to.field_72449_c - from.field_72449_c)
         .func_72314_b(1.0, 1.0, 1.0);

      for (Entity other : mc.field_71441_e.func_72839_b(entity, area)) {
         if (other.func_70067_L()) {
            float border = Math.max(other.func_70111_Y(), 0.3F);
            AxisAlignedBB bb = other.func_174813_aQ().func_72314_b(border, border, border);
            if (bb.func_72318_a(from)) {
               if (best > 0.0) {
                  this.hitBlock = start;
                  end = from;
                  best = from.func_72436_e(end);
               }
            } else {
               MovingObjectPosition hit = bb.func_72327_a(from, to);
               double d;
               if (hit != null && hit.field_72307_f != null && (d = from.func_72436_e(hit.field_72307_f)) < best) {
                  double step = border + 0.001;
                  this.hitBlock = new BlockPos(
                     MathHelper.func_76128_c(hit.field_72307_f.field_72450_a + dx * step),
                     MathHelper.func_76128_c(hit.field_72307_f.field_72448_b + dy * step),
                     MathHelper.func_76128_c(hit.field_72307_f.field_72449_c + dz * step)
                  );
                  AxisAlignedBB cell = new AxisAlignedBB(
                     this.hitBlock.func_177958_n(),
                     this.hitBlock.func_177956_o(),
                     this.hitBlock.func_177952_p(),
                     this.hitBlock.func_177958_n() + 1,
                     this.hitBlock.func_177956_o() + 1,
                     this.hitBlock.func_177952_p() + 1
                  );
                  MovingObjectPosition cellHit = cell.func_72327_a(from, to);
                  end = cellHit != null && cellHit.field_72307_f != null ? cellHit.field_72307_f : hit.field_72307_f;
                  best = d;
               }
            }
         }
      }

      return end;
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == fireballEnemy && !b.isToggled()) {
         this.aiming.clear();
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         if (held != 0) {
            float yaw = (float)Math.toRadians(mc.field_71439_g.field_70177_z);
            float pitch = (float)Math.toRadians(mc.field_71439_g.field_70125_A);
            RenderManager rm = mc.func_175598_ae();
            double x = rm.field_78730_l - MathHelper.func_76134_b(yaw) * 0.16F;
            double y = rm.field_78731_m + mc.field_71439_g.func_70047_e() - 0.1;
            double z = rm.field_78728_n - MathHelper.func_76126_a(yaw) * 0.16F;
            boolean isBow = held == 2;
            float power = isBow ? 1.0F : 0.4F;
            float mx = -MathHelper.func_76126_a(yaw) * MathHelper.func_76134_b(pitch) * power;
            float my = -MathHelper.func_76126_a(pitch) * power;
            float mz = MathHelper.func_76134_b(yaw) * MathHelper.func_76134_b(pitch) * power;
            double len = Math.sqrt(mx * mx + my * my + mz * mz);
            mx = (float)(mx / len);
            my = (float)(my / len);
            mz = (float)(mz / len);
            if (isBow) {
               float use = 72000 - mc.field_71439_g.func_71052_bv() + e.partialTicks;
               float f = use / 20.0F;
               if ((f = (f * f + f * 2.0F) / 3.0F) > 1.0F) {
                  f = 1.0F;
               }

               float var65;
               mx *= var65 = f * 3.0F;
               my *= var65;
               mz *= var65;
            } else {
               mx = (float)(mx * 1.5);
               my = (float)(my * 1.5);
               mz = (float)(mz * 1.5);
            }

            GL11.glPushMatrix();
            GL11.glEnable(2848);
            GL11.glBlendFunc(770, 771);
            GL11.glEnable(3042);
            GL11.glDisable(3553);
            GL11.glDisable(2929);
            GL11.glEnable(32925);
            GL11.glDepthMask(false);
            double gravity = isBow ? 0.05 : 0.03;
            ArrayList<double[]> points = new ArrayList<>();
            MovingObjectPosition blockHit = null;
            Entity entityHit = null;
            EnumFacing entityFace = null;
            EnumFacing blockFace = null;

            for (int i = 0; i < 100; i++) {
               for (int n2 = 0; n2 < 2; n2++) {
                  points.add(new double[]{x - rm.field_78730_l, y - rm.field_78731_m, z - rm.field_78728_n});
                  Vec3 from = new Vec3(x, y, z);
                  Vec3 to = new Vec3(x + mx / 2.0F, y + my / 2.0F, z + mz / 2.0F);
                  double sx = mx / 2.0F;
                  double sy = my / 2.0F;
                  double sz = mz / 2.0F;
                  x = to.field_72450_a;
                  y = to.field_72448_b;
                  z = to.field_72449_c;
                  double drag = Math.pow(0.99, 0.5);
                  mx = (float)(mx * drag);
                  my = (float)(my * drag);
                  mz = (float)(mz * drag);
                  my = (float)(my - gravity / 2.0);
                  double h = 0.5;
                  AxisAlignedBB area = new AxisAlignedBB(x - h, y - h, z - h, x + h, y + h, z + h).func_72321_a(sx, sy, sz).func_72314_b(1.0, 1.0, 1.0);
                  List<Entity> list = mc.field_71441_e.func_72839_b(mc.func_175606_aa(), area);
                  double best = 0.0;

                  for (Entity other : list) {
                     if (other instanceof EntityLivingBase
                        && !(other instanceof EntityArmorStand)
                        && other.func_70067_L()
                        && ((EntityLivingBase)other).field_70725_aQ == 0
                        && (!(other instanceof EntityPlayer) || !BotCheck.isBot(other, false))) {
                        AxisAlignedBB bb = other.func_174813_aQ().func_72314_b(0.3F, 0.3F, 0.3F);
                        MovingObjectPosition hit = bb.func_72327_a(from, to);
                        if (hit != null) {
                           double d = from.func_72436_e(hit.field_72307_f);
                           if (entityHit == null || d < best) {
                              entityHit = other;
                              entityFace = hit.field_178784_b;
                              best = d;
                           }
                        }
                     }
                  }

                  blockHit = mc.field_71441_e.func_72933_a(from, to);
                  if (blockHit != null) {
                     blockFace = blockHit.field_178784_b;
                  }

                  if (entityHit != null || blockHit != null) {
                     break;
                  }
               }

               if (entityHit != null || blockHit != null) {
                  break;
               }
            }

            if (entityHit != null && blockHit != null) {
               if (mc.field_71439_g.func_70068_e(entityHit) >= mc.field_71439_g.func_174831_c(blockHit.func_178782_a())) {
                  entityHit = null;
                  entityFace = null;
               } else {
                  blockHit = null;
                  blockFace = null;
               }
            }

            EnumFacing face = entityFace == null ? blockFace : entityFace;
            if (entityHit != null && highlightOnEntity.isToggled()) {
               Render3D.color(-55770);
            } else if (face == EnumFacing.UP) {
               Render3D.color(-14221530);
            } else {
               GlStateManager.func_179124_c(1.0F, 1.0F, 1.0F);
            }

            GL11.glLineWidth(1.8F);
            GL11.glBegin(3);

            for (int i = 0; i < points.size(); i++) {
               if (i != 0 || !shortenLine.isToggled()) {
                  double[] p = points.get(i);
                  GL11.glVertex3d(p[0], p[1], p[2]);
               }
            }

            double ex = x - rm.field_78730_l;
            double ey = y - rm.field_78731_m;
            double ez = z - rm.field_78728_n;
            double dist = 0.0;
            if (entityHit != null) {
               dist = mc.field_71439_g.func_174818_b(entityHit.func_180425_c());
            } else if (blockHit != null) {
               dist = mc.field_71439_g.func_174818_b(blockHit.func_178782_a());
            }

            if (face != null) {
               double s = autoScaleTarget.isToggled() ? Math.min(0.1 * (1.0 + dist / 500.0), 0.5) : 0.1;
               switch (face) {
                  case WEST:
                  case EAST:
                     GL11.glVertex3d(ex, ey, ez);
                     GL11.glVertex3d(ex, ey - s, ez - s);
                     GL11.glVertex3d(ex, ey + s, ez + s);
                     GL11.glVertex3d(ex, ey, ez);
                     GL11.glVertex3d(ex, ey - s, ez + s);
                     GL11.glVertex3d(ex, ey + s, ez - s);
                     break;
                  case NORTH:
                  case SOUTH:
                     GL11.glVertex3d(ex, ey, ez);
                     GL11.glVertex3d(ex - s, ey - s, ez);
                     GL11.glVertex3d(ex + s, ey + s, ez);
                     GL11.glVertex3d(ex, ey, ez);
                     GL11.glVertex3d(ex + s, ey - s, ez);
                     GL11.glVertex3d(ex - s, ey + s, ez);
                     break;
                  case DOWN:
                  case UP:
                     GL11.glVertex3d(ex, ey, ez);
                     GL11.glVertex3d(ex - s, ey, ez - s);
                     GL11.glVertex3d(ex + s, ey, ez + s);
                     GL11.glVertex3d(ex, ey, ez);
                     GL11.glVertex3d(ex + s, ey, ez - s);
                     GL11.glVertex3d(ex - s, ey, ez + s);
               }
            }

            GlStateManager.func_179117_G();
            GL11.glEnd();
            GL11.glDisable(3042);
            GL11.glEnable(3553);
            GL11.glEnable(2929);
            GL11.glDisable(32925);
            GL11.glDepthMask(true);
            GL11.glDisable(2848);
            GL11.glPopMatrix();
            if (blockHit != null && face != null && drawBlockOutline.isToggled()) {
               int n3 = face == EnumFacing.UP ? -14221530 : -1;
               Render3D.face(blockHit.func_178782_a(), face, n3, true, false);
            }
         }

         if (!this.thrown.isEmpty() || !this.aiming.isEmpty()) {
            RenderManager rm = mc.func_175598_ae();
            double cx = rm.field_78730_l;
            double cy = rm.field_78731_m;
            double cz = rm.field_78728_n;
            GL11.glPushMatrix();
            GlStateManager.func_179090_x();
            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 771);
            GL11.glEnable(2848);

            for (EntityLivingBase en : this.aiming) {
               this.aimLine(en, cx, cy, cz, e.partialTicks);
            }

            for (Entity en : this.thrown) {
               if (en instanceof EntityEnderPearl) {
                  this.pearlPath(en, cx, cy, cz, rm.field_78732_j, rm.field_78735_i);
               } else if (en instanceof EntityLargeFireball) {
                  this.fireballPath(en, cx, cy, cz, rm.field_78732_j, rm.field_78735_i);
               }
            }

            GL11.glDisable(2848);
            GL11.glDisable(3042);
            GlStateManager.func_179098_w();
            GL11.glPopMatrix();
            RenderUtils.resetColor();
         }
      }
   }

   public void cross(Vec3 v, double nx, double ny, double nz, double cx, double cy, double cz) {
      double s = 0.1;
      double x = v.field_72450_a - cx;
      double y = v.field_72448_b - cy;
      double z = v.field_72449_c - cz;
      double ux = 0.0;
      double uy = 1.0;
      double uz = 0.0;
      if (Math.abs(ny) > 0.95) {
         ux = 1.0;
         uy = 0.0;
      }

      double ax = ny * uz - nz * uy;
      double ay = nz * ux - nx * uz;
      double az = nx * uy - ny * ux;
      double len = Math.sqrt(ax * ax + ay * ay + az * az);
      if (len != 0.0) {
         ax /= len;
         ay /= len;
         az /= len;
         double bx = ay * nz - az * ny;
         double by = az * nx - ax * nz;
         double bz = ax * ny - ay * nx;
         double p1x = (ax + bx) * s;
         double p1y = (ay + by) * s;
         double p1z = (az + bz) * s;
         double p2x = (ax - bx) * s;
         double p2y = (ay - by) * s;
         double p2z = (az - bz) * s;
         GL11.glLineWidth(2.0F);
         GL11.glBegin(1);
         GL11.glVertex3d(x - p1x, y - p1y, z - p1z);
         GL11.glVertex3d(x + p1x, y + p1y, z + p1z);
         GL11.glVertex3d(x - p2x, y - p2y, z - p2z);
         GL11.glVertex3d(x + p2x, y + p2y, z + p2z);
         GL11.glEnd();
      }
   }

   private void fireballPath(Entity e, double cx, double cy, double cz, float pitch, float yaw) {
      float r = 1.0F;
      float g = 0.1F;
      float b = 0.1F;
      GlStateManager.func_179131_c(r, g, b, 0.8F);
      double dx = e.field_70165_t - e.field_70142_S;
      double dy = e.field_70163_u - e.field_70137_T;
      double dz = e.field_70161_v - e.field_70136_U;
      if (dx == 0.0 && dy == 0.0 && dz == 0.0) {
         dx = e.field_70159_w;
         dy = e.field_70181_x;
         dz = e.field_70179_y;
      }

      double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (speed != 0.0 && !Double.isNaN(speed)) {
         dx /= speed;
         dy /= speed;
         dz /= speed;
         Vec3 from = new Vec3(e.field_70165_t, e.field_70163_u, e.field_70161_v);
         Vec3 to = new Vec3(e.field_70165_t + dx * 75.0, e.field_70163_u + dy * 75.0, e.field_70161_v + dz * 75.0);
         this.hitBlock = null;
         Vec3 end = this.trace(e, from, to);
         GL11.glLineWidth(3.0F);
         GL11.glBegin(1);
         GL11.glVertex3d(from.field_72450_a - cx, from.field_72448_b - cy, from.field_72449_c - cz);
         GL11.glVertex3d(end.field_72450_a - cx, end.field_72448_b - cy, end.field_72449_c - cz);
         GL11.glEnd();
         if (this.hitBlock != null) {
            GL11.glDisable(2929);
            GL11.glDepthMask(false);
            this.outline(this.hitBlock, cx, cy, cz, r, g, b, true);
            double seconds = from.func_72438_d(end) / speed / 20.0;
            this.timeLabel(this.hitBlock, seconds, pitch, yaw, cx, cy, cz);
            GL11.glEnable(2929);
            GL11.glDepthMask(true);
         }
      }
   }

   @Override
   public void onDisable() {
      held = 0;
      this.thrown.clear();
      this.aiming.clear();
   }
}
