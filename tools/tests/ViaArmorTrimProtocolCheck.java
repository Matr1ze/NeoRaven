package xyz.daikirai.via.modern;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.minecraft.item.data.trim.ArmorTrim26_3;
import com.viaversion.viaversion.api.minecraft.item.data.trim.ArmorTrimMaterial26_3;
import com.viaversion.viaversion.api.minecraft.item.data.trim.ArmorTrimPattern;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.storage.ArmorTrimStorage;
import com.viaversion.viaversion.util.KeyMappings;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;

/** Actual item rewriters and native 1.8 wire codecs; no simulated Via or OpenGL. */
public final class ViaArmorTrimProtocolCheck {
    private static final String[] MATERIALS = {"amethyst", "copper", "diamond", "emerald", "gold",
            "iron", "lapis", "netherite", "quartz", "redstone", "resin"};
    private static final String[] PATTERNS = {"bolt", "coast", "dune", "eye", "flow", "host", "raiser",
            "rib", "sentry", "shaper", "silence", "snout", "spire", "tide", "vex", "ward", "wayfinder", "wild"};
    private static final String[] SLOTS = {"helmet", "chestplate", "leggings", "boots"};
    private static final String NETHERITE_ID = "VB|Protocol1_16To1_15_2|id";
    private static int assertions, cases, inlineCases, registryCases, legacyCases, backupCases;

    public static void main(String[] args) {
        int status = 0;
        try { run(args); } catch (Throwable failure) { failure.printStackTrace(); status = 1; }
        System.exit(status);
    }

