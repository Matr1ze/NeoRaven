package xyz.daikirai.module.movement;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WorldRenderState;
import xyz.daikirai.util.MoveDirection;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationUtils;

public final class TargetStrafeModule extends Module {
   private SliderSetting range;
   private SliderSetting dots;
   private SliderSetting thickness;
   private ButtonSetting holdJump;
   private ButtonSetting requireSpeedOrFlight;
   private ButtonSetting autoThirdPerson;
   private ButtonSetting circle;
   private ButtonSetting glow;
   private ButtonSetting behind;
   private EntityLivingBase target;
   private float yaw;
   private MoveDirection inputDirection;
   private boolean left;
   private boolean collided;
   private boolean ownsCamera;
   private boolean manualCamera;

   public TargetStrafeModule(int key) {
      super("TargetStrafe", Category.movement, key);
   }

   @Override
   public void link() {
      this.range = (SliderSetting)ModuleManager.setting(this, "Range");
      this.dots = (SliderSetting)ModuleManager.setting(this, "Dots");
      this.thickness = (SliderSetting)ModuleManager.setting(this, "Thickness");
      this.holdJump = (ButtonSetting)ModuleManager.setting(this, "Hold Jump");
      this.requireSpeedOrFlight = (ButtonSetting)ModuleManager.setting(this, "Require Speed or Flight");
      this.autoThirdPerson = (ButtonSetting)ModuleManager.setting(this, "Auto third person camera");
      this.circle = (ButtonSetting)ModuleManager.setting(this, "Circle");
      this.glow = (ButtonSetting)ModuleManager.setting(this, "Glow");
      this.behind = (ButtonSetting)ModuleManager.setting(this, "Behind");
   }

   @Override
   public void onEnable() {
      this.left = this.collided = false;
   }

   @Override
   public void onDisable() {
      this.clearTarget();
   }

