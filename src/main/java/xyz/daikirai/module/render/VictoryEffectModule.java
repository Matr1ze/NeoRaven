package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.client.FakePlayer;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.victory.ChampionsScene;
import xyz.daikirai.render.victory.VictoryPlayback;
import xyz.daikirai.render.victory.VictoryScene;

public final class VictoryEffectModule extends VisualModule {
    private static final Pattern WIN = Pattern.compile(
            "^(?:victory|you (?:win|won)(?: the game)?|your team (?:wins|won)|"
            + "(?:你|您|你们|你所在的队伍|你的队伍)?(?:获得了?|取得了?)?(?:游戏)?胜利|你赢了|勝利)[!！。. ]*$",
            Pattern.CASE_INSENSITIVE);
    private static final String NAME = "([A-Za-z0-9_]{1,16}|你|您)(?![A-Za-z0-9_])";
    private static final Pattern PASSIVE = Pattern.compile("^" + NAME
            + "\\s*(?:was .{1,64}? by |fell into the void while (?:escaping|fighting) |"
            + "被(?=.{1,64}(?:击杀|击败|淘汰|杀死|虚空|摔死|击落|推下))|死于)\\s*" + NAME,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ACTIVE = Pattern.compile("^" + NAME
            + "\\s*(?:killed |slayed |eliminated |(?:最终)?(?:击杀|击败|淘汰|杀死)了?\\s*)" + NAME,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TAGS = Pattern.compile("\\[[^\\]]{1,32}\\]\\s*");
    private final Map<String, Target> recent = new HashMap<>();
    private final SliderSetting mode = mode("Mode", 0, "Champions 2021", "Champions 2023");
    private final ButtonSetting waitForMusic = toggle("Wait for victory music", false);
    private final ButtonSetting debug = toggle("Debug", false);
    private final ButtonSetting showGiant = toggle("Show giant player", false);
    private VictoryPlayback playback;
    private WorldClient world;
    private Target finisher;
    private VictoryScene scene;
    private ChampionsScene champions;
    private long killedAt;
    private long wonAt;

    public VictoryEffectModule(int key) {
        super("Victory Effect", key);
    }

    public static VictoryEffectModule debugInstance() {
        VictoryEffectModule module = (VictoryEffectModule) ModuleManager.get("Victory Effect");
        return module != null && module.isEnabled() && module.debug.isToggled() ? module : null;
    }

    public void onPracticeKill(FakePlayer victim) {
        if (victim.worldObj != mc.theWorld || mc.thePlayer == null) return;
        long now = System.nanoTime();
        Target target = new Target();
        target.update(victim, now);
        startDebug(target, now);
    }

    public void resetProfileSettings() {
        mode.setValue(mode.defaultValue);
        showGiant.set(false);
    }

    @Override public ArrayList<Setting> getSettings() {
        if (mode.getInput() == 0) return super.getSettings();
        ArrayList<Setting> rows = new ArrayList<>(super.getSettings());
        rows.remove(waitForMusic);
        rows.remove(showGiant);
        return rows;
    }

    @Override public ArrayList<Setting> persistedSettings() {
        return super.getSettings();
    }

    @Override public void onDisable() {
        finish();
        world = null;
        clearTargets();
    }

    private void clearTargets() {
        recent.clear();
        finisher = null;
        wonAt = 0;
    }

    private void finish() {
        if (champions != null) champions.dispose();
        champions = null;
        if (scene != null) scene.dispose();
        scene = null;
        VictoryPlayback previous = playback;
        playback = null;
        if (previous != null) previous.finish();
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (world != mc.theWorld) {
            if (mc.theWorld == null || playback == null || !playback.continuing()) finish();
            clearTargets();
            world = mc.theWorld;
        }
        long now = System.nanoTime();
        if (champions != null && champions.finished(now)) finish();
        if (scene != null && playback.shouldFinish(waitForMusic.isToggled(), scene.finished(now), now)) {
            finish();
            return;
        }
        if (world == null || mc.thePlayer == null) return;
        if (champions != null) champions.updateEntry(now, mc.thePlayer.getPositionVector());
        if (scene != null) {
            scene.resumeAfterTransfer();
            if (scene.checkEntry(now)) playback.enterEclipse(now);
        }
        if (finisher != null && now - killedAt > 2_500_000_000L) finisher = null;
        if (wonAt != 0 && now - wonAt > 1_000_000_000L) wonAt = 0;
        recent.values().removeIf(target -> now - target.lastSeen > 6_000_000_000L);
        // The server can remove a player before broadcasting the kill, including for bow and void kills.
        for (EntityPlayer player : world.playerEntities) {
            if (!(player instanceof AbstractClientPlayer) || player instanceof FakePlayer
                    || player == mc.thePlayer || player.isSpectator()
                    || player.isDead || player.getHealth() <= 0) continue;
            if (mc.thePlayer.isOnSameTeam(player) || Hypixel.sameTeam(player)) {
                recent.remove(player.getName());
                continue;
            }
            Target target = recent.computeIfAbsent(player.getName(), name -> new Target());
            target.update((AbstractClientPlayer) player, now);
        }
    }

    @Override public boolean onReceivePacket(Packet packet, INetHandler handler) {
        IChatComponent component;
        boolean title = packet instanceof S45PacketTitle;
        if (title) {
            component = ((S45PacketTitle) packet).getMessage();
        } else if (packet instanceof S02PacketChat && ((S02PacketChat) packet).getType() != 2) {
            component = ((S02PacketChat) packet).getChatComponent();
        } else return true;
        if (component != null) {
            String line = EnumChatFormatting.getTextWithoutFormattingCodes(component.getUnformattedText()).trim();
            mc.addScheduledTask(() -> {
                if (isEnabled() && world != null && world == mc.theWorld && mc.thePlayer != null
                        && handler == mc.getNetHandler() && (!playing() || debug.isToggled())) message(line, title);
            });
        }
        return true;
    }

    private void message(String line, boolean title) {
        long now = System.nanoTime();
        if (WIN.matcher(line).matches()) {
            if (debug.isToggled()) return;
            wonAt = now;
        } else {
            if (title || line.contains(":") || line.contains("：")) return;
            String text = TAGS.matcher(line).replaceAll("").trim();
            Matcher passive = PASSIVE.matcher(text);
            Matcher active = ACTIVE.matcher(text);
            String victim;
            String killer;
            if (passive.find()) {
                victim = passive.group(1);
                killer = passive.group(2);
            } else if (active.find()) {
                victim = active.group(2);
                killer = active.group(1);
            } else return;
            // A later elimination credited to someone else supersedes our earlier kill.
            boolean ownKill = mc.thePlayer.getName().equalsIgnoreCase(killer) || "You".equalsIgnoreCase(killer)
                    || "你".equals(killer) || "您".equals(killer);
            finisher = ownKill ? recent.get(victim) : null;
            killedAt = now;
            if (debug.isToggled() && finisher != null) {
                startDebug(finisher, now);
                return;
            }
        }
        if (finisher != null && wonAt != 0 && now - killedAt <= 2_500_000_000L && now - wonAt <= 1_000_000_000L) {
            start(now);
        }
    }

    private void startDebug(Target target, long now) {
        finisher = null;
        if (playback != null && !playback.canRestart()) return;
        if (playing() && now - target.lastTrigger <= 1_000_000_000L) return;
        finish();
        world = mc.theWorld;
        finisher = target;
        start(now);
    }

    private boolean playing() {
        return scene != null || champions != null;
    }

    public boolean replacesClouds() {
        return champions != null && world == mc.theWorld && champions.replacesClouds(System.nanoTime());
    }

    private void start(long now) {
        if (mode.getInput() == 1) {
            champions = new ChampionsScene(finisher.position, finisher.skin, finisher.slim, now);
        } else {
            scene = new VictoryScene(finisher.position, finisher.skin, finisher.slim, now);
            playback = new VictoryPlayback(scene, waitForMusic.isToggled(), now);
        }
        finisher.lastTrigger = now;
        finisher = null;
        wonAt = 0;
    }

    @SubscribeEvent public void render(RenderWorldLastEvent event) {
        if (world != mc.theWorld || mc.getRenderViewEntity() == null) return;
        if (champions != null) champions.render(System.nanoTime());
        if (scene != null) scene.render(System.nanoTime(), showGiant.isToggled());
    }

    private static final class Target {
        long lastSeen;
        long lastTrigger;
        ResourceLocation skin;
        boolean slim;
        Vec3 position;
        Vec3 ground;

        void update(AbstractClientPlayer player, long now) {
            lastSeen = now;
            skin = player.getLocationSkin();
            slim = "slim".equals(player.getSkinType());
            position = player.getPositionVector();
            if (player.onGround) ground = position;
            if (ground != null && position.yCoord < ground.yCoord - 4) position = ground;
        }
    }
}
