package xyz.daikirai.module.player;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockBed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RotationUtils;

import java.awt.Color;

/**
 * Port of Moon Client's {@code BedBreakerModule} (Moon 4.1.1) as a standalone NeoRaven module.
 *
 * <p>The Moon module keeps its own mining state instead of driving vanilla's controller: it picks
 * the nearest bed in a cube around the player, optionally digs out the block covering it, then
 * sends {@code START_DESTROY_BLOCK} + swing + {@code STOP_DESTROY_BLOCK} itself and accumulates
 * hardness locally to know when the block should be gone, re-sending the pair every ten ticks.
 * The non-packet path is closer to vanilla: it starts a break, waits for the rotation, and re-sends
 * {@code START} every fifteen ticks.</p>
 *
 * <p>Adapted to NeoRaven's APIs: hardness comes from {@link BlockUtils#breakSpeed}, the tool swap
 * mirrors {@code BedAura}'s {@code C09} handling, rotation is served through
 * {@link #getRotations} (registered in {@code RotationManager}), and the progress bar uses the
 * vanilla overlay because {@code UI} is meant for GUI/HUD passes, not the in-game overlay.</p>
 */
public class BedAura2Module extends Module {
    public static BedAura2Module instance;

    private static final BlockPos[] SURROUND_OFFSETS = {
            new BlockPos(0, 1, 0),
            new BlockPos(1, 0, 0),
            new BlockPos(-1, 0, 0),
            new BlockPos(0, 0, 1),
            new BlockPos(0, 0, -1)
    };

    private SliderSetting searchRadius;
    private ButtonSetting packetBreak, breakSurrounding, maintainGroundSpeed, autoTool, onlyRotateOnAction,
            showSwing, markBreakingBlock, colorByProgress, showProgressBar;
    private ColorSetting progressColor;

    private BlockPos bedPos;
    private BlockPos surroundingPos;
    private boolean surrounding;
    private BlockPos breakingPos;
    private BlockPos rotatePos;
    private double progress;
    private boolean packetBreaking;
    private boolean normalBreaking;
    private int resendTicks;
    private boolean rotateNext;
    private boolean rotated;
    private int swapBack = -1;
    private int sentSlot = -1;
    private float barAlpha;

    public BedAura2Module(int key) {
        super("BedAura2", Category.player, key);
        instance = this;
    }

    @Override
    public void link() {
        searchRadius = slider("Search radius");
        packetBreak = button("Packet break");
        breakSurrounding = button("Break surrounding (Hypixel)");
        maintainGroundSpeed = button("Maintain ground speed");
        autoTool = button("Auto tool");
        onlyRotateOnAction = button("Only rotate on action");
        showSwing = button("Show swing");
        markBreakingBlock = button("Mark breaking block");
        colorByProgress = button("Color by progress");
        progressColor = (ColorSetting) ModuleManager.setting(this, "Progress color");
        showProgressBar = button("Show progress bar");
    }

    private SliderSetting slider(String name) {
        return (SliderSetting) ModuleManager.setting(this, name);
    }

    private ButtonSetting button(String name) {
        return (ButtonSetting) ModuleManager.setting(this, name);
    }

    private static Minecraft mc() {
        return Minecraft.getMinecraft();
    }

    @Override
    public String getInfo() {
        return breakingPos == null ? null : String.format("%.0f%%", Math.min(progress, 1.0) * 100.0);
    }

    @Override
    public void onEnable() {
        reset();
    }

    @Override
    public void onDisable() {
        if (normalBreaking && breakingPos != null) {
            abort(breakingPos);
        }
        restoreTool();
        reset();
    }

    private void reset() {
        bedPos = null;
        surroundingPos = null;
        surrounding = false;
        breakingPos = null;
        rotatePos = null;
        progress = 0.0;
        packetBreaking = false;
        normalBreaking = false;
        resendTicks = 0;
        rotateNext = false;
        rotated = false;
    }

