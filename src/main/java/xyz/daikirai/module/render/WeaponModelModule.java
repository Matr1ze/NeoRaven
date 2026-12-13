package xyz.daikirai.module.render;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.gui.onyx.MissingWeaponModelScreen;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.weaponmodel.BlockDeltaAssetManager;
import xyz.daikirai.render.weaponmodel.BlockDeltaPaths;
import xyz.daikirai.render.weaponmodel.FirstPersonWeaponRenderer;
import xyz.daikirai.render.weaponmodel.PlayerMotionController;
import xyz.daikirai.render.weaponmodel.PlayerMotionPose;
import xyz.daikirai.render.weaponmodel.ThirdPersonWeaponRenderer;
import xyz.daikirai.render.weaponmodel.WeaponAnimationController;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;

public final class WeaponModelModule extends VisualModule {
    public static WeaponModelModule instance;
    private static final int[] INSPECT_KEYS = {Keyboard.KEY_Y, Keyboard.KEY_R, Keyboard.KEY_F, Keyboard.KEY_G,
            Keyboard.KEY_H, Keyboard.KEY_V, Keyboard.KEY_X, Keyboard.KEY_Z, Keyboard.KEY_NONE};

    public final SliderSetting weapon = mode("Weapon", 0,
            "w01 重塑", "w02 信条", "w03 北极星", "w04 坠星者", "w05 暗星",
            "w06 黑伤", "w07 龙牙", "w08 怜悯", "w09 黑海", "w10 赤枭",
            "w11 影锋", "w12 黑鹰", "w13 战术匕首", "w14 挽歌", "w15 电锯惊魂",
            "w16 处刑者1阶", "w17 处刑者2阶", "w18 处刑者3阶", "w19 处刑者4阶");
    public final ButtonSetting firstPerson = toggle("First-person weapon", true);
    public final ButtonSetting ysmHands = toggle("Use YSM hands", true);
    public final ButtonSetting thirdPersonWeapon = toggle("Third-person weapon", true);
    public final ButtonSetting thirdPersonRun = toggle("Third-person movement", true);
    public final ButtonSetting selfOnlyRun = toggle("Only animate self", true);
    public final ButtonSetting metallic = toggle("Metallic highlight", true);
    public final ButtonSetting enchantGlint = toggle("Enchantment glint", true);
    public final SliderSetting glintStrength = slider("Glint strength", .85, .1, 1.5, .01, "x");
    public final ButtonSetting sheathed = toggle("Sheathed form", true);
    public final ButtonSetting playSounds = toggle("Weapon sounds", true);
    public final SliderSetting soundVolume = slider("Weapon sound volume", .85, 0, 1.5, .01, "x");
    public final SliderSetting inspectKey = mode("Inspect weapon key", 0, "Y", "R", "F", "G", "H", "V", "X", "Z", "None");
    public final SliderSetting weaponScale = slider("Weapon scale", 1, .5, 1.8, .01, "x");
    public final SliderSetting handScale = slider("Hand scale", 1, .6, 1.5, .01, "x");
    public final SliderSetting animationSpeed = slider("Weapon animation speed", 1, .5, 2, .01, "x");
    public final SliderSetting attackAnimationLimit = slider("Attack animation limit", 20, 1, 20, 1, " CPS");

    private final WeaponAnimationController animation = new WeaponAnimationController();
    private final BlockDeltaAssetManager assets = BlockDeltaAssetManager.getInstance();
    private EntityPlayerSP lastPlayer;
    private boolean lastSwing;
    private int lastSwingTick;
    private int lastDirectAttackTick = Integer.MIN_VALUE;
    private boolean inspectHeld;
    private AbstractClientPlayer posedPlayer;
    private PlayerMotionPose displayedPose;

    public WeaponModelModule(int key) {
        super("WeaponModel", key);
        instance = this;
        selfOnlyRun.nestInOnyx(thirdPersonRun, selfOnlyRun.getName());
        glintStrength.nestInOnyx(enchantGlint, glintStrength.getName());
        soundVolume.nestInOnyx(playSounds, soundVolume.getName());
        handScale.nestInOnyx(firstPerson, handScale.getName());
        ysmHands.nestInOnyx(firstPerson, ysmHands.getName());
        inspectKey.nestInOnyx(firstPerson, inspectKey.getName());
    }

