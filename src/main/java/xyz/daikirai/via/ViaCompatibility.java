package xyz.daikirai.via;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.channel.Channel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xyz.daikirai.gui.onyx.menu.ViaProtocolScreen;
import xyz.daikirai.via.modern.ViaClient;
import xyz.daikirai.via.modern.ViaSession;
import xyz.daikirai.via.modern.ViaVersions;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** NeoRaven's existing protocol picker backed by the ported 26.3 protocol bridge. */
public final class ViaCompatibility {
    private static final Logger LOG = LogManager.getLogger("NeoRaven/Via");
    private static final ProtocolVersion NATIVE = ProtocolVersion.v1_8;
    private static volatile ProtocolVersion target = NATIVE;
    private static Path targetFile;
    private static boolean initialized;

    private ViaCompatibility() { }

    public static synchronized void initialize(File gameDirectory) {
        if (initialized) return;
        initialized = true;
        // Keep the existing selection file and UI; each channel freezes its own target.
        File legacyFolder = new File(gameDirectory, "ViaMCP");
        targetFile = new File(legacyFolder, "target.txt").toPath();
        target = readTarget();
        ViaClient.helloSource = () -> {
            net.minecraft.client.settings.GameSettings settings = Minecraft.getMinecraft().gameSettings;
            int parts = 0;
            for (net.minecraft.entity.player.EnumPlayerModelParts part : settings.getModelParts()) {
                parts |= part.getPartMask();
            }
            return new ViaClient.Hello(settings.language, settings.renderDistanceChunks,
                    settings.chatVisibility.getChatVisibility(), settings.chatColours, parts,
                    net.minecraft.client.ClientBrandRetriever.getClientModName());
        };
        ViaClient.start(new File(gameDirectory, "config/NeoRaven/via"), "1.0.0", Loader.isModLoaded("viaforge"));
        MinecraftForge.EVENT_BUS.register(new ViaMenuButton());
    }

    public static boolean available() { return ViaClient.ready(); }

    public static List<ProtocolVersion> versions() {
        List<ProtocolVersion> supported = new ArrayList<>();
        supported.add(NATIVE);
        for (ProtocolVersion version : ViaVersions.selectable()) {
            if (version.newerThan(NATIVE)) supported.add(version);
        }
        return Collections.unmodifiableList(supported);
    }

    public static ProtocolVersion target() { return target; }
    public static String name(ProtocolVersion version) {
        return version == null || version.equalTo(NATIVE) ? "1.8.9" : version.getName();
    }
    public static String protocolLabel() { return "Protocol " + name(target); }
    public static void openSelector(GuiScreen parent) {
        Minecraft.getMinecraft().displayGuiScreen(new ViaProtocolScreen(parent));
    }

    public static void select(ProtocolVersion version) throws IOException {
        if (version == null || !versions().contains(version)) throw new IOException("Protocol is not ready or not supported");
        if (version.equalTo(target)) return;
        if (targetFile == null) throw new IOException("Via has not initialized");
        Files.createDirectories(targetFile.getParent());
        Path temporary = Files.createTempFile(targetFile.getParent(), "target-", ".tmp");
        try {
            Files.write(temporary, Collections.singletonList(Integer.toString(version.getVersion())), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
            target = version;
        } finally { Files.deleteIfExists(temporary); }
    }

    private static ProtocolVersion readTarget() {
        try {
            if (Files.isRegularFile(targetFile)) {
                ProtocolVersion version = ProtocolVersion.getProtocol(Integer.parseInt(
                        new String(Files.readAllBytes(targetFile), StandardCharsets.UTF_8).trim()));
                if (version.isKnown() && version.newerThanOrEqualTo(NATIVE)) return version;
            }
        } catch (IOException | NumberFormatException e) { LOG.warn("Unable to read the saved Via target", e); }
        return NATIVE;
    }

    public static void attach(Channel channel) {
        if (channel == null || ViaClient.state() == ViaClient.State.DISABLED) return;
        ProtocolVersion selected = xyz.daikirai.via.modern.ViaConnect.takeForcedTarget(target);
        if (selected == null || selected.equalTo(NATIVE) || ViaSession.of(channel) != null) return;
        if (!ViaClient.ready() && !ViaClient.await(60000)) {
            // Never send a native handshake when the user explicitly selected another version.
            channel.close();
            LOG.error("Cannot connect using {}: {}", selected.getName(), ViaClient.problem());
            return;
        }
        if (channel.pipeline().get("decoder") != null && channel.pipeline().get("encoder") != null) {
            ViaClient.attach(channel, selected);
            if (ViaSession.of(channel) == null) channel.close();
        }
    }

    public static void reorderAfterCompression(Channel channel) { ViaClient.afterCompression(channel); }

    /** Retained for integrations that query the old API; all modern versions now participate. */
    public static boolean usesMovement1206(NetworkManager network) {
        ViaSession session = network == null ? null : ViaSession.of(network.channel());
        return session != null && session.target.newerThanOrEqualTo(ProtocolVersion.v1_20_5);
    }

    public static void flushAttackSwing(NetworkManager network) {
        ViaSession session = network == null ? null : ViaSession.of(network.channel());
        if (session != null) ViaClient.finishNativeAttack();
    }

    public static void playPlacementSound(World world, double x, double y, double z,
                                          String sound, float volume, float pitch) {
        if (world instanceof net.minecraft.client.multiplayer.WorldClient && ViaClient.clientPlacesSounds()) {
            ((net.minecraft.client.multiplayer.WorldClient) world).playSound(x, y, z, sound, volume, pitch, false);
        } else { world.playSoundEffect(x, y, z, sound, volume, pitch); }
    }

    static UserConnection connection(Channel channel) {
        ViaSession session = ViaSession.of(channel);
        return session == null ? null : session.user;
    }

    // The new decoder/encoder bridge owns teleport IDs and acknowledgements end to end.
    public static S08PacketPlayerPosLook restorePositionCorrection(Channel channel, S08PacketPlayerPosLook packet) {
        return packet;
    }
}
