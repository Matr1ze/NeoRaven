package xyz.daikirai.via.modern;

import com.google.gson.Gson;
import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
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

/** Keep bundled modern weapon sounds before Via substitutes or drops them for a 1.8 client. */
public final class ViaModernSoundProtocol {
    private static final String[] SOURCES = {
            "master", "music", "record", "weather", "block", "hostile", "neutral", "player", "ambient", "voice"
    };
    private static final Set<String> CATALOG = loadCatalog();
    private static boolean installed;

    private ViaModernSoundProtocol() { }

    private static Set<String> loadCatalog() {
        try (InputStream stream = ViaModernSoundProtocol.class.getResourceAsStream("/assets/boop/modern_sound_catalog.json")) {
            if (stream == null) throw new IllegalStateException("Missing modern sound catalog");
            String[] names = new Gson().fromJson(new InputStreamReader(stream, "UTF-8"), String[].class);
            return Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(names)));
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot load modern sound catalog", failure);
        }
    }

    static void install() throws ReflectiveOperationException {
        if (installed) return;
        ViaWindChargeExplosionProtocol.install();
        final Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        if (protocol == null || protocol.getMappingData().getFullSoundMappings() == null)
            throw new IllegalStateException("Missing 26.3 sound identifiers");
        Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
        field.setAccessible(true);
        PacketMappings mappings = (PacketMappings) field.get(protocol);
        intercept(mappings, ClientboundPackets26_3.SOUND, wrapper -> readSound(protocol, wrapper, false));
        intercept(mappings, ClientboundPackets26_3.SOUND_ENTITY, wrapper -> readSound(protocol, wrapper, true));
        intercept(mappings, ClientboundPackets26_3.ENTITY_EVENT, wrapper -> {
            int entity = wrapper.passthrough(Types.INT);
            byte event = wrapper.passthrough(Types.BYTE);
            // Vanilla 26.3 plays TOTEM_USE for entity status 35, independently of SOUND packets.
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
            // Still forward STOP_SOUND so other sounds retain the normal downgrade behavior.
        });
        intercept(mappings, ClientboundPackets26_3.LOGIN, wrapper -> reset(wrapper.user()));
        intercept(mappings, ClientboundPackets26_3.RESPAWN, wrapper -> reset(wrapper.user()));
        installed = true;
    }

    private static void readSound(Protocol26_3To26_2 protocol, PacketWrapper wrapper, boolean entitySound) throws com.viaversion.viaversion.exception.InformativeException {
        Holder<SoundEvent> holder = wrapper.passthrough(Types.SOUND_EVENT);
        String name = normalize(holder.hasId() ? protocol.getMappingData().getFullSoundMappings().identifier(holder.id()) : holder.value().identifier());
        if (!CATALOG.contains(name)) return;
        int source = wrapper.passthrough(Types.VAR_INT);
        int entity = -1;
        double x = 0, y = 0, z = 0;
        if (entitySound) entity = wrapper.passthrough(Types.VAR_INT);
        else {
            x = wrapper.passthrough(Types.INT) / 8.0F;
            y = wrapper.passthrough(Types.INT) / 8.0F;
            z = wrapper.passthrough(Types.INT) / 8.0F;
        }
        float volume = wrapper.passthrough(Types.FLOAT), pitch = wrapper.passthrough(Types.FLOAT);
        wrapper.passthrough(Types.LONG); // Source seed is consumed; 1.8 chooses weighted samples itself.
        publish(wrapper.user(), storage(wrapper.user()).offer(name, source, entity, x, y, z, volume, pitch));
        wrapper.cancel(); // A modern sound must not also play Via's legacy approximation.
    }

    /** Invoked by the native wind-explosion packet hook after normal main-thread scheduling. */
    static void windBurst(UserConnection user, String name, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        float pitch = (1 + (mc.theWorld.rand.nextFloat() - mc.theWorld.rand.nextFloat()) * .2F) * .7F;
        ISound sound = new PositionedSoundRecord(location(name, 4), 4, pitch, (float)x, (float)y, (float)z);
        mc.getSoundHandler().playSound(sound);
        storage(user).playing.add(new Playing(name, 4, sound));
    }

    private static void intercept(PacketMappings mappings, ClientboundPackets26_3 type, PacketHandler handler) {
        PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
        if (mapping == null) {
            // Unchanged packet ids deliberately have no table entry in AbstractProtocol.
            // Resolve the output type by name rather than guessing that its id stayed equal.
            Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
            com.viaversion.viaversion.api.protocol.packet.ClientboundPacketType output =
                    protocol.getPacketTypesProvider().mappedClientboundType(State.PLAY, type.name());
            if (output == null) throw new IllegalStateException("Missing modern sound output type " + type);
            mapping = PacketMapping.of(output, null);
            mappings.addMapping(State.PLAY, type.getId(), mapping);
        }
        final PacketHandler original = mapping.handler();
        mapping.setHandler(wrapper -> {
            if (ViaNativePlayerState.usesModernTerrainPhysics(wrapper.user())) {
                handler.handle(wrapper);
                if (wrapper.isCancelled()) return;
                wrapper.resetReader();
            }
            if (original != null) original.handle(wrapper);
        });
    }

    static String normalize(String name) {
        return name != null && name.startsWith("minecraft:") ? name.substring(10) : name;
    }

    static boolean supports(String name) { return CATALOG.contains(normalize(name)); }

    /** Item.use predicts local start sounds; the server excludes the initiating player. */
    public static void localUse(EntityPlayer player, ItemStack stack) {
        localSpearSound(player, stack, "use");
        localSpyglassSound(player, stack, "item.spyglass.use");
    }

    /** Both explicit release and the 1200-tick completion clear the native use stack once. */
    public static void localStopUsing(EntityPlayer player, ItemStack stack) {
        localSpyglassSound(player, stack, "item.spyglass.stop_using");
    }

    private static void localSpyglassSound(EntityPlayer player, ItemStack stack, String name) {
        Minecraft mc = Minecraft.getMinecraft();
        UserConnection user = ViaOffhandBridge.connection();
        if (mc == null || player == null || player != mc.thePlayer || player.worldObj != mc.theWorld
                || user == null || !ViaModernItemUsePhysics.isSpyglass(stack)) return;
        // SpyglassItem.playSound uses volume=1, pitch=1. Keep the sample's own
        // 0.5 volume and weighted pitch alternatives in sounds.json, not in Java.
        ISound sound = new PositionedSoundRecord(location(name, 7), 1, 1,
                (float)player.posX, (float)player.posY, (float)player.posZ);
        mc.getSoundHandler().playSound(sound);
        storage(user).playing.add(new Playing(name, 7, sound));
    }

    public static void localSpearAttack(EntityPlayer player, ItemStack stack) {
        localSpearSound(player, stack, "attack");
    }

    private static void localSpearSound(EntityPlayer player, ItemStack stack, String action) {
        Minecraft mc = Minecraft.getMinecraft();
        UserConnection user = ViaOffhandBridge.connection();
        if (mc == null || player != mc.thePlayer || player.worldObj != mc.theWorld
                || !ViaNativePlayerState.usesModernTerrainPhysics(user) || !ViaModernItemUsePhysics.isSpear(stack)) return;
        String name = spearSound(stack, action);
        Storage state = storage(user);
        ISound sound = new PositionedSoundRecord(location(name, 7), 1, 1, (float)player.posX, (float)player.posY, (float)player.posZ);
        mc.getSoundHandler().playSound(sound);
        state.playing.add(new Playing(name, 7, sound));
    }

    static String spearSound(ItemStack stack, String action) {
        return (stack.getTagCompound().getInteger("VB|Protocol1_21_11To1_21_9|id") == 1296
                ? "item.spear_wood." : "item.spear.") + action;
    }

    static ResourceLocation location(String name, int source) {
        int category = source >= 0 && source < SOURCES.length ? source : 7;
        return new ResourceLocation("boop", "modern." + SOURCES[category] + "." + normalize(name));
    }

    static Storage storage(UserConnection user) {
        synchronized (user) {
            Storage state = user.get(Storage.class);
            if (state == null) { state = new Storage(); user.put(state); }
            return state;
        }
    }

    private static void reset(UserConnection user) { publish(user, storage(user).reset()); }

    private static void publish(final UserConnection user, final Event event) {
        final Storage state = storage(user);
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return; // Offline protocol replays inspect pending publications directly.
        mc.addScheduledTask(() -> {
            state.pending.remove(event);
            if (ViaOffhandBridge.connection() != user || user.get(Storage.class) != state || event.epoch != state.epoch) return;
            if (event.kind == 2) {
                for (Playing playing : state.playing) mc.getSoundHandler().stopSound(playing.sound);
                state.playing.clear();
                state.world = null;
                ViaModernTotemEffect.clear();
                return;
            }
            if (mc.theWorld == null || !state.accepts(event, mc.theWorld)) return;
            for (Iterator<Playing> iterator = state.playing.iterator(); iterator.hasNext();) {
                Playing playing = iterator.next();
                if (event.kind == 1 && (event.name == null || event.name.equals(playing.name)) && (event.source < 0 || event.source == playing.source)) {
                    mc.getSoundHandler().stopSound(playing.sound);
                    iterator.remove();
                } else if (!mc.getSoundHandler().isSoundPlaying(playing.sound)) iterator.remove();
            }
            if (event.kind == 1) return;
            Entity entity = event.entity < 0 ? null : mc.theWorld.getEntityByID(event.entity);
            if (event.kind == 3 && entity != null) {
                ViaModernTotemEffect.onStatus(entity, mc.thePlayer, mc.theWorld);
            }
            int source = event.source >= 0 ? event.source : entity instanceof EntityPlayer ? 7 : entity instanceof IMob ? 5 : 6;
            ISound sound = sound(event, entity, source);
            if (sound == null) return;
            mc.getSoundHandler().playSound(sound);
            state.playing.add(new Playing(event.name, source, sound));
        });
    }

    static ISound sound(Event event, Entity entity, int source) {
        if (event.entity < 0)
            return new PositionedSoundRecord(location(event.name, source), event.volume, event.pitch, (float)event.x, (float)event.y, (float)event.z);
        if (entity == null) return null;
        // ClientPacketListener's totem status uses playLocalSound at the current position.
        // Unlike SOUND_ENTITY it neither follows the entity nor checks its silent flag.
        if (event.kind == 3)
            return new PositionedSoundRecord(location(event.name, source), event.volume, event.pitch, (float)entity.posX, (float)entity.posY, (float)entity.posZ);
        return entity.isSilent() ? null : new EntitySound(location(event.name, source), event.volume, event.pitch, entity);
    }

    static final class Event {
        final long epoch;
        final int kind, source, entity;
        final String name;
        final double x, y, z;
        final float volume, pitch;
        Event(long epoch, int kind, String name, int source, int entity, double x, double y, double z, float volume, float pitch) {
            this.epoch = epoch; this.kind = kind; this.name = name; this.source = source; this.entity = entity;
            this.x = x; this.y = y; this.z = z; this.volume = volume; this.pitch = pitch;
        }
    }

    static final class Storage implements StorableObject {
        final ConcurrentLinkedQueue<Event> pending = new ConcurrentLinkedQueue<Event>();
        final List<Playing> playing = new ArrayList<Playing>(); // Minecraft thread only.
        volatile long epoch;
        private long appliedEpoch = -1;
        private Object world;
        synchronized Event offer(String name, int source, int entity, double x, double y, double z, float volume, float pitch) {
            return offer(new Event(epoch, 0, name, source, entity, x, y, z, volume, pitch));
        }
        synchronized Event stop(String name, int source) { return offer(new Event(epoch, 1, name, source, -1, 0, 0, 0, 0, 0)); }
        synchronized Event reset() { return offer(new Event(++epoch, 2, null, -1, -1, 0, 0, 0, 0, 0)); }
        synchronized Event statusSound(String name, int entity) { return offer(new Event(epoch, 3, name, -1, entity, 0, 0, 0, 1, 1)); }
        private Event offer(Event event) { pending.offer(event); return event; }
        boolean accepts(Event event, Object nativeWorld) {
            if (event.epoch != epoch || nativeWorld == null) return false;
            if (appliedEpoch != epoch) { appliedEpoch = epoch; world = null; }
            if (world == null) world = nativeWorld;
            return world == nativeWorld;
        }
    }

    private static final class Playing {
        final String name;
        final int source;
        final ISound sound;
        Playing(String name, int source, ISound sound) { this.name = name; this.source = source; this.sound = sound; }
    }

    /** SOUND_ENTITY follows its source for the lifetime of the sample, as vanilla does. */
    private static final class EntitySound extends MovingSound {
        private final Entity entity;
        private final Object world;
        EntitySound(ResourceLocation location, float volume, float pitch, Entity entity) {
            super(location);
            this.entity = entity; this.world = entity.worldObj; this.volume = volume; this.pitch = pitch;
            update();
        }
        @Override public void update() {
            if (entity.isDead || entity.worldObj != world || Minecraft.getMinecraft().theWorld != world) { donePlaying = true; return; }
            xPosF = (float) entity.posX; yPosF = (float) entity.posY; zPosF = (float) entity.posZ;
        }
    }
}
