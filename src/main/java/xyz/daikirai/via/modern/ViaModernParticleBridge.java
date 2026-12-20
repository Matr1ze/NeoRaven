package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.network.play.server.S2APacketParticles;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

public final class ViaModernParticleBridge {
   static final String MARKER = "minecraft:cloud";
   static final int MARKER_COUNT = Integer.MIN_VALUE;

   private ViaModernParticleBridge() {
   }

   static boolean observe(UserConnection user, Protocol protocol, ParticleMappings mappings, PacketWrapper wrapper, Particle particle) throws Exception {
      boolean overrideLimiter = wrapper.passthrough(Types.BOOLEAN);
      boolean alwaysShow = wrapper.passthrough(Types.BOOLEAN);
      double x = wrapper.passthrough(Types.DOUBLE);
      double y = wrapper.passthrough(Types.DOUBLE);
      double z = wrapper.passthrough(Types.DOUBLE);
      float spreadX = wrapper.passthrough(Types.FLOAT);
      float spreadY = wrapper.passthrough(Types.FLOAT);
      float spreadZ = wrapper.passthrough(Types.FLOAT);
      float maxSpeedX = wrapper.passthrough(Types.FLOAT);
      float maxSpeedY = wrapper.passthrough(Types.FLOAT);
      float maxSpeedZ = wrapper.passthrough(Types.FLOAT);
      int count = wrapper.passthrough(Types.VAR_INT);
      int randomizationType = wrapper.passthrough(Types.VAR_INT);
      String source = mappings == null ? null : mappings.identifier(particle.id());
      if (!isModernOnly(source)) {
         return false;
      } else {
         int marker = mappings == null ? -1 : mappings.id("minecraft:cloud");
         if (marker >= 0 && mappings.getNewId(marker) >= 0) {
            enqueue(
               user,
               new ViaModernParticleBridge.Event(
                  source,
                  x,
                  y,
                  z,
                  spreadX,
                  spreadY,
                  spreadZ,
                  maxSpeedX,
                  maxSpeedY,
                  maxSpeedZ,
                  count,
                  overrideLimiter,
                  alwaysShow,
                  randomizationType,
                  copyArguments(particle)
               )
            );
            particle.setId(marker);
            particle.getArguments().clear();
            wrapper.set(Types.VAR_INT, 0, Integer.MIN_VALUE);
            return true;
         } else {
            return false;
         }
      }
   }

   private static List<Object> copyArguments(Particle particle) {
      List<Object> values = new ArrayList<>();
      if (particle != null && particle.getArguments() != null) {
         values.addAll(particle.getArguments());
      }

      return values;
   }

   static boolean isModernOnly(String identifier) {
      if (identifier == null) {
         return false;
      }

      String name = identifier.startsWith("minecraft:") ? identifier.substring(10) : identifier;
      return name.equals("gust")
         || name.equals("small_gust")
         || name.equals("gust_emitter")
         || name.equals("gust_emitter_large")
         || name.equals("gust_emitter_small")
         || name.equals("wind")
         || name.equals("sculk_charge")
         || name.equals("sculk_charge_pop")
         || name.equals("shriek")
         || name.equals("sonic_boom")
         || name.equals("trial_spawner_detection")
         || name.equals("trial_spawner_detection_ominous")
         || name.equals("ominous_spawning")
         || name.equals("infested")
         || name.equals("leaf_litter")
         || name.equals("scrape")
         || name.equals("wax_on")
         || name.equals("wax_off")
         || name.equals("electric_spark")
         || name.equals("glow")
         || name.equals("cherry_leaves")
         || name.equals("pale_oak_leaves")
         || name.equals("red_poplar_leaves")
         || name.equals("orange_poplar_leaves")
         || name.equals("yellow_poplar_leaves")
         || name.equals("tinted_leaves")
         || name.equals("noxious_gas")
         || name.equals("sulfur_bubbles")
         || name.equals("geyser_base")
         || name.equals("geyser_plume")
         || name.equals("geyser_poof")
         || name.equals("sulfur_cube_goo")
         || name.equals("vault_connection")
         || name.equals("trial_omen");
   }

   private static void enqueue(UserConnection user, ViaModernParticleBridge.Event event) {
      if (user != null && event != null) {
         ViaModernEntityProtocol.storage(user).modernParticles.offer(event);
      }
   }