   @Override
   public void onUpdate() {
      if (this.eligible() && (this.target == null || this.valid(this.target))) {
         this.updateCamera();
      } else {
         this.clearTarget();
      }
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world.field_72995_K) {
         this.clearTarget();
      }
   }

   private void clearTarget() {
      this.target = null;
      this.collided = false;
      this.updateCamera();
   }

   private boolean eligible() {
      return mc.field_71441_e != null
         && mc.field_71439_g != null
         && mc.field_71439_g.func_70089_S()
         && !mc.field_71439_g.func_175149_v()
         && mc.field_71439_g.field_70154_o == null
         && mc.func_175606_aa() == mc.field_71439_g
         && mc.field_71462_r == null
         && ModuleManager.enabled("Scaffold") == null
         && ModuleManager.enabled("Scaffold2") == null
         && (!this.holdJump.isToggled() || mc.field_71474_y.field_74314_A.func_151470_d())
         && (!this.requireSpeedOrFlight.isToggled() || ModuleManager.enabled("Speed") != null || this.flying());
   }

   private boolean flying() {
      return mc.field_71439_g.field_71075_bZ.field_75100_b || ModuleManager.enabled("Fly") != null;
   }

   private boolean valid(Entity entity) {
      if (entity instanceof EntityLivingBase && entity != mc.field_71439_g && entity.field_70170_p == mc.field_71441_e && entity.func_70089_S()) {
         double limit = this.range.getInput() + 6.0;
         return mc.field_71439_g.func_70068_e(entity) <= limit * limit;
      } else {
         return false;
      }
   }

   private EntityLivingBase findTarget() {
      Module aura2 = ModuleManager.enabled("KillAura2");
      Entity primary = aura2 == null ? null : aura2.getTarget();
      if (this.valid(primary)) {
         return (EntityLivingBase)primary;
      }

      Module aura = ModuleManager.enabled("KillAura");
      Entity fallback = aura == null ? null : aura.getTarget();
      return this.valid(fallback) ? (EntityLivingBase)fallback : null;
   }

   @Override
   public void onPostPlayerInput() {
      this.target = this.eligible() ? this.findTarget() : null;
      if (this.target == null) {
         this.clearTarget();
      } else {
         EntityPlayerSP player = mc.field_71439_g;
         boolean leftKey = mc.field_71474_y.field_74370_x.func_151470_d();
         boolean rightKey = mc.field_71474_y.field_74366_z.func_151470_d();
         if (leftKey != rightKey) {
            this.left = leftKey;
         } else if (player.field_70123_F && !this.collided) {
            this.left = !this.left;
         }

         this.collided = player.field_70123_F;
         this.yaw = this.orbitYaw(player, this.target);
         if (player.field_70122_E && !this.flying() && !this.groundAhead(player, this.yaw)) {
            if (!this.behind.isToggled()) {
               this.left = !this.left;
               this.yaw = this.orbitYaw(player, this.target);
            }

            if (!this.groundAhead(player, this.yaw)) {
               this.clearTarget();
               return;
            }
         }

         float forward = player.field_71158_b.field_78900_b;
         float strafe = player.field_71158_b.field_78902_a;
         this.inputDirection = PlayerUtils.direction(forward, strafe);
         player.field_71158_b.field_78900_b = (float)Math.min(1.0, Math.hypot(forward, strafe));
         player.field_71158_b.field_78902_a = 0.0F;
         this.updateCamera();
      }
   }

   private float orbitYaw(EntityPlayerSP player, EntityLivingBase center) {
      float bearing = RotationUtils.fromDelta(center.field_70165_t - player.field_70165_t, 0.0, center.field_70161_v - player.field_70161_v)[0];
      double orbit = Math.toRadians(this.behind.isToggled() ? center.field_70177_z + 180.0F : bearing + (this.left ? -135 : 135));
      double x = center.field_70165_t - Math.sin(orbit) * this.range.getInput();
      double z = center.field_70161_v + Math.cos(orbit) * this.range.getInput();
      return RotationUtils.fromDelta(x - player.field_70165_t, 0.0, z - player.field_70161_v)[0];
   }

   private boolean groundAhead(EntityPlayerSP player, float direction) {
      double radians = Math.toRadians(direction);
      double x = player.field_70165_t - Math.sin(radians);
      double z = player.field_70161_v + Math.cos(radians);
      return mc.field_71441_e.func_72933_a(new Vec3(x, player.field_70163_u + 0.1, z), new Vec3(x, player.field_70163_u - 3.0, z)) != null;
   }

   @Override
   public Float getMovementYaw() {
      return this.eligible() && this.valid(this.target) ? this.yaw : null;
   }

   public static TargetStrafeModule activeOrbit() {
      TargetStrafeModule module = (TargetStrafeModule)ModuleManager.enabled("TargetStrafe");
      return module != null && module.getMovementYaw() != null ? module : null;
   }

   public float orbitDirection() {
      return this.yaw;
   }

   MoveDirection inputDirection() {
      return this.inputDirection;
   }

   private void updateCamera() {
      if (this.target != null && this.autoThirdPerson.isToggled()) {
         if (this.ownsCamera && mc.field_71474_y.field_74320_O != 1) {
            this.ownsCamera = false;
            this.manualCamera = true;
         } else if (!this.ownsCamera && !this.manualCamera && mc.field_71474_y.field_74320_O == 0) {
            mc.field_71474_y.field_74320_O = 1;
            this.ownsCamera = true;
         }
      } else {
         if (this.ownsCamera && mc.field_71474_y.field_74320_O == 1) {
            mc.field_71474_y.field_74320_O = 0;
         }

         this.ownsCamera = this.manualCamera = false;
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.circle.isToggled() && this.eligible() && this.valid(this.target)) {
         Vec3 center = WorldRenderState.position(this.target, event.partialTicks);
         RenderManager origin = mc.func_175598_ae();
         double x = center.field_72450_a - origin.field_78730_l;
         double y = center.field_72448_b - origin.field_78731_m + 0.025;
         double z = center.field_72449_c - origin.field_78728_n;
         int color = Theme.scheme().primary;
         float size = (float)this.thickness.getInput();

         try (WorldRenderState state = new WorldRenderState(false)) {
            GL11.glEnable(2832);
            if (this.glow.isToggled()) {
               this.drawDots(x, y, z, size + 4.0F, color, 0.14);
               this.drawDots(x, y, z, size + 2.0F, color, 0.3);
            }

            this.drawDots(x, y, z, size, color, 0.94);
         }
      }
   }

   private void drawDots(double x, double y, double z, float size, int color, double alpha) {
      double radius = this.range.getInput();
      int step = Math.max(1, (int)this.dots.getInput());
      GL11.glPointSize(size);
      WorldRenderState.color(color, alpha);
      GL11.glBegin(0);

      for (int i = 0; i < 360; i += step) {
         double angle = Math.toRadians(i);
         GL11.glVertex3d(x + Math.sin(angle) * radius, y, z + Math.cos(angle) * radius);
      }

      GL11.glEnd();
   }
}
