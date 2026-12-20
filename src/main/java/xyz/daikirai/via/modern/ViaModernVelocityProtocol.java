package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.utils.VelocityUtil;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

public final class ViaModernVelocityProtocol {
   private ViaModernVelocityProtocol() {
   }

   static ViaModernVelocityProtocol.Motion capture(UserConnection user, ByteBuf input) throws Exception {
      if (!ViaNativePlayerState.usesModernInteractionPackets(user)) {
         return null;
      }

      ByteBuf frame = input.duplicate();
      if (Types.VAR_INT.readPrimitive(frame) != ClientboundPackets26_3.SET_ENTITY_MOTION.getId()) {
         return null;
      }

      int entity = Types.VAR_INT.readPrimitive(frame);
      Vector3d movement = Types.MOVEMENT_VECTOR.read(frame);
      return frame.isReadable() ? null : new ViaModernVelocityProtocol.Motion(user, entity, movement);
   }

   static Object preserve(ViaModernVelocityProtocol.Motion motion, ByteBuf translated) throws Exception {
      if (motion == null) {
         return translated;
      } else {
         ByteBuf frame = translated.duplicate();
         if (Types.VAR_INT.readPrimitive(frame) != 18) {
            return translated;
         } else {
            ViaModernVelocityProtocol.MotionPacket packet = new ViaModernVelocityProtocol.MotionPacket(motion);
            packet.func_148837_a(new PacketBuffer(frame));
            if (!frame.isReadable() && packet.matches()) {
               translated.release();
               return packet;
            } else {
               return translated;
            }
         }
      }
   }

   public static Vector3d movement(S12PacketEntityVelocity packet) {
      return movement(packet, ViaOffhandBridge.connection());
   }

   static Vector3d movement(S12PacketEntityVelocity packet, UserConnection current) {
      if (!(packet instanceof ViaModernVelocityProtocol.MotionPacket)) {
         return null;
      }

      ViaModernVelocityProtocol.MotionPacket exact = (ViaModernVelocityProtocol.MotionPacket)packet;
      return exact.motion.user == current && exact.matches() ? exact.motion.movement : null;
   }

   static final class Motion {
      final UserConnection user;
      final int entity;
      final Vector3d movement;

      Motion(UserConnection user, int entity, Vector3d movement) {
         this.user = user;
         this.entity = entity;
         this.movement = movement;
      }
   }

   private static final class MotionPacket extends S12PacketEntityVelocity {
      final ViaModernVelocityProtocol.Motion motion;

      MotionPacket(ViaModernVelocityProtocol.Motion motion) {
         this.motion = motion;
      }

      boolean matches() {
         return this.func_149412_c() == this.motion.entity
            && this.func_149411_d() == VelocityUtil.toLegacyVelocity(this.motion.movement.x())
            && this.func_149410_e() == VelocityUtil.toLegacyVelocity(this.motion.movement.y())
            && this.func_149409_f() == VelocityUtil.toLegacyVelocity(this.motion.movement.z());
      }
   }
}
