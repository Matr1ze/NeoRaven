package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.data.BiMappings;
import com.viaversion.viaversion.api.data.MappingData;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.minecraft.item.data.UseCooldown;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.util.IdAndData;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.io.File;
import java.lang.reflect.Field;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;

/** Native item identities/components plus real source-server cooldown rewriters; no game or sockets. */
public final class ViaPearlCooldownCheck {
    private static final String PEARL = "minecraft:ender_pearl";
    private static final String WIND = "minecraft:wind_charge";
    private static final String SNOWBALL = "minecraft:snowball";
    private static final String CUSTOM = "boop:shared_pearl";
    private static int assertions;

    @SuppressWarnings("rawtypes")
    private static final class Fixture implements AutoCloseable {
        final EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        final UserConnectionImpl user = new UserConnectionImpl(channel, true);
        final ProtocolVersion version;
        final List<ProtocolPathEntry> path;
        Fixture(ProtocolVersion version) throws Exception {
            this.version = version;
            ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            user.getProtocolInfo().setServerProtocolVersion(version);
            user.getProtocolInfo().setClientState(State.PLAY);
            user.getProtocolInfo().setServerState(State.PLAY);
            path = Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, version);
            require(path != null && !path.isEmpty(), "Real native-to-server path exists: " + version);
            List<Protocol> protocols = new ArrayList<Protocol>();
            for (ProtocolPathEntry entry : path) protocols.add(entry.protocol());
            pipeline.add(protocols);
        }
        public void close() {
            try { channel.finish(); }
            finally {
                Object packet;
                while ((packet = channel.readInbound()) != null) ReferenceCountUtil.release(packet);
                while ((packet = channel.readOutbound()) != null) ReferenceCountUtil.release(packet);
            }
        }
    }

    public static void main(String[] args) {
        int exit = 0;
        try {
            if (args.length != 1) throw new IllegalArgumentException("Expected isolated config directory");
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
                @Override public void checkListen(int port) { throw new SecurityException("No listeners"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("No accepts"); }
            });
            Field boot = Bootstrap.class.getDeclaredField("alreadyRegistered");
            boot.setAccessible(true); boot.setBoolean(null, true);
            Block.registerBlocks(); Item.registerItems();
            ViaClient.load(new File(args[0]), "pearl-cooldown-check");
            require(ViaClient.ready(), "Actual Via bootstrap reaches READY: " + ViaClient.problem());
            Field installed = ViaPearlCooldown.class.getDeclaredField("installed");
            installed.setAccessible(true);
            require(installed.getBoolean(null), "Production startup installs item cooldown observers");
            ViaPearlCooldown.install(); ViaPearlCooldown.install();
            state();
            items();
            actualNativeItem();
            for (ProtocolVersion version : new ProtocolVersion[]{ProtocolVersion.v1_9, ProtocolVersion.v1_12_2,
                    ProtocolVersion.v1_13, ProtocolVersion.v1_16, ProtocolVersion.v1_19_4,
                    ProtocolVersion.v1_20_5, ProtocolVersion.v1_21, ProtocolVersion.v1_21_2,
                    ProtocolVersion.v1_21_5, ProtocolVersion.v26_3}) protocol(version);
            isolationAndReset();
            System.out.println("PASS ViaPearlCooldownCheck (" + assertions
                    + " assertions; pearl/wind predictions, exact proxy identity, server item cooldowns, native NBT groups, real numeric/string"
                    + " 1.9/1.12.2/1.13/1.16/1.19.4/1.20.5/1.21.1/1.21.2/1.21.5/26.3 cooldown chains; no sockets/OpenGL)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        finally { System.exit(exit); }
    }

    private static void state() {
        ViaPearlCooldown.Storage state = new ViaPearlCooldown.Storage();
        equal(state.fraction(PEARL, 0F), 0F, "No fabricated initial cooldown");
        state.start(PEARL, 20);
        equal(state.fraction(PEARL, 0F), 1F, "A successful local pearl use starts a full 20-tick cooldown");
        equal(state.fraction(PEARL, .5F), 19.5F / 20F, "Rendering interpolates remaining duration within a tick");
        equal(state.fraction(PEARL, -8F), 1F, "Negative partial tick cannot extend past full");
        equal(state.fraction(PEARL, Float.NaN), 1F, "NaN partial tick is safe");
        equal(state.fraction(PEARL, 8F), 19F / 20F, "Oversized partial tick is clamped");
        for (int tick = 1; tick <= 20; tick++) {
            state.tick();
            equal(state.fraction(PEARL, 0F), (20 - tick) / 20F, "Exact native cooldown tick " + tick);
        }
        state.tick();
        equal(state.fraction(PEARL, 0F), 0F, "Expired entries remain absent");
        state.start(PEARL, 20);
        state.start(CUSTOM, 40);
        for (int tick = 0; tick < 10; tick++) state.tick();
        equal(state.fraction(PEARL, 0F), .5F, "Default group has its own duration");
        equal(state.fraction(CUSTOM, 0F), .75F, "A custom group advances independently");
        state.receive(PEARL, 2);
        equal(state.fraction(PEARL, 0F), .5F, "Network updates do not mutate game-thread state immediately");
        state.tick();
        equal(state.fraction(PEARL, 0F), 1F, "Server can shorten a predicted cooldown");
        state.tick();
        equal(state.fraction(PEARL, 0F), .5F, "Shortened server duration has its own interpolation denominator");
        state.receive(PEARL, 100); state.tick();
        equal(state.fraction(PEARL, .5F), 99.5F / 100F, "Server can extend and replace predicted duration");
        state.receive(PEARL, 0); state.tick();
        equal(state.fraction(PEARL, 0F), 0F, "Zero server duration removes the cooldown");
        require(state.fraction(CUSTOM, 0F) > 0F, "Clearing one group does not clear another");
        state.receive("ender_pearl", 11); state.tick();
        equal(state.fraction(PEARL, 0F), 1F, "Server unqualified vanilla groups normalize to minecraft namespace");
        state.receive(PEARL, 5); state.receive(PEARL, 0); state.receive(PEARL, 8); state.tick();
        state.tick();
        equal(state.fraction(PEARL, 0F), 7F / 8F, "Queued updates apply in server order");
        state.receive(PEARL, 200); state.reset(); state.tick();
        equal(state.fraction(PEARL, 0F), 0F, "Reset drops both active and pending server state");
        equal(state.fraction(CUSTOM, 0F), 0F, "Reset drops every group");
        state.start(PEARL, 0);
        equal(state.fraction(PEARL, 0F), 0F, "Zero custom prediction does not fabricate a cooldown");
        state.start(WIND, 10);
        state.start(PEARL, 20);
        equal(state.fraction(SNOWBALL, 0F), 0F, "Wind's snowball carrier does not share its cooldown group");
        for (int tick = 1; tick <= 10; tick++) {
            state.tick();
            equal(state.fraction(WIND, 0F), (10 - tick) / 10F, "Exact native wind-charge cooldown tick " + tick);
        }
        equal(state.fraction(PEARL, 0F), .5F, "Wind expires while pearl remains on its independent cooldown");
    }

    private static ItemStack component(float seconds, String group) {
        return component(new ItemStack(Items.ender_pearl, 4), seconds, group);
    }

    private static ItemStack component(ItemStack stack, float seconds, String group) {
        NBTTagCompound root = new NBTTagCompound(), backup = new NBTTagCompound(), use = new NBTTagCompound();
        use.setFloat("seconds", seconds);
        if (group != null) use.setString("cooldown_group", group);
        backup.setTag("use_cooldown", use);
        root.setTag("VB|Protocol1_21_2To1_21|inconvertible_data", backup);
        stack.setTagCompound(root);
        return stack;
    }

    private static void items() {
        ItemStack pearl = new ItemStack(Items.ender_pearl, 1);
        require(ViaPearlCooldown.pearl(pearl), "True native pearl identity is accepted");
        require(!ViaPearlCooldown.pearl(null), "Null stack is not a pearl");
        require(!ViaPearlCooldown.pearl(new ItemStack(Items.ender_eye)), "A different item is never a pearl");
        pearl.stackSize = 0;
        require(!ViaPearlCooldown.pearl(pearl), "Consumed pearl stacks are inactive");
        pearl.stackSize = 1;
        require(ViaPearlCooldown.predictionTicks(pearl) == 20, "Native modern pearl default is 20 ticks");
        require(PEARL.equals(ViaPearlCooldown.group(pearl)), "Ordinary pearl uses the vanilla item cooldown group");
        require(PEARL.equals(ViaPearlCooldown.identity(pearl)), "Untranslated pearl retains its source identity");
        require(ViaPearlCooldown.projectile(pearl), "Pearl supports immediate native use prediction");
        require(ViaPearlCooldown.identity(null) == null, "Empty slot has no item identity");
        require(!ViaPearlCooldown.projectile(new ItemStack(Items.snowball)), "Ordinary snowball never gains the wind-charge prediction");
        require(SNOWBALL.equals(ViaPearlCooldown.group(new ItemStack(Items.snowball))), "Ordinary snowball keeps its own group");
        require(ViaPearlCooldown.predictionTicks(new ItemStack(Items.snowball)) == 0, "Ordinary snowball has no invented cooldown duration");
        require(ViaPearlCooldown.predictionTicks(new ItemStack(Items.apple)) == 0, "An ordinary item has no invented default cooldown");
        ItemStack custom = component(2.5F, CUSTOM);
        require(ViaPearlCooldown.predictionTicks(custom) == 50, "Reversible use_cooldown seconds override local duration");
        require(CUSTOM.equals(ViaPearlCooldown.group(custom)), "Reversible use_cooldown keeps custom namespace/group");
        require("minecraft:shared".equals(ViaPearlCooldown.group(component(1F, "shared"))), "Unqualified custom group is normalized");
        require(PEARL.equals(ViaPearlCooldown.group(component(1F, ""))), "Empty group falls back to pearl identity");
        require(PEARL.equals(ViaPearlCooldown.group(component(1F, null))), "Absent group falls back to pearl identity");
        require(ViaPearlCooldown.predictionTicks(component(0F, CUSTOM)) == 0, "Zero-second custom cooldown is preserved");
        require(ViaPearlCooldown.predictionTicks(component(Float.NaN, CUSTOM)) == 20, "Invalid NaN metadata uses safe native default");
        require(ViaPearlCooldown.predictionTicks(component(Float.POSITIVE_INFINITY, CUSTOM)) == 20, "Invalid infinite metadata uses safe native default");
        require(ViaPearlCooldown.predictionTicks(component(-1F, CUSTOM)) == 20, "Invalid negative metadata uses safe native default");
        NBTTagCompound before = (NBTTagCompound) custom.getTagCompound().copy();
        ViaPearlCooldown.group(custom); ViaPearlCooldown.predictionTicks(custom);
        require(before.equals(custom.getTagCompound()), "Reading native group/duration leaves reversible item metadata unchanged");
        ItemStack apple = component(new ItemStack(Items.apple, 2), 1.5F, CUSTOM);
        require(CUSTOM.equals(ViaPearlCooldown.group(apple)), "Custom cooldown groups apply to non-projectile items too");
        require(ViaPearlCooldown.predictionTicks(apple) == 30, "Non-projectile use_cooldown duration survives metadata lookup");
        require("minecraft:apple".equals(ViaPearlCooldown.group(component(new ItemStack(Items.apple), 1F, null))),
                "Missing custom group falls back to that item's identity rather than pearl");
        require(!ViaPearlCooldown.projectile(apple), "Use-cooldown food does not become an instant-use projectile");
    }

    @SuppressWarnings("rawtypes")
    private static void actualNativeItem() throws Exception {
        for (ProtocolVersion version : new ProtocolVersion[]{ProtocolVersion.v1_20_5, ProtocolVersion.v1_21,
                ProtocolVersion.v1_21_2, ProtocolVersion.v1_21_5, ProtocolVersion.v26_3}) {
            try (Fixture fixture = new Fixture(version)) {
                ItemStack wind = nativeItem(fixture, WIND, null, null);
                ItemStack snowball = nativeItem(fixture, SNOWBALL, null, null);
                require(wind.getItem() == Items.snowball && snowball.getItem() == Items.snowball,
                        "Wind charge and ordinary snowball really use the same native carrier: " + version);
                require(WIND.equals(ViaPearlCooldown.identity(wind)), "Via's reversible source ID identifies wind charge: " + version);
                require(SNOWBALL.equals(ViaPearlCooldown.identity(snowball)), "Ordinary snowball is never mistaken for its wind proxy: " + version);
                require(ViaPearlCooldown.projectile(wind) && !ViaPearlCooldown.projectile(snowball),
                        "Only the identified wind proxy gains native cooldown prediction: " + version);
                require(ViaPearlCooldown.predictionTicks(wind) == 10 && ViaPearlCooldown.predictionTicks(snowball) == 0,
                        "Wind charge gets ten ticks while ordinary snowball has no default cooldown: " + version);
                require(WIND.equals(ViaPearlCooldown.group(wind)), "Default wind group retains original modern identity: " + version);
                ViaPearlCooldown.Storage state = ViaPearlCooldown.storage(fixture.user);
                cooldown(fixture, WIND, WIND, 10); state.tick();
                equal(state.fraction(ViaPearlCooldown.group(wind), 0F), 1F,
                        "Real server wind cooldown addresses the converted native proxy: " + version);
                equal(state.fraction(ViaPearlCooldown.group(snowball), 0F), 0F,
                        "Real wind cooldown cannot dim ordinary snowballs: " + version);
                state.reset();
                NBTTagCompound before = (NBTTagCompound) wind.getTagCompound().copy();
                ViaPearlCooldown.identity(wind); ViaPearlCooldown.group(wind); ViaPearlCooldown.predictionTicks(wind);
                require(before.equals(wind.getTagCompound()), "Wind identity lookup preserves every reversible Via marker: " + version);
                wind.stackSize = 0;
                require(!ViaPearlCooldown.projectile(wind), "Consumed wind stack cannot predict another use: " + version);
                if (version.olderThan(ProtocolVersion.v1_21_2)) continue;
                for (String name : new String[]{PEARL, WIND, "minecraft:apple"}) {
                    for (String group : new String[]{CUSTOM, null}) {
                        float seconds = group == null ? 1.25F : 2.5F;
                        ItemStack nativeStack = nativeItem(fixture, name, seconds, group);
                        String expectedGroup = group == null ? name : group;
                        require(expectedGroup.equals(ViaPearlCooldown.group(nativeStack)),
                                "Actual Via component backup reaches native cooldown group " + expectedGroup + ": " + version);
                        require(ViaPearlCooldown.predictionTicks(nativeStack) == (int) (seconds * 20F),
                                "Actual Via component backup reaches native custom seconds: " + version);
                        cooldown(fixture, expectedGroup, null, 50); state.tick();
                        equal(state.fraction(ViaPearlCooldown.group(nativeStack), 0F), 1F,
                                "Real source cooldown and converted " + name + " address the same group: " + version);
                        state.reset();
                    }
                }
                ItemStack shield = nativeItem(fixture, "minecraft:shield", null, null);
                ItemStack horn = nativeItem(fixture, "minecraft:goat_horn", null, null);
                ItemStack netheriteSword = nativeItem(fixture, "minecraft:netherite_sword", null, null);
                ItemStack diamondSword = nativeItem(fixture, "minecraft:diamond_sword", null, null);
                require("minecraft:shield".equals(ViaPearlCooldown.identity(shield)), "Shield's banner carrier keeps source cooldown identity: " + version);
                require("minecraft:goat_horn".equals(ViaPearlCooldown.identity(horn)), "Goat horn's carrier keeps source cooldown identity: " + version);
                require("minecraft:netherite_sword".equals(ViaPearlCooldown.identity(netheriteSword)),
                        "The special netherite-sword model keeps source cooldown identity too: " + version);
                require(netheriteSword.getItem() == Items.diamond_sword && diamondSword.getItem() == Items.diamond_sword,
                        "Netherite and diamond swords really share their native carrier: " + version);
                require("minecraft:diamond_sword".equals(ViaPearlCooldown.identity(diamondSword)),
                        "An ordinary diamond sword keeps its independent identity: " + version);
                cooldown(fixture, "minecraft:netherite_sword", null, 30); state.tick();
                equal(state.fraction(ViaPearlCooldown.group(netheriteSword), 0F), 1F,
                        "The server can cool down a translated netherite sword: " + version);
                equal(state.fraction(ViaPearlCooldown.group(diamondSword), 0F), 0F,
                        "A translated netherite-sword cooldown does not dim ordinary diamond swords: " + version);
                state.reset();
            }
        }
    }

    @SuppressWarnings("rawtypes")
    private static ItemStack nativeItem(Fixture fixture, String identifier, Float seconds, String group) throws Exception {
        Protocol source = fixture.path.get(fixture.path.size() - 1).protocol();
        StructuredItem item = new StructuredItem(sourceItem(fixture, identifier), 4);
        item.dataContainer().setIdLookup(source, false);
        if (seconds != null) item.dataContainer().set(StructuredDataKey.USE_COOLDOWN, new UseCooldown(seconds, group));
        ByteBuf sourceWire = Unpooled.buffer(), nativeWire = Unpooled.buffer();
        try {
            // Window 0 has the same one-byte encoding on both sides of 1.21.2's VarInt change.
            Types.VAR_INT.writePrimitive(sourceWire, 0);
            Types.VAR_INT.writePrimitive(sourceWire, 1);
            sourceWire.writeShort(36);
            itemType(fixture.version).write(sourceWire, item);
            PacketType type = source.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "CONTAINER_SET_SLOT");
            require(type != null, "Actual source slot-update packet exists: " + fixture.version);
            PacketWrapper update = PacketWrapper.create(type, sourceWire, fixture.user);
            fixture.user.getProtocolInfo().getPipeline().transform(Direction.CLIENTBOUND, State.PLAY, update);
            require(!update.isCancelled(), "Real " + identifier + " slot update survives the full path: " + fixture.version);
            update.writeToBuffer(nativeWire);
            require(Types.VAR_INT.readPrimitive(nativeWire) == 0x2F, "Actual source SET_SLOT reaches native S2F id");
            require(nativeWire.readByte() == 0 && nativeWire.readShort() == 36,
                    "Full item path retains player inventory window and selected hotbar slot");
            ItemStack stack = new PacketBuffer(nativeWire).readItemStackFromBuffer();
            require(stack != null && stack.stackSize == 4, "Native item reader retains source count: " + identifier);
            require(!nativeWire.isReadable(), "Native packet reader consumes exact item payload without tails");
            return stack;
        } finally { sourceWire.release(); nativeWire.release(); }
    }

    private static Type<com.viaversion.viaversion.api.minecraft.item.Item> itemType(ProtocolVersion version) {
        if (version.equalTo(ProtocolVersion.v1_20_5)) return VersionedTypes.V1_20_5.item;
        if (version.equalTo(ProtocolVersion.v1_21)) return VersionedTypes.V1_21.item;
        if (version.equalTo(ProtocolVersion.v1_21_2)) return VersionedTypes.V1_21_2.item;
        if (version.equalTo(ProtocolVersion.v1_21_5)) return VersionedTypes.V1_21_5.item;
        if (version.equalTo(ProtocolVersion.v26_3)) return VersionedTypes.V26_3.item;
        throw new IllegalArgumentException("Unsupported item fixture " + version);
    }

    private static void protocol(ProtocolVersion version) throws Exception {
        try (Fixture fixture = new Fixture(version)) {
            ViaPearlCooldown.Storage state = ViaPearlCooldown.storage(fixture.user);
            cooldown(fixture, PEARL, "minecraft:ender_pearl", 20);
            equal(state.fraction(PEARL, 0F), 0F, "Actual packet is queued before the game tick: " + version);
            state.tick();
            equal(state.fraction(PEARL, 0F), 1F, "Real full source-server chain retains pearl cooldown: " + version);
            for (int tick = 0; tick < 19; tick++) state.tick();
            equal(state.fraction(PEARL, 0F), .05F, "Captured server duration expires after exactly 20 ticks: " + version);
            state.tick();
            equal(state.fraction(PEARL, 0F), 0F, "Captured pearl cooldown expires: " + version);
            cooldown(fixture, PEARL, "minecraft:ender_pearl", 80); state.tick();
            for (int tick = 0; tick < 10; tick++) state.tick();
            cooldown(fixture, PEARL, "minecraft:ender_pearl", 2); state.tick(); state.tick();
            equal(state.fraction(PEARL, 0F), .5F, "Real packet overrides an active duration: " + version);
            cooldown(fixture, PEARL, "minecraft:ender_pearl", 0); state.tick();
            equal(state.fraction(PEARL, 0F), 0F, "Real zero cooldown clears server state: " + version);
            cooldown(fixture, "minecraft:ender_eye", "minecraft:ender_eye", 40); state.tick();
            equal(state.fraction(PEARL, 0F), 0F, "Other item cooldown cannot become a pearl cooldown: " + version);
            equal(state.fraction("minecraft:ender_eye", 0F), 1F, "Server cooldown for a different native item is retained: " + version);
            cooldown(fixture, "minecraft:shield", "minecraft:shield", 100); state.tick();
            equal(state.fraction("minecraft:shield", 0F), 1F, "Server shield cooldown keeps its modern identity: " + version);
            if (version.newerThanOrEqualTo(ProtocolVersion.v1_19)) {
                cooldown(fixture, "minecraft:goat_horn", "minecraft:goat_horn", 140); state.tick();
                equal(state.fraction("minecraft:goat_horn", 0F), 1F, "Server goat-horn cooldown is captured before substitute conversion: " + version);
            }
            if (version.newerThanOrEqualTo(ProtocolVersion.v1_20_5)) {
                cooldown(fixture, WIND, WIND, 10); state.tick();
                equal(state.fraction(WIND, 0F), 1F, "Real numeric/string wind cooldown survives item substitution: " + version);
                equal(state.fraction(SNOWBALL, 0F), 0F, "Wind never starts an ordinary snowball cooldown: " + version);
                cooldown(fixture, SNOWBALL, SNOWBALL, 30); state.tick();
                equal(state.fraction(WIND, 0F), .9F, "A server-defined snowball cooldown does not overwrite wind: " + version);
                equal(state.fraction(SNOWBALL, 0F), 1F, "Server-defined ordinary snowball cooldown remains independently valid: " + version);
                cooldown(fixture, WIND, WIND, 0); state.tick();
                equal(state.fraction(WIND, 0F), 0F, "Real zero duration clears wind's original group: " + version);
                require(state.fraction(SNOWBALL, 0F) > 0F, "Clearing wind preserves the snowball group's independent state: " + version);
            }
            if (version.newerThanOrEqualTo(ProtocolVersion.v1_21_2)) {
                cooldown(fixture, CUSTOM, null, 40); state.tick();
                equal(state.fraction(CUSTOM, 0F), 1F, "Custom groups are captured before Via can discard them: " + version);
                equal(state.fraction(PEARL, 0F), 0F, "Custom groups remain separate from the ordinary pearl: " + version);
                cooldown(fixture, CUSTOM, null, 0); state.tick();
                equal(state.fraction(CUSTOM, 0F), 0F, "Custom group cancellation survives the full path: " + version);
            }
            System.out.println("Item cooldown full path " + version + " PASS");
        }
    }

    @SuppressWarnings("rawtypes")
    private static void cooldown(Fixture fixture, String group, String itemName, int duration) throws Exception {
        Protocol source = fixture.path.get(fixture.path.size() - 1).protocol();
        PacketType type = source.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "COOLDOWN");
        require(type != null, "Actual source-server COOLDOWN packet type exists: " + fixture.version);
        ByteBuf data = Unpooled.buffer();
        try {
            if (fixture.version.newerThanOrEqualTo(ProtocolVersion.v1_21_2)) Types.STRING.write(data, group);
            else Types.VAR_INT.writePrimitive(data, sourceItem(fixture, itemName));
            Types.VAR_INT.writePrimitive(data, duration);
            PacketWrapper packet = PacketWrapper.create(type, data, fixture.user);
            try { fixture.user.getProtocolInfo().getPipeline().transform(Direction.CLIENTBOUND, State.PLAY, packet); }
            catch (CancelException cancelled) { require(packet.isCancelled(), "Via cancellation is represented on its wrapper"); }
            require(packet.isCancelled(), "Original Via cooldown cancellation remains authoritative for the 1.8 client");
        } finally { data.release(); }
    }

    private static int sourceItem(Fixture fixture, String identifier) {
        for (int index = fixture.path.size() - 1; index >= 0; index--) {
            MappingData data = fixture.path.get(index).protocol().getMappingData();
            FullMappings names = data == null ? null : data.getFullItemMappings();
            if (names != null) {
                int id = names.id(identifier);
                require(id >= 0, "Actual bundled source item registry contains " + identifier + " for " + fixture.version);
                return id;
            }
        }
        int id;
        if (PEARL.equals(identifier)) id = 368;
        else if ("minecraft:ender_eye".equals(identifier)) id = 381;
        else if ("minecraft:shield".equals(identifier)) id = 442;
        else throw new AssertionError("Unknown original native item " + identifier);
        // Some older mapping tables (notably 1.13) omit FullMappings names.
        // Invert their actual bundled numeric mappings from the known native identity.
        // 1.13's real COOLDOWN rewriter applies IdAndData.getId(mapped), so that
        // boundary's inverse must include the original item's zero data value.
        for (ProtocolPathEntry entry : fixture.path) {
            MappingData data = entry.protocol().getMappingData();
            BiMappings items = data == null ? null : data.getItemMappings();
            if (items == null) continue;
            int target = entry.protocol() instanceof com.viaversion.viabackwards.protocol.v1_13to1_12_2.Protocol1_13To1_12_2
                    ? IdAndData.toRawData(id) : id;
            id = items.inverse().getNewId(target);
            require(id >= 0, "Actual bundled inverse item mapping resolves " + identifier
                    + " at " + entry.protocol().getClass().getSimpleName());
        }
        return id;
    }

    private static void isolationAndReset() throws Exception {
        try (Fixture first = new Fixture(ProtocolVersion.v26_3); Fixture other = new Fixture(ProtocolVersion.v26_3)) {
            ViaPearlCooldown.Storage a = ViaPearlCooldown.storage(first.user), b = ViaPearlCooldown.storage(other.user);
            require(a != b, "Cooldown state belongs to each connection");
            cooldown(first, PEARL, null, 80); a.tick();
            equal(b.fraction(PEARL, 0F), 0F, "One server connection never changes another's cooldown");
            cooldown(other, PEARL, null, 40); b.tick();
            a.receive(CUSTOM, 60);
            // Exercise the real final 1.9 respawn mapping: this source boundary is present in every modern path.
            ByteBuf data = Unpooled.buffer();
            try {
                Types.INT.writePrimitive(data, 0); Types.UNSIGNED_BYTE.write(data, (short) 2);
                Types.UNSIGNED_BYTE.write(data, (short) 0); Types.STRING.write(data, "default");
                PacketWrapper respawn = PacketWrapper.create(ClientboundPackets1_9.RESPAWN, data, first.user);
                Protocol1_9To1_8 rewind = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
                try { rewind.transform(Direction.CLIENTBOUND, State.PLAY, respawn); }
                catch (CancelException cancelled) { require(respawn.isCancelled(), "Respawn retains original cancellation behavior"); }
            } finally { data.release(); }
            a.tick();
            equal(a.fraction(PEARL, 0F), 0F, "Real respawn clears active pearl state");
            equal(a.fraction(CUSTOM, 0F), 0F, "Real respawn clears pending group updates");
            equal(b.fraction(PEARL, 0F), 1F, "Respawning one connection preserves the other connection's state");
        }
    }

    private static void equal(float actual, float expected, String message) {
        require(Math.abs(actual - expected) < 0.000001F, message + "; actual=" + actual + ", expected=" + expected);
    }
    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
