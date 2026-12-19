package xyz.daikirai.via.modern;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.NetworkManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.crypto.Cipher;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;

/**
 * What the mixins call. Nothing here mentions a ViaVersion type, and only the cross-version code
 * itself is guarded:
 * <ul>
 * <li>A connection's own errors (refused, timed out, unknown host) always reach the caller
 * untouched, exactly as without cross-version support. They never count as a Via failure.</li>
 * <li>If the bundled ViaVersion cannot be linked at all ({@link LinkageError}), cross-version
 * support switches off for the session; the UI says so and connections go out as plain 1.8.</li>
 * <li>Any other error in the cross-version code affects that one call only: it is logged, the
 * player is told, and the next connection tries again.</li>
 * </ul>
 */
public final class ViaHooks {
    private ViaHooks() { }

    private static final Logger LOGGER = LogManager.getLogger("NeoRaven/Via");
    private static volatile String disabled;

    /** Why cross-version support was switched off for this session, or null while it is on. */
    public static String disabledReason() {
        return disabled;
    }

    /**
     * An error in the cross-version code (never one of the connection's own).
     *
     * @param what what was being done, shown to the player
     */
    private static void failed(String what, Throwable t) {
        if (t instanceof LinkageError) {
            if (disabled == null) {
                disabled = "Via 无法加载（" + t.getClass().getSimpleName() + "）";
                LOGGER.error("Cross-version support disabled for this session: the bundled ViaVersion cannot be linked", t);
                notifyPlayer("跨版本已停用", "Via 无法加载，本次游戏按 1.8 连接");
            }
            return;
        }
        LOGGER.error("Cross-version: {} failed", what, t);
        notifyPlayer("跨版本出错", what + "失败，这次按 1.8 连接");
    }

    private static void notifyPlayer(String title, String message) {
        try {
            ViaConnect.notifyLater(title, message);
        } catch (Throwable ignored) {
            // The notification itself must never get in the way.
        }
    }

    // ------------------------------------------------------------------ startup

    public enum WorldConfiguration { NONE, ACTIVE, BRIEF }

    /** Called once per client tick. A short configuration can finish between two ticks. */
    public static WorldConfiguration pollWorldConfiguration() {
        if (disabled != null) return WorldConfiguration.NONE;
        try {
            ViaSession session = ViaClient.ready() ? ViaClient.currentSession() : null;
            if (session == null || session.dialog != null) return WorldConfiguration.NONE;
            boolean started = session.reconfigurationPending.get() && session.reconfigurationPending.getAndSet(false);
            if (session.configurationSince != 0) return WorldConfiguration.ACTIVE;
            if (started) return WorldConfiguration.BRIEF;
        } catch (Throwable failure) {
            failed("读取世界配置状态", failure);
        }
        return WorldConfiguration.NONE;
    }

    public static void onClientTickEnd() {
        if (disabled != null) return;
        try {
            ViaClient.onClientTickEnd();
        } catch (Throwable t) {
            failed("结束客户端 tick", t);
        }
    }

    public static int nativeReminderTicks(int original) {
        if (disabled != null) return original;
        try { return ViaClient.nativeReminderTicks(original); }
        catch (Throwable failure) { failed("读取移动心跳间隔", failure); return original; }
    }

    public static double nativePositionThreshold(double original) {
        if (disabled != null) return original;
        try { return ViaClient.nativePositionThreshold(original); }
        catch (Throwable failure) { failed("读取移动发包阈值", failure); return original; }
    }

    public static boolean usesModernCollisionShapes() {
        if (disabled != null) return false;
        try { return ViaClient.usesModernCollisionShapes(); }
        catch (Throwable failure) { failed("读取现代碰撞兼容状态", failure); return false; }
    }

    public static int nativeMovementPhysicsMode(net.minecraft.entity.EntityLivingBase entity) {
        if (disabled != null) return 0;
        try {
            if (net.minecraft.client.Minecraft.getMinecraft().thePlayer != entity) return 0;
            return ViaClient.nativeMovementPhysicsMode();
        } catch (Throwable failure) { failed("读取现代移动兼容状态", failure); return 0; }
    }

