package xyz.daikirai.via.modern;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.*;
import com.viaversion.viaversion.api.protocol.*;
import com.viaversion.viaversion.api.protocol.packet.*;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import com.viaversion.viaversion.data.item.ItemHasherBase;
import com.viaversion.viaversion.protocols.v1_17to1_17_1.packet.ClientboundPackets1_17_1;
import com.viaversion.viaversion.protocols.v1_16_4to1_17.packet.ServerboundPackets1_17;
import com.viaversion.viaversion.protocols.v1_21_4to1_21_5.packet.ClientboundPackets1_21_5;
import com.viaversion.viaversion.protocols.v1_21_4to1_21_5.packet.ServerboundPackets1_21_5;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import io.netty.buffer.*;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Real native click predictions through every actual 47->1.17.1/1.21.5/26.3 Via stage. */
public final class ViaInventoryProtocolCheck {
    private static int assertions;
    private static final Map<Integer, Map<Integer, Integer>> SOURCE_HASHES = new HashMap<Integer, Map<Integer, Integer>>();

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                public void checkPermission(Permission permission) { }
                public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
                public void checkListen(int port) { throw new SecurityException("No listeners"); }
            });
            Field boot = Bootstrap.class.getDeclaredField("alreadyRegistered"); boot.setAccessible(true); boot.setBoolean(null, true);
            net.minecraft.block.Block.registerBlocks(); net.minecraft.item.Item.registerItems();
            ViaClient.load(new File(args[0]), "inventory-prediction-check");
            require(ViaClient.ready() && ViaInventoryProtocol.installed(), "Production startup installs inventory bridge");
            ViaInventoryProtocol.install(); ViaInventoryProtocol.install();
            anchors(Paths.get(args[1]));
            swapBoundaries();
            for (ProtocolVersion version : new ProtocolVersion[]{ProtocolVersion.v1_17_1, ProtocolVersion.v1_21_5, ProtocolVersion.v26_3})
                try (Fixture fixture = new Fixture(version)) { replay(fixture); }
            System.out.println("PASS ViaInventoryProtocolCheck (" + assertions + " assertions; actual native right/left-click, merge, shift, number-key, drag, offhand, reusable stateId, corrections, close/reset, fallback, modern hashed items through full 1.17.1/1.21.5/26.3 chains; no sockets/OpenGL)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    @SuppressWarnings("rawtypes")
    private static final class Fixture implements AutoCloseable {
        final EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        final UserConnectionImpl user = new UserConnectionImpl(channel, true);
        final ProtocolVersion version;
        final List<ProtocolPathEntry> path;
        short action;
        Fixture(ProtocolVersion version) {
            this.version = version;
            SOURCE_HASHES.clear();
            ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            user.getProtocolInfo().setServerProtocolVersion(version);
            user.getProtocolInfo().setClientState(State.PLAY); user.getProtocolInfo().setServerState(State.PLAY);
            ViaSession session = new ViaSession(version, user);
            channel.attr(ViaSession.KEY).set(session);
            channel.pipeline().addFirst(ViaEncodeHandler.NAME, new ViaClientEncodeHandler(user, session));
            path = Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, version);
            List<Protocol> protocols = new ArrayList<Protocol>();
            for (ProtocolPathEntry entry : path) protocols.add(entry.protocol());
            pipeline.add(protocols);
            for (com.viaversion.viaversion.api.data.entity.EntityTracker tracker : user.getEntityTrackers()) tracker.setClientEntityId(1);
        }
        boolean hashed() { return version.newerThanOrEqualTo(ProtocolVersion.v1_21_5); }
        int id(String name) {
            for (int i = path.size() - 1; i >= 0; i--) {
                Protocol protocol = path.get(i).protocol();
                FullMappings mappings = protocol.getMappingData() == null ? null : protocol.getMappingData().getFullItemMappings();
                if (mappings != null) return mappings.id("minecraft:" + name);
            }
            throw new AssertionError("Source item registry");
        }
        Type<Item> itemType() { return version == ProtocolVersion.v26_3 ? VersionedTypes.V26_3.item : VersionedTypes.V1_21_5.item; }
        int setSlotId() { return version == ProtocolVersion.v26_3 ? ClientboundPackets26_3.CONTAINER_SET_SLOT.getId() : hashed() ? ClientboundPackets1_21_5.CONTAINER_SET_SLOT.getId() : ClientboundPackets1_17_1.CONTAINER_SET_SLOT.getId(); }
        int clickId() { return version == ProtocolVersion.v26_3 ? ServerboundPackets26_3.CONTAINER_CLICK.getId() : hashed() ? ServerboundPackets1_21_5.CONTAINER_CLICK.getId() : ServerboundPackets1_17.CONTAINER_CLICK.getId(); }
        ItemStack source(int window, int state, int slot, String name, int amount) throws Exception {
            return source(window, state, slot, name, amount, null);
        }
        ItemStack source(int window, int state, int slot, String name, int amount, Integer stackLimit) throws Exception {
            ByteBuf bytes = Unpooled.buffer();
            try {
                if (hashed()) Types.VAR_INT.writePrimitive(bytes, window); else bytes.writeByte(window);
                Types.VAR_INT.writePrimitive(bytes, state); bytes.writeShort(slot);
                Item source;
                if (hashed()) {
                    StructuredItem structured = new StructuredItem(id(name), amount);
                    structured.dataContainer().setIdLookup(path.get(path.size() - 1).protocol(), false);
                    CompoundTag custom = new CompoundTag(); custom.putString("inventory_fixture", "preserve exact hash");
                    structured.dataContainer().set(StructuredDataKey.CUSTOM_DATA, custom);
                    if (stackLimit != null) structured.dataContainer().set(StructuredDataKey.MAX_STACK_SIZE, stackLimit);
                    ItemHasherBase hasher = user.getItemHasher(path.get(path.size() - 1).protocol());
                    HashedItem original = hasher.toHashedItem(structured, false);
                    SOURCE_HASHES.put(structured.identifier(), new HashMap<Integer, Integer>(original.dataHashesById()));
                    source = structured; itemType().write(bytes, source);
                } else {
                    source = new DataItem(id(name), (byte) amount, (short) 0, null); Types.ITEM1_13_2.write(bytes, source);
                }
                PacketWrapper wrapper = PacketWrapper.create(setSlotId(), bytes, user);
                try { wrapper.apply(Direction.CLIENTBOUND, State.PLAY, user.getProtocolInfo().getPipeline().reversedPipes()); }
                catch (CancelException offhand) {
                    require(window == 0 && slot == 45, "Only native offhand packet is lawfully consumed by Rewind");
                    ViaOffhandStorage.Update update;
                    while ((update = ViaOffhandProtocol.storage(user).poll()) != null) if (update.kind == ViaOffhandStorage.LOCAL_ITEM) {
                        ByteBuf nativeOffhand = Unpooled.wrappedBuffer(update.item);
                        try { return new PacketBuffer(nativeOffhand).readItemStackFromBuffer(); }
                        finally { nativeOffhand.release(); }
                    }
                    throw new AssertionError("Native offhand observer preserved the cancelled packet's item");
                }
                ByteBuf nativeBytes = Unpooled.buffer();
                try {
                    wrapper.writeToBuffer(nativeBytes);
                    require(Types.VAR_INT.readPrimitive(nativeBytes) == 0x2F, "Source update reaches actual native SET_SLOT: " + version);
                    require(nativeBytes.readUnsignedByte() == window && nativeBytes.readShort() == slot, "Native window and slot retained");
                    return new PacketBuffer(nativeBytes).readItemStackFromBuffer();
                } finally { nativeBytes.release(); }
            } finally { bytes.release(); discard(channel); }
        }
        Wire click(Container container, EntityPlayer player, int slot, int button, int mode) throws Exception {
            ItemStack[] before = ViaInventoryBridge.before(container);
            ItemStack clicked = ViaInventoryBridge.click(container, slot, button, mode, player);
            ViaInventoryBridge.Prediction prediction = ViaInventoryBridge.after(container, player, before);
            C0EPacketClickWindow packet = new C0EPacketClickWindow(container.windowId, slot, button, mode, clicked, ++action);
            ViaInventoryBridge.record(user, packet, prediction);
            return send(packet);
        }
        Wire send(C0EPacketClickWindow packet) throws Exception {
            ByteBuf payload = Unpooled.buffer(), output = null;
            try {
                packet.writePacketData(new PacketBuffer(payload));
                PacketWrapper wrapper = PacketWrapper.create(0x0E, payload, user);
                try {
                    wrapper.apply(Direction.SERVERBOUND, State.PLAY, user.getProtocolInfo().getPipeline().pipes());
                    output = Unpooled.buffer(); wrapper.writeToBuffer(output);
                } catch (CancelException replacement) {
                    channel.runPendingTasks(); output = (ByteBuf) channel.readOutbound();
                }
                require(output != null, "Native click emits a translated packet: " + version);
                require(Types.VAR_INT.readPrimitive(output) == clickId(), "Actual modern CONTAINER_CLICK id");
                Wire wire = new Wire();
                wire.window = hashed() ? Types.VAR_INT.readPrimitive(output) : output.readUnsignedByte();
                wire.state = Types.VAR_INT.readPrimitive(output); wire.slot = output.readShort();
                wire.button = output.readByte(); wire.mode = Types.VAR_INT.readPrimitive(output);
                int size = Types.VAR_INT.readPrimitive(output);
                for (int i = 0; i < size; i++) wire.changed.put((int) output.readShort(), hashed() ? Types.HASHED_ITEM.read(output) : Types.ITEM1_13_2.read(output));
                wire.carried = hashed() ? Types.HASHED_ITEM.read(output) : Types.ITEM1_13_2.read(output);
                require(!output.isReadable(), "Entire modern payload consumed, including changed slots and cursor");
                require(channel.readOutbound() == null, "One modern packet per click");
                return wire;
            } finally { payload.release(); if (output != null) output.release(); discard(channel); }
        }
        public void close() { channel.finish(); discard(channel); }
    }

    private static final class Wire {
        int window, state, slot, button, mode;
        final Map<Integer, ItemBase> changed = new LinkedHashMap<Integer, ItemBase>();
        ItemBase carried;
    }

    private static void swapBoundaries() throws Exception {
        EntityPlayer player = player();
        Container limit = new OneSlotContainer(false);
        limit.putStackInSlot(0, new ItemStack(Items.diamond, 1));
        player.inventory.setInventorySlotContents(0, new ItemStack(Items.stone_pickaxe, 1));
        ViaInventoryBridge.click(limit, 0, 0, 2, player);
        require(limit.getSlot(0).getStack().getItem() == Items.stone_pickaxe && player.inventory.getStackInSlot(0).getItem() == Items.diamond, "Occupied one-item slot swaps without overflow");
        limit.putStackInSlot(0, new ItemStack(Items.diamond, 1));
        player.inventory.setInventorySlotContents(0, new ItemStack(Items.apple, 8));
        player.inventory.setInventorySlotContents(1, null);
        ViaInventoryBridge.click(limit, 0, 0, 2, player);
        require(limit.getSlot(0).getStack().getItem() == Items.apple && limit.getSlot(0).getStack().stackSize == 1, "Oversized hotbar swap obeys clicked slot capacity");
        require(player.inventory.getStackInSlot(0).stackSize == 7 && player.inventory.getStackInSlot(1).getItem() == Items.diamond, "Capacity-limited swap retains hotbar remainder and relocates displaced item");
        Container blocked = new OneSlotContainer(true); blocked.putStackInSlot(0, new ItemStack(Items.diamond, 1));
        ViaInventoryBridge.click(blocked, 0, 0, 2, player);
        require(blocked.getSlot(0).getStack().getItem() == Items.diamond && player.inventory.getStackInSlot(0).stackSize == 7, "A slot denying pickup cannot be swapped");
        Container rejects = new OneSlotContainer(false, true); rejects.putStackInSlot(0, new ItemStack(Items.diamond, 1));
        ViaInventoryBridge.click(rejects, 0, 0, 2, player);
        require(rejects.getSlot(0).getStack().getItem() == Items.diamond && player.inventory.getStackInSlot(0).stackSize == 7, "A slot rejecting the hotbar stack remains unchanged");
        player.inventory.setInventorySlotContents(0, null);
        ViaInventoryBridge.click(rejects, 0, 0, 2, player);
        require(rejects.getSlot(0).getStack() == null && player.inventory.getStackInSlot(0).getItem() == Items.diamond, "Empty hotbar may take an output stack even though output rejects insertion");
        ContainerPlayer inventory = new ContainerPlayer(player.inventory, true, player);
        ItemStack unchanged = player.inventory.getStackInSlot(0);
        ViaInventoryBridge.click(inventory, 36, 0, 2, player);
        require(player.inventory.getStackInSlot(0) == unchanged, "Swapping a hotbar slot with itself leaves native stack unchanged");
        Container brewing = new ContainerBrewingStand(player.inventory, new InventoryBasic("brewing", false, 4));
        ItemStack[] before = ViaInventoryBridge.before(brewing);
        brewing.putStackInSlot(4, new ItemStack(Items.apple, 3));
        ViaInventoryBridge.Prediction shifted = ViaInventoryBridge.after(brewing, player, before);
        require(shifted.changed.size() == 1 && shifted.changed.containsKey((short) 5), "Brewing prediction skips the 1.9 fuel slot at modern index4");
    }
    private static final class OneSlotContainer extends Container {
        OneSlotContainer(boolean blocked) { this(blocked, false); }
        OneSlotContainer(final boolean blocked, final boolean rejects) {
            addSlotToContainer(new Slot(new InventoryBasic("capacity", false, 1), 0, 0, 0) {
                public int getSlotStackLimit() { return 1; }
                public boolean canTakeStack(EntityPlayer player) { return !blocked; }
                public boolean isItemValid(ItemStack item) { return !rejects; }
            });
        }
        public boolean canInteractWith(EntityPlayer player) { return true; }
    }

    private static void replay(Fixture fixture) throws Exception {
        EntityPlayer player = player();
        ContainerChest container = new ContainerChest(player.inventory, new InventoryBasic("fixture", false, 27), player);
        container.windowId = 7; player.openContainer = container;
        ItemStack stone = fixture.source(7, 42, 0, "stone", 7);
        container.putStackInSlot(0, stone.copy());
        Wire split = fixture.click(container, player, 0, 1, 0);
        require(split.window == 7 && split.state == 42 && split.slot == 0 && split.button == 1 && split.mode == 0, "Right-click preserves full modern header and current state");
        require(split.changed.size() == 1, "Only actually split source slot changes");
        item(split.changed.get(0), fixture.id("stone"), 3, fixture.hashed(), "Right-click leaves floor half in source");
        item(split.carried, fixture.id("stone"), 4, fixture.hashed(), "Right-click carries ceiling half");
        Wire mergeOne = fixture.click(container, player, 0, 1, 0);
        require(mergeOne.state == 42, "Same server stateId is reused by the second click without intervening server packets");
        item(mergeOne.changed.get(0), fixture.id("stone"), 4, fixture.hashed(), "Right-click merging predicts one extra in slot");
        item(mergeOne.carried, fixture.id("stone"), 3, fixture.hashed(), "Right-click merging predicts reduced cursor");
        Wire mergeAll = fixture.click(container, player, 0, 0, 0);
        require(mergeAll.state == 42, "Third click also keeps latest stateId");
        item(mergeAll.changed.get(0), fixture.id("stone"), 7, fixture.hashed(), "Left-click merges all cursor items");
        empty(mergeAll.carried, "Left-click merge clears cursor");

        ItemStack correction = fixture.source(7, 73, 0, "stone", 9); container.putStackInSlot(0, correction.copy());
        Wire corrected = fixture.click(container, player, 0, 1, 0);
        require(corrected.state == 73, "Server correction replaces latest stateId");
        item(corrected.carried, fixture.id("stone"), 5, fixture.hashed(), "Server-corrected count drives next native prediction");
        clear(container, player);
        container.putStackInSlot(0, correction.copy());
        Wire shift = fixture.click(container, player, 0, 0, 1);
        require(shift.state == 73 && shift.mode == 1, "Shift-click carries actual latest state instead of forced -1");
        require(shift.changed.size() == 2 && shift.changed.containsKey(0) && shift.changed.containsKey(62), "Shift-click reports both native source and destination");
        empty(shift.changed.get(0), "Shift-click empties chest source"); item(shift.changed.get(62), fixture.id("stone"), 9, fixture.hashed(), "Shift-click target matches native reverse hotbar merge");
        empty(shift.carried, "Shift-click keeps empty cursor");

        clear(container, player);
        ItemStack diamond = fixture.source(7, 91, 54, "diamond", 2);
        container.putStackInSlot(0, stone.copy()); container.putStackInSlot(54, diamond);
        Wire swap = fixture.click(container, player, 0, 0, 2);
        require(swap.state == 91 && swap.changed.size() == 2, "Modern chest number-key swap preserves state and reports exactly two changes");
        item(swap.changed.get(0), fixture.id("diamond"), 2, fixture.hashed(), "Modern chest swap places occupied hotbar stack directly into clicked slot");
        item(swap.changed.get(54), fixture.id("stone"), 7, fixture.hashed(), "Number-key chest item reaches hotbar"); empty(swap.carried, "Number-key swap leaves cursor empty");

        clear(container, player); ItemStack drag = stone.copy(); drag.stackSize = 8; player.inventory.setItemStack(drag);
        Wire start = fixture.click(container, player, -999, 0, 5);
        require(start.changed.isEmpty() && start.state == 91, "Drag-start sends empty changed map with actual state");
        item(start.carried, fixture.id("stone"), 8, fixture.hashed(), "Drag-start preserves real cursor");
        require(fixture.click(container, player, 0, 1, 5).changed.isEmpty(), "Adding first drag slot does not mutate inventory");
        require(fixture.click(container, player, 1, 1, 5).changed.isEmpty(), "Adding second drag slot does not mutate inventory");
        Wire end = fixture.click(container, player, -999, 2, 5);
        require(end.state == 91 && end.changed.size() == 2, "Drag end contains both actual changes");
        item(end.changed.get(0), fixture.id("stone"), 4, fixture.hashed(), "Drag divides first slot exactly");
        item(end.changed.get(1), fixture.id("stone"), 4, fixture.hashed(), "Drag divides second slot exactly"); empty(end.carried, "Drag end cursor is empty");

        if (fixture.hashed()) {
            clear(container, player);
            ItemStack wind = fixture.source(7, 101, 0, "wind_charge", 6);
            require(wind.getItem() == Items.snowball, "Real modern wind charge reaches native snowball proxy");
            require(ViaInventoryBridge.stackLimit(wind, 16) == 64, "Modern wind proxy uses 64-stack limit while carrier snowball is 16");
            require(ViaInventoryBridge.stackLimit(new ItemStack(Items.snowball), 16) == 16, "Ordinary snowball keeps its native stack limit");
            container.putStackInSlot(0, wind.copy());
            Wire pickupWind = fixture.click(container, player, 0, 0, 0);
            require(pickupWind.state == 101, "Wind-charge click retains current state");
            empty(pickupWind.changed.get(0), "Wind pickup empties source slot");
            item(pickupWind.carried, fixture.id("wind_charge"), 6, true, "Wind cursor restores modern wind-charge identity and source component hashes");
            Wire placeWind = fixture.click(container, player, 1, 1, 0);
            item(placeWind.changed.get(1), fixture.id("wind_charge"), 1, true, "Changed slot restores wind-charge identity instead of ordinary snowball");
            item(placeWind.carried, fixture.id("wind_charge"), 5, true, "Wind cursor count changes while component hash survives");
            clear(container, player); container.putStackInSlot(0, wind.copy());
            Wire dropWind = fixture.click(container, player, 0, 0, 4);
            require(dropWind.changed.size() == 1 && dropWind.state == 101, "Throw uses precise changed map and current state");
            item(dropWind.changed.get(0), fixture.id("wind_charge"), 5, true, "Throw predicts one wind charge removed"); empty(dropWind.carried, "Throw keeps cursor empty");
        }

        clear(container, player);
        ContainerPlayer inventory = new ContainerPlayer(player.inventory, true, player); player.inventoryContainer = inventory; player.openContainer = inventory;
        inventory.putStackInSlot(9, fixture.source(0, 103, 9, "stone", 7));
        inventory.putStackInSlot(36, fixture.source(0, 104, 36, "diamond", 2));
        Wire playerSwap = fixture.click(inventory, player, 9, 0, 2);
        require(playerSwap.state == 104 && playerSwap.changed.size() == 2, "Player-inventory number-key swap reports exactly two slots");
        item(playerSwap.changed.get(9), fixture.id("diamond"), 2, fixture.hashed(), "Player-inventory number-key swap moves hotbar stack to inventory");
        item(playerSwap.changed.get(36), fixture.id("stone"), 7, fixture.hashed(), "Player-inventory number-key swap moves inventory stack to hotbar");
        clear(inventory, player);
        ViaOffhandInventory.attach(player); ViaOffhandState.set(player, fixture.source(0, 105, 45, "stone", 7));
        Wire offhand = fixture.click(inventory, player, 45, 1, 0);
        require(offhand.window == 0 && offhand.state == 105 && offhand.slot == 45 && offhand.changed.size() == 1, "Native offhand slot45 uses same full modern prediction path");
        item(offhand.changed.get(45), fixture.id("stone"), 3, fixture.hashed(), "Offhand split source is exact"); item(offhand.carried, fixture.id("stone"), 4, fixture.hashed(), "Offhand split cursor is exact");
        ViaOffhandInventory.detach(player); ViaOffhandState.clear();

        C0EPacketClickWindow fallback = new C0EPacketClickWindow(7, 0, 0, 0, null, ++fixture.action);
        Wire unchanged = fixture.send(fallback);
        require(unchanged.changed.isEmpty(), "Uncaptured module/native packets retain original Via fallback");
        fixture.source(200, 123, 0, "stone", 4);
        require(ViaInventoryProtocol.storage(fixture.user).stateIds.get(200) == 123, "SET_SLOT observer stores unsigned window ids above 127 without treating them as cursor sentinels");
        if (fixture.hashed()) {
            ItemStack shield = fixture.source(7, 130, 0, "shield", 1);
            ItemStack horn = fixture.source(7, 131, 0, "goat_horn", 1);
            require(ViaInventoryBridge.stackLimit(shield, 64) == 1 && ViaInventoryBridge.stackLimit(horn, 64) == 1, "Shield and goat-horn proxies retain modern unstackable defaults");
            ItemStack customLimit = fixture.source(7, 132, 0, "snowball", 20, 42);
            require(ViaInventoryBridge.stackLimit(customLimit, 16) == 42, "Real modern max_stack_size component survives the entire clientbound chain");
            NBTTagCompound tag = customLimit.getTagCompound(), backup = tag.getCompoundTag("VV|DataComponents");
            require(backup.hasKey("max_stack_size", 3), "Modern max-stack component is stored in Via's actual reversible backup");
            backup.setInteger("max_stack_size", 999); require(ViaInventoryBridge.stackLimit(customLimit, 16) == 99, "Oversized backup stack limit is clamped");
            backup.setInteger("max_stack_size", 0); require(ViaInventoryBridge.stackLimit(customLimit, 16) == 1, "Zero backup stack limit is clamped");
            backup.setInteger("max_stack_size", -5); require(ViaInventoryBridge.stackLimit(customLimit, 16) == 1, "Negative backup stack limit is clamped");
        }
        ViaInventoryProtocol.Storage storage = ViaInventoryProtocol.storage(fixture.user);
        fixture.click(container, player, 0, 0, 0); // Consume any prior precise marker before cleanup probes.
        int closeId = fixture.version == ProtocolVersion.v26_3 ? ClientboundPackets26_3.CONTAINER_CLOSE.getId() : fixture.hashed() ? ClientboundPackets1_21_5.CONTAINER_CLOSE.getId() : ClientboundPackets1_17_1.CONTAINER_CLOSE.getId();
        ByteBuf closed = Unpooled.buffer();
        try {
            if (fixture.hashed()) Types.VAR_INT.writePrimitive(closed, 7); else closed.writeByte(7);
            PacketWrapper wrapper = PacketWrapper.create(closeId, closed, fixture.user);
            wrapper.apply(Direction.CLIENTBOUND, State.PLAY, fixture.user.getProtocolInfo().getPipeline().reversedPipes());
        } finally { closed.release(); discard(fixture.channel); }
        require(!storage.stateIds.containsKey(7) && storage.stateIds.containsKey(0), "Server close clears only that container's state");
        PacketWrapper respawn = PacketWrapper.create(ClientboundPackets1_9.RESPAWN, fixture.user);
        respawn.write(Types.INT, 0); respawn.write(Types.UNSIGNED_BYTE, (short) 2); respawn.write(Types.UNSIGNED_BYTE, (short) 0); respawn.write(Types.STRING, "default");
        respawn.resetReader();
        fixture.user.getProtocolInfo().getPipeline().getProtocol(Protocol1_9To1_8.class).transform(Direction.CLIENTBOUND, State.PLAY, respawn);
        require(storage.stateIds.isEmpty(), "Registered real respawn boundary clears all remembered container states");
    }

    private static void anchors(Path root) throws Exception {
        ClassNode controller = read("net/minecraft/client/multiplayer/PlayerControllerMP"); int slots = 0, sends = 0;
        for (Object method : controller.methods) {
            MethodNode node = (MethodNode) method; if (!node.name.equals("windowClick")) continue;
            for (AbstractInsnNode instruction : node.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
                MethodInsnNode invoke = (MethodInsnNode) instruction;
                if (invoke.owner.equals("net/minecraft/inventory/Container") && invoke.name.equals("slotClick")) slots++;
                if (invoke.owner.equals("net/minecraft/client/network/NetHandlerPlayClient") && invoke.name.equals("addToSendQueue")) sends++;
            }
        }
        require(slots == 1 && sends == 1, "Exact native windowClick has one slotClick and one send matching require=1 anchors");
        ClassNode mixin = read("xyz/daikirai/mixin/via/client/MixinPlayerControllerMPInventoryVia"); int before = 0, after = 0, attach = 0;
        for (Object method : mixin.methods) for (AbstractInsnNode instruction : ((MethodNode) method).instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode invoke = (MethodInsnNode) instruction;
            if (invoke.owner.equals("xyz/daikirai/via/modern/ViaInventoryBridge")) { if (invoke.name.equals("before")) before++; if (invoke.name.equals("after")) after++; if (invoke.name.equals("attach")) attach++; }
        }
        require(before == 1 && after == 1 && attach == 1, "Registered mixin captures both sides once and associates original packet");
        require(new String(Files.readAllBytes(root.resolve("src/main/resources/clickgui.mixins.json")), "UTF-8").contains("client.MixinPlayerControllerMPInventoryVia"), "Inventory capture mixin enabled");
        ClassNode stack = read("net/minecraft/item/ItemStack"); int limits = 0;
        for (Object method : stack.methods) if (((MethodNode) method).name.equals("getMaxStackSize")) {
            require(((MethodNode) method).desc.equals("()I"), "Stack-limit return hook has exact native method descriptor"); limits++;
        }
        require(limits == 1, "Exactly one actual ItemStack.getMaxStackSize method matches return hook");
        require(new String(Files.readAllBytes(root.resolve("src/main/resources/clickgui.mixins.json")), "UTF-8").contains("inventory.MixinItemStackInventoryVia"), "Modern proxy stack-limit mixin enabled");
    }
    private static ClassNode read(String name) throws Exception {
        try (InputStream stream = ViaInventoryProtocolCheck.class.getClassLoader().getResourceAsStream(name + ".class")) { ClassNode node = new ClassNode(); new ClassReader(stream).accept(node, 0); return node; }
    }
    private static EntityPlayer player() throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        EntityPlayer player = (EntityPlayer) ((Unsafe) field.get(null)).allocateInstance(Player.class);
        player.inventory = new InventoryPlayer(player); player.capabilities = new PlayerCapabilities(); return player;
    }
    public static final class Player extends EntityPlayer {
        public Player() { super(null, new com.mojang.authlib.GameProfile(new UUID(0, 1), "inventoryCheck")); }
        public boolean isSpectator() { return false; }
        public EntityItem dropPlayerItemWithRandomChoice(ItemStack stack, boolean trace) { return null; }
    }
    private static void clear(Container container, EntityPlayer player) { for (int i = 0; i < container.inventorySlots.size(); i++) container.putStackInSlot(i, null); player.inventory.setItemStack(null); }
    private static void item(ItemBase item, int id, int count, boolean hashed, String message) {
        require(item != null && item.identifier() == id && item.amount() == count, message + " (id/count)");
        if (hashed) {
            require(item instanceof HashedItem && !((HashedItem) item).dataHashesById().isEmpty(), message + " (preserves server component hashes)");
            require(((HashedItem) item).dataHashesById().equals(SOURCE_HASHES.get(id)), message + " (component hash map exactly equals original server item)");
        }
    }
    private static void empty(ItemBase item, String message) { require(item == null || item.isEmpty(), message); }
    private static void discard(EmbeddedChannel channel) { Object item; while ((item = channel.readInbound()) != null) ReferenceCountUtil.release(item); while ((item = channel.readOutbound()) != null) ReferenceCountUtil.release(item); }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
