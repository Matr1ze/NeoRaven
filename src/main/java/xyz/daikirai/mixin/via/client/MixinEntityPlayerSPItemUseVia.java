package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaCosmeticSwordController;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernSwimmingState;
import xyz.daikirai.via.modern.ViaOffhandState;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Real modern item use retains its modern movement cut after native input listeners. */
@Mixin(value = EntityPlayerSP.class, priority = 500)
public abstract class MixinEntityPlayerSPItemUseVia {
    @Shadow protected int sprintToggleTimer;
    @Unique private ItemStack boop$realUseStack;
    @Unique private Object boop$realUseSession;
    @Unique private boolean boop$realUseOffhand;
    @Unique private float boop$realUseStrafe;
    @Unique private float boop$realUseForward;
    @Unique private int boop$realUseSprintToggle;

    @Inject(method = "onLivingUpdate", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void boop$resetRealUse(CallbackInfo callback) {
        boop$realUseStack = null;
        boop$realUseSession = null;
        boop$realUseOffhand = false;
    }

    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;isUsingItem()Z", ordinal = 0),
            require = 1, expect = 1, allow = 1)
    private void boop$captureRealUse(CallbackInfo callback) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        Object session = ViaHooks.nativeInteractionSessionIdentity(player);
        boop$realUseOffhand = session == null && ViaOffhandState.using(player);
        if (boop$realUseOffhand) session = ViaOffhandBridge.sessionIdentity();
        if (session == null || player.isRiding()) return;
        // Capture before the conditional legacy .2 cut, including a currently idle hand.
        // Input listeners can start/release use or replace the stack before travel.
        boop$realUseStack = player.isUsingItem() && !boop$cosmeticUse(player) ? player.getItemInUse() : null;
        boop$realUseSession = session;
        boop$realUseStrafe = player.movementInput.moveStrafe;
        boop$realUseForward = player.movementInput.moveForward;
        boop$realUseSprintToggle = sprintToggleTimer;
    }

    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;getFoodStats()Lnet/minecraft/util/FoodStats;"),
            require = 1, expect = 1, allow = 1)
    private void boop$realUseBeforeSprint(CallbackInfo callback) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (boop$realUseSession == null || !player.isUsingItem() || boop$cosmeticUse(player)
                || (boop$realUseOffhand ? ViaOffhandBridge.sessionIdentity()
                    : ViaHooks.nativeInteractionSessionIdentity(player)) != boop$realUseSession) return;
        // Sprint eligibility reads scaled input, so correct the carrier's .2 cut here too,
        // before native forward-threshold checks can stop an otherwise valid spear sprint.
        ItemStack current = player.getItemInUse();
        float multiplier = ViaModernItemUsePhysics.speedMultiplier(current);
        player.movementInput.moveStrafe = boop$realUseStrafe * multiplier;
        player.movementInput.moveForward = boop$realUseForward * multiplier;
        if (ViaModernItemUsePhysics.canSprint(current)) sprintToggleTimer = boop$realUseSprintToggle;
    }

    @Redirect(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;isUsingItem()Z", ordinal = 1),
            require = 1, expect = 1, allow = 1)
    private boolean boop$doubleTapUsePreventsSprint(EntityPlayerSP player) {
        return boop$usingPreventsSprint(player);
    }

    @Redirect(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;isUsingItem()Z", ordinal = 2),
            require = 1, expect = 1, allow = 1)
    private boolean boop$sprintKeyUsePreventsSprint(EntityPlayerSP player) {
        return boop$usingPreventsSprint(player);
    }

    @Unique
    private static boolean boop$usingPreventsSprint(EntityPlayerSP player) {
        if (!player.isUsingItem()) return false;
        boolean selected = ViaHooks.nativeInteractionSessionIdentity(player) != null
                || ViaOffhandState.using(player) && ViaOffhandBridge.sessionIdentity() != null;
        return !selected || !ViaModernItemUsePhysics.canSprint(player.getItemInUse());
    }

    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/AbstractClientPlayer;onLivingUpdate()V"),
            require = 1, expect = 1, allow = 1)
    private void boop$realUseBeforeTravel(CallbackInfo callback) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (boop$realUseSession == null
                || (boop$realUseOffhand ? ViaOffhandBridge.sessionIdentity()
                    : ViaHooks.nativeInteractionSessionIdentity(player)) != boop$realUseSession
                || player.isRiding() || boop$cosmeticUse(player)) return;
        if (!player.isUsingItem()) {
            if (boop$realUseStack != null) {
                // Release/completion can run after native's earlier .2 multiplication.
                // Modern modifyInput checks current use, for consumables and weapons alike.
                player.movementInput.moveStrafe = boop$realUseStrafe;
                player.movementInput.moveForward = boop$realUseForward;
            }
            return;
        }
        ItemStack current = player.getItemInUse();
        float multiplier = ViaModernItemUsePhysics.speedMultiplier(current);
        player.movementInput.moveStrafe = boop$realUseStrafe * multiplier;
        player.movementInput.moveForward = boop$realUseForward * multiplier;
        // Modern using-item rules prevent starting sprint, but do not end an existing
        // swim sprint. The swimming controller already applies its actual stop rules.
        if (!ViaModernItemUsePhysics.canSprint(current)
                && !ViaModernSwimmingState.swimming(player)) player.setSprinting(false);
    }

    @Unique
    private static boolean boop$cosmeticUse(EntityPlayerSP player) {
        PlayerControllerMP controller = Minecraft.getMinecraft().playerController;
        return controller instanceof ViaCosmeticSwordController
                && ((ViaCosmeticSwordController) controller).boop$isCosmeticSwordUse(player);
    }
}
