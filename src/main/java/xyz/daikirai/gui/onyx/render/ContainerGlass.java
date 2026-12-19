package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiHopper;
import net.minecraft.client.gui.inventory.GuiBrewingStand;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.gui.inventory.GuiDispenser;
import net.minecraft.client.gui.inventory.GuiFurnace;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.resources.I18n;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotCrafting;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.render.CustomGuiModule;

/** One shared scene texture for the scrim and the panel. Never sample the animated foreground FBO. */
public final class ContainerGlass {
    private static final UI UI_LAYER = new UI();

    private ContainerGlass() { }

    /** Do not remove custom art or controls supplied by another mod's subclass. */
    public static boolean styled(GuiContainer gui) {
        if (!CustomGuiModule.containerGlass() || Minecraft.getMinecraft().thePlayer == null) return false;
        Class<?> type = gui.getClass();
        return type == GuiInventory.class || type == GuiChest.class || type == GuiCrafting.class
                || type == GuiHopper.class || type == GuiDispenser.class || type == GuiFurnace.class
                || type == GuiBrewingStand.class;
    }

    public static void backdrop(int width, int height, float opacity) {
        ClickGuiModule.sync();
        if (HudBlur.texture() <= 0 && Theme.frost()) Blur.prepare();
        UI ui = UI_LAYER;
        ui.begin();
        try {
            ui.alphaPush(opacity * .52F);
            boolean glass = ui.hudFrost(0, 0, width, height, 0, Theme.scheme().surfaceContainerHigh, .10F);
            ui.alphaPop();
            ui.alphaPush(opacity);
            ui.rect(0, 0, width, height, glass ? 0x20060910 : 0x60060910);
            ui.alphaPop();
        } finally {
            ui.end();
        }
    }

    public static void panel(GuiContainer gui, int x, int y, int w, int h) {
        UI ui = UI_LAYER;
        Scheme s = Theme.scheme();
        ui.begin();
        ui.push();
        try {
            ui.translate(x, y);
            ui.shadow(0, 0, w, h, 9, 3);
            ui.hudBackground(0, 0, w, h, 9, s.surfaceContainerHigh, true, .72F);
            ui.outline(0, 0, w, h, 9, .6F, Material.withAlpha(s.onSurface, .15F));
            boolean inventory = gui instanceof GuiInventory;
            boolean crafting = inventory || gui instanceof GuiCrafting;
            IInventory upper = gui.inventorySlots.getSlot(0).inventory;
            if (inventory) {
                ui.rounded(26, 7, 50, 70, 6, Material.withAlpha(s.onSurface, .09F));
            }
            String title = crafting ? I18n.format("container.crafting") : upper.getDisplayName().getFormattedText();
            float titleX = inventory ? 97 : gui instanceof GuiCrafting ? 29 : 8;
            ui.text(Typeface.CAPTION, ui.truncate(Typeface.CAPTION, title, w - titleX - 7),
                    titleX, 9, Theme.hudText(s.primary, s.onSurface), UI.ALIGN_LEFT);
            if (!inventory) {
                ui.text(Typeface.MICRO, I18n.format("container.inventory"), 8, h - 90,
                        Theme.hudText(s.primary, s.onSurfaceVariant), UI.ALIGN_LEFT);
            }

            // Only the surface moves with the screen. Every cell uses the original slot's coordinates.
            for (Slot slot : gui.inventorySlots.inventorySlots) {
                int sx = slot.xDisplayPosition, sy = slot.yDisplayPosition;
                if (sx < 0 || sy < 0 || sx + 16 > w || sy + 16 > h || !slot.canBeHovered()) continue;
                boolean hotbar = slot.inventory == Minecraft.getMinecraft().thePlayer.inventory
                        && slot.getSlotIndex() >= 0 && slot.getSlotIndex() < 9;
                boolean result = slot instanceof SlotCrafting || gui instanceof GuiFurnace && slot.slotNumber == 2;
                int fill = result || hotbar ? Material.withAlpha(s.primary, result ? .24F : .14F)
                        : Material.withAlpha(s.onSurface, .105F);
                ui.rounded(sx - .5F, sy - .5F, 17, 17, 3.5F, fill);
                if (result) ui.outline(sx - .5F, sy - .5F, 17, 17, 3.5F, .8F, Material.withAlpha(s.primary, .68F));
            }

            if (crafting) {
                Slot output = gui.inventorySlots.getSlot(0);
                ui.icon("\ue5c8", output.xDisplayPosition - (inventory ? 10 : 21),
                        output.yDisplayPosition + 8, 13, s.primary);
            } else if (gui instanceof GuiFurnace) {
                int burn = upper.getField(0), length = upper.getField(1);
                progress(ui, s, 56, 42, 16, burn / (float) (length > 0 ? length : 200));
                progress(ui, s, 79, 42, 24, upper.getField(2) / (float) Math.max(1, upper.getField(3)));
                ui.icon("\ue80e", 64, 37, 9, burn > 0 ? s.primary : s.onSurfaceVariant);
                ui.icon("\ue5c8", 91, 35, 12, s.primary);
            } else if (gui instanceof GuiBrewingStand) {
                int time = upper.getField(0);
                progress(ui, s, 67, 39, 42, time > 0 ? 1 - time / 400F : 0);
            }
        } finally {
            ui.pop();
            ui.end();
        }
    }

    /** GuiContainer already selected the slot, translated to panel coordinates and masked alpha. */
    public static void hover(int x, int y) {
        UI ui = UI_LAYER;
        ui.begin();
        try {
            int primary = Theme.scheme().primary;
            ui.rounded(x - .5F, y - .5F, 17, 17, 3.5F, Material.withAlpha(primary, .25F));
            ui.outline(x - .5F, y - .5F, 17, 17, 3.5F, .85F, Material.withAlpha(primary, .9F));
        } finally {
            ui.end();
        }
    }

    private static void progress(UI ui, Scheme s, int x, int y, int width, float amount) {
        ui.rounded(x, y, width, 3, 1.5F, Material.withAlpha(s.onSurface, .15F));
        if (amount > 0) ui.rounded(x, y, width * Math.min(1F, amount), 3, 1.5F, s.primary);
    }
}