    @Override
    public void enable() {
        if (isEnabled() || noToggle) return;
        if (BlockDeltaPaths.hasModels()) {
            super.enable();
        } else if (!(mc.currentScreen instanceof MissingWeaponModelScreen)
                && (mc.currentScreen != null || mc.theWorld != null)) {
            mc.displayGuiScreen(new MissingWeaponModelScreen(mc.currentScreen));
        }
    }

    private String weaponId() {
        return weapon.options[(int) weapon.getInput()].substring(0, 3);
    }

    private float speed() {
        return (float) animationSpeed.getInput();
    }

    private boolean replaces(AbstractClientPlayer player) {
        // Cosmetics follow the visible main hand, independently of server-only slot changes.
        return isEnabled() && player != null && player == mc.thePlayer && !player.isSpectator()
                && isMeleeWeapon(player.getHeldItem());
    }

    private static boolean isMeleeWeapon(ItemStack stack) {
        return stack != null && stack.stackSize > 0
                && (ItemUtils.isSword(stack) || stack.getItem() instanceof ItemAxe);
    }

    private BlockDeltaAssetManager.LoadedWeapon updateWeapon(EntityPlayerSP player) {
        String id = weaponId();
        boolean holding = replaces(player) && (firstPerson.isToggled() || thirdPersonWeapon.isToggled());
        BlockDeltaAssetManager.LoadedWeapon loaded = holding ? assets.getWeapon(id) : null;
        animation.setPreferSheathedForm(sheathed.isToggled());
        animation.updateHeldWeapon(id, loaded);
        return loaded;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (!isEnabled() || event.phase != TickEvent.Phase.END) return;
        EntityPlayerSP player = mc.thePlayer;
        if (lastPlayer != player) {
            resetMotion();
            lastPlayer = player;
        }
        if (player == null || mc.theWorld == null || mc.isGamePaused()) return;
        BlockDeltaAssetManager.LoadedWeapon loaded = updateWeapon(player);
        boolean freshSwing = player.isSwingInProgress && (!lastSwing || player.swingProgressInt < lastSwingTick);
        lastSwing = player.isSwingInProgress;
        lastSwingTick = player.swingProgressInt;
        // Direct hits also start a native swing. Use the swing edge only for swings
        // that did not arrive through the hit listener before this client tick.
        if (loaded != null && freshSwing && player.ticksExisted - 1 > lastDirectAttackTick) {
            animation.triggerAttack(loaded, (int) attackAnimationLimit.getInput());
        }

        int key = INSPECT_KEYS[(int) inspectKey.getInput()];
        boolean pressed = key != Keyboard.KEY_NONE && Keyboard.isCreated() && Keyboard.isKeyDown(key);
        if (loaded != null && firstPerson.isToggled() && mc.currentScreen == null && pressed && !inspectHeld) {
            animation.triggerInspect(loaded);
        }
        inspectHeld = pressed;
        animation.tickSounds(loaded, playSounds.isToggled(), (float) soundVolume.getInput(), speed());
        animation.advance(loaded, speed());
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (event.entityPlayer != mc.thePlayer || !replaces(mc.thePlayer)) return;
        lastDirectAttackTick = mc.thePlayer.ticksExisted;
        animation.triggerAttack(updateWeapon(mc.thePlayer), (int) attackAnimationLimit.getInput());
    }

    public boolean renderFirstPerson(EntityPlayerSP player, float partialTicks) {
        BlockDeltaAssetManager.LoadedWeapon loaded = updateWeapon(player);
        if (loaded == null || loaded.firstPersonModel == null || loaded.handTracks == null) return false;
        WeaponAnimationSet.HandPose pose = animation.evaluateFirstPerson(loaded, speed());
        if (pose == null) return false;
        FirstPersonWeaponRenderer.render(player, loaded, pose, animation.getCurrentClip(),
                animation.getCurrentElapsedSeconds() * speed(), metallic.isToggled(), glint(player.getHeldItem()),
                (float) weaponScale.getInput(), (float) handScale.getInput(),
                !ViaOffhandBridge.active() || ViaOffhandState.get(player) == null, player.getBrightness(partialTicks),
                ysmHands.isToggled(), partialTicks);
        return true;
    }

