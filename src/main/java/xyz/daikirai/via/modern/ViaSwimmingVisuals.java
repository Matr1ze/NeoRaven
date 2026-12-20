package xyz.daikirai.via.modern;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

public final class ViaSwimmingVisuals {
   private static final Map<Integer, Boolean> FLAGS = new HashMap<>();
   private static final Map<Integer, ViaSwimmingAnimation> ANIMATIONS = new HashMap<>();
   private static Object world;
   private static Object session;

   private ViaSwimmingVisuals() {
   }

   private static boolean prepare() {
      Minecraft minecraft = Minecraft.func_71410_x();
      Object connection = ViaOffhandBridge.sessionIdentity();
      if (world != minecraft.field_71441_e || session != connection) {
         clear();
         world = minecraft.field_71441_e;
         session = connection;
      }

      return connection != null && world != null && ViaClient.usesModernTerrainPhysics();
   }

   public static void clear() {
      FLAGS.clear();
      ANIMATIONS.clear();
      world = null;
      session = null;
   }

   public static void remove(int entity) {
      FLAGS.remove(entity);
      ANIMATIONS.remove(entity);
   }

   public static void flags(int entity, int flags) {
      if (prepare()) {
         FLAGS.put(entity, (flags & 16) != 0);
      }
   }

   public static boolean swimmingPose(EntityPlayer player) {
      if (player == null || !prepare() || player.field_70170_p != world || player.field_70128_L || player.func_70608_bn() || ViaElytraState.flying(player)) {
         return false;
      }

      if (player != Minecraft.func_71410_x().field_71439_g) {
         return Boolean.TRUE.equals(FLAGS.get(player.func_145782_y()));
      }

      if (!(player instanceof ViaModernSwimmingAccess)) {
         return false;
      }

      ViaModernSwimmingAccess.State state = ((ViaModernSwimmingAccess)player).boop$swimmingState();
      return state.managed && (state.pose == 2 || state.pose == 3);
   }

   public static void tick(EntityLivingBase entity) {
      if (entity instanceof EntityPlayer && prepare() && entity.field_70170_p == world) {
         EntityPlayer player = (EntityPlayer)entity;
         ViaSwimmingAnimation animation = ANIMATIONS.get(player.func_145782_y());
         if (animation == null) {
            animation = new ViaSwimmingAnimation();
            ANIMATIONS.put(player.func_145782_y(), animation);
         }

         animation.tick(swimmingPose(player));
      }
   }

   public static float amount(EntityPlayer player, float partial) {
      if (player != null && prepare() && player.field_70170_p == world) {
         ViaSwimmingAnimation animation = ANIMATIONS.get(player.func_145782_y());
         return animation == null ? 0.0F : animation.amount(partial);
      } else {
         return 0.0F;
      }
   }

   public static void pose(ModelBiped model, EntityPlayer player, float walk, float age) {
      float partial = Math.max(0.0F, Math.min(1.0F, age - player.field_70173_aa));
      float amount = amount(player, partial);
      if (!(amount <= 0.0F)) {
         ViaSwimmingAnimation.Pose pose = new ViaSwimmingAnimation.Pose();
         read(pose.head, model.field_78116_c);
         read(pose.rightArm, model.field_178723_h);
         read(pose.leftArm, model.field_178724_i);
         read(pose.rightLeg, model.field_178721_j);
         read(pose.leftLeg, model.field_178722_k);
         boolean rightBusy = player.func_70678_g(partial) > 0.0F || ViaModernItemUsePhysics.isSpear(player.func_70694_bm());
         boolean leftBusy = ViaOffhandState.swingProgress(player, partial) > 0.0F || ViaModernItemUsePhysics.isSpear(ViaOffhandState.get(player));
         ViaSwimmingAnimation.pose(
            pose, walk, amount, ViaElytraState.flying(player), player.func_71039_bw() || ViaOffhandState.using(player), rightBusy, leftBusy
         );
         write(model.field_78116_c, pose.head);
         write(model.field_178720_f, pose.head);
         write(model.field_178723_h, pose.rightArm);
         write(model.field_178724_i, pose.leftArm);
         write(model.field_178721_j, pose.rightLeg);
         write(model.field_178722_k, pose.leftLeg);
      }
   }

   private static void read(ViaSwimmingAnimation.Part destination, ModelRenderer source) {
      destination.xRot = source.field_78795_f;
      destination.yRot = source.field_78796_g;
      destination.zRot = source.field_78808_h;
   }

   private static void write(ModelRenderer destination, ViaSwimmingAnimation.Part source) {
      destination.field_78795_f = source.xRot;
      destination.field_78796_g = source.yRot;
      destination.field_78808_h = source.zRot;
   }
}
