package xyz.daikirai.via.modern;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.EnumPlayerModelParts;

/** Worn wings adapted from Unfair's LayerElytra; the stack remains the reversible Via proxy. */
public final class ViaElytraLayer implements LayerRenderer<AbstractClientPlayer> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("textures/entity/equipment/wings/elytra.png");
    private final RenderPlayer renderer;
    private final Wings model=new Wings();
    public ViaElytraLayer(RenderPlayer renderer) { this.renderer=renderer; }
    @Override public void doRenderLayer(AbstractClientPlayer player,float limb,float amount,float partial,
            float age,float yaw,float pitch,float scale) {
        if (!ViaElytraState.isElytra(player.getCurrentArmor(2)) || player.isInvisible()) return;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.color(1F,1F,1F,1F);
            ResourceLocation cape = player.isWearing(EnumPlayerModelParts.CAPE)
                    ? player.getLocationCape() : null;
            renderer.bindTexture(cape != null ? cape : TEXTURE);
            GlStateManager.translate(0F,0F,.125F);
            ViaElytraAnimation animation=ViaElytraState.animation(player);
            float x=animation==null ? .2617994F : animation.wingX(partial);
            float y=animation==null ? 0F : animation.wingY(partial);
            float z=animation==null ? -.2617994F : animation.wingZ(partial);
            model.left.rotationPointY=player.isSneaking() && !ViaElytraState.flying(player)?3F:0F;
            model.right.rotationPointY=model.left.rotationPointY;
            model.left.rotateAngleX=model.right.rotateAngleX=x;
            model.left.rotateAngleY=y;model.right.rotateAngleY=-y;
            model.left.rotateAngleZ=z;model.right.rotateAngleZ=-z;
            model.left.render(scale);model.right.render(scale);
        } finally { GlStateManager.popMatrix(); }
    }
    @Override public boolean shouldCombineTextures() { return false; }
    private static final class Wings extends ModelBase {
        final ModelRenderer left,right;
        Wings() {
            textureWidth=64;textureHeight=32;
            left=new ModelRenderer(this,22,0);left.addBox(-10F,0F,0F,10,20,2,1F);left.setRotationPoint(5F,0F,0F);
            right=new ModelRenderer(this,22,0);right.mirror=true;right.addBox(0F,0F,0F,10,20,2,1F);right.setRotationPoint(-5F,0F,0F);
        }
    }
}
