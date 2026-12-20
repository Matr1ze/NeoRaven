package xyz.daikirai.via.modern;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;

public final class ViaModernSoulSpeed {
   static final UUID SOUL_SPEED_FEET = UUID.nameUUIDFromBytes("minecraft:enchantment.soul_speed/feet".getBytes(StandardCharsets.UTF_8));

   private ViaModernSoulSpeed() {
   }

   public static float speedFactor(EntityLivingBase entity, float blockFactor) {
      return speedFactor(entity.func_110148_a(SharedMonsterAttributes.field_111263_d), blockFactor);
   }

   static float speedFactor(IAttributeInstance movementSpeed, float blockFactor) {
      AttributeModifier soulSpeed = movementSpeed == null ? null : movementSpeed.func_111127_a(SOUL_SPEED_FEET);
      return soulSpeed != null && soulSpeed.func_111169_c() == 0 && soulSpeed.func_111164_d() > 0.0 && !Double.isInfinite(soulSpeed.func_111164_d())
         ? blockFactor + 1.0F * (1.0F - blockFactor)
         : blockFactor;
   }
}
