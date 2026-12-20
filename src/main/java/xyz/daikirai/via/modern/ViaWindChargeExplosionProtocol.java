package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import io.netty.buffer.ByteBuf;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.BlockPos;

public final class ViaWindChargeExplosionProtocol {
   private static final ThreadLocal<ViaWindChargeExplosionProtocol.Source> DECODING = new ThreadLocal<>();
   private static boolean installed;

   private ViaWindChargeExplosionProtocol() {
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         Protocol1_9To1_8 legacy = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
         Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
         field.setAccessible(true);
         PacketMappings mappings = (PacketMappings)field.get(legacy);

         for (ClientboundPackets1_9 type : new ClientboundPackets1_9[]{ClientboundPackets1_9.SOUND, ClientboundPackets1_9.CUSTOM_SOUND}) {
            PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
            if (mapping == null) {
               throw new IllegalStateException("Missing wind-burst sound mapping " + type);
            }

            PacketHandler original = mapping.handler();
            mapping.setHandler(wrapper -> {
               ViaWindChargeExplosionProtocol.Source source = DECODING.get();
               if (source != null && source.user == wrapper.user()) {
                  wrapper.cancel();
               } else {
                  if (original != null) {
                     original.handle(wrapper);
                  }
               }
            });
         }

         installed = true;
      }
   }

   static ViaWindChargeExplosionProtocol.Source currentDecode() {
      return DECODING.get();
   }

   static void beginDecode(ViaWindChargeExplosionProtocol.Source source) {
      if (source == null) {
         DECODING.remove();
      } else {
         DECODING.set(source);
      }
   }

   static void endDecode(ViaWindChargeExplosionProtocol.Source previous) {
      beginDecode(previous);
   }

   static ViaWindChargeExplosionProtocol.Source capture(UserConnection user, ByteBuf input) throws Exception {
      if (ViaNativePlayerState.usesModernTerrainPhysics(user) && user.getProtocolInfo().getServerState() == State.PLAY) {
         ByteBuf frame = input.duplicate();
         if (Types.VAR_INT.readPrimitive(frame) != ClientboundPackets26_3.EXPLODE.getId()) {
            return null;
         }

         Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
         double x = frame.readDouble();
         double y = frame.readDouble();
         double z = frame.readDouble();
         frame.readFloat();
         frame.readInt();
         Vector3d push = frame.readBoolean() ? new Vector3d(frame.readDouble(), frame.readDouble(), frame.readDouble()) : null;
         Particle particle = protocol.getParticleRewriter().particleType().read(frame);
         Holder<SoundEvent> sound = Types.SOUND_EVENT.read(frame);
         String name = ViaModernSoundProtocol.normalize(
            sound.hasId() ? protocol.getMappingData().getFullSoundMappings().identifier(sound.id()) : sound.value().identifier()
         );
         if (!isWindBurst(name)) {
            return null;
         }

         if (Types.VAR_INT.readPrimitive(frame) != 0) {
            return null;
         }

         boolean playSound = frame.readBoolean();
         if (frame.isReadable()) {
            return null;
         }

         String particleName = protocol.getMappingData().getParticleMappings().identifier(particle.id());
         return new ViaWindChargeExplosionProtocol.Source(user, name, x, y, z, push, particleName, playSound);
      } else {
         return null;
      }
   }

   static boolean isWindBurst(String name) {
      name = ViaModernSoundProtocol.normalize(name);
      return "entity.wind_charge.wind_burst".equals(name) || "entity.breeze.wind_burst".equals(name);
   }

   static Object preserve(ViaWindChargeExplosionProtocol.Source source, ByteBuf translated) throws Exception {
      if (source == null) {
         return translated;
      }

      ByteBuf frame = translated.duplicate();
      if (Types.VAR_INT.readPrimitive(frame) != 39) {
         return translated;
      }

      ViaWindChargeExplosionProtocol.WindPacket packet = new ViaWindChargeExplosionProtocol.WindPacket(source);
      packet.func_148837_a(new PacketBuffer(frame));
      if (frame.isReadable()) {
         return translated;
      }

      packet.snapshot();
      translated.release();
      return packet;
   }

   static ViaWindChargeExplosionProtocol.Source source(S27PacketExplosion packet, UserConnection current) {
      if (!(packet instanceof ViaWindChargeExplosionProtocol.WindPacket)) {
         return null;
      }

      ViaWindChargeExplosionProtocol.WindPacket wind = (ViaWindChargeExplosionProtocol.WindPacket)packet;
      return wind.source.user == current && wind.matchesShape() ? wind.source : null;
   }

   public static boolean handle(S27PacketExplosion packet) {
      ViaWindChargeExplosionProtocol.Source source = source(packet, ViaOffhandBridge.connection());
      if (source == null) {
         return false;
      }

      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e != null && mc.field_71439_g != null) {
         applyImpulse(source, packet, mc.field_71439_g);
         if (source.playSound) {
            ViaModernSoundProtocol.windBurst(source.user, source.name, source.x, source.y, source.z);
         }

         if (mc.field_71452_i != null && source.particle != null) {
            mc.field_71452_i.func_78873_a(new ViaModernParticle(mc.field_71441_e, source.particle, source.x, source.y, source.z, 1.0, 0.0, 0.0));
         }

         return true;
      } else {
         return false;
      }
   }

   static void applyImpulse(ViaWindChargeExplosionProtocol.Source source, S27PacketExplosion packet, EntityPlayer player) {
      if (player != null) {
         ViaWindChargeExplosionProtocol.WindPacket wind = (ViaWindChargeExplosionProtocol.WindPacket)packet;
         if (!wind.matchesImpulse()) {
            player.field_70159_w = player.field_70159_w + packet.func_149149_c();
            player.field_70181_x = player.field_70181_x + packet.func_149144_d();
            player.field_70179_y = player.field_70179_y + packet.func_149147_e();
         } else if (source.push != null) {
            player.field_70159_w = player.field_70159_w + source.push.x();
            player.field_70181_x = player.field_70181_x + source.push.y();
            player.field_70179_y = player.field_70179_y + source.push.z();
         }
      }
   }

   static final class Source {
      final UserConnection user;
      final String name;
      final String particle;
      final double x;
      final double y;
      final double z;
      final Vector3d push;
      final boolean playSound;

      Source(UserConnection user, String name, double x, double y, double z, Vector3d push, String particle, boolean playSound) {
         this.user = user;
         this.name = name;
         this.x = x;
         this.y = y;
         this.z = z;
         this.push = push;
         this.particle = particle;
         this.playSound = playSound;
      }
   }

   private static final class WindPacket extends S27PacketExplosion {
      final ViaWindChargeExplosionProtocol.Source source;
      private double x;
      private double y;
      private double z;
      private float strength;
      private float pushX;
      private float pushY;
      private float pushZ;
      private List<BlockPos> blocks;

      WindPacket(ViaWindChargeExplosionProtocol.Source source) {
         this.source = source;
      }

      void snapshot() {
         this.x = this.func_149148_f();
         this.y = this.func_149143_g();
         this.z = this.func_149145_h();
         this.strength = this.func_149146_i();
         this.pushX = this.func_149149_c();
         this.pushY = this.func_149144_d();
         this.pushZ = this.func_149147_e();
         this.blocks = new ArrayList<>(this.func_149150_j());
      }

      boolean matchesShape() {
         return Double.compare(this.x, this.func_149148_f()) == 0
            && Double.compare(this.y, this.func_149143_g()) == 0
            && Double.compare(this.z, this.func_149145_h()) == 0
            && Float.compare(this.strength, this.func_149146_i()) == 0
            && this.blocks.equals(this.func_149150_j());
      }

      boolean matchesImpulse() {
         return Float.compare(this.pushX, this.func_149149_c()) == 0
            && Float.compare(this.pushY, this.func_149144_d()) == 0
            && Float.compare(this.pushZ, this.func_149147_e()) == 0;
      }
   }
}
