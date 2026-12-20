package xyz.daikirai.via.modern;

import java.nio.Buffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.util.glu.GLU;

public final class ViaModernBlockOverlay {
   private static final FloatBuffer POINT = BufferUtils.createFloatBuffer(3);

   private ViaModernBlockOverlay() {
   }

   public static BlockPos blockingPosition(EntityPlayerSP player) {
      if (player != null && !player.field_70145_X && !player.func_70608_bn() && player.field_70170_p != null) {
         AxisAlignedBB near = nearPlane(player);

         for (int i = 0; i < 8; i++) {
            BlockPos pos = new BlockPos(
               player.field_70165_t + ((i >> 0) % 2 - 0.5F) * player.field_70130_N * 0.8F,
               player.field_70163_u + player.func_70047_e() + ((i >> 1) % 2 - 0.5F) * 0.1F,
               player.field_70161_v + ((i >> 2) % 2 - 0.5F) * player.field_70130_N * 0.8F
            );
            boolean nativeValue = player.field_70170_p.func_180495_p(pos).func_177230_c().func_176214_u();
            if (ViaModernBlockRenderCatalog.blocksView(ViaModernWorldProtocol.state(pos), pos, near, nativeValue)) {
               return pos;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static AxisAlignedBB nearPlane(EntityPlayerSP player) {
      double minX = Double.POSITIVE_INFINITY;
      double minY = minX;
      double minZ = minX;
      double maxX = Double.NEGATIVE_INFINITY;
      double maxY = maxX;
      double maxZ = maxX;
      int vx = ViaModernBlockOverlay.CameraMatrices.VIEWPORT.get(0);
      int vy = ViaModernBlockOverlay.CameraMatrices.VIEWPORT.get(1);
      int vw = ViaModernBlockOverlay.CameraMatrices.VIEWPORT.get(2);
      int vh = ViaModernBlockOverlay.CameraMatrices.VIEWPORT.get(3);
      if (vw > 0 && vh > 0) {
         for (int i = 0; i < 4; i++) {
            ((Buffer)POINT).clear();
            if (!GLU.gluUnProject(
               vx + ((i & 1) == 0 ? 0 : vw),
               vy + ((i & 2) == 0 ? 0 : vh),
               0.0F,
               ViaModernBlockOverlay.CameraMatrices.MODELVIEW,
               ViaModernBlockOverlay.CameraMatrices.PROJECTION,
               ViaModernBlockOverlay.CameraMatrices.VIEWPORT,
               POINT
            )) {
               return null;
            }

            double x = POINT.get(0) + player.field_70165_t;
            double y = POINT.get(1) + player.field_70163_u;
            double z = POINT.get(2) + player.field_70161_v;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
         }

         return new AxisAlignedBB(minX, minY, minZ, maxX, maxY, maxZ);
      } else {
         return null;
      }
   }

   private static final class CameraMatrices {
      static final IntBuffer VIEWPORT = (IntBuffer)ReflectionHelper.getPrivateValue(ActiveRenderInfo.class, null, new String[]{"VIEWPORT", "field_178814_a"});
      static final FloatBuffer MODELVIEW = (FloatBuffer)ReflectionHelper.getPrivateValue(
         ActiveRenderInfo.class, null, new String[]{"MODELVIEW", "field_178812_b"}
      );
      static final FloatBuffer PROJECTION = (FloatBuffer)ReflectionHelper.getPrivateValue(
         ActiveRenderInfo.class, null, new String[]{"PROJECTION", "field_178813_c"}
      );
   }
}