    @Override
    public void onPreMotion(MotionEvent e) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.thePlayer.isSpectator()) {
            return;
        }
        findTarget();
        if (packetBreak.isToggled()) {
            packetTick();
        } else {
            normalTick();
        }
    }

    // ------------------------------------------------------------------ //
    // Target search (Moon: hF)
    // ------------------------------------------------------------------ //

    private void findTarget() {
        if (bedPos != null) {
            if (mc.thePlayer.getDistance(bedPos.getX(), bedPos.getY(), bedPos.getZ()) > searchRadius.getInput()) {
                if (normalBreaking && breakingPos != null) {
                    abort(breakingPos);
                }
                restoreTool();
                progress = 0.0;
                bedPos = null;
                surroundingPos = null;
                surrounding = false;
                breakingPos = null;
                rotatePos = null;
                packetBreaking = false;
                normalBreaking = false;
            }
            return;
        }
        int radius = (int) searchRadius.getInput();
        for (int dx = -radius; dx < radius; ++dx) {
            for (int dy = -radius; dy < radius; ++dy) {
                for (int dz = -radius; dz < radius; ++dz) {
                    BlockPos pos = new BlockPos(mc.thePlayer.posX + dx, mc.thePlayer.posY + dy, mc.thePlayer.posZ + dz);
                    if (mc.thePlayer.getDistance(pos.getX(), pos.getY(), pos.getZ()) >= radius) {
                        continue;
                    }
                    if (!(BlockUtils.getBlock(pos) instanceof BlockBed)) {
                        continue;
                    }
                    if (breakSurrounding.isToggled() && !exposed(pos, pos)) {
                        surrounding = true;
                        surroundingPos = bestNeighbour(pos, pos).pos;
                    }
                    bedPos = pos;
                    return;
                }
            }
        }
    }

    /** Moon's recursive exposure check over a connected bed chain. */
    private boolean exposed(BlockPos pos, BlockPos origin) {
        for (BlockPos offset : SURROUND_OFFSETS) {
            BlockPos neighbour = shift(pos, offset);
            if (neighbour.equals(origin)) {
                continue;
            }
            Block block = BlockUtils.getBlock(neighbour);
            if (block instanceof BlockBed) {
                if (exposed(neighbour, origin)) {
                    return true;
                }
            } else if (block instanceof BlockAir) {
                return true;
            }
        }
        return false;
    }

    private static final class Neighbour {
        final BlockPos pos;
        final double speed;

        Neighbour(BlockPos pos, double speed) {
            this.pos = pos;
            this.speed = speed;
        }
    }

    /** Moon's recursive "fastest block around the bed" pick. */
    private Neighbour bestNeighbour(BlockPos pos, BlockPos origin) {
        Neighbour best = new Neighbour(null, 0.0);
        for (BlockPos offset : SURROUND_OFFSETS) {
            BlockPos neighbour = shift(pos, offset);
            if (neighbour.equals(origin)) {
                continue;
            }
            Block block = BlockUtils.getBlock(neighbour);
            if (block instanceof BlockBed) {
                Neighbour sub = bestNeighbour(neighbour, origin);
                if (sub.speed > best.speed) {
                    best = sub;
                }
            } else {
                int slot = ItemUtils.bestToolSlot(block);
                ItemStack stack = mc.thePlayer.inventory.getStackInSlot(
                        slot == -1 ? mc.thePlayer.inventory.currentItem : slot);
                double speed = BlockUtils.breakSpeed(block, stack, maintainGroundSpeed.isToggled());
                if (speed > best.speed) {
                    best = new Neighbour(neighbour, speed);
                }
            }
        }
        return best;
    }

    private static BlockPos shift(BlockPos pos, BlockPos offset) {
        return new BlockPos(pos.getX() - offset.getX(), pos.getY() - offset.getY(), pos.getZ() - offset.getZ());
    }

    // ------------------------------------------------------------------ //
    // Packet path (Moon: packet-break branch)
    // ------------------------------------------------------------------ //

    private void packetTick() {
        if (!packetBreaking) {
            BlockPos target = surrounding ? surroundingPos : bedPos;
            if (target == null) {
                return;
            }
            if (BlockUtils.getBlock(target) instanceof BlockAir) {
                clearHalf();
                return;
            }
            swapToTool(target);
            sendStart(target);
            swing();
            sendStop(target);
            breakingPos = target;
            rotatePos = target;
            rotateNext = true;
            resendTicks = 10;
            packetBreaking = true;
        } else if (breakingPos != null) {
            Block block = BlockUtils.getBlock(breakingPos);
            progress += BlockUtils.breakSpeed(block, currentStack(), maintainGroundSpeed.isToggled());
            if (progress >= 1.0) {
                if (block instanceof BlockAir) {
                    progress = 0.0;
                    breakingPos = null;
                    packetBreaking = false;
                    restoreTool();
                    clearHalf();
                } else if (++resendTicks >= 10) {
                    sendStart(breakingPos);
                    swing();
                    sendStop(breakingPos);
                    rotateNext = true;
                    resendTicks = 0;
                }
            }
        }
    }

    // ------------------------------------------------------------------ //
    // Normal path (Moon: non-packet branch)
    // ------------------------------------------------------------------ //

    private void normalTick() {
        if (!normalBreaking) {
            BlockPos initial = surrounding ? surroundingPos : bedPos;
            if (initial == null) {
                return;
            }
            if (BlockUtils.getBlock(initial) instanceof BlockAir) {
                clearHalf();
                return;
            }
            swapToTool(initial);
            sendStart(initial);
            swing();
            breakingPos = initial;
            rotatePos = initial;
            rotateNext = true;
            normalBreaking = true;
            progress = 0.0;
            resendTicks = 15;
            rotated = false;
        } else if (breakingPos != null) {
            Block block = BlockUtils.getBlock(breakingPos);
            progress += BlockUtils.breakSpeed(block, currentStack(), maintainGroundSpeed.isToggled());
            if (progress >= 1.0) {
                if (block instanceof BlockAir) {
                    progress = 0.0;
                    breakingPos = null;
                    normalBreaking = false;
                    restoreTool();
                    clearHalf();
                    resendTicks = 15;
                } else {
                    if (++resendTicks >= 15 && rotated) {
                        sendStart(breakingPos);
                        progress = 0.0;
                        resendTicks = 0;
                        rotated = false;
                        return;
                    }
                    if (!rotated) {
                        rotatePos = breakingPos;
                        rotateNext = true;
                        rotated = true;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ //
    // Packets, tool, helpers
    // ------------------------------------------------------------------ //

    private void sendStart(BlockPos pos) {
        PacketUtils.send(new C07PacketPlayerDigging(
                C07PacketPlayerDigging.Action.START_DESTROY_BLOCK, pos, facing(pos)));
    }

    private void sendStop(BlockPos pos) {
        PacketUtils.send(new C07PacketPlayerDigging(
                C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK, pos, facing(pos)));
    }

    private void abort(BlockPos pos) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        mc.theWorld.sendBlockBreakProgress(mc.thePlayer.getEntityId(), pos, -1);
        PacketUtils.send(new C07PacketPlayerDigging(
                C07PacketPlayerDigging.Action.ABORT_DESTROY_BLOCK, pos, EnumFacing.DOWN));
    }

    /** Side the break ray would hit, so the server sees a valid face; UP is Moon's fallback. */
    private EnumFacing facing(BlockPos pos) {
        float[] rotations = RotationUtils.toBlock(pos, null);
        MovingObjectPosition hit = PlayerUtils.rayTraceBlocks(searchRadius.getInput(), rotations[0], rotations[1]);
        return hit == null ? EnumFacing.UP : hit.sideHit;
    }

    private void swing() {
        PlayerUtils.swing(!showSwing.isToggled(), false);
    }

    private ItemStack currentStack() {
        return mc.thePlayer.inventory.getStackInSlot(
                sentSlot == -1 ? mc.thePlayer.inventory.currentItem : sentSlot);
    }

    private void swapToTool(BlockPos pos) {
        if (!autoTool.isToggled()) {
            return;
        }
        int slot = ItemUtils.bestToolSlot(BlockUtils.getBlock(pos));
        if (slot == -1 || slot == mc.thePlayer.inventory.currentItem || slot == sentSlot) {
            return;
        }
        if (swapBack == -1) {
            swapBack = mc.thePlayer.inventory.currentItem;
        }
        sentSlot = slot;
        PacketUtils.send(new C09PacketHeldItemChange(slot));
    }

    private void restoreTool() {
        if (swapBack == -1) {
            return;
        }
        if (mc.getNetHandler() != null) {
            PacketUtils.send(new C09PacketHeldItemChange(swapBack));
        }
        swapBack = -1;
        sentSlot = -1;
    }

    private void clearHalf() {
        if (surrounding) {
            surroundingPos = null;
            surrounding = false;
        } else {
            bedPos = null;
        }
    }

    @Override
    public float[] getRotations(float yaw, float pitch) {
        if (breakingPos == null) {
            return null;
        }
        if (onlyRotateOnAction.isToggled() && !rotateNext) {
            return null;
        }
        rotateNext = false;
        return RotationUtils.toBlockFixed(rotatePos == null ? breakingPos : rotatePos, null, yaw, pitch);
    }

    @Override
    public boolean onSendPacket(Packet<?> packet) {
        // Moon cancels its block-placement event while a bed is being broken; the equivalent here is
        // dropping the placement packet, but never item use (direction 255).
        if (packet instanceof C08PacketPlayerBlockPlacement && bedPos != null && breakingPos != null) {
            C08PacketPlayerBlockPlacement place = (C08PacketPlayerBlockPlacement) packet;
            return place.getPlacedBlockDirection() == 255;
        }
        return true;
    }

    // ------------------------------------------------------------------ //
    // Rendering
    // ------------------------------------------------------------------ //

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        if (!markBreakingBlock.isToggled() || breakingPos == null || mc.theWorld == null) {
            return;
        }
        int color;
        if (colorByProgress.isToggled()) {
            color = Color.HSBtoRGB((float) Math.max(0.0, Math.min(1.0, progress / 3.0)), 1.0f, 1.0f) | 0xFF000000;
        } else {
            color = progressColor.color();
        }
        Render3D.blockBox(breakingPos.getX(), breakingPos.getY(), breakingPos.getZ(),
                0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f, color, true, true);
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (!showProgressBar.isToggled()
                || event.type != RenderGameOverlayEvent.ElementType.EXPERIENCE
                && event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        barAlpha += ((breakingPos != null ? 1.0f : 0.0f) - barAlpha) * 0.3f;
        if (barAlpha <= 0.01f) {
            return;
        }
        ScaledResolution resolution = new ScaledResolution(mc);
        float width = resolution.getScaledWidth();
        float height = resolution.getScaledHeight();
        float barWidth = 150.0f;
        float barHeight = 10.0f;
        float x = width / 2.0f - barWidth / 2.0f;
        float y = height - 60.0f - 10.0f * barAlpha;
        int alpha = (int) (barAlpha * 255.0f);
        float clamped = Math.max(0.0f, Math.min(1.0f, (float) progress));
        Gui.drawRect((int) x, (int) y, (int) (x + barWidth), (int) (y + barHeight),
                alpha << 24);
        Gui.drawRect((int) x, (int) y, (int) (x + Math.max(barWidth * clamped, 12.0f)), (int) (y + barHeight),
                (alpha << 24) | (-7196417 & 0xFFFFFF));
        String text = String.format("%.2f%%", clamped * 100.0f);
        mc.fontRendererObj.drawStringWithShadow(text,
                width / 2.0f - mc.fontRendererObj.getStringWidth(text) / 2.0f, y + 1.0f,
                (alpha << 24) | 0xFFFFFF);
    }
}
