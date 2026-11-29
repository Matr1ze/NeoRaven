package xyz.daikirai.gui.compose

import androidx.compose.ui.ComposeScene
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.key.KeyEvent
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import java.awt.Canvas
import java.awt.event.InputEvent
import java.awt.event.KeyEvent as AwtKeyEvent

private val keyEventSource by lazy { Canvas() }

/** Returns whether the LWJGL key was forwarded to Compose. */
@OptIn(ExperimentalComposeUiApi::class)
internal fun ComposeScene.sendMinecraftKeyEvent(): Boolean {
    val key = when (Keyboard.getEventKey()) {
        Keyboard.KEY_TAB -> AwtKeyEvent.VK_TAB
        Keyboard.KEY_RETURN -> AwtKeyEvent.VK_ENTER
        Keyboard.KEY_SPACE -> AwtKeyEvent.VK_SPACE
        Keyboard.KEY_LEFT -> AwtKeyEvent.VK_LEFT
        Keyboard.KEY_RIGHT -> AwtKeyEvent.VK_RIGHT
        Keyboard.KEY_UP -> AwtKeyEvent.VK_UP
        Keyboard.KEY_DOWN -> AwtKeyEvent.VK_DOWN
        Keyboard.KEY_HOME -> AwtKeyEvent.VK_HOME
        Keyboard.KEY_END -> AwtKeyEvent.VK_END
        Keyboard.KEY_PRIOR -> AwtKeyEvent.VK_PAGE_UP
        Keyboard.KEY_NEXT -> AwtKeyEvent.VK_PAGE_DOWN
        else -> return false
    }
    sendKeyEvent(KeyEvent(AwtKeyEvent(
        keyEventSource,
        if (Keyboard.getEventKeyState()) AwtKeyEvent.KEY_PRESSED else AwtKeyEvent.KEY_RELEASED,
        System.currentTimeMillis(),
        if (GuiScreen.isShiftKeyDown()) InputEvent.SHIFT_DOWN_MASK else 0,
        key, Keyboard.getEventCharacter(), AwtKeyEvent.KEY_LOCATION_STANDARD
    )))
    return true
}
