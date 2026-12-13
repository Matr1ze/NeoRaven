package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import xyz.daikirai.module.setting.ButtonSetting;

/** Moon's independent player model flags, applied only during living entity rendering. */
public final class ModelModifierModule extends VisualModule {
    public static final String NAME = "Model Modifier";
    private static ModelModifierModule instance;

    private final class Options {
        final ButtonSetting baby, riding, hideArmor;

        Options(String group) {
            baby = toggle(group + ": Baby", true);
            riding = toggle(group + ": Riding", false);
            hideArmor = toggle(group + ": Hide armor", false);
        }
    }

    private final Options self = new Options("Self");
    private final Options others = new Options("Others");

    public ModelModifierModule(int key) {
        super(NAME, key);
        instance = this;
    }

    private static Options options(EntityLivingBase player) {
        if (!(player instanceof EntityPlayer) || instance == null || !instance.isEnabled()) return null;
        return player == Minecraft.getMinecraft().thePlayer ? instance.self : instance.others;
    }

    public static void apply(EntityLivingBase player, ModelBase model) {
        Options flags = options(player);
        if (flags == null) return;
        model.isChild = flags.baby.isToggled();
        model.isRiding = flags.riding.isToggled();
    }

    public static boolean baby(EntityLivingBase player) {
        Options flags = options(player);
        return flags != null && flags.baby.isToggled();
    }

    public static boolean hideArmor(EntityLivingBase player) {
        Options flags = options(player);
        return flags != null && flags.hideArmor.isToggled();
    }
}
