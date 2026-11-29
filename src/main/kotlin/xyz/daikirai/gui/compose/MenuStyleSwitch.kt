package xyz.daikirai.gui.compose

import androidx.compose.ui.ComposeScene
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.minecraft.client.Minecraft
import net.minecraft.client.audio.PositionedSoundRecord
import net.minecraft.client.gui.GuiMainMenu
import net.minecraft.client.gui.GuiScreen
import net.minecraft.util.ResourceLocation
import net.minecraftforge.client.event.GuiOpenEvent
import net.minecraftforge.client.event.GuiScreenEvent
import net.minecraftforge.fml.common.eventhandler.EventPriority
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent
import org.apache.logging.log4j.LogManager
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import xyz.daikirai.gui.onyx.menu.AndroidMainMenu
import xyz.daikirai.gui.onyx.menu.MainMenu
import xyz.daikirai.gui.onyx.menu.MenuStyle
import kotlin.math.roundToInt

/** Draws and routes input to the same Compose popup on all three title screens. */
class MenuStyleSwitch {
    private var overlay: MenuStyleOverlay? = null
    private var failed = false

    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun draw(event: GuiScreenEvent.DrawScreenEvent.Post) {
        val mc = Minecraft.getMinecraft()
        val screen = event.gui
        if (failed || screen !== mc.currentScreen) return
        val visible = when (screen) {
            is AndroidMainMenu -> screen.showsMenuStyleSwitch()
            is MainMenu -> true
            else -> screen.javaClass == GuiMainMenu::class.java
        }
        guarded {
            if (!visible) {
                releaseOverlay()
            } else {
                if (overlay?.screen !== screen) {
                    releaseOverlay()
                    overlay = MenuStyleOverlay(screen)
                }
                overlay?.draw(mc)
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun screenOpened(event: GuiOpenEvent) {
        if (overlay?.screen !== event.gui) guarded { releaseOverlay() }
    }

    @SubscribeEvent
    fun mouse(event: GuiScreenEvent.MouseInputEvent.Pre) {
        withOverlay(event.gui) { current, mc ->
            if (current.mouse(mc)) event.isCanceled = true
            applySelection(current, mc)
        }
    }

    @SubscribeEvent
    fun keyboard(event: GuiScreenEvent.KeyboardInputEvent.Pre) {
        withOverlay(event.gui) { current, mc ->
            if (current.keyboard()) event.isCanceled = true
            applySelection(current, mc)
        }
    }

    private inline fun withOverlay(screen: GuiScreen, action: (MenuStyleOverlay, Minecraft) -> Unit) {
        val current = overlay ?: return
        val mc = Minecraft.getMinecraft()
        if (current.screen === screen && mc.currentScreen === screen) guarded { action(current, mc) }
    }

    private fun applySelection(current: MenuStyleOverlay, mc: Minecraft) {
        val chosen = current.takeSelection() ?: return
        mc.soundHandler.playSound(PositionedSoundRecord.create(ResourceLocation("gui.button.press"), 1f))
        if (chosen != MenuStyle.current()) {
            MenuStyle.select(chosen)
            mc.displayGuiScreen(chosen.screen())
        }
    }

    private fun releaseOverlay() {
        val current = overlay
        overlay = null
        current?.close()
    }

    private inline fun guarded(action: () -> Unit) {
        try {
            action()
        } catch (error: RuntimeException) {
            disable(error)
        } catch (error: LinkageError) {
            disable(error)
        }
    }

    private fun disable(error: Throwable) {
        failed = true
        try {
            releaseOverlay()
        } catch (cleanup: RuntimeException) {
            error.addSuppressed(cleanup)
        } catch (cleanup: LinkageError) {
            error.addSuppressed(cleanup)
        }
        LogManager.getLogger("NeoRaven").error("Could not use the Compose menu style selector", error)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private class MenuStyleOverlay(val screen: GuiScreen) : AutoCloseable {
    private val android = screen is AndroidMainMenu
    private var palette by mutableStateOf(MenuStylePalette.read(android))
    private var expanded by mutableStateOf(false)
    private var button = Rect.Zero
    private var selected: MenuStyle? = null
    private var origin = Offset.Zero
    private var surface: ComposeTexture? = null
    private var pendingMove: Offset? = null
    private var lastMove: Offset? = null
    private val capturedButtons = mutableSetOf<Int>()
    private val scene = ComposeScene()

    init {
        scene.setContent {
            MenuStylePopup(
                palette = palette,
                selectedStyle = MenuStyle.current(),
                expanded = expanded,
                onToggle = { expanded = !expanded },
                onDismiss = { expanded = false },
                onAnchorPlaced = { button = it },
                onSelect = {
                    expanded = false
                    selected = it
                }
            )
        }
    }

    fun draw(mc: Minecraft) {
        val width = mc.displayWidth.coerceAtLeast(1)
        val height = mc.displayHeight.coerceAtLeast(1)
        val density = minOf(height / 580f, width / 380f)
        val viewWidth = (288 * density).roundToInt().coerceAtLeast(1)
        val viewHeight = (304 * density).roundToInt().coerceAtLeast(1)
        val newOrigin = Offset((width - viewWidth).toFloat(), (height - viewHeight).toFloat())
        if (scene.density.density != density || origin != newOrigin) {
            scene.density = Density(density)
            origin = newOrigin
            pendingMove = null
            lastMove = null
        }
        val texture = surface?.takeIf { it.matches(viewWidth, viewHeight) } ?: makeTexture(viewWidth, viewHeight)
        palette = MenuStylePalette.read(android)
        flushMove()
        texture.draw(origin, screen.width.toFloat() / width, screen.height.toFloat() / height, scene.hasInvalidations()) {
            scene.render(it, System.nanoTime())
        }
    }

    private fun makeTexture(width: Int, height: Int): ComposeTexture {
        surface?.close()
        surface = null
        // The main layout fills the viewport. A separate Popup must keep its content size.
        scene.constraints = Constraints(maxWidth = width, maxHeight = height)
        return ComposeTexture(width, height).also { surface = it }
    }

    fun mouse(mc: Minecraft): Boolean {
        val position = Offset(Mouse.getEventX().toFloat(), mc.displayHeight - 1f - Mouse.getEventY()) - origin
        val buttonIndex = Mouse.getEventButton()
        if (buttonIndex < 0) {
            pendingMove = position
            return expanded && Mouse.getEventDWheel() != 0
        }

        val pressed = Mouse.getEventButtonState()
        if (pressed) {
            if (!expanded && (buttonIndex != 0 || !button.contains(position))) return false
            capturedButtons.add(buttonIndex)
        } else if (!capturedButtons.remove(buttonIndex)) {
            return false
        }

        if (buttonIndex == 0) {
            flushMove()
            lastMove = position
            scene.sendPointerEvent(
                if (pressed) PointerEventType.Press else PointerEventType.Release,
                position, button = PointerButton.Primary
            )
        }
        return true
    }

    fun keyboard(): Boolean {
        if (!expanded) return false
        if (Keyboard.getEventKey() == Keyboard.KEY_ESCAPE) {
            if (Keyboard.getEventKeyState()) expanded = false
            return true
        }
        return scene.sendMinecraftKeyEvent()
    }

    fun takeSelection(): MenuStyle? = selected.also { selected = null }

    private fun flushMove() {
        val position = pendingMove ?: return
        pendingMove = null
        if (lastMove != position) {
            scene.sendPointerEvent(PointerEventType.Move, position)
            lastMove = position
        }
    }

    override fun close() {
        try {
            scene.close()
        } finally {
            surface?.close()
            surface = null
        }
    }
}
