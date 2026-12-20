package xyz.daikirai.module.render;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.SliderSetting;

public final class FreelookModule extends Module {
   public static FreelookModule instance;
   private SliderSetting perspective;
   private SliderSetting sensitivity;
   private WorldClient world;
   private Entity player;
   private boolean active;
   private int savedPerspective;
   private float yaw;
   private float pitch;
   private float previousYaw;
   private float previousPitch;

   public FreelookModule(int key) {
      super("Freelook", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      this.perspective = (SliderSetting)ModuleManager.setting(this, "Perspective");
      this.sensitivity = (SliderSetting)ModuleManager.setting(this, "Sensitivity");
   }

   @Override
   public void onEnable() {
      this.restore();
   }

   @Override
   public void onDisable() {
      this.restore();
   }

   private void restore() {
      if (this.active) {
         mc.field_71474_y.field_74320_O = this.savedPerspective;
      }

      this.active = false;
      this.world = null;
      this.player = null;
   }

   public void prepareCamera() {
      if (this.world != mc.field_71441_e || this.player != mc.field_71439_g) {
         this.restore();
      }

      if (this.isEnabled() && mc.field_71439_g != null && mc.field_71441_e != null) {
         if (!this.active) {
            this.yaw = this.previousYaw = mc.field_71439_g.field_70177_z;
            this.pitch = this.previousPitch = mc.field_71439_g.field_70125_A;
            this.savedPerspective = mc.field_71474_y.field_74320_O;
            this.world = mc.field_71441_e;
            this.player = mc.field_71439_g;
            this.active = true;
         }

         mc.field_71474_y.field_74320_O = (int)this.perspective.getInput() + 1;
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.START) {
         this.prepareCamera();
         this.previousYaw = this.yaw;
         this.previousPitch = this.pitch;
      }
   }

   public boolean mouse(float deltaYaw, float deltaPitch) {
      this.prepareCamera();
      if (this.active && mc.func_175606_aa() == mc.field_71439_g) {
         float factor = 0.15F * (float)this.sensitivity.getInput() / 100.0F;
         this.yaw += deltaYaw * factor;
         this.pitch = MathHelper.func_76131_a(this.pitch - deltaPitch * factor, -90.0F, 90.0F);
         return true;
      } else {
         return false;
      }
   }

   public static float cameraAngle(Entity entity, float vanilla, boolean vertical, boolean previous) {
      FreelookModule module = instance;
      if (module != null && module.isEnabled() && module.active && entity == module.player) {
         return vertical ? (previous ? module.previousPitch : module.pitch) : (previous ? module.previousYaw : module.yaw);
      } else {
         return vanilla;
      }
   }
}
