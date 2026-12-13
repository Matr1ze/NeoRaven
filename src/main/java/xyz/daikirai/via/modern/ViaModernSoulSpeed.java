package xyz.daikirai.via.modern;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Restores Soul Speed's movement efficiency lost with the modern-only attribute. */
public final class ViaModernSoulSpeed {
    // Official 26.3 EnchantmentAttributeEffect appends /<equipment slot> to its id.
    // Via's 1.21 -> 1.20.5 layer uses nameUUIDFromBytes for this otherwise unmapped id.
    static final UUID SOUL_SPEED_FEET = UUID.nameUUIDFromBytes(
            "minecraft:enchantment.soul_speed/feet".getBytes(StandardCharsets.UTF_8));

    private ViaModernSoulSpeed() { }

    /** Called only by the local player's exact-26.3 terrain compatibility path. */
    public static float speedFactor(EntityLivingBase entity, float blockFactor) {
        return speedFactor(entity.getEntityAttribute(SharedMonsterAttributes.movementSpeed), blockFactor);
    }

    static float speedFactor(IAttributeInstance movementSpeed, float blockFactor) {
        AttributeModifier soulSpeed = movementSpeed == null ? null : movementSpeed.getModifier(SOUL_SPEED_FEET);
        // Both official effects have the same activation requirements: movement_speed gets
        // ADD_VALUE, while movement_efficiency gets ADD_VALUE 1. The former already reaches
        // vanilla's attribute map. Never apply another speed bonus or alter that map here.
        if (soulSpeed == null || soulSpeed.getOperation() != 0 || !(soulSpeed.getAmount() > 0.0D)
                || Double.isInfinite(soulSpeed.getAmount())) return blockFactor;
        // LivingEntity.getBlockSpeedFactor uses Mth.lerp(efficiency, blockFactor, 1F).
        // Follow the server's modifier, including removal and its airborne persistence;
        // neither item lore nor the sneak key determines whether the effect is active.
        return blockFactor + 1.0F * (1.0F - blockFactor);
    }
}
