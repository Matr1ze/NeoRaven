package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.packet.ClientboundPackets1_21_2;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

public final class ViaPearlCooldown {
   static final String PEARL = "minecraft:ender_pearl";
   static final String WIND_CHARGE = "minecraft:wind_charge";
   private static final String BACKUP = "VB|Protocol1_21_2To1_21|inconvertible_data";
   private static boolean installed;

   private ViaPearlCooldown() {
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
         field.setAccessible(true);
         Protocol1_9To1_8 legacy = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
         PacketMappings old = (PacketMappings)field.get(legacy);
         observe(old, ClientboundPackets1_9.COOLDOWN.getId(), wrapper -> {
            int item = wrapper.passthrough(Types.VAR_INT);
            int ticks = wrapper.passthrough(Types.VAR_INT);
            if (numericBoundary(wrapper.user()) == legacy) {
               String name = ViaModernItemModels.legacyIdentifier(item);
               if (name == null && Item.func_150899_d(item) != null) {
                  name = ((ResourceLocation)Item.field_150901_e.func_177774_c(Item.func_150899_d(item))).toString();
               }

               if (name != null) {
                  storage(wrapper.user()).receive(name, ticks);
               }
            }
         });

         for (Protocol<?, ?, ?, ?> protocol : Via.getManager().getProtocolManager().getProtocols()) {
            if (namedBoundary(protocol)) {
               PacketType type = protocol.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "COOLDOWN");
               PacketMappings mappings = (PacketMappings)field.get(protocol);
               observe(mappings, type.getId(), wrapper -> {
                  if (numericBoundary(wrapper.user()) == protocol) {
                     int item = wrapper.passthrough(Types.VAR_INT);
                     int ticks = wrapper.passthrough(Types.VAR_INT);
                     String name = protocol.getMappingData().getFullItemMappings().identifier(item);
                     if (name != null) {
                        storage(wrapper.user()).receive(name, ticks);
                     }
                  }
               });
            }
         }