    public static boolean nativeBubbleColumnPhysics(net.minecraft.entity.EntityLivingBase entity) {
        if (disabled != null || !(entity instanceof net.minecraft.client.entity.EntityPlayerSP)) return false;
        try {
            net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getMinecraft();
            if (client == null) return false;
            net.minecraft.client.entity.EntityPlayerSP player = client.thePlayer;
            ViaSession session = ViaClient.currentSession();
            return player != null && player == entity && !player.capabilities.isFlying && !player.isRiding()
                    && session != null && ViaBubbleColumnProtocol.active(session.user);
        } catch (Throwable failure) { failed("读取气泡柱兼容状态", failure); return false; }
    }

    public static boolean nativeBubbleColumnEffectsAfterTravel(net.minecraft.entity.EntityLivingBase entity) {
        if (!nativeBubbleColumnPhysics(entity)) return false;
        ViaSession session = ViaClient.currentSession();
        return session != null && ViaBubbleColumnProtocol.effectsAfterTravel(session.user);
    }

    public static double nativeBubbleColumnInset(net.minecraft.entity.EntityLivingBase entity) {
        ViaSession session = ViaClient.currentSession();
        return ViaBubbleColumnProtocol.inset(session == null ? null : session.user);
    }

    public static boolean nativeBubbleColumnOpenSurface(net.minecraft.entity.EntityLivingBase entity) {
        ViaSession session = ViaClient.currentSession();
        return session != null && ViaBubbleColumnProtocol.openSurfacePredicate(session.user);
    }

    public static boolean nativeModernTerrainPhysics(net.minecraft.entity.EntityLivingBase entity) {
        if (disabled != null) return false;
        try {
            net.minecraft.client.entity.EntityPlayerSP player = net.minecraft.client.Minecraft.getMinecraft().thePlayer;
            return player != null && player == entity && !player.capabilities.isFlying && !player.isRiding()
                    && ViaClient.usesModernTerrainPhysics();
        } catch (Throwable failure) { failed("读取地形与流体兼容状态", failure); return false; }
    }

    public static boolean nativeSneakSlowdown(net.minecraft.util.MovementInput input,
                                              boolean previousSneak, boolean currentSneak) {
        if (disabled != null) return currentSneak;
        try {
            net.minecraft.client.entity.EntityPlayerSP player = net.minecraft.client.Minecraft.getMinecraft().thePlayer;
            if (player == null || player.movementInput != input || player.capabilities.isFlying || player.isRiding()) {
                return currentSneak;
            }
            Boolean modernSlow = ViaModernSwimmingState.slowInput(player);
            if (modernSlow != null) return modernSlow;
            return ViaClient.usesModernSneakTiming() ? previousSneak : currentSneak;
        } catch (Throwable failure) { failed("同步现代蹲伏减速时序", failure); return currentSneak; }
    }

    public static void onNativePlayerTick(net.minecraft.client.entity.EntityPlayerSP player) {
        if (disabled != null) return;
        try {
            net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getMinecraft();
            if (minecraft.thePlayer != player) return;
            net.minecraft.client.settings.GameSettings keys = minecraft.gameSettings;
            // Modern Input contains the seven held controls, including opposite keys and the
            // sprint key itself. It is not a reconstruction from velocity or sprinting state.
            int flags = (keys.keyBindForward.isKeyDown() ? 1 : 0)
                    | (keys.keyBindBack.isKeyDown() ? 2 : 0)
                    | (keys.keyBindLeft.isKeyDown() ? 4 : 0)
                    | (keys.keyBindRight.isKeyDown() ? 8 : 0)
                    | (keys.keyBindJump.isKeyDown() ? 16 : 0)
                    | (keys.keyBindSneak.isKeyDown() ? 32 : 0)
                    | (keys.keyBindSprint.isKeyDown() ? 64 : 0);
            ViaClient.captureNativeInput(flags, player, player.isCollidedHorizontally);
        } catch (Throwable failure) { failed("同步原生玩家输入", failure); }
    }

    public static void onNativeUseItem(net.minecraft.entity.player.EntityPlayer player) {
        if (disabled != null) return;
        try {
            net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getMinecraft();
            if (!minecraft.isCallingFromMinecraftThread() || minecraft.thePlayer != player) return;
            // Copy values now; the event-loop callback must not read a later game tick's view.
            ViaClient.captureNativeUseRotation(player.rotationYaw, player.rotationPitch);
        } catch (Throwable failure) { failed("同步右键交互视角", failure); }
    }

