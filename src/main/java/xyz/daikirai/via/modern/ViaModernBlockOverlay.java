package xyz.daikirai.via.modern;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import org.lwjgl.BufferUtils;
import org.lwjgl.util.glu.GLU;

/** Selects the source block for the full-screen obstruction overlay, independent of legacy proxies. */
public final class ViaModernBlockOverlay {
    private static final FloatBuffer POINT=BufferUtils.createFloatBuffer(3);
    private ViaModernBlockOverlay(){}
    // Read the same cached camera buffers without a Boop-specific access transformer.
    // Forge resolves MCP names in development and SRG names in the production client.
    private static final class CameraMatrices {
        static final IntBuffer VIEWPORT = (IntBuffer) net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                ActiveRenderInfo.class, null, "VIEWPORT", "field_178814_a");
        static final FloatBuffer MODELVIEW = (FloatBuffer) net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                ActiveRenderInfo.class, null, "MODELVIEW", "field_178812_b");
        static final FloatBuffer PROJECTION = (FloatBuffer) net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                ActiveRenderInfo.class, null, "PROJECTION", "field_178813_c");
    }
    public static BlockPos blockingPosition(EntityPlayerSP player){
        if(player==null||player.noClip||player.isPlayerSleeping()||player.worldObj==null)return null;
        AxisAlignedBB near=nearPlane(player);
        for(int i=0;i<8;i++){
            BlockPos pos=new BlockPos(player.posX+(((i>>0)%2)-0.5F)*player.width*0.8F,
                    player.posY+player.getEyeHeight()+(((i>>1)%2)-0.5F)*0.1F,
                    player.posZ+(((i>>2)%2)-0.5F)*player.width*0.8F);
            boolean nativeValue=player.worldObj.getBlockState(pos).getBlock().isVisuallyOpaque();
            if(ViaModernBlockRenderCatalog.blocksView(ViaModernWorldProtocol.state(pos),pos,near,nativeValue))return pos;
        }
        return null;
    }
    /** ActiveRenderInfo retains the world camera matrices while the hand/overlay matrices are changed. */
    private static AxisAlignedBB nearPlane(EntityPlayerSP player){
        double minX=Double.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX,maxZ=maxX;
        int vx=CameraMatrices.VIEWPORT.get(0),vy=CameraMatrices.VIEWPORT.get(1),vw=CameraMatrices.VIEWPORT.get(2),vh=CameraMatrices.VIEWPORT.get(3);
        if(vw<=0||vh<=0)return null;
        for(int i=0;i<4;i++){
            POINT.clear();if(!GLU.gluUnProject(vx+((i&1)==0?0:vw),vy+((i&2)==0?0:vh),0.0F,CameraMatrices.MODELVIEW,CameraMatrices.PROJECTION,CameraMatrices.VIEWPORT,POINT))return null;
            double x=POINT.get(0)+player.posX,y=POINT.get(1)+player.posY,z=POINT.get(2)+player.posZ;
            minX=Math.min(minX,x);minY=Math.min(minY,y);minZ=Math.min(minZ,z);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);maxZ=Math.max(maxZ,z);
        }
        return new AxisAlignedBB(minX,minY,minZ,maxX,maxY,maxZ);
    }
}