    private static void run(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected repository root");
        Path root = Paths.get(args[0]);
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int port) { throw new SecurityException("No listeners"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("No accept"); }
        });
        Field boot = Bootstrap.class.getDeclaredField("alreadyRegistered");
        boot.setAccessible(true); boot.setBoolean(null, true);
        net.minecraft.block.Block.registerBlocks(); Item.registerItems();
        ViaClient.load(root.resolve("work/armor-trim-protocol-check/config").toFile(), "armor-trim-protocol-check");
        require(ViaClient.ready(), "Real Via initializes offline: " + ViaClient.problem());
        try (Fixture latest = new Fixture(ProtocolVersion.v26_3)) {
            for (String base : new String[]{"diamond", "netherite"}) for (int slot = 0; slot < SLOTS.length; slot++) {
                // Every material and every pattern crosses both layers and all eight armor identities.
                for (String material : MATERIALS) latest.case26(base, slot, material, "sentry", false);
                for (String pattern : PATTERNS) latest.case26(base, slot, "gold", pattern, false);
            }
            // Deliberately permute registry order: these IDs are not Vanilla's/default Via IDs.
            latest.registryOrder();
            for (int i = 0; i < Math.max(MATERIALS.length, PATTERNS.length); i++) {
                latest.case26(i % 2 == 0 ? "diamond" : "netherite", i % 4,
                        MATERIALS[i % MATERIALS.length], PATTERNS[i % PATTERNS.length], true);
            }
        }
        try (Fixture legacy = new Fixture(ProtocolVersion.v1_20)) {
            for (String base : new String[]{"diamond", "netherite"}) for (int slot = 0; slot < SLOTS.length; slot++) {
                legacy.case120(base, slot, "redstone", "sentry");
                legacy.case120(base, slot, "diamond", "spire");
                legacy.case120(base, slot, "netherite", "silence");
            }
        }
        require(inlineCases == 232 && registryCases == 18 && legacyCases == 24,
                "Every intended inline, ID-holder and legacy item completed its real roundtrip");
        require(backupCases > 0, "At least one actual Via-hidden trim was rendered without changing its backup");
        System.out.println("PASS ViaArmorTrimProtocolCheck (" + assertions + " assertions; " + cases
                + " item roundtrips: " + inlineCases + " 26.3 inline, " + registryCases
                + " permuted registry-ID holders, " + legacyCases + " 1.20 string NBT, " + backupCases
                + " backup-only render selections; no sockets/OpenGL)");
    }

    private static final class Fixture implements AutoCloseable {
        final List<ProtocolPathEntry> path;
        final UserConnectionImpl user;
        final EmbeddedChannel channel;
        final FullMappings items;
        final Protocol source;
        Fixture(ProtocolVersion version) throws Exception {
            path = Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, version);
            require(path != null && !path.isEmpty(), "Full protocol path exists: " + version);
            List<Protocol> protocols = new ArrayList<Protocol>();
            for (ProtocolPathEntry entry : path) {
                Via.getManager().getProtocolManager().completeMappingDataLoading(entry.protocol().getClass());
                protocols.add(entry.protocol());
            }
            channel = new EmbeddedChannel(new ChannelDuplexHandler());
            user = new UserConnectionImpl(channel, true);
            ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            user.getProtocolInfo().setServerProtocolVersion(version);
            user.getProtocolInfo().setClientState(State.PLAY);
            user.getProtocolInfo().setServerState(State.PLAY);
            pipeline.add(protocols);
            for (EntityTracker tracker : user.getEntityTrackers()) tracker.setInstaBuild(true);
            source = path.get(path.size() - 1).protocol();
            items = source.getMappingData().getFullItemMappings();
        }

        void registryOrder() {
            ArmorTrimStorage storage = user.get(ArmorTrimStorage.class);
            require(storage != null, "Real pipeline initializes ArmorTrimStorage");
            storage.setTrimMaterials(new KeyMappings(reversed(MATERIALS)));
            storage.setTrimPatterns(new KeyMappings(reversed(PATTERNS)));
            require(storage.trimMaterials().keyToId("redstone") != 9, "Test registry differs from Via defaults");
            require(storage.trimPatterns().keyToId("sentry") != 6, "Test pattern IDs differ from Via defaults");
        }

        void case26(String base, int slot, String material, String pattern, boolean registry) throws Exception {
            String label = "26.3 " + base + "_" + SLOTS[slot] + " " + pattern + "/" + material + (registry ? " IDs" : " inline");
            int id = itemId(base, slot);
            com.viaversion.viaversion.api.minecraft.item.Item item = new StructuredItem(id, 1);
            item.dataContainer().setIdLookup(source, false);
            ArmorTrim26_3 trim;
            if (registry) {
                ArmorTrimStorage storage = user.get(ArmorTrimStorage.class);
                trim = new ArmorTrim26_3(Holder.<ArmorTrimMaterial26_3>of(storage.trimMaterials().keyToId(material)),
                        Holder.<ArmorTrimPattern>of(storage.trimPatterns().keyToId(pattern)));
            } else {
                trim = new ArmorTrim26_3(Holder.of(new ArmorTrimMaterial26_3("minecraft:trim/" + material, new StringTag(material))),
                        Holder.of(new ArmorTrimPattern("minecraft:" + pattern, new StringTag(pattern), false)));
            }
            item.dataContainer().set(StructuredDataKey.TRIM26_3, trim);
            ByteBuf sourceWire = Unpooled.buffer();
            try {
                VersionedTypes.V26_3.item.write(sourceWire, item);
                item = VersionedTypes.V26_3.item.read(sourceWire);
                require(!sourceWire.isReadable(), "Source 26.3 codec consumes entire trim component: " + label);
            } finally { sourceWire.release(); }
            ItemStack nativeStack = toNative(item);
            ItemStack damaged = checkNative(nativeStack, base, slot, material, pattern, label, user);
            item = toSource(nativeStack);
            require(item.identifier() == id && item.amount() == 1, "Source item identity/count survive: " + label);
            ArmorTrim26_3 restored = item.dataContainer().get(StructuredDataKey.TRIM26_3);
            require(trim.equals(restored), "Source trim holders/values survive native roundtrip: " + label + " got " + restored);
            item = toSource(damaged);
            require(item.identifier() == id && Integer.valueOf(17).equals(item.dataContainer().get(StructuredDataKey.DAMAGE)),
                    "Native durability update reaches correct source item: " + label);
            require(trim.equals(item.dataContainer().get(StructuredDataKey.TRIM26_3)), "Damaged copy preserves source trim: " + label);
            cases++; if (registry) registryCases++; else inlineCases++;
        }

        void case120(String base, int slot, String material, String pattern) throws Exception {
            String label = "1.20 " + base + "_" + SLOTS[slot] + " " + pattern + "/" + material;
            int id = itemId(base, slot);
            CompoundTag trim = new CompoundTag();
            trim.putString("material", "minecraft:" + material); trim.putString("pattern", "minecraft:" + pattern);
            CompoundTag tag = new CompoundTag(); tag.put("Trim", trim.copy());
            ItemStack nativeStack = toNative(new DataItem(id, (byte) 1, (short) 0, tag));
            ItemStack damaged = checkNative(nativeStack, base, slot, material, pattern, label, user);
            com.viaversion.viaversion.api.minecraft.item.Item restored = toSource(nativeStack);
            require(restored.identifier() == id && restored.amount() == 1, "Legacy source identity/count survive: " + label);
            require(restored.tag() != null && trim.equals(restored.tag().getCompoundTag("Trim")),
                    "Legacy string trim survives exact native roundtrip: " + label);
            restored = toSource(damaged);
            require(restored.identifier() == id && restored.tag() != null && restored.tag().getInt("Damage") == 17,
                    "Native durability update reaches correct legacy source item: " + label);
            require(trim.equals(restored.tag().getCompoundTag("Trim")), "Damaged legacy copy preserves source trim: " + label);
            cases++; legacyCases++;
        }

        int itemId(String base, int slot) {
            int id = items.id("minecraft:" + base + "_" + SLOTS[slot]);
            require(id >= 0, "Real source registry includes " + base + "_" + SLOTS[slot]);
            return id;
        }

        ItemStack toNative(com.viaversion.viaversion.api.minecraft.item.Item item) throws Exception {
            for (int i = path.size() - 1; i >= 0; i--) if (path.get(i).protocol().getItemRewriter() != null)
                item = path.get(i).protocol().getItemRewriter().handleItemToClient(user, item);
            ByteBuf wire = Unpooled.buffer();
            try {
                Types.ITEM1_8.write(wire, item);
                ItemStack stack = new PacketBuffer(wire).readItemStackFromBuffer();
                require(!wire.isReadable(), "Native 1.8 codec consumes entire downgraded item");
                return stack;
            } finally { wire.release(); }
        }

        com.viaversion.viaversion.api.minecraft.item.Item toSource(ItemStack stack) throws Exception {
            ByteBuf wire = Unpooled.buffer();
            com.viaversion.viaversion.api.minecraft.item.Item item;
            try {
                new PacketBuffer(wire).writeItemStackToBuffer(stack);
                item = Types.ITEM1_8.read(wire);
                require(!wire.isReadable(), "Native reverse codec consumes entire rendered item");
            } finally { wire.release(); }
            for (ProtocolPathEntry entry : path) if (entry.protocol().getItemRewriter() != null)
                item = entry.protocol().getItemRewriter().handleItemToServer(user, item);
            return item;
        }

        @Override public void close() {
            channel.finish();
            Object pending;
            while ((pending = channel.readInbound()) != null) io.netty.util.ReferenceCountUtil.release(pending);
            while ((pending = channel.readOutbound()) != null) io.netty.util.ReferenceCountUtil.release(pending);
        }
    }

    private static ItemStack checkNative(ItemStack stack, String base, int slot, String material, String pattern, String label, UserConnection user) {
        Item[] proxy = {Items.diamond_helmet, Items.diamond_chestplate, Items.diamond_leggings, Items.diamond_boots};
        require(stack != null && stack.getItem() == proxy[slot], "Expected exact native armor proxy: " + label);
        NBTTagCompound tag = stack.getTagCompound();
        require(tag != null && (tag.hasKey("Trim", 10) || tag.getCompoundTag("VV|DataComponents").hasKey("trim", 10)
                        || tag.hasKey("VB|Protocol1_20To1_19_4|Trim", 10)),
                "Native stack retains root Trim or reversible Via backup: " + label + " NBT=" + tag);
        if (!tag.hasKey("Trim", 10)) backupCases++;
        if (base.equals("netherite")) require(tag.getInteger(NETHERITE_ID) == 642 + slot, "Netherite source identity retained: " + label);
        NBTTagCompound before = (NBTTagCompound) tag.copy();
        int layer = slot == 2 ? 2 : 1;
        String palette = material.equals(base) ? material + "_darker" : material;
        String expected = "minecraft:textures/trims/entity/" + (layer == 2 ? "humanoid_leggings/" : "humanoid/")
                + pattern + "_" + palette + ".png";
        ResourceLocation texture = ViaArmorTrims.texture(stack, layer, user);
        require(texture != null && expected.equals(texture.toString()), "Actual source trim selects correct pattern/color/layer: " + label + " got " + texture);
        require(before.equals(stack.getTagCompound()), "Texture selection preserves every native NBT tag: " + label);
        require(ViaArmorTrims.texture(stack, layer == 2 ? 1 : 2, user) == null, "Wrong layer is excluded: " + label);
        ItemStack copied = stack.copy();
        require(copied != stack && copied.getTagCompound() != tag && before.equals(copied.getTagCompound()), "Native inventory copy deep-copies wire NBT: " + label);
        copied.setItemDamage(17);
        ResourceLocation damagedTexture = ViaArmorTrims.texture(copied, layer, user);
        require(damagedTexture != null && expected.equals(damagedTexture.toString()), "Durability updates preserve trim selection: " + label);
        require(before.equals(copied.getTagCompound()) && before.equals(stack.getTagCompound()), "Rendering damaged copy leaves both tags intact: " + label);
        return copied;
    }

    private static String[] reversed(String[] values) {
        String[] result = new String[values.length];
        for (int i = 0; i < values.length; i++) result[i] = values[values.length - i - 1];
        return result;
    }

    private static void require(boolean condition, String message) {
        assertions++; if (!condition) throw new AssertionError(message);
    }
}
