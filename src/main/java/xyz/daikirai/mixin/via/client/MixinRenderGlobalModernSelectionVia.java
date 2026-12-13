package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernBlockSelection;
import net.minecraft.client.renderer.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobalModernSelectionVia {
    @Inject(method="drawSelectionBox",at=@At("HEAD"),cancellable=true,require=1,expect=1,allow=1)
    private void boop$sourceOutline(EntityPlayer player,MovingObjectPosition hit,int pass,float partial,CallbackInfo callback){
        if(pass!=0||hit==null||hit.typeOfHit!=MovingObjectPosition.MovingObjectType.BLOCK)return;
        BlockPos pos=hit.getBlockPos();AxisAlignedBB[] boxes=ViaModernBlockSelection.boxes(player.worldObj,pos);if(boxes==null)return;
        callback.cancel();if(boxes.length==0||!player.worldObj.getWorldBorder().contains(pos))return;
        double x=player.lastTickPosX+(player.posX-player.lastTickPosX)*partial,y=player.lastTickPosY+(player.posY-player.lastTickPosY)*partial,z=player.lastTickPosZ+(player.posZ-player.lastTickPosZ)*partial;
        GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);GlStateManager.color(0F,0F,0F,0.4F);GL11.glLineWidth(2F);GlStateManager.disableTexture2D();GlStateManager.depthMask(false);
        for(AxisAlignedBB box:boxes)RenderGlobal.drawSelectionBoundingBox(box.expand(0.002D,0.002D,0.002D).offset(-x,-y,-z));
        GlStateManager.depthMask(true);GlStateManager.enableTexture2D();GlStateManager.disableBlend();
    }
}
