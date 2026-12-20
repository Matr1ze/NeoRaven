package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypeMap;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFireworkRocket;

public final class ViaModernEntityProtocol {
   private static boolean installed;

   private ViaModernEntityProtocol() {
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
         if (protocol == null) {
            throw new IllegalStateException("Missing 26.3 entity protocol");
         }

         Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
         field.setAccessible(true);
         PacketMappings mappings = (PacketMappings)field.get(protocol);
         installEntityIdentityObservers(field);
         installNativeWindChargeSpawn(field);
         observe(mappings, ClientboundPackets26_3.SET_ENTITY_DATA, wrapper -> {
            int id = wrapper.passthrough(Types.VAR_INT);
            List<EntityData> data = wrapper.passthrough(protocol.types().entityDataList());
            ViaModernEntityProtocol.Visual visual = storage(wrapper.user()).entities.get(id);
            if (visual != null && visual.kind.equals("firework_rocket")) {
               for (EntityData entry : data) {
                  if (entry.id() == 9 && (entry.getValue() == null || entry.getValue() instanceof Integer)) {
                     visual.attached = entry.getValue() == null ? -1 : (Integer)entry.getValue();
                  }
               }
            }
         });
         observe(mappings, ClientboundPackets26_3.LEVEL_PARTICLES, wrapper -> {
            Particle particle = wrapper.passthrough(protocol.types().particle());
            ParticleMappings particleMappings = protocol.getMappingData().getParticleMappings();

            boolean modern;
            try {
               modern = ViaModernParticleBridge.observe(wrapper.user(), protocol, particleMappings, wrapper, particle);
            } catch (Exception failure) {
               ViaClient.LOGGER.debug("Modern particle observer kept the normal mapping: {}", new Object[]{failure.toString()});
               modern = false;
            }

            if (!modern) {
               ViaModernParticleFallbacks.rewriteUnmapped(particleMappings, particle);
            }
         });
         observe(mappings, ClientboundPackets26_3.UPDATE_MOB_EFFECT, wrapper -> {
            int entity = wrapper.passthrough(Types.VAR_INT);
            int effect = wrapper.passthrough(Types.VAR_INT);
            ViaModernEntityProtocol.Storage state = storage(wrapper.user());
            publishEffect(wrapper.user(), state, state.effect(entity, effect, true));
         });
         observe(mappings, ClientboundPackets26_3.REMOVE_MOB_EFFECT, wrapper -> {
            int entity = wrapper.passthrough(Types.VAR_INT);
            int effect = wrapper.passthrough(Types.VAR_INT);
            ViaModernEntityProtocol.Storage state = storage(wrapper.user());
            publishEffect(wrapper.user(), state, state.effect(entity, effect, false));
         });
         observe(mappings, ClientboundPackets26_3.LOGIN, wrapper -> resetEffects(wrapper.user()));
         observe(mappings, ClientboundPackets26_3.RESPAWN, wrapper -> resetEffects(wrapper.user()));
         installed = true;
      }
   }

   private static void installEntityIdentityObservers(Field mappingField) throws IllegalAccessException {
      for (Protocol protocol : Via.getManager().getProtocolManager().getProtocols()) {
         if (protocol instanceof AbstractProtocol && protocol.getMappingData() != null && protocol.getMappingData().getEntityMappings() != null) {
            Map<State, ?> packetTypes = protocol.getPacketTypesProvider().unmappedClientboundPacketTypes();
            Object play = packetTypes == null ? null : packetTypes.get(State.PLAY);
            if (play instanceof PacketTypeMap) {
               PacketTypeMap<?> types = (PacketTypeMap<?>)play;
               PacketType spawn = types.typeByName("ADD_ENTITY");
               if (spawn == null) {
                  spawn = types.typeByName("SPAWN_ENTITY");
               }

               if (spawn != null) {
                  PacketMappings packetMappings = (PacketMappings)mappingField.get(protocol);
                  PacketMapping mapping = packetMappings.mappedPacket(State.PLAY, spawn.getId());
                  if (mapping != null) {
                     PacketHandler original = mapping.handler();
                     Protocol sourceProtocol = protocol;
                     mapping.setHandler(wrapper -> {
                        if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                           int id = wrapper.passthrough(Types.VAR_INT);
                           wrapper.passthrough(Types.UUID);
                           int type = wrapper.passthrough(Types.VAR_INT);
                           String name = sourceProtocol.getMappingData().getEntityMappings().identifier(type);
                           if (name != null) {
                              int rank = sourceProtocol.getServerVersion() == null ? 0 : sourceProtocol.getServerVersion().getVersion();
                              String sourceName = name.replace("minecraft:", "");
                              storage(wrapper.user()).entities.compute(id, (entity, old) -> sourceVisual(old, sourceName, rank));
                           }

                           wrapper.resetReader();
                        }

                        if (original != null) {
                           original.handle(wrapper);
                        }
                     });
                     PacketType remove = types.typeByName("REMOVE_ENTITIES");
                     if (remove != null) {
                        PacketMapping removeMapping = packetMappings.mappedPacket(State.PLAY, remove.getId());
                        if (removeMapping != null) {
                           PacketHandler removeOriginal = removeMapping.handler();
                           removeMapping.setHandler(wrapper -> {
                              if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                                 removeEntities(wrapper);
                                 wrapper.resetReader();
                              }

                              if (removeOriginal != null) {
                                 removeOriginal.handle(wrapper);
                              }
                           });
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void installNativeWindChargeSpawn(Field mappingField) throws IllegalAccessException {
      Protocol1_9To1_8 rewind = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
      if (rewind == null) {
         throw new IllegalStateException("Missing native wind-charge spawn boundary");
      }

      PacketMappings mappings = (PacketMappings)mappingField.get(rewind);
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, ClientboundPackets1_9.ADD_ENTITY.getId());
      if (mapping == null) {
         throw new IllegalStateException("Missing Rewind ADD_ENTITY mapping");
      }

      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (original != null) {
            original.handle(wrapper);
         }

         if (!wrapper.isCancelled() && ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
            ViaModernEntityProtocol.Storage state = wrapper.user().get(ViaModernEntityProtocol.Storage.class);
            ViaModernEntityProtocol.Visual visual = state == null ? null : state.entities.get(wrapper.get(Types.VAR_INT, 0));
            if (visual != null && (visual.kind.equals("wind_charge") || visual.kind.equals("breeze_wind_charge"))) {
               wrapper.set(Types.BYTE, 0, (byte)61);
            }
         }
      });
   }

   private static void removeEntities(PacketWrapper wrapper) {
      for (int id : wrapper.passthrough(Types.VAR_INT_ARRAY_PRIMITIVE)) {
         ViaModernEntityProtocol.Storage state = storage(wrapper.user());
         state.entities.remove(id);
         publishEffect(wrapper.user(), state, state.removeEffects(id));
      }
   }

   static ViaModernEntityProtocol.Visual sourceVisual(ViaModernEntityProtocol.Visual previous, String kind, int protocolVersion) {
      return previous != null && protocolVersion <= previous.sourceVersion ? previous : new ViaModernEntityProtocol.Visual(kind, protocolVersion);
   }

   private static void observe(PacketMappings mappings, ClientboundPackets26_3 type, PacketHandler observer) {
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
      if (mapping == null) {
         throw new IllegalStateException("Missing entity mapping " + type);
      }

      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
            try {
               observer.handle(wrapper);
            } catch (Exception failure) {
               ViaClient.LOGGER.debug("Modern {} observer kept the normal mapping: {}", new Object[]{type, failure.toString()});
            } finally {
               wrapper.resetReader();
            }
         }

         if (original != null) {
            original.handle(wrapper);
         }
      });
   }

   static ViaModernEntityProtocol.Storage storage(UserConnection user) {
      synchronized (user) {
         ViaModernEntityProtocol.Storage storage = user.get(ViaModernEntityProtocol.Storage.class);
         if (storage == null) {
            storage = new ViaModernEntityProtocol.Storage();
            user.put(storage);
         }

         return storage;
      }
   }

   public static ViaModernEntityProtocol.Visual visual(Entity entity) {
      if (entity == null) {
         return null;
      } else {
         ViaSession session = ViaClient.currentSession();
         if (session != null && ViaNativePlayerState.usesModernCollisionShapes(session.user)) {
            ViaModernEntityProtocol.Storage storage = session.user.get(ViaModernEntityProtocol.Storage.class);
            return storage == null ? null : storage.entities.get(entity.func_145782_y());
         } else {
            return null;
         }
      }
   }

   public static boolean attachedRocket(Entity entity) {
      ViaModernEntityProtocol.Visual v = visual(entity);
      return v != null && v.kind.equals("firework_rocket") && v.attached >= 0;
   }

   public static boolean tickRocket(EntityFireworkRocket rocket) {
      ViaModernEntityProtocol.Visual visual = visual(rocket);
      if (visual != null && visual.kind.equals("firework_rocket") && visual.attached >= 0) {
         Entity target = rocket.field_70170_p.func_73045_a(visual.attached);
         if (target == null) {
            return false;
         }

         rocket.func_70030_z();
         if (target == Minecraft.func_71410_x().field_71439_g && target instanceof EntityPlayerSP && ViaElytraState.flying((EntityPlayerSP)target)) {
            ViaElytraPhysics.Vector boosted = rocketBoost(
               new ViaElytraPhysics.Vector(target.field_70159_w, target.field_70181_x, target.field_70179_y),
               ViaElytraPhysics.look(target.field_70125_A, target.field_70177_z)
            );
            target.field_70159_w = boosted.x;
            target.field_70181_x = boosted.y;
            target.field_70179_y = boosted.z;
         }

         rocket.func_70107_b(target.field_70165_t, target.field_70163_u, target.field_70161_v);
         rocket.field_70159_w = target.field_70159_w;
         rocket.field_70181_x = target.field_70181_x;
         rocket.field_70179_y = target.field_70179_y;
         return true;
      } else {
         return false;
      }
   }

   static ViaElytraPhysics.Vector rocketBoost(ViaElytraPhysics.Vector movement, ViaElytraPhysics.Vector look) {
      return movement.add(
         look.x * 0.1 + (look.x * 1.5 - movement.x) * 0.5, look.y * 0.1 + (look.y * 1.5 - movement.y) * 0.5, look.z * 0.1 + (look.z * 1.5 - movement.z) * 0.5
      );
   }

   private static void resetEffects(UserConnection user) {
      ViaModernEntityProtocol.Storage state = storage(user);
      state.entities.clear();
      publishEffect(user, state, state.resetEffects());
   }

   private static void publishEffect(UserConnection user, ViaModernEntityProtocol.Storage state, ViaModernEntityProtocol.EffectUpdate update) {
      if (update != null) {
         Minecraft minecraft = Minecraft.func_71410_x();
         if (minecraft != null) {
            minecraft.func_152344_a(() -> {
               if (ViaOffhandBridge.connection() == user && minecraft.field_71441_e != null && user.get(ViaModernEntityProtocol.Storage.class) == state) {
                  state.applyEffect(update, minecraft.field_71441_e);
               } else {
                  state.pendingEffects.remove(update);
               }
            });
         }
      }
   }

   static boolean hasFlightEffect(UserConnection user, int entity, int mask, Object world) {
      ViaModernEntityProtocol.Storage state = user.get(ViaModernEntityProtocol.Storage.class);
      Integer flags = state != null && state.effectWorld == world ? state.flightEffects.get(entity) : null;
      return flags != null && (flags & mask) != 0;
   }

   static final class EffectUpdate {
      final long epoch;
      final int entity;
      final int mask;
      final int kind;
      final boolean add;

      EffectUpdate(long epoch, int entity, int mask, int kind, boolean add) {
         this.epoch = epoch;
         this.entity = entity;
         this.mask = mask;
         this.kind = kind;
         this.add = add;
      }
   }

   static final class Storage implements StorableObject {
      final ConcurrentHashMap<Integer, ViaModernEntityProtocol.Visual> entities = new ConcurrentHashMap<>();
      final ConcurrentLinkedQueue<ViaModernParticleBridge.Event> modernParticles = new ConcurrentLinkedQueue<>();
      final Map<Integer, Integer> flightEffects = new HashMap<>();
      final ConcurrentLinkedQueue<ViaModernEntityProtocol.EffectUpdate> pendingEffects = new ConcurrentLinkedQueue<>();
      private volatile long sourceEpoch;
      private long appliedEpoch = -1L;
      private Object effectWorld;

      synchronized ViaModernEntityProtocol.EffectUpdate effect(int entity, int effect, boolean add) {
         int mask = effect == 24 ? 1 : (effect == 27 ? 2 : 0);
         return mask == 0 ? null : this.offer(new ViaModernEntityProtocol.EffectUpdate(this.sourceEpoch, entity, mask, 0, add));
      }

      synchronized ViaModernEntityProtocol.EffectUpdate removeEffects(int entity) {
         return this.offer(new ViaModernEntityProtocol.EffectUpdate(this.sourceEpoch, entity, 0, 1, false));
      }

      synchronized ViaModernEntityProtocol.EffectUpdate resetEffects() {
         this.modernParticles.clear();
         return this.offer(new ViaModernEntityProtocol.EffectUpdate(++this.sourceEpoch, 0, 0, 2, false));
      }

      private ViaModernEntityProtocol.EffectUpdate offer(ViaModernEntityProtocol.EffectUpdate update) {
         this.pendingEffects.offer(update);
         return update;
      }

      void applyEffect(ViaModernEntityProtocol.EffectUpdate update, Object world) {
         this.pendingEffects.remove(update);
         if (update.epoch >= this.appliedEpoch) {
            if (this.appliedEpoch != update.epoch || update.kind == 2) {
               this.flightEffects.clear();
               this.effectWorld = null;
               this.appliedEpoch = update.epoch;
            }

            if (update.kind != 2) {
               if (this.effectWorld == null) {
                  this.effectWorld = world;
               }

               if (this.effectWorld == world) {
                  if (update.kind == 1) {
                     this.flightEffects.remove(update.entity);
                  } else {
                     Integer old = this.flightEffects.get(update.entity);
                     int value = old == null ? 0 : old;
                     value = update.add ? value | update.mask : value & ~update.mask;
                     if (value == 0) {
                        this.flightEffects.remove(update.entity);
                     } else {
                        this.flightEffects.put(update.entity, value);
                     }
                  }
               }
            }
         }
      }
   }

   public static final class Visual {
      public final String kind;
      final int sourceVersion;
      public volatile int attached = -1;

      Visual(String kind) {
         this(kind, 0);
      }

      Visual(String kind, int sourceVersion) {
         this.kind = kind;
         this.sourceVersion = sourceVersion;
      }
   }
}