    public boolean canRenderFirstPerson(EntityPlayerSP player) {
        if (!firstPerson.isToggled() || !replaces(player)) return false;
        BlockDeltaAssetManager.LoadedWeapon loaded = assets.getWeapon(weaponId());
        return loaded != null && loaded.firstPersonModel != null && loaded.handTracks != null;
    }

    public boolean renderPlayerPose(ModelPlayer model, AbstractClientPlayer player,
                                    float limbSwing, float limbAmount, float age,
                                    float yaw, float pitch, float scale) {
        if (!isEnabled()) return false;
        boolean isSelf = player == mc.thePlayer;
        boolean movement = thirdPersonRun.isToggled() && (!selfOnlyRun.isToggled() || isSelf);
        boolean weaponPose = thirdPersonWeapon.isToggled() && replaces(player) && assets.getWeapon(weaponId()) != null;
        posedPlayer = player;
        displayedPose = PlayerMotionController.evaluate(player, age - player.ticksExisted, movement, weaponPose,
                weaponPose ? weaponId() : null, animation.getCurrentClip(), animation.getCurrentElapsedSeconds(), speed());
        if (displayedPose == null) return false;
        model.setRotationAngles(limbSwing, limbAmount, age, yaw, pitch, scale, player);
        ThirdPersonWeaponRenderer.drawPose(model, displayedPose, yaw, pitch, scale);
        return true;
    }

    public boolean renderThirdPerson(ModelBiped model, AbstractClientPlayer player, float partialTicks) {
        if (!thirdPersonWeapon.isToggled() || !replaces(player) || player.isInvisible()) return false;
        BlockDeltaAssetManager.LoadedWeapon loaded = assets.getWeapon(weaponId());
        if (loaded == null || loaded.worldModel == null) return false;
        PlayerMotionPose pose = posedPlayer == player ? displayedPose : null;
        GlStateManager.pushMatrix();
        try {
            ThirdPersonWeaponRenderer.drawWeapon(model, pose, loaded, animation.getCurrentClip(),
                    animation.getCurrentElapsedSeconds() * speed(), (float) weaponScale.getInput(),
                    metallic.isToggled(), glint(player.getHeldItem()), player.getBrightness(partialTicks), player.isSneaking());
        } finally {
            GlStateManager.popMatrix();
        }
        return true;
    }

    public boolean canRenderAtYsmLocator(AbstractClientPlayer player, ItemStack stack) {
        return mc.gameSettings.thirdPersonView != 0 && thirdPersonWeapon.isToggled()
                && replaces(player) && stack == player.getHeldItem() && Loader.isModLoaded("yes_steve_model");
    }

    public boolean renderAtYsmLocator(AbstractClientPlayer player, ItemStack stack) {
        BlockDeltaAssetManager.LoadedWeapon loaded = assets.getWeapon(weaponId());
        if (loaded == null || loaded.worldModel == null) return false;
        GlStateManager.pushMatrix();
        try {
            // Align the mesh's -Y blade axis and X-facing broad side to the diagonal item plane.
            GlStateManager.rotate(135F, 0F, 0F, 1F);
            GlStateManager.rotate(90F, 0F, 1F, 0F);
            ThirdPersonWeaponRenderer.drawMesh(loaded, animation.getCurrentClip(),
                    animation.getCurrentElapsedSeconds() * speed(), (float) weaponScale.getInput(),
                    metallic.isToggled(), glint(stack), player.getBrightness(1F));
        } finally {
            GlStateManager.popMatrix();
        }
        return true;
    }

    private float glint(ItemStack stack) {
        return enchantGlint.isToggled() && stack != null && stack.hasEffect() ? (float) glintStrength.getInput() : 0F;
    }

    @Override public void onDisable() {
        resetMotion();
        assets.reloadAll();
    }

    private void resetMotion() {
        animation.reset();
        PlayerMotionController.clear();
        posedPlayer = null;
        displayedPose = null;
        lastSwing = false;
        lastDirectAttackTick = Integer.MIN_VALUE;
        inspectHeld = false;
    }

    @Override public String getInfo() {
        return weaponId();
    }
}