    /** Local-only interaction state must not survive a change of connection or player. */
    public static Object nativeInteractionSessionIdentity(net.minecraft.entity.player.EntityPlayer player) {
        if (disabled != null || player == null) return null;
        try {
            net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getMinecraft();
            if (minecraft.thePlayer != player || !minecraft.isCallingFromMinecraftThread()) return null;
            return ViaClient.nativeInteractionSessionIdentity();
        } catch (Throwable failure) { failed("读取现代交互兼容状态", failure); return null; }
    }

    public static boolean nativeModernInteractionPackets(net.minecraft.client.entity.EntityPlayerSP player) {
        return nativeInteractionSessionIdentity(player) != null;
    }

    public static void onNativeAttack(net.minecraft.entity.player.EntityPlayer player) {
        if (nativeInteractionSessionIdentity(player) == null) return;
        try { ViaClient.finishNativeAttack(); }
        catch (Throwable failure) { failed("同步普通攻击挥手顺序", failure); }
    }

    public static void onNativeSpearAttack(net.minecraft.entity.player.EntityPlayer player) {
        if (nativeInteractionSessionIdentity(player) == null) return;
        try { ViaClient.sendNativeSpearAttack(); }
        catch (Throwable failure) { failed("发送现代长矛刺击", failure); }
    }

    /** A legacy sword's BLOCK action is a local animation on the selected 26.3 connection. */
    public static boolean nativeCosmeticSwordBlock(net.minecraft.entity.player.EntityPlayer player,
                                                   net.minecraft.item.ItemStack stack) {
        if (stack == null || nativeInteractionSessionIdentity(player) == null) return false;
        net.minecraft.item.Item item = stack.getItem();
        return (item == net.minecraft.init.Items.wooden_sword || item == net.minecraft.init.Items.stone_sword
                || item == net.minecraft.init.Items.iron_sword || item == net.minecraft.init.Items.golden_sword
                || item == net.minecraft.init.Items.diamond_sword)
                && stack.getItemUseAction() == net.minecraft.item.EnumAction.BLOCK
                && !ViaModernItemUsePhysics.hasTranslatedIdentity(stack);
    }

    /** Starts loading in the background and adds the vanilla server list button. */
    public static void start(java.io.File folder, String clientVersion) {
        try {
            boolean viaForge = net.minecraftforge.fml.common.Loader.isModLoaded("viaforge");
            ViaClient.helloSource = () -> {
                // The client's own options, as it would send them after Join Game.
                net.minecraft.client.settings.GameSettings settings = net.minecraft.client.Minecraft.getMinecraft().gameSettings;
                int parts = 0;
                for (net.minecraft.entity.player.EnumPlayerModelParts part : settings.getModelParts()) parts |= part.getPartMask();
                return new ViaClient.Hello(settings.language, settings.renderDistanceChunks, settings.chatVisibility.getChatVisibility(),
                        settings.chatColours, parts, net.minecraft.client.ClientBrandRetriever.getClientModName());
            };
            // Dialogs a 1.21.6+ server shows before Join Game are drawn by the client itself.
            // Boop has no glass dialog toolkit, so the presenter stays unset and ViaDialogView
            // falls back to its own rendering path.
            ViaClient.start(folder, clientVersion, viaForge);
            // Boop does not bundle an account manager, so the plain Forge bus is used.
        } catch (Throwable t) {
            failed("启动跨版本", t);
        }
    }

    // ------------------------------------------------------------------ connecting

    public static void noteServerData(ServerData data) {
        if (disabled != null) return;
        try {
            ViaConnect.noteServerData(data);
        } catch (Throwable t) {
            failed("记录服务器", t);
        }
    }

    public static void prepare(Object screen, String host, int port) {
        if (disabled != null) return;
        try {
            ViaConnect.prepare(screen, host, port);
        } catch (Throwable t) {
            failed("准备连接", t);
        }
    }

    /** The connecting screen's connection: the version is decided first, then the connection is opened. */
    public static NetworkManager connectFromScreen(InetAddress address, int port, boolean nativeTransport) throws IOException {
        Object target = null;
        boolean cancelled = false;
        if (disabled == null) {
            try {
                target = ViaConnect.decideForScreen(address, port);
                cancelled = ViaConnect.screenCancelled();
            } catch (Throwable t) {
                target = null;
                failed("选择版本", t);
            }
        }
        // The player gave up while the version was being checked; vanilla returns quietly on this.
        if (cancelled) throw new ConnectException("Connection cancelled");
        return target == null
                ? NetworkManager.createNetworkManagerAndConnect(address, port, nativeTransport)
                : ViaConnect.open(target, address, port, nativeTransport);
    }

