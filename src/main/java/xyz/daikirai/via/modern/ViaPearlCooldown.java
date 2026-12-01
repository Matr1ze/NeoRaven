package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viabackwards.api.BackwardsProtocol;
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
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.packet.ClientboundPackets1_21_2;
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

/** Item/group cooldowns lost by legacy translation, with native pearl and wind-charge prediction. */
public final class ViaPearlCooldown {
    static final String PEARL = "minecraft:ender_pearl";
    static final String WIND_CHARGE = "minecraft:wind_charge";
    private static final String BACKUP = "VB|Protocol1_21_2To1_21|inconvertible_data";
    private static boolean installed;
    private ViaPearlCooldown() { }

    static void install() throws ReflectiveOperationException {
        if (installed) return;
        Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
        field.setAccessible(true);
        Protocol1_9To1_8 legacy = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        PacketMappings old = (PacketMappings) field.get(legacy);
        observe(old, ClientboundPackets1_9.COOLDOWN.getId(), wrapper -> {
            int item = wrapper.passthrough(Types.VAR_INT);
            int ticks = wrapper.passthrough(Types.VAR_INT);
            // Older paths have no named registry. Read before Rewind substitutes/cancels items.
            if (numericBoundary(wrapper.user()) == legacy) {
                String name = ViaModernItemModels.legacyIdentifier(item);
                if (name == null && Item.getItemById(item) != null)
                    name = Item.itemRegistry.getNameForObject(Item.getItemById(item)).toString();
                if (name != null) storage(wrapper.user()).receive(name, ticks);
            }
        });
        // Capture at the server's first named registry, before e.g. wind_charge becomes snowball.
        // Every later mapping remains responsible for the actual wire packet and cancellation.
        for (Protocol<?, ?, ?, ?> protocol : Via.getManager().getProtocolManager().getProtocols()) {
            if (!namedBoundary(protocol)) continue;
            PacketType type = protocol.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "COOLDOWN");
            PacketMappings mappings = (PacketMappings) field.get(protocol);
            observe(mappings, type.getId(), wrapper -> {
                if (numericBoundary(wrapper.user()) != protocol) return;
                int item = wrapper.passthrough(Types.VAR_INT);
                int ticks = wrapper.passthrough(Types.VAR_INT);
                String name = protocol.getMappingData().getFullItemMappings().identifier(item);
                if (name != null) storage(wrapper.user()).receive(name, ticks);
            });
        }
        observe(old, ClientboundPackets1_9.LOGIN.getId(), wrapper -> storage(wrapper.user()).reset());
        observe(old, ClientboundPackets1_9.RESPAWN.getId(), wrapper -> storage(wrapper.user()).reset());
        Protocol1_21_2To1_21 modern = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
        observe((PacketMappings) field.get(modern), ClientboundPackets1_21_2.COOLDOWN.getId(), wrapper -> {
            String group = wrapper.passthrough(Types.STRING);
            int ticks = wrapper.passthrough(Types.VAR_INT);
            storage(wrapper.user()).receive(group, ticks);
        });
        installed = true;
    }

    private static void observe(PacketMappings mappings, int id, PacketHandler handler) {
        PacketMapping mapping = mappings.mappedPacket(State.PLAY, id);
        if (mapping == null) throw new IllegalStateException("Missing item cooldown mapping " + id);
        PacketHandler original = mapping.handler();
        mapping.setHandler(wrapper -> {
            if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                handler.handle(wrapper);
                wrapper.resetReader();
            }
            if (original != null) original.handle(wrapper);
        });
    }

    private static boolean namedBoundary(Protocol<?, ?, ?, ?> protocol) {
        if (!(protocol instanceof BackwardsProtocol) || protocol.getMappingData() == null
                || protocol.getMappingData().getFullItemMappings() == null) return false;
        PacketType type = protocol.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "COOLDOWN");
        return type != null;
    }

    private static Protocol<?, ?, ?, ?> numericBoundary(UserConnection user) {
        if (user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_2)) return null;
        for (Protocol<?, ?, ?, ?> protocol : user.getProtocolInfo().getPipeline().reversedPipes())
            if (namedBoundary(protocol) || protocol instanceof Protocol1_9To1_8) return protocol;
        return null;
    }

    static Storage storage(UserConnection user) {
        synchronized (user) {
            Storage state = user.get(Storage.class);
            if (state == null) { state = new Storage(); user.put(state); }
            return state;
        }
    }

    static boolean pearl(ItemStack stack) {
        return PEARL.equals(identity(stack));
    }

    static String identity(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0 || stack.getItem() == null) return null;
        String source = ViaModernItemModels.sourceIdentifier(stack);
        return source != null ? source : Item.itemRegistry.getNameForObject(stack.getItem()).toString();
    }

    static boolean projectile(ItemStack stack) {
        String name = identity(stack);
        return PEARL.equals(name) || WIND_CHARGE.equals(name);
    }

    private static UserConnection connection(EntityPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.stackSize <= 0) return null;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer != player || mc.theWorld == null || player.worldObj != mc.theWorld) return null;
        return ViaOffhandBridge.connection();
    }

    static boolean ready(EntityPlayer player, ItemStack stack) {
        UserConnection user = connection(player, stack);
        return user != null && projectile(stack) && !player.isSpectator() && storage(user).fraction(group(stack), 0F) <= 0F;
    }

    public static boolean coolingDown(EntityPlayer player, ItemStack stack) {
        UserConnection user = connection(player, stack);
        return user != null && storage(user).fraction(group(stack), 0F) > 0F;
    }

    /** Called at the actual air-use callback, before the last projectile can be consumed. */
    public static void predict(EntityPlayer player, ItemStack stack) {
        UserConnection user = connection(player, stack);
        if (user != null && projectile(stack) && !player.isSpectator()) storage(user).start(group(stack), predictionTicks(stack));
    }

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        UserConnection user = ViaOffhandBridge.connection();
        if (user != null && mc != null && mc.theWorld != null && mc.thePlayer != null) storage(user).tick();
    }

    public static float fraction(ItemStack stack, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        UserConnection user = mc == null ? null : connection(mc.thePlayer, stack);
        return user == null ? 0F : storage(user).fraction(group(stack), partialTicks);
    }

    private static NBTTagCompound component(ItemStack stack) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        if (tag == null || !tag.hasKey(BACKUP, 10)) return null;
        NBTTagCompound backup = tag.getCompoundTag(BACKUP);
        return backup.hasKey("use_cooldown", 10) ? backup.getCompoundTag("use_cooldown") : null;
    }

    static String group(ItemStack stack) {
        NBTTagCompound component = component(stack);
        String value = component == null ? "" : component.getString("cooldown_group");
        return value.isEmpty() ? identity(stack) : normalize(value);
    }

    static int predictionTicks(ItemStack stack) {
        NBTTagCompound component = component(stack);
        int fallback = pearl(stack) ? 20 : WIND_CHARGE.equals(identity(stack)) ? 10 : 0;
        if (component == null || !component.hasKey("seconds", 99)) return fallback;
        float seconds = component.getFloat("seconds");
        return Float.isNaN(seconds) || Float.isInfinite(seconds) || seconds < 0F ? fallback : (int) (seconds * 20F);
    }

    private static String normalize(String group) { return group.indexOf(':') < 0 ? "minecraft:" + group : group; }

    /** Only the game thread advances ticks; network updates are applied at its next tick. */
    static final class Storage implements StorableObject {
        private final Map<String, Entry> cooldowns = new HashMap<String, Entry>();
        private final ArrayDeque<Update> pending = new ArrayDeque<Update>();
        private long ticks;
        synchronized void receive(String group, int duration) {
            if (pending.size() == 4096) pending.removeFirst();
            pending.addLast(new Update(normalize(group), duration));
        }
        synchronized void tick() {
            ++ticks;
            Iterator<Entry> it = cooldowns.values().iterator();
            while (it.hasNext()) if (it.next().end <= ticks) it.remove();
            while (!pending.isEmpty()) {
                Update update = pending.removeFirst();
                start(update.group, update.duration);
            }
        }
        synchronized void start(String group, int duration) {
            if (duration <= 0) cooldowns.remove(group);
            else cooldowns.put(group, new Entry(ticks, ticks + duration));
        }
        synchronized float fraction(String group, float partialTicks) {
            Entry entry = cooldowns.get(group);
            if (entry == null) return 0F;
            float partial = Float.isNaN(partialTicks) ? 0F : Math.max(0F, Math.min(1F, partialTicks));
            return Math.max(0F, Math.min(1F, (entry.end - ticks - partial) / (float) (entry.end - entry.start)));
        }
        synchronized void reset() { cooldowns.clear(); pending.clear(); }
    }
    private static final class Entry {
        final long start, end;
        Entry(long start, long end) { this.start = start; this.end = end; }
    }
    private static final class Update {
        final String group;
        final int duration;
        Update(String group, int duration) { this.group = group; this.duration = duration; }
    }
}
