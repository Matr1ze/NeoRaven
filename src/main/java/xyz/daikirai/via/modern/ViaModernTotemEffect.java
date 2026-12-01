package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Client-side visual half of the modern entity status 35 event. */
public final class ViaModernTotemEffect {
    private static final Random RANDOM = new Random();
    private static final List<Emitter> EMITTERS = new ArrayList<Emitter>();
    private static final Activation ACTIVATION = new Activation();
    private static World world;
    private static Entity localPlayer;

    private ViaModernTotemEffect() { }

    static void onStatus(Entity entity, Entity player, World currentWorld) {
        if (entity == null || currentWorld == null || entity.worldObj != currentWorld) return;
        if (world != currentWorld) clear();
        world = currentWorld;
        EMITTERS.add(new Emitter(entity, currentWorld));
        EMITTERS.get(EMITTERS.size() - 1).spawn();
        EMITTERS.get(EMITTERS.size() - 1).age = 1;
        if (shouldActivateLocally(entity, player)) {
            localPlayer = player;
            ACTIVATION.begin(RANDOM.nextFloat() * 2.0F - 1.0F, RANDOM.nextFloat() * 2.0F - 1.0F);
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (world != null && (mc.theWorld != world || mc.thePlayer != localPlayer && ACTIVATION.active())) {
            clear();
        }
        if (world == null || mc.theWorld != world) return;
        ACTIVATION.tick();
        for (Iterator<Emitter> iterator = EMITTERS.iterator(); iterator.hasNext();) {
            Emitter emitter = iterator.next();
            if (emitter.entity.isDead || emitter.entity.worldObj != emitter.world || emitter.age >= 30) {
                iterator.remove();
            } else {
                emitter.spawn();
                emitter.age++;
            }
        }
        if (!ACTIVATION.active()) localPlayer = null;
    }

    public static void render(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!ACTIVATION.active() || mc.thePlayer == null || mc.thePlayer != localPlayer
                || mc.theWorld == null || mc.theWorld != world) return;
        ItemStack stack = ViaTotemContent.activationStack();
        if (stack == null) return;

        ScaledResolution resolution = new ScaledResolution(mc);
        int elapsed = 40 - ACTIVATION.ticks;
        float progress = animationProgress(elapsed, partialTicks);
        float angle = progress * (float)Math.PI;
        float offsetX = ACTIVATION.offX * (resolution.getScaledWidth() / 4.0F);
        float offsetY = ACTIVATION.offY * (resolution.getScaledHeight() / 4.0F);
        float wobble = MathHelper.abs(MathHelper.sin(angle * 2.0F));

        GlStateManager.pushAttrib();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.enableAlpha();
            GlStateManager.enableDepth();
            GlStateManager.disableCull();
            RenderHelper.enableStandardItemLighting();
            GlStateManager.translate(resolution.getScaledWidth() / 2.0F + offsetX * wobble,
                    resolution.getScaledHeight() / 2.0F + offsetY * wobble, -50.0F);
            float scale = 50.0F + 175.0F * MathHelper.sin(angle);
            GlStateManager.scale(scale, -scale, scale);
            GlStateManager.rotate(900.0F * MathHelper.abs(MathHelper.sin(angle)), 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(6.0F * MathHelper.cos(progress * 8.0F), 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(6.0F * MathHelper.cos(progress * 8.0F), 0.0F, 0.0F, 1.0F);
            mc.getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.FIXED);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.popAttrib();
        }
    }

    static void clear() {
        ACTIVATION.reset();
        EMITTERS.clear();
        world = null;
        localPlayer = null;
    }

    static float animationProgress(int elapsed, float partialTicks) {
        float f = (elapsed + partialTicks) / 40.0F;
        float f2 = f * f;
        float f3 = f * f2;
        return 10.25F * f3 * f2 - 24.95F * f2 * f2 + 25.5F * f3 - 13.8F * f2 + 4.0F * f;
    }

    static boolean shouldActivateLocally(Object entity, Object player) {
        return entity != null && entity == player;
    }

    static final class Activation {
        private int ticks;
        private float offX;
        private float offY;

        void begin(float x, float y) { ticks = 40; offX = x; offY = y; }
        void tick() { if (ticks > 0) ticks--; }
        void reset() { ticks = 0; offX = 0; offY = 0; }
        boolean active() { return ticks > 0; }
        int ticks() { return ticks; }
        float offsetX() { return offX; }
        float offsetY() { return offY; }
    }

    private static final class Emitter {
        private final Entity entity;
        private final World world;
        private int age;

        Emitter(Entity entity, World world) { this.entity = entity; this.world = world; }

        void spawn() {
            Minecraft mc = Minecraft.getMinecraft();
            for (int i = 0; i < 16; i++) {
                double x = RANDOM.nextFloat() * 2.0F - 1.0F;
                double y = RANDOM.nextFloat() * 2.0F - 1.0F;
                double z = RANDOM.nextFloat() * 2.0F - 1.0F;
                if (x * x + y * y + z * z > 1.0D) continue;
                double px = entity.posX + x * entity.width / 4.0D;
                double py = entity.getEntityBoundingBox().minY + entity.height / 2.0D + y * entity.height / 4.0D;
                double pz = entity.posZ + z * entity.width / 4.0D;
                ViaTotemContent.spawn(world, px, py, pz, x * 0.8D, (y + 0.1D) * 0.8D, z * 0.8D);
            }
        }
    }
}
