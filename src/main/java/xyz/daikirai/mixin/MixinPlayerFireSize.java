package xyz.daikirai.mixin;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.module.render.ModelModifierModule;

@Mixin(Render.class)
public abstract class MixinPlayerFireSize {
   @Redirect(method = "renderEntityOnFire", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;width:F"))
   private float clickgui$fireWidth(Entity entity) {
      return entity instanceof EntityPlayer && ModelModifierModule.baby((EntityPlayer)entity) ? entity.field_70130_N * 0.5F : entity.field_70130_N;
   }
}
