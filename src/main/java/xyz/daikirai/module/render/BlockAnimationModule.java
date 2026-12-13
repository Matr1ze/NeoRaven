package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

/**
 * Sword blocking poses, ported from OpenMoon's {@code AnimationsModule}.
 *
 * <p>{@code MixinItemRendererBlockAnimation} redirects the two calls of the vanilla {@code BLOCK}
 * branch in {@code ItemRenderer.renderItemInFirstPerson} - {@code transformFirstPersonItem} and
 * {@code doBlockTransformations} - and this class supplies the numbers for them. Each style is the
 * same three-step recipe OpenMoon uses: prep before the hand transform, extra rotation after it, and
 * extra rotation after the vanilla block pose. Everything else about the frame (lightmap, player
 * rotation, item render, rescale normal) stays vanilla, which is why the item no longer breaks the
 * way it did when the whole method was cancelled.</p>
 *
 * <p>"Slow animation down" makes the local player's own arm swing last {@code 10 + strength} ticks
 * instead of the vanilla 6 ({@code MixinEntityLivingBase}); a 6-tick swing is over in 0.3 s and is
 * barely visible once the sword is held out. Only the local swing progress is slowed - no packet,
 * reach or attack timing changes - exactly like OpenMoon.</p>
 */
public final class BlockAnimationModule extends VisualModule {
    public static final int V18 = 0, V17 = 1, SLIDE = 2, XIV = 3, EXHIBITION = 4, OLD_EXHIBITION = 5, WINGY = 6;

    private static final float PI = (float) Math.PI;

    public static volatile BlockAnimationModule instance;

    public final SliderSetting mode = mode("Mode", SLIDE,
            "1.8", "1.7", "Slide", "XIV", "Exhibition", "Old Exhibition", "Wingy");
    public final ButtonSetting slowDown = toggle("Slow animation down", false);
    public final SliderSetting slowStrength = slider("Slow down strength", 5.0, 1.0, 15.0, 1.0, "");
    public final ButtonSetting alwaysTranslate = toggle("Always translate", false);
    public final SliderSetting posX = slider("X Position", 0.0, -1.5, 1.0, 0.025, "");
    public final SliderSetting posY = slider("Y Position", 0.0, -0.5, 1.0, 0.025, "");
    public final SliderSetting itemScale = slider("Scale", 1.0, 0.1, 3.0, 0.025, "x");

    public BlockAnimationModule(int key) {
        super("Block Animation", key);
        slowStrength.nestInOnyx(slowDown, "Slow down strength");
        instance = this;
    }

    /** The module when it is on, else null. */
    public static BlockAnimationModule active() {
        BlockAnimationModule m = instance;
        return m != null && m.isEnabled() ? m : null;
    }

    public int style() {
        return (int) Math.round(mode.getInput());
    }

    public boolean slowDown() {
        return slowDown.isToggled();
    }

    /** Arm swing length for the local player while "Slow animation down" is on. */
    public int slowTicks() {
        return 10 + (int) Math.round(slowStrength.getInput());
    }

    /**
     * Starts the swing for a left click made while a sword is held out in the block pose.
     *
     * <p>1.8.9 drains the attack clicks inside {@code Minecraft.runTick}'s {@code isUsingItem()}
     * branch and never reaches {@code clickMouse()}, so nothing starts a swing and
     * {@code getSwingProgress} stays at 0 for as long as the block is held - every style then draws
     * its rest pose and the sword looks frozen. This starts the swing by hand instead.</p>
     *
     * <p>Local only: {@code EntityPlayerSP.swingItem()} would also queue a {@code C0APacketAnimation},
     * and this is a pose, not an attack - nothing about what reaches the server changes.</p>
     */
    public static void swingWhileBlocking(Minecraft minecraft) {
        if (active() == null) return;
        EntityPlayerSP player = minecraft.thePlayer;
        if (player == null || !player.isBlocking()) return;
        PlayerUtils.restartSwing();
    }

    /** Screen-space offset, applied while blocking (and to every held item with "Always translate"). */
    public void translate() {
        float x = (float) posX.getInput();
        float y = (float) posY.getInput();
        if (x != 0.0F || y != 0.0F) GlStateManager.translate(x, y, 0.0F);
    }

    public float scale() {
        return (float) itemScale.getInput();
    }

    public float equipArg(float equip) {
        switch (style()) {
            case SLIDE:   return 0.0F;
            case V17:     return equip - 0.3F;
            case EXHIBITION:
            case OLD_EXHIBITION: return equip / 2.0F;
            default:      return equip;
        }
    }

    /** Swing progress handed to the hand transform; only 1.7 and Wingy move with the swing. */
    public float swingArg(float swing) {
        int s = style();
        return s == V17 || s == WINGY ? swing : 0.0F;
    }

    /** Before the hand transform: syle-specific nudge, then the transform runs. */
    public void beforeTransform(float swing) {
        float k = MathHelper.sin(MathHelper.sqrt_float(swing) * PI);
        switch (style()) {
            case EXHIBITION:
                GlStateManager.translate(-0.1F, 0.15F, 0.0F);
                break;
            case OLD_EXHIBITION:
                GlStateManager.translate(-0.1F, 0.1F, 0.0F);
                break;
            case WINGY:
                GlStateManager.translate(0.1F, 0.1F, 0.1F);
                GlStateManager.rotate(-k * 30.0F, -8.0F, -0.2F, 9.0F);
                break;
            default:
                break;
        }
    }

    /** After the hand transform, before the block pose. */
    public void afterTransform(float swing) {
        float k = MathHelper.sin(MathHelper.sqrt_float(swing) * PI);
        switch (style()) {
            case EXHIBITION:
                GlStateManager.rotate(-k * 45.0F / 1.5F, k / 1.5F, 0.0F, 9.0F);
                GlStateManager.rotate(-k * 55.0F, 1.0F, k / 2.0F, 0.0F);
                break;
            case OLD_EXHIBITION:
                GlStateManager.rotate(-k * 40.0F / 2.0F, k / 2.0F, 0.0F, 9.0F);
                GlStateManager.rotate(-k * 30.0F, 1.0F, k / 2.0F, 0.0F);
                break;
            default:
                break;
        }
    }

    /** After the vanilla block pose: the swing-driven slide and jab. */
    public void afterPose(float swing) {
        float k = MathHelper.sin(MathHelper.sqrt_float(swing) * PI);
        switch (style()) {
            case SLIDE:
                GlStateManager.translate(-0.05F, 0.0F, 0.35F);
                GlStateManager.rotate(-k * 60.0F / 2.0F, -15.0F, 0.0F, 9.0F);
                GlStateManager.rotate(-k * 70.0F, 1.0F, -0.4F, 0.0F);
                break;
            case XIV: {
                float t = MathHelper.sin(swing * swing * PI);
                GlStateManager.rotate(-t * 20.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.rotate(-k * 20.0F, 0.0F, 0.0F, 1.0F);
                GlStateManager.rotate(-k * 80.0F, 1.0F, 0.0F, 0.0F);
                break;
            }
            default:
                break;
        }
    }
}
