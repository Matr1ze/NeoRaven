package xyz.daikirai.module.player;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import org.lwjgl.input.Mouse;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.PlayerUtils;

/**
 * Port of Moon Client's edge sneak ("Eagle") behaviour as a standalone player module.
 *
 * <p>The Moon 4.1.1 reconstruction has no class named Eagle; its only edge-sneak logic lives in
 * {@code SafeWalkModule}'s "Sneak" option, which scans up to four blocks below the player and holds
 * the sneak key while there is nothing to stand on. That is the behaviour ported here as
 * {@link #MODE_BELOW}. {@link #MODE_PREDICTIVE} additionally looks one or more ticks ahead along the
 * player's own motion and tests the corners of the bounding box, so it sneaks before the feet leave
 * the block instead of after.</p>
 *
 * <p>Sneak is written to {@code movementInput} from {@link #onPostPlayerInput()} (the
 * {@code updatePlayerMoveState} RETURN hook, the only place a module may touch it), the same way
 * BridgeAssist does, so no key state leaks into the vanilla key handling. The sneak key always wins
 * over the module.</p>
 */
public class EagleModule extends Module {
    public static EagleModule instance;

    private static final int MODE_BELOW = 0;
    private static final int MODE_PREDICTIVE = 1;

    private SliderSetting mode, checkDepth, edgeTolerance, prediction, unsneakDelay, minimumPitch;
    private ButtonSetting onlyWhileBridging, onlyWhileRightClicking, disableOnForward;

    private boolean sneakingFromModule;
    private long lastEdgeAt;

    public EagleModule(int key) {
        super("Eagle", Category.player, key);
        instance = this;
    }

    @Override
    public void link() {
        mode = (SliderSetting) ModuleManager.setting(this, "Mode");
        checkDepth = (SliderSetting) ModuleManager.setting(this, "Check depth");
        edgeTolerance = (SliderSetting) ModuleManager.setting(this, "Edge tolerance");
        prediction = (SliderSetting) ModuleManager.setting(this, "Prediction");
        unsneakDelay = (SliderSetting) ModuleManager.setting(this, "Unsneak delay");
        minimumPitch = (SliderSetting) ModuleManager.setting(this, "Minimum pitch");
        onlyWhileBridging = (ButtonSetting) ModuleManager.setting(this, "Only while bridging");
        onlyWhileRightClicking = (ButtonSetting) ModuleManager.setting(this, "Only while right clicking");
        disableOnForward = (ButtonSetting) ModuleManager.setting(this, "Disable on forward");
    }

    private int modeIndex() {
        return (int) mode.getInput();
    }

    @Override
    public String getInfo() {
        return modeIndex() == MODE_BELOW ? "Below" : "Predict";
    }

    @Override
    public void onEnable() {
        sneakingFromModule = false;
        lastEdgeAt = 0L;
    }

    @Override
    public void onDisable() {
        stopSneak();
    }

    @Override
    public void onPostPlayerInput() {
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null
                || mc.thePlayer.capabilities.isFlying || mc.thePlayer.isSpectator()
                || !mc.thePlayer.isEntityAlive()) {
            stopSneak();
            return;
        }
        // The sneak key wins: never hold sneak against the player's own input.
        if (mc.thePlayer.movementInput.sneak) {
            sneakingFromModule = false;
            return;
        }
        if (!conditions() || !mc.thePlayer.onGround) {
            stopSneak();
            return;
        }
        if (modeIndex() == MODE_BELOW ? noGroundBelow() : atEdge()) {
            lastEdgeAt = System.currentTimeMillis();
            sneakingFromModule = true;
            PlayerUtils.setSneak(true);
        } else if (sneakingFromModule
                && (double) (System.currentTimeMillis() - lastEdgeAt) >= unsneakDelay.getInput()) {
            stopSneak();
        }
    }

    private boolean conditions() {
        if (onlyWhileBridging.isToggled() && !PlayerUtils.holdingScaffoldBlock()) {
            return false;
        }
        if (onlyWhileRightClicking.isToggled() && !Mouse.isButtonDown(1)) {
            return false;
        }
        if (disableOnForward.isToggled() && mc.thePlayer.movementInput.moveForward > 0.0F) {
            return false;
        }
        return minimumPitch.isAtMin() || (double) mc.thePlayer.rotationPitch >= minimumPitch.getInput();
    }

    /** Moon's check: nothing solid under the player's centre within {@code Check depth} blocks. */
    private boolean noGroundBelow() {
        EntityPlayerSP p = mc.thePlayer;
        int depth = (int) checkDepth.getInput();
        for (int i = 0; i <= depth; ++i) {
            if (!mc.theWorld.isAirBlock(new BlockPos(p.posX, p.posY - (double) i, p.posZ))) {
                return false;
            }
        }
        return true;
    }

    /**
     * One or more ticks of the player's own motion applied to the bounding box; the module sneaks
     * as soon as one corner would no longer be over a solid block.
     */
    private boolean atEdge() {
        EntityPlayerSP p = mc.thePlayer;
        double ticks = prediction.getInput();
        AxisAlignedBB box = p.getEntityBoundingBox()
                .offset(p.motionX * ticks, 0.0, p.motionZ * ticks);
        double tolerance = edgeTolerance.getInput();
        double y = box.minY - 0.05;
        return !supported(box.minX - tolerance, y, box.minZ - tolerance)
                || !supported(box.maxX + tolerance, y, box.minZ - tolerance)
                || !supported(box.minX - tolerance, y, box.maxZ + tolerance)
                || !supported(box.maxX + tolerance, y, box.maxZ + tolerance);
    }

    private boolean supported(double x, double y, double z) {
        return mc.theWorld.getBlockState(new BlockPos(x, y, z)).getBlock().getMaterial().isSolid();
    }

    private void stopSneak() {
        if (!sneakingFromModule) {
            return;
        }
        sneakingFromModule = false;
        if (mc.thePlayer != null && !KeyUtils.isDown(mc.gameSettings.keyBindSneak)) {
            PlayerUtils.setSneak(false);
        }
    }
}