         observe(old, ClientboundPackets1_9.LOGIN.getId(), wrapper -> storage(wrapper.user()).reset());
         observe(old, ClientboundPackets1_9.RESPAWN.getId(), wrapper -> storage(wrapper.user()).reset());
         Protocol1_21_2To1_21 modern = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
         observe((PacketMappings)field.get(modern), ClientboundPackets1_21_2.COOLDOWN.getId(), wrapper -> {
            String group = wrapper.passthrough(Types.STRING);
            int ticks = wrapper.passthrough(Types.VAR_INT);
            storage(wrapper.user()).receive(group, ticks);
         });
         installed = true;
      }
   }

   private static void observe(PacketMappings mappings, int id, PacketHandler handler) {
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, id);
      if (mapping == null) {
         throw new IllegalStateException("Missing item cooldown mapping " + id);
      }

      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
            handler.handle(wrapper);
            wrapper.resetReader();
         }

         if (original != null) {
            original.handle(wrapper);
         }
      });
   }

   private static boolean namedBoundary(Protocol<?, ?, ?, ?> protocol) {
      if (protocol instanceof BackwardsProtocol && protocol.getMappingData() != null && protocol.getMappingData().getFullItemMappings() != null) {
         PacketType type = protocol.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "COOLDOWN");
         return type != null;
      } else {
         return false;
      }
   }

   private static Protocol<?, ?, ?, ?> numericBoundary(UserConnection user) {
      if (user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_2)) {
         return null;
      }

      for (Protocol<?, ?, ?, ?> protocol : user.getProtocolInfo().getPipeline().reversedPipes()) {
         if (namedBoundary(protocol) || protocol instanceof Protocol1_9To1_8) {
            return protocol;
         }
      }

      return null;
   }

   static ViaPearlCooldown.Storage storage(UserConnection user) {
      synchronized (user) {
         ViaPearlCooldown.Storage state = user.get(ViaPearlCooldown.Storage.class);
         if (state == null) {
            state = new ViaPearlCooldown.Storage();
            user.put(state);
         }

         return state;
      }
   }

   static boolean pearl(ItemStack stack) {
      return "minecraft:ender_pearl".equals(identity(stack));
   }

   static String identity(ItemStack stack) {
      if (stack != null && stack.field_77994_a > 0 && stack.func_77973_b() != null) {
         String source = ViaModernItemModels.sourceIdentifier(stack);
         return source != null ? source : ((ResourceLocation)Item.field_150901_e.func_177774_c(stack.func_77973_b())).toString();
      } else {
         return null;
      }
   }

   static boolean projectile(ItemStack stack) {
      String name = identity(stack);
      return "minecraft:ender_pearl".equals(name) || "minecraft:wind_charge".equals(name);
   }

   private static UserConnection connection(EntityPlayer player, ItemStack stack) {
      if (player != null && stack != null && stack.field_77994_a > 0) {
         Minecraft mc = Minecraft.func_71410_x();
         return mc != null && mc.field_71439_g == player && mc.field_71441_e != null && player.field_70170_p == mc.field_71441_e
            ? ViaOffhandBridge.connection()
            : null;
      } else {
         return null;
      }
   }

   static boolean ready(EntityPlayer player, ItemStack stack) {
      UserConnection user = connection(player, stack);
      return user != null && projectile(stack) && !player.func_175149_v() && storage(user).fraction(group(stack), 0.0F) <= 0.0F;
   }

   public static boolean coolingDown(EntityPlayer player, ItemStack stack) {
      UserConnection user = connection(player, stack);
      return user != null && storage(user).fraction(group(stack), 0.0F) > 0.0F;
   }

   public static void predict(EntityPlayer player, ItemStack stack) {
      UserConnection user = connection(player, stack);
      if (user != null && projectile(stack) && !player.func_175149_v()) {
         storage(user).start(group(stack), predictionTicks(stack));
      }
   }

   public static void tick() {
      Minecraft mc = Minecraft.func_71410_x();
      UserConnection user = ViaOffhandBridge.connection();
      if (user != null && mc != null && mc.field_71441_e != null && mc.field_71439_g != null) {
         storage(user).tick();
      }
   }

   public static float fraction(ItemStack stack, float partialTicks) {
      Minecraft mc = Minecraft.func_71410_x();
      UserConnection user = mc == null ? null : connection(mc.field_71439_g, stack);
      return user == null ? 0.0F : storage(user).fraction(group(stack), partialTicks);
   }

   private static NBTTagCompound component(ItemStack stack) {
      NBTTagCompound tag = stack == null ? null : stack.func_77978_p();
      if (tag != null && tag.func_150297_b("VB|Protocol1_21_2To1_21|inconvertible_data", 10)) {
         NBTTagCompound backup = tag.func_74775_l("VB|Protocol1_21_2To1_21|inconvertible_data");
         return backup.func_150297_b("use_cooldown", 10) ? backup.func_74775_l("use_cooldown") : null;
      } else {
         return null;
      }
   }

   static String group(ItemStack stack) {
      NBTTagCompound component = component(stack);
      String value = component == null ? "" : component.func_74779_i("cooldown_group");
      return value.isEmpty() ? identity(stack) : normalize(value);
   }

   static int predictionTicks(ItemStack stack) {
      NBTTagCompound component = component(stack);
      int fallback = pearl(stack) ? 20 : ("minecraft:wind_charge".equals(identity(stack)) ? 10 : 0);
      if (component != null && component.func_150297_b("seconds", 99)) {
         float seconds = component.func_74760_g("seconds");
         return !Float.isNaN(seconds) && !Float.isInfinite(seconds) && !(seconds < 0.0F) ? (int)(seconds * 20.0F) : fallback;
      } else {
         return fallback;
      }
   }

   private static String normalize(String group) {
      return group.indexOf(58) < 0 ? "minecraft:" + group : group;
   }

   private static final class Entry {
      final long start;
      final long end;

      Entry(long start, long end) {
         this.start = start;
         this.end = end;
      }
   }

   static final class Storage implements StorableObject {
      private final Map<String, ViaPearlCooldown.Entry> cooldowns = new HashMap<>();
      private final ArrayDeque<ViaPearlCooldown.Update> pending = new ArrayDeque<>();
      private long ticks;

      synchronized void receive(String group, int duration) {
         if (this.pending.size() == 4096) {
            this.pending.removeFirst();
         }

         this.pending.addLast(new ViaPearlCooldown.Update(ViaPearlCooldown.normalize(group), duration));
      }

      synchronized void tick() {
         this.ticks++;
         Iterator<ViaPearlCooldown.Entry> it = this.cooldowns.values().iterator();

         while (it.hasNext()) {
            if (it.next().end <= this.ticks) {
               it.remove();
            }
         }

         while (!this.pending.isEmpty()) {
            ViaPearlCooldown.Update update = this.pending.removeFirst();
            this.start(update.group, update.duration);
         }
      }

      synchronized void start(String group, int duration) {
         if (duration <= 0) {
            this.cooldowns.remove(group);
         } else {
            this.cooldowns.put(group, new ViaPearlCooldown.Entry(this.ticks, this.ticks + duration));
         }
      }

      synchronized float fraction(String group, float partialTicks) {
         ViaPearlCooldown.Entry entry = this.cooldowns.get(group);
         if (entry == null) {
            return 0.0F;
         }

         float partial = Float.isNaN(partialTicks) ? 0.0F : Math.max(0.0F, Math.min(1.0F, partialTicks));
         return Math.max(0.0F, Math.min(1.0F, ((float)(entry.end - this.ticks) - partial) / (float)(entry.end - entry.start)));
      }

      synchronized void reset() {
         this.cooldowns.clear();
         this.pending.clear();
      }
   }

   private static final class Update {
      final String group;
      final int duration;

      Update(String group, int duration) {
         this.group = group;
         this.duration = duration;
      }
   }
}
