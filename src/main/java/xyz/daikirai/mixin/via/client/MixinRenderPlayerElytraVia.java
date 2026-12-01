package xyz.daikirai.mixin.via.client;
import xyz.daikirai.via.modern.ViaElytraLayer;
import xyz.daikirai.via.modern.ViaElytraState;
import xyz.daikirai.via.modern.ViaElytraAnimation;
import xyz.daikirai.via.modern.ViaElytraPhysics;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(RenderPlayer.class)
public abstract class MixinRenderPlayerElytraVia {
    @Inject(method="<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V",at=@At("RETURN"),require=1)
    private void boop$elytraLayer(RenderManager manager,boolean slim,CallbackInfo callback) {
        RenderPlayer renderer=(RenderPlayer)(Object)this;renderer.addLayer(new ViaElytraLayer(renderer));
    }
    @Inject(method="rotateCorpse(Lnet/minecraft/client/entity/AbstractClientPlayer;FFF)V",at=@At("RETURN"),require=1)
    private void boop$fallFlyingPose(AbstractClientPlayer player,float age,float yaw,float partial,CallbackInfo callback) {
        if (!ViaElytraState.flying(player)) return;
        ViaElytraAnimation animation=ViaElytraState.animation(player);
        if (animation==null) return;
        float pitch=ViaElytraAnimation.lerp(partial,player.prevRotationPitch,player.rotationPitch);
        float headYaw=ViaElytraAnimation.lerp(partial,player.prevRotationYaw,player.rotationYaw);
        GlStateManager.rotate(animation.bodyPitch(pitch,partial),1F,0F,0F);
        GlStateManager.rotate(animation.bodyYaw(ViaElytraPhysics.look(pitch,headYaw),partial)*180F/(float)Math.PI,0F,1F,0F);
    }
    @Inject(method="setModelVisibilities",at=@At("RETURN"),require=1)
    private void boop$glidingIsNotCrouching(AbstractClientPlayer player,CallbackInfo callback) {
        if (ViaElytraState.flying(player)) ((RenderPlayer)(Object)this).getMainModel().isSneak=false;
    }
}
