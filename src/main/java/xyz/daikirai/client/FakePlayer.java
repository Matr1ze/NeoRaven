package xyz.daikirai.client;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.BlockPos;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;

import java.lang.ref.WeakReference;
import java.util.UUID;

/** A client-side practice target using the local player's skin. */
public final class FakePlayer extends EntityOtherPlayerMP {
    private static WeakReference<FakePlayer> active = new WeakReference<>(null);

    private final boolean damageable;
    private final ResourceLocation skin;
    private final String skinType;

    private FakePlayer(WorldClient world, EntityPlayerSP player, boolean damageable) {
        super(world, new GameProfile(UUID.randomUUID(), "FakePlayer"));
        this.damageable = damageable;
        skin = player.getLocationSkin();
        skinType = player.getSkinType();
        setHealth(20.0F);
    }

    public static boolean spawn(boolean damageable) {
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.theWorld;
        EntityPlayerSP player = mc.thePlayer;
        if (world == null || player == null) return false;

        FakePlayer previous = active.get();
        if (previous != null && world.getEntityByID(previous.getEntityId()) == previous) {
            world.removeEntityFromWorld(previous.getEntityId());
        }

        FakePlayer target = new FakePlayer(world, player, damageable);
        float yaw = player.rotationYaw + 180.0F;
        double angle = Math.toRadians(player.rotationYaw);
        target.setPositionAndRotation(player.posX - 2.0 * Math.sin(angle), player.posY,
                player.posZ + 2.0 * Math.cos(angle), yaw, 0.0F);
        if (!world.isBlockLoaded(new BlockPos(target))
                || !world.getCollidingBoundingBoxes(target, target.getEntityBoundingBox()).isEmpty()) {
            target.setPositionAndRotation(player.posX, player.posY, player.posZ, yaw, 0.0F);
        }
        target.rotationYawHead = target.prevRotationYawHead = yaw;
        target.renderYawOffset = target.prevRenderYawOffset = yaw;

        int id = -target.getEntityId();
        while (world.getEntityByID(id) != null) id--;
        world.addEntityToWorld(id, target);
        active = new WeakReference<>(target);
        return true;
    }

    @Override
    public ResourceLocation getLocationSkin() {
        return skin;
    }

    @Override
    public String getSkinType() {
        return skinType;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (!isEntityAlive() || !(amount > 0.0F) || player == null || source.getEntity() != player
                || hurtResistantTime > maxHurtResistantTime / 2) return false;
        hurtResistantTime = maxHurtResistantTime;
        hurtTime = maxHurtTime = 10;
        if (damageable) setHealth(getHealth() - amount);
        return true;
    }

    @Override
    protected void onDeathUpdate() {
        super.onDeathUpdate();
        if (isDead && worldObj.getEntityByID(getEntityId()) == this) {
            ((WorldClient) worldObj).removeEntityFromWorld(getEntityId());
        }
    }
}
