package xyz.daikirai.gui.onyx.hud;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.player.ChestStealerModule;
import xyz.daikirai.module.player.ChestStealerModule.LootSession;
import xyz.daikirai.module.player.ChestStealerModule.LootTransfer;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.RainGlassModule;
import xyz.daikirai.module.render.WatermarkModule;

/** A read-only view of the current loot session. Vanilla still owns the open window. */
public final class FloatingChest {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final float WIDTH = 240F, STEP = 24F, CELL = 21F;
    private static FloatingChest queued;
    private static long waitUntil;
    private static BlockPos pending;
    private static long pendingAt;
    private final FloatBuffer model = BufferUtils.createFloatBuffer(16);
    private final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
    private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
    private final FloatBuffer point = BufferUtils.createFloatBuffer(4);
    private Vec3 lid;
    private UI ui;
    private LootSession shown;
    private long started;
    private float anchorX, anchorY;

    private static boolean eligible() {
        if (!(mc.currentScreen instanceof GuiChest) || !CustomGuiModule.floatingChestEnabled()
                || mc.theWorld == null || mc.thePlayer == null || mc.gameSettings.hideGUI
                || mc.gameSettings.showDebugInfo || ChestStealerModule.instance == null
                || ((GuiChest) mc.currentScreen).inventorySlots != mc.thePlayer.openContainer
                || !(mc.thePlayer.openContainer instanceof ContainerChest)
                || WatermarkModule.replacesChestScreen()) return false;
        return true;
    }

    public static boolean replacesScreen() {
        if (!eligible()) return false;
        if (ChestStealerModule.instance.visualSession() != null) return true;
        return waitUntil != 0 && System.nanoTime() < waitUntil
                && ChestStealerModule.instance.awaitingVisualContents((ContainerChest) mc.thePlayer.openContainer);
    }

