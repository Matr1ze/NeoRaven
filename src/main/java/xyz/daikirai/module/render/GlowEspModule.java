package xyz.daikirai.module.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.MoonGlow;
import xyz.daikirai.render.MoonEntityLights;
import xyz.daikirai.module.setting.Setting;
import java.util.ArrayList;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

public final class GlowEspModule extends Module {
    private ColorSetting color;
    private ButtonSetting players, mobs, renderSelf;
    private SliderSetting radius;
    private Shader halo;
    private final MoonGlow moon = new MoonGlow();
    private SliderSetting mode, moonRadius, iterations, offset, exposure;
    private ButtonSetting cut, dynamicLights;
    private SliderSetting lightRadius, lightIntensity;
    private final MoonEntityLights lights = new MoonEntityLights();

    public GlowEspModule(int key) { super("Glow ESP", Category.render, key); }

    @Override
    public void link() {
        color = (ColorSetting) ModuleManager.setting(this, "Color");
        players = (ButtonSetting) ModuleManager.setting(this, "Players");
        mobs = (ButtonSetting) ModuleManager.setting(this, "Mobs");
        renderSelf = (ButtonSetting) ModuleManager.setting(this, "Render self");
        radius = (SliderSetting) ModuleManager.setting(this, "Glow radius");
        moonRadius = (SliderSetting) ModuleManager.setting(this, "Moon radius");
        iterations = (SliderSetting) ModuleManager.setting(this, "Blur iterations");
        offset = (SliderSetting) ModuleManager.setting(this, "Blur offset");
        exposure = (SliderSetting) ModuleManager.setting(this, "Blur exposure");
        cut = (ButtonSetting) ModuleManager.setting(this, "Cut entity");
        dynamicLights = (ButtonSetting) ModuleManager.setting(this, "Dynamic lights");
        lightRadius = (SliderSetting) ModuleManager.setting(this, "Light radius");
        lightIntensity = (SliderSetting) ModuleManager.setting(this, "Light intensity");
        mode = (SliderSetting) ModuleManager.setting(this, "Mode");
    }

    @Override
    public ArrayList<Setting> persistedSettings() {
        return super.getSettings();
    }

    @Override
    public ArrayList<Setting> getSettings() {
        if (mode == null) return super.getSettings();
        ArrayList<Setting> rows = new ArrayList<>(super.getSettings());
        if (mode.getInput() == 1) {
            rows.remove(radius);
            if (!dynamicLights.isToggled()) {
                rows.remove(lightRadius);
                rows.remove(lightIntensity);
            }
        } else {
            rows.removeIf(s -> s == moonRadius || s == iterations || s == offset || s == exposure || s == cut
                    || s == dynamicLights || s == lightRadius || s == lightIntensity);
        }
        return rows;
    }

    public boolean drawMoon(MoonGlow renderer, int texture, int width, int height, int rgb) {
        return mode.getInput() == 1 && renderer.render(texture, width, height, rgb,
                (int) moonRadius.getInput(), (int) iterations.getInput(), (float) offset.getInput(),
                (float) exposure.getInput(), cut.isToggled());
    }

    @Override
    public void onDisable() {
        moon.release();
        lights.release();
    }

    private boolean lightSource(Entity entity) {
        if (entity == mc.thePlayer) return renderSelf.isToggled() && mc.thePlayer.isEntityAlive()
                && !mc.thePlayer.isPlayerSleeping();
        return entity instanceof EntityLivingBase && entity != mc.getRenderViewEntity()
                && !(entity instanceof EntityArmorStand) && entity.isEntityAlive() && !entity.isInvisible()
                && (entity instanceof EntityPlayer ? players.isToggled() : mobs.isToggled());
    }

    private boolean accepts(Entity entity) {
        if (entity == mc.thePlayer) return Render3D.showSelf(renderSelf);
        return lightSource(entity) && Render3D.isVisible(entity);
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null || !OpenGlHelper.isFramebufferEnabled()
                || !OpenGlHelper.shadersSupported) return;
        int rgb = color.color();
        if (mode.getInput() == 1 && dynamicLights.isToggled()) {
            lights.render(event.partialTicks, this::lightSource, rgb, (float) lightRadius.getInput(),
                    (float) lightIntensity.getInput() / 100F);
        } else if (lights.allocated()) {
            lights.release();
        }
        if (!players.isToggled() && !mobs.isToggled() && !Render3D.showSelf(renderSelf)) return;
        if (halo == null) halo = Shader.load("onyx_entity_glow", "onyx_jump_glass");
        if (!halo.valid()) return;
        PlayerESPModule.renderMask(event.partialTicks, mc.theWorld.loadedEntityList, this::accepts, entity -> rgb, mask -> {
            GlStateManager.disableAlpha();
            if (drawMoon(moon, mask.framebufferTexture, mask.framebufferWidth, mask.framebufferHeight, rgb)) return;
            halo.use();
            halo.uniform1i("mask", 0);
            halo.uniform2f("texel", 1F / mask.framebufferTextureWidth, 1F / mask.framebufferTextureHeight);
            halo.uniform1f("radius", (float) radius.getInput());
            halo.uniform3f("tint", (rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
            GlStateManager.bindTexture(mask.framebufferTexture);
            RenderUtils.screenQuad();
            GlStateManager.bindTexture(0);
        });
    }
}
