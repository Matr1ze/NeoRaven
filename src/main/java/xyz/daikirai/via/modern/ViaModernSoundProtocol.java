package xyz.daikirai.via.modern;

import com.google.gson.Gson;
import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.ClientboundPacketType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.exception.InformativeException;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

public final class ViaModernSoundProtocol {
   private static final String[] SOURCES = new String[]{"master", "music", "record", "weather", "block", "hostile", "neutral", "player", "ambient", "voice"};
   private static final Set<String> CATALOG = loadCatalog();
   private static boolean installed;

   private ViaModernSoundProtocol() {
   }

   private static Set<String> loadCatalog() {
      try (InputStream stream = ViaModernSoundProtocol.class.getResourceAsStream("/assets/boop/modern_sound_catalog.json")) {
         if (stream == null) {
            throw new IllegalStateException("Missing modern sound catalog");
         }

         String[] names = (String[])new Gson().fromJson(new InputStreamReader(stream, "UTF-8"), String[].class);
         return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(names)));
      } catch (Exception failure) {
         throw new IllegalStateException("Cannot load modern sound catalog", failure);
      }
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         ViaWindChargeExplosionProtocol.install();
         Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
         if (protocol != null && protocol.getMappingData().getFullSoundMappings() != null) {
            Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
            field.setAccessible(true);
            PacketMappings mappings = (PacketMappings)field.get(protocol);
            intercept(mappings, ClientboundPackets26_3.SOUND, wrapper -> readSound(protocol, wrapper, false));
            intercept(mappings, ClientboundPackets26_3.SOUND_ENTITY, wrapper -> readSound(protocol, wrapper, true));
            intercept(mappings, ClientboundPackets26_3.ENTITY_EVENT, wrapper -> {
               int entity = wrapper.passthrough(Types.INT);
               byte event = wrapper.passthrough(Types.BYTE);
               if (event == 35) {
                  publish(wrapper.user(), storage(wrapper.user()).statusSound("item.totem.use", entity));
                  wrapper.cancel();
               }
            });
            intercept(mappings, ClientboundPackets26_3.STOP_SOUND, wrapper -> {
               byte flags = wrapper.passthrough(Types.BYTE);
               int source = (flags & 1) != 0 ? wrapper.passthrough(Types.VAR_INT) : -1;
               String name = (flags & 2) != 0 ? normalize(wrapper.passthrough(Types.STRING)) : null;
               publish(wrapper.user(), storage(wrapper.user()).stop(name, source));
            });
            intercept(mappings, ClientboundPackets26_3.LOGIN, wrapper -> reset(wrapper.user()));
            intercept(mappings, ClientboundPackets26_3.RESPAWN, wrapper -> reset(wrapper.user()));
            installed = true;
         } else {
            throw new IllegalStateException("Missing 26.3 sound identifiers");
         }
      }
   }

   private static void readSound(Protocol26_3To26_2 protocol, PacketWrapper wrapper, boolean entitySound) throws InformativeException {
      Holder<SoundEvent> holder = wrapper.passthrough(Types.SOUND_EVENT);
      String name = normalize(holder.hasId() ? protocol.getMappingData().getFullSoundMappings().identifier(holder.id()) : holder.value().identifier());
      if (CATALOG.contains(name)) {
         int source = wrapper.passthrough(Types.VAR_INT);
         int entity = -1;
         double x = 0.0;
         double y = 0.0;
         double z = 0.0;
         if (entitySound) {
            entity = wrapper.passthrough(Types.VAR_INT);
         } else {
            x = wrapper.passthrough(Types.INT).intValue() / 8.0F;
            y = wrapper.passthrough(Types.INT).intValue() / 8.0F;
            z = wrapper.passthrough(Types.INT).intValue() / 8.0F;
         }

         float volume = wrapper.passthrough(Types.FLOAT);
         float pitch = wrapper.passthrough(Types.FLOAT);
         wrapper.passthrough(Types.LONG);
         publish(wrapper.user(), storage(wrapper.user()).offer(name, source, entity, x, y, z, volume, pitch));
         wrapper.cancel();
      }
   }

   static void windBurst(UserConnection user, String name, double x, double y, double z) {
      Minecraft mc = Minecraft.func_71410_x();
      float pitch = (1.0F + (mc.field_71441_e.field_73012_v.nextFloat() - mc.field_71441_e.field_73012_v.nextFloat()) * 0.2F) * 0.7F;
      ISound sound = new PositionedSoundRecord(location(name, 4), 4.0F, pitch, (float)x, (float)y, (float)z);
      mc.func_147118_V().func_147682_a(sound);
      storage(user).playing.add(new ViaModernSoundProtocol.Playing(name, 4, sound));
   }

   private static void intercept(PacketMappings mappings, ClientboundPackets26_3 type, PacketHandler handler) {
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
      if (mapping == null) {
         Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
         ClientboundPacketType output = protocol.getPacketTypesProvider().mappedClientboundType(State.PLAY, type.name());
         if (output == null) {
            throw new IllegalStateException("Missing modern sound output type " + type);
         }

         mapping = PacketMapping.of(output, null);
         mappings.addMapping(State.PLAY, type.getId(), mapping);
      }

      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (ViaNativePlayerState.usesModernTerrainPhysics(wrapper.user())) {
            handler.handle(wrapper);
            if (wrapper.isCancelled()) {
               return;
            }

            wrapper.resetReader();
         }

         if (original != null) {
            original.handle(wrapper);
         }
      });
   }

   static String normalize(String name) {
      return name != null && name.startsWith("minecraft:") ? name.substring(10) : name;
   }

   static boolean supports(String name) {
      return CATALOG.contains(normalize(name));
   }

   public static void localUse(EntityPlayer player, ItemStack stack) {
      localSpearSound(player, stack, "use");
      localSpyglassSound(player, stack, "item.spyglass.use");
   }

   public static void localStopUsing(EntityPlayer player, ItemStack stack) {
      localSpyglassSound(player, stack, "item.spyglass.stop_using");
   }

   private static void localSpyglassSound(EntityPlayer player, ItemStack stack, String name) {
      Minecraft mc = Minecraft.func_71410_x();
      UserConnection user = ViaOffhandBridge.connection();
      if (mc != null
         && player != null
         && player == mc.field_71439_g
         && player.field_70170_p == mc.field_71441_e
         && user != null
         && ViaModernItemUsePhysics.isSpyglass(stack)) {
         ISound sound = new PositionedSoundRecord(
            location(name, 7), 1.0F, 1.0F, (float)player.field_70165_t, (float)player.field_70163_u, (float)player.field_70161_v
         );
         mc.func_147118_V().func_147682_a(sound);
         storage(user).playing.add(new ViaModernSoundProtocol.Playing(name, 7, sound));
      }
   }

   public static void localSpearAttack(EntityPlayer player, ItemStack stack) {
      localSpearSound(player, stack, "attack");
   }

   private static void localSpearSound(EntityPlayer player, ItemStack stack, String action) {
      Minecraft mc = Minecraft.func_71410_x();
      UserConnection user = ViaOffhandBridge.connection();
      if (mc != null
         && player == mc.field_71439_g
         && player.field_70170_p == mc.field_71441_e
         && ViaNativePlayerState.usesModernTerrainPhysics(user)
         && ViaModernItemUsePhysics.isSpear(stack)) {
         String name = spearSound(stack, action);
         ViaModernSoundProtocol.Storage state = storage(user);
         ISound sound = new PositionedSoundRecord(
            location(name, 7), 1.0F, 1.0F, (float)player.field_70165_t, (float)player.field_70163_u, (float)player.field_70161_v
         );
         mc.func_147118_V().func_147682_a(sound);
         state.playing.add(new ViaModernSoundProtocol.Playing(name, 7, sound));
      }
   }

   static String spearSound(ItemStack stack, String action) {
      return (stack.func_77978_p().func_74762_e("VB|Protocol1_21_11To1_21_9|id") == 1296 ? "item.spear_wood." : "item.spear.") + action;
   }

   static ResourceLocation location(String name, int source) {
      int category = source >= 0 && source < SOURCES.length ? source : 7;
      return new ResourceLocation("boop", "modern." + SOURCES[category] + "." + normalize(name));
   }

   static ViaModernSoundProtocol.Storage storage(UserConnection user) {
      synchronized (user) {
         ViaModernSoundProtocol.Storage state = user.get(ViaModernSoundProtocol.Storage.class);
         if (state == null) {
            state = new ViaModernSoundProtocol.Storage();
            user.put(state);
         }

         return state;
      }
   }

   private static void reset(UserConnection user) {
      publish(user, storage(user).reset());
   }

   private static void publish(UserConnection user, ViaModernSoundProtocol.Event event) {
      ViaModernSoundProtocol.Storage state = storage(user);
      Minecraft mc = Minecraft.func_71410_x();
      if (mc != null) {
         mc.func_152344_a(() -> {
            state.pending.remove(event);
            if (ViaOffhandBridge.connection() == user && user.get(ViaModernSoundProtocol.Storage.class) == state && event.epoch == state.epoch) {
               if (event.kind == 2) {
                  for (ViaModernSoundProtocol.Playing playing : state.playing) {
                     mc.func_147118_V().func_147683_b(playing.sound);
                  }

                  state.playing.clear();
                  state.world = null;
                  ViaModernTotemEffect.clear();
               } else if (mc.field_71441_e != null && state.accepts(event, mc.field_71441_e)) {
                  Iterator<ViaModernSoundProtocol.Playing> iterator = state.playing.iterator();

                  while (iterator.hasNext()) {
                     ViaModernSoundProtocol.Playing playing = iterator.next();
                     if (event.kind != 1 || event.name != null && !event.name.equals(playing.name) || event.source >= 0 && event.source != playing.source) {
                        if (!mc.func_147118_V().func_147692_c(playing.sound)) {
                           iterator.remove();
                        }
                     } else {
                        mc.func_147118_V().func_147683_b(playing.sound);
                        iterator.remove();
                     }
                  }

                  if (event.kind != 1) {
                     Entity entity = event.entity < 0 ? null : mc.field_71441_e.func_73045_a(event.entity);
                     if (event.kind == 3 && entity != null) {
                        ViaModernTotemEffect.onStatus(entity, mc.field_71439_g, mc.field_71441_e);
                     }

                     int source = event.source >= 0 ? event.source : (entity instanceof EntityPlayer ? 7 : (entity instanceof IMob ? 5 : 6));
                     ISound sound = sound(event, entity, source);
                     if (sound != null) {
                        mc.func_147118_V().func_147682_a(sound);
                        state.playing.add(new ViaModernSoundProtocol.Playing(event.name, source, sound));
                     }
                  }
               }
            }
         });
      }
   }

   static ISound sound(ViaModernSoundProtocol.Event event, Entity entity, int source) {
      if (event.entity < 0) {
         return new PositionedSoundRecord(location(event.name, source), event.volume, event.pitch, (float)event.x, (float)event.y, (float)event.z);
      } else if (entity == null) {
         return null;
      } else if (event.kind == 3) {
         return new PositionedSoundRecord(
            location(event.name, source), event.volume, event.pitch, (float)entity.field_70165_t, (float)entity.field_70163_u, (float)entity.field_70161_v
         );
      } else {
         return entity.func_174814_R() ? null : new ViaModernSoundProtocol.EntitySound(location(event.name, source), event.volume, event.pitch, entity);
      }
   }

   private static final class EntitySound extends MovingSound {
      private final Entity entity;
      private final Object world;

      EntitySound(ResourceLocation location, float volume, float pitch, Entity entity) {
         super(location);
         this.entity = entity;
         this.world = entity.field_70170_p;
         this.field_147662_b = volume;
         this.field_147663_c = pitch;
         this.func_73660_a();
      }

      public void func_73660_a() {
         if (!this.entity.field_70128_L && this.entity.field_70170_p == this.world && Minecraft.func_71410_x().field_71441_e == this.world) {
            this.field_147660_d = (float)this.entity.field_70165_t;
            this.field_147661_e = (float)this.entity.field_70163_u;
            this.field_147658_f = (float)this.entity.field_70161_v;
         } else {
            this.field_147668_j = true;
         }
      }
   }

   static final class Event {
      final long epoch;
      final int kind;
      final int source;
      final int entity;
      final String name;
      final double x;
      final double y;
      final double z;
      final float volume;
      final float pitch;

      Event(long epoch, int kind, String name, int source, int entity, double x, double y, double z, float volume, float pitch) {
         this.epoch = epoch;
         this.kind = kind;
         this.name = name;
         this.source = source;
         this.entity = entity;
         this.x = x;
         this.y = y;
         this.z = z;
         this.volume = volume;
         this.pitch = pitch;
      }
   }

   private static final class Playing {
      final String name;
      final int source;
      final ISound sound;

      Playing(String name, int source, ISound sound) {
         this.name = name;
         this.source = source;
         this.sound = sound;
      }
   }

   static final class Storage implements StorableObject {
      final ConcurrentLinkedQueue<ViaModernSoundProtocol.Event> pending = new ConcurrentLinkedQueue<>();
      final List<ViaModernSoundProtocol.Playing> playing = new ArrayList<>();
      volatile long epoch;
      private long appliedEpoch = -1L;
      private Object world;

      synchronized ViaModernSoundProtocol.Event offer(String name, int source, int entity, double x, double y, double z, float volume, float pitch) {
         return this.offer(new ViaModernSoundProtocol.Event(this.epoch, 0, name, source, entity, x, y, z, volume, pitch));
      }

      synchronized ViaModernSoundProtocol.Event stop(String name, int source) {
         return this.offer(new ViaModernSoundProtocol.Event(this.epoch, 1, name, source, -1, 0.0, 0.0, 0.0, 0.0F, 0.0F));
      }

      synchronized ViaModernSoundProtocol.Event reset() {
         return this.offer(new ViaModernSoundProtocol.Event(++this.epoch, 2, null, -1, -1, 0.0, 0.0, 0.0, 0.0F, 0.0F));
      }

      synchronized ViaModernSoundProtocol.Event statusSound(String name, int entity) {
         return this.offer(new ViaModernSoundProtocol.Event(this.epoch, 3, name, -1, entity, 0.0, 0.0, 0.0, 1.0F, 1.0F));
      }

      private ViaModernSoundProtocol.Event offer(ViaModernSoundProtocol.Event event) {
         this.pending.offer(event);
         return event;
      }

      boolean accepts(ViaModernSoundProtocol.Event event, Object nativeWorld) {
         if (event.epoch == this.epoch && nativeWorld != null) {
            if (this.appliedEpoch != this.epoch) {
               this.appliedEpoch = this.epoch;
               this.world = null;
            }

            if (this.world == null) {
               this.world = nativeWorld;
            }

            return this.world == nativeWorld;
         } else {
            return false;
         }
      }
   }
}