   public static boolean handle(S2APacketParticles packet) {
      if (packet != null && packet.func_179749_a() == EnumParticleTypes.CLOUD && packet.func_149222_k() == Integer.MIN_VALUE) {
         ViaSession session = ViaClient.currentSession();
         UserConnection user = session != null && ViaNativePlayerState.usesModernCollisionShapes(session.user) ? session.user : null;
         if (user == null) {
            return false;
         }

         ViaModernParticleBridge.Event event = ViaModernEntityProtocol.storage(user).modernParticles.poll();
         if (event == null) {
            return false;
         }

         Minecraft minecraft = Minecraft.func_71410_x();
         World world = minecraft == null ? null : minecraft.field_71441_e;
         if (world != null && minecraft.field_71452_i != null) {
            int amount = event.count <= 0 ? 1 : Math.min(event.count, 128);

            for (int index = 0; index < amount; index++) {
               boolean batch = event.count > 0;
               double x;
               double y;
               double z;
               double vx;
               double vy;
               double vz;
               if (!batch) {
                  x = event.x;
                  y = event.y;
                  z = event.z;
                  vx = event.spreadX * event.maxSpeedX;
                  vy = event.spreadY * event.maxSpeedY;
                  vz = event.spreadZ * event.maxSpeedZ;
               } else if (event.randomizationType != 1 && event.randomizationType != 2) {
                  x = event.x + world.field_73012_v.nextGaussian() * event.spreadX;
                  y = event.y + world.field_73012_v.nextGaussian() * event.spreadY;
                  z = event.z + world.field_73012_v.nextGaussian() * event.spreadZ;
                  vx = world.field_73012_v.nextGaussian() * event.maxSpeedX;
                  vy = world.field_73012_v.nextGaussian() * event.maxSpeedY;
                  vz = world.field_73012_v.nextGaussian() * event.maxSpeedZ;
               } else {
                  x = event.x + world.field_73012_v.nextDouble() * event.spreadX;
                  y = event.y + world.field_73012_v.nextDouble() * event.spreadY;
                  z = event.z + world.field_73012_v.nextDouble() * event.spreadZ;
                  double speedX = event.maxSpeedX;
                  double speedY = event.maxSpeedY;
                  double speedZ = event.maxSpeedZ;
                  if (event.randomizationType == 2) {
                     speedX *= world.field_73012_v.nextDouble();
                     speedY *= world.field_73012_v.nextDouble();
                     speedZ *= world.field_73012_v.nextDouble();
                  }

                  vx = speedX;
                  vy = speedY;
                  vz = speedZ;
               }

               EntityFX particle = new ViaModernParticle(world, event.source, x, y, z, vx, vy, vz, event.arguments);
               minecraft.field_71452_i.func_78873_a(particle);
            }

            return true;
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   static void clear(UserConnection user) {
      if (user != null) {
         ViaModernEntityProtocol.storage(user).modernParticles.clear();
      }
   }

   static final class Event {
      final String source;
      final double x;
      final double y;
      final double z;
      final float spreadX;
      final float spreadY;
      final float spreadZ;
      final float maxSpeedX;
      final float maxSpeedY;
      final float maxSpeedZ;
      final int count;
      final boolean overrideLimiter;
      final boolean alwaysShow;
      final int randomizationType;
      final List<Object> arguments;

      Event(
         String source,
         double x,
         double y,
         double z,
         float spreadX,
         float spreadY,
         float spreadZ,
         float maxSpeedX,
         float maxSpeedY,
         float maxSpeedZ,
         int count,
         boolean overrideLimiter,
         boolean alwaysShow,
         int randomizationType,
         List<Object> arguments
      ) {
         this.source = source;
         this.x = x;
         this.y = y;
         this.z = z;
         this.spreadX = spreadX;
         this.spreadY = spreadY;
         this.spreadZ = spreadZ;
         this.maxSpeedX = maxSpeedX;
         this.maxSpeedY = maxSpeedY;
         this.maxSpeedZ = maxSpeedZ;
         this.count = count;
         this.overrideLimiter = overrideLimiter;
         this.alwaysShow = alwaysShow;
         this.randomizationType = randomizationType;
         this.arguments = arguments;
      }
   }
}