    public static void pinging(ServerData server) {
        if (disabled != null) return;
        try {
            ViaConnect.pinging(server);
        } catch (Throwable t) {
            failed("服务器列表 ping", t);
        }
    }

    /** A server list ping's connection: decided first, then opened; a server that is down just fails its ping. */
    public static NetworkManager connectForPing(InetAddress address, int port, boolean nativeTransport) {
        Object target = null;
        if (disabled == null) {
            try {
                target = ViaConnect.decideForPing();
            } catch (Throwable t) {
                target = null;
                failed("服务器列表 ping", t);
            }
        }
        return target == null
                ? NetworkManager.createNetworkManagerAndConnect(address, port, nativeTransport)
                : ViaConnect.open(target, address, port, nativeTransport);
    }

    /** The connecting screen's extra line: the check in progress, "Via 1.21.4", or "". */
    public static String connectingLine(boolean connected) {
        if (disabled != null) return "";
        try {
            if (!connected && ViaConnect.stage != null) return ViaConnect.stage;
            return ViaConnect.connecting == null ? "" : "Via " + ViaVersions.name(ViaConnect.connecting);
        } catch (Throwable t) {
            return "";
        }
    }

    /** The step the connecting screen shows before the connection exists, or null for its own text. */
    public static String connectingStage() {
        if (disabled != null) return null;
        try {
            return ViaConnect.stage;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The step the connecting screen shows once the connection exists and is past login, or null for its own text. */
    public static String loginStage(NetworkManager manager) {
        if (disabled != null || manager == null) return null;
        try {
            return ViaClient.loginStage(manager.channel());
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------------ pipeline

    public static NetworkManager bind(NetworkManager manager) {
        if (disabled != null) return manager;
        try {
            return ViaConnect.bind(manager);
        } catch (Throwable t) {
            failed("记录连接版本", t);
            return manager;
        }
    }

    public static void inject(Channel channel, Object networkManager) {
        if (disabled != null) return;
        try {
            ViaClient.inject(channel, networkManager);
        } catch (Throwable t) {
            failed("启动转换", t);
        }
    }

    public static void afterCompression(Channel channel) {
        if (disabled != null) return;
        try {
            ViaClient.afterCompression(channel);
        } catch (Throwable t) {
            failed("调整压缩顺序", t);
        }
    }

    public static boolean legacyEncryption(Channel channel) {
        if (disabled != null) return false;
        try {
            return ViaClient.legacyEncryption(channel);
        } catch (Throwable t) {
            failed("1.6.4 加密", t);
            return false;
        }
    }

    public static void enableLegacyEncryption(Channel channel, Cipher decrypt, ChannelHandler encoder) {
        ViaClient.enableLegacyEncryption(channel, decrypt, encoder);
    }

    public static boolean skipLegacySessionJoin(Channel channel) {
        if (disabled != null) return false;
        try {
            return ViaClient.skipLegacySessionJoin(channel);
        } catch (Throwable t) {
            failed("旧版本登录", t);
            return false;
        }
    }

    // ------------------------------------------------------------------ in game

    public static boolean clientPlacesSounds() {
        if (disabled != null) return false;
        try {
            return ViaClient.clientPlacesSounds();
        } catch (Throwable t) {
            if (t instanceof LinkageError) failed("放置音效", t);
            return false;
        }
    }

    /** A placement sound: played locally on a translated 1.9+ connection (the server no longer sends it), else as vanilla. */
    public static void placeSound(net.minecraft.world.World world, double x, double y, double z, String sound, float volume, float pitch) {
        if (world.isRemote && clientPlacesSounds()) world.playSound(x, y, z, sound, volume, pitch, false);
        else world.playSoundEffect(x, y, z, sound, volume, pitch);
    }

    public static int chatLimit(int vanilla) {
        if (disabled != null) return vanilla;
        try {
            return ViaClient.chatLimit(vanilla);
        } catch (Throwable t) {
            if (t instanceof LinkageError) failed("聊天长度", t);
            return vanilla;
        }
    }

    public static String debugLine() {
        if (disabled != null) return null;
        try {
            return ViaClient.debugLine();
        } catch (Throwable t) {
            if (t instanceof LinkageError) failed("F3 信息", t);
            return null;
        }
    }
}