    // The client-side GuiChest inventory does not expose a tile position. Remember the actual
    // block use, including controller opens where the crosshair may already point elsewhere.
    public static void interacted(BlockPos pos) {
        if (pos == null || pos.getY() < 0 || !CustomGuiModule.floatingChestEnabled()
                || ChestStealerModule.instance == null || !ChestStealerModule.instance.isEnabled()) return;
        World world = mc.theWorld;
        if (world == null) return;
        if (!mc.isCallingFromMinecraftThread()) {
            BlockPos copy = new BlockPos(pos);
            mc.addScheduledTask(() -> { if (mc.theWorld == world) interacted(copy); });
            return;
        }
        Block block = world.getBlockState(pos).getBlock();
        pending = block instanceof BlockChest || block instanceof BlockEnderChest ? new BlockPos(pos) : null;
        pendingAt = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void open(GuiOpenEvent event) {
        queued = null;
        waitUntil = event.gui instanceof GuiChest ? System.nanoTime() + 350_000_000L : 0L;
        BlockPos pos = pending;
        pending = null;
        shown = null;
        lid = null;
        anchorX = .5F;
        anchorY = .58F;
        if (!(event.gui instanceof GuiChest) || mc.theWorld == null || !CustomGuiModule.floatingChestEnabled()) return;
        if (pos == null || System.nanoTime() - pendingAt > 3000000000L) {
            MovingObjectPosition hit = mc.objectMouseOver;
            if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;
            pos = hit.getBlockPos();
        }
        Block block = mc.theWorld.getBlockState(pos).getBlock();
        if (!(block instanceof BlockChest || block instanceof BlockEnderChest)) return;
        lid = new Vec3(pos.getX() + .5, pos.getY() + .91, pos.getZ() + .5);
        GuiChest chest = (GuiChest) event.gui;
        if (block instanceof BlockChest && chest.inventorySlots instanceof ContainerChest
                && ((ContainerChest) chest.inventorySlots).getLowerChestInventory().getSizeInventory() == 54) {
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                if (mc.theWorld.getBlockState(pos.offset(side)).getBlock() == block) {
                    lid = lid.addVector(.5 * side.getFrontOffsetX(), 0, .5 * side.getFrontOffsetZ());
                    break;
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void project(RenderWorldLastEvent event) {
        if (lid == null || !replacesScreen()) return;
        RenderManager rm = mc.getRenderManager();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, model);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewport);
        if (Project.gluProject((float) (lid.xCoord - rm.viewerPosX), (float) (lid.yCoord - rm.viewerPosY),
                (float) (lid.zCoord - rm.viewerPosZ), model, projection, viewport, point)
                && point.get(2) >= 0 && point.get(2) < 1) {
            anchorX = Material.clamp(point.get(0) / mc.displayWidth, 0F, 1F);
            anchorY = Material.clamp(1F - point.get(1) / mc.displayHeight, 0F, 1F);
        }
    }

    @SubscribeEvent
    public void mouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (event.gui == mc.currentScreen && replacesScreen()) event.setCanceled(true);
    }

    @SubscribeEvent
    public void keyboard(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (event.gui != mc.currentScreen || !replacesScreen()) return;
        int key = Keyboard.getEventKey();
        if (key != Keyboard.KEY_ESCAPE && key != mc.gameSettings.keyBindInventory.getKeyCode()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void draw(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (event.gui != mc.currentScreen || !replacesScreen()) return;
        event.setCanceled(true);
        LootSession current = ChestStealerModule.instance.visualSession();
        if (current == null) return; // Waiting for the first inventory snapshot.
        if (shown != current) {
            shown = current;
            started = System.nanoTime();
        }
        ClickGuiModule.sync();
        // Capture before other overlays draw and before Blur's end-of-frame reset.
        if (Theme.frost() && (HudBlur.texture() <= 0 || RainGlassModule.active() != null)) Blur.prepare();
        queued = this;
    }

    /** Flush only the card requested by this frame's Forge screen pass, after all HUD listeners. */
    public static void drawAboveHud() {
        FloatingChest view = queued;
        queued = null;
        if (view == null || !eligible() || view.shown != ChestStealerModule.instance.visualSession()) return;
        mc.entityRenderer.setupOverlayRendering();
        if (view.ui == null) view.ui = new UI();
        view.ui.begin();
        view.ui.push();
        try {
            view.card(mc.currentScreen, view.shown, (System.nanoTime() - view.started) / 1000000F);
        } finally {
            view.ui.pop();
            view.ui.end();
        }
    }

    private void card(GuiScreen screen, LootSession loot, float elapsed) {
        IInventory inventory = loot.container.getLowerChestInventory();
        int size = inventory.getSizeInventory();
        float height = 46F + STEP * ((size + 8) / 9);
        float scale = Math.min(.87F, Math.min((screen.width - 20F) / WIDTH, (screen.height - 24F) / height));
        float t = Material.clamp((elapsed + 12F) / 260F, 0F, 1F);
        float tail = 1F - t;
        float rise = 1F - tail * tail * tail;
        float pop = 1F + tail * tail * (1.4F - 2.4F * tail);
        float x = anchorX * screen.width, y = anchorY * screen.height;
        // Clamp the animated bounds too, including the small overshoot on open.
        float zoom = Math.min(scale * (.12F + .88F * pop),
                Math.min((screen.width - 18F) / WIDTH, (screen.height - 20F) / height));
        float half = WIDTH * zoom * .5F;
        float cx = Material.clamp(x, half + 9F, screen.width - half - 9F);
        float bottom = Material.clamp(y - 10F * rise, height * zoom + 10F, screen.height - 10F);
        ui.translate(cx, bottom);
        ui.scale(zoom, 0, 0);
        ui.translate(-WIDTH * .5F, -height);
        ui.alphaPush(Math.min(1F, t * 3F));
        Scheme s = Theme.scheme();
        boolean rain = Theme.frost() && RainGlassModule.active() != null;
        if (rain || !HudBlur.layered()) ui.softShadow(0, 0, WIDTH, height, 14F, 8F, 0x55000000);
        if (!rain || !ui.rainLayer(0, 0, WIDTH, height, 14F, s.surfaceContainerHigh, .68F)) {
            ui.hudBackground(0, 0, WIDTH, height, 14F, s.surfaceContainerHigh, true, .68F);
        }
        ui.icon("\ue8b1", 20F, 17F, 15F, s.primary);
        String name = Text.strip(inventory.getDisplayName().getUnformattedText());
        ui.text(Typeface.LABEL, ui.truncate(Typeface.LABEL, name, WIDTH - 110F), 34F, 17F, s.onSurface, UI.ALIGN_LEFT);
        String count = loot.transfers.size() + " / " + loot.total;
        float badge = Typeface.CAPTION.width(count) + 16F;
        ui.rounded(WIDTH - 12F - badge, 8F, badge, 18F, 9F, Material.withAlpha(s.primary, .16F));
        ui.text(Typeface.CAPTION, count, WIDTH - 12F - badge / 2F, 17F, s.primary, UI.ALIGN_CENTER);

        long now = System.currentTimeMillis();
        for (int slot = 0; slot < size; slot++) {
            float left = 13.5F + slot % 9 * STEP, top = 33F + slot / 9 * STEP;
            boolean next = loot.processed < loot.total && slot == loot.nextSlot;
            int fill = next ? Material.withAlpha(s.primary, .27F) : Material.withAlpha(s.onSurface, .10F);
            ui.rounded(left, top, CELL, CELL, 5F, fill);
            if (next) ui.outline(left, top, CELL, CELL, 5F, 1F, Material.withAlpha(s.primary, .85F));
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack != null) ChestLoot.drawItem(ui, s, stack, left + CELL / 2F, top + CELL / 2F, 1F, true);
        }
        for (int i = loot.transfers.size() - 1; i >= 0; i--) {
            LootTransfer transfer = loot.transfers.get(i);
            float fade = 1F - (now - transfer.time) / 220F;
            if (fade <= 0) break;
            ui.rounded(13.5F + transfer.slot % 9 * STEP, 33F + transfer.slot / 9 * STEP,
                    CELL, CELL, 5F, Material.withAlpha(s.primary, .4F * fade));
        }
        float track = WIDTH - 27F;
        ui.rounded(13.5F, height - 10F, track, 3F, 1.5F, Material.withAlpha(s.onSurface, .13F));
        if (loot.processed > 0) ui.rounded(13.5F, height - 10F, track * loot.processed / loot.total,
                3F, 1.5F, s.primary);
        ui.alphaPop();
    }
}
