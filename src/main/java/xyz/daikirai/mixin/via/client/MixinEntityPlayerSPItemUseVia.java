package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaCosmeticSwordController;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernSwimmingState;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;

@Mixin(value = EntityPlayerSP.class, priority = 500)
public abstract class MixinEntityPlayerSPItemUseVia {
   @Shadow
   protected int field_71156_d;
   @Unique
   private ItemStack boop$realUseStack;
   @Unique
   private Object boop$realUseSession;
   @Unique
   private boolean boop$realUseOffhand;
   @Unique
   private float boop$realUseStrafe;
   @Unique
   private float boop$realUseForward;
   @Unique
   private int boop$realUseSprintToggle;

   @Inject(method = "onLivingUpdate", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$resetRealUse(CallbackInfo callback) {
      this.boop$realUseStack = null;
      this.boop$realUseSession = null;
      this.boop$realUseOffhand = false;
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;isUsingItem()Z", ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$captureRealUse(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      Object session = ViaHooks.nativeInteractionSessionIdentity(player);
      this.boop$realUseOffhand = session == null && ViaOffhandState.using(player);
      if (this.boop$realUseOffhand) {
         session = ViaOffhandBridge.sessionIdentity();
      }

      if (session != null && !player.func_70115_ae()) {
         this.boop$realUseStack = player.func_71039_bw() && !boop$cosmeticUse(player) ? player.func_71011_bu() : null;
         this.boop$realUseSession = session;
         this.boop$realUseStrafe = player.field_71158_b.field_78902_a;
         this.boop$realUseForward = player.field_71158_b.field_78900_b;
         this.boop$realUseSprintToggle = this.field_71156_d;
      }
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;getFoodStats()Lnet/minecraft/util/FoodStats;"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$realUseBeforeSprint(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      if (this.boop$realUseSession != null
         && player.func_71039_bw()
         && !boop$cosmeticUse(player)
         && (this.boop$realUseOffhand ? ViaOffhandBridge.sessionIdentity() : ViaHooks.nativeInteractionSessionIdentity(player)) == this.boop$realUseSession) {
         ItemStack current = player.func_71011_bu();
         float multiplier = ViaModernItemUsePhysics.speedMultiplier(current);
         player.field_71158_b.field_78902_a = this.boop$realUseStrafe * multiplier;
         player.field_71158_b.field_78900_b = this.boop$realUseForward * multiplier;
         if (ViaModernItemUsePhysics.canSprint(current)) {
            this.field_71156_d = this.boop$realUseSprintToggle;
         }
      }
   }

   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;isUsingItem()Z", ordinal = 1),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$doubleTapUsePreventsSprint(EntityPlayerSP player) {
      return boop$usingPreventsSprint(player);
   }

   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;isUsingItem()Z", ordinal = 2),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$sprintKeyUsePreventsSprint(EntityPlayerSP player) {
      return boop$usingPreventsSprint(player);
   }

   @Unique
   private static boolean boop$usingPreventsSprint(EntityPlayerSP player) {
      if (!player.func_71039_bw()) {
         return false;
      }

      boolean selected = ViaHooks.nativeInteractionSessionIdentity(player) != null
         || ViaOffhandState.using(player) && ViaOffhandBridge.sessionIdentity() != null;
      return !selected || !ViaModernItemUsePhysics.canSprint(player.func_71011_bu());
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;onLivingUpdate()V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$realUseBeforeTravel(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      if (this.boop$realUseSession != null
         && (this.boop$realUseOffhand ? ViaOffhandBridge.sessionIdentity() : ViaHooks.nativeInteractionSessionIdentity(player)) == this.boop$realUseSession
         && !player.func_70115_ae()
         && !boop$cosmeticUse(player)) {
         if (!player.func_71039_bw()) {
            if (this.boop$realUseStack != null) {
               player.field_71158_b.field_78902_a = this.boop$realUseStrafe;
               player.field_71158_b.field_78900_b = this.boop$realUseForward;
            }
         } else {
            ItemStack current = player.func_71011_bu();
            float multiplier = ViaModernItemUsePhysics.speedMultiplier(current);
            player.field_71158_b.field_78902_a = this.boop$realUseStrafe * multiplier;
            player.field_71158_b.field_78900_b = this.boop$realUseForward * multiplier;
            if (!ViaModernItemUsePhysics.canSprint(current) && !ViaModernSwimmingState.swimming(player)) {
               player.func_70031_b(false);
            }
         }
      }
   }

   @Unique
   private static boolean boop$cosmeticUse(EntityPlayerSP player) {
      PlayerControllerMP controller = Minecraft.func_71410_x().field_71442_b;
      return controller instanceof ViaCosmeticSwordController && ((ViaCosmeticSwordController)controller).boop$isCosmeticSwordUse(player);
   }
}
