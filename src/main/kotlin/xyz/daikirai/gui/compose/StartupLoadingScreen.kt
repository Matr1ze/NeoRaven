package xyz.daikirai.gui.compose

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import net.minecraft.client.gui.GuiScreen
import xyz.daikirai.gui.onyx.menu.MenuStyle

/** The one-time transition between Forge's splash and the first title screen. */
class StartupLoadingScreen(private val titleScreen: GuiScreen) : ComposeGuiScreen() {
    override val centeredComposeSize = DpSize(48.dp, 48.dp)
    private var finished = false
    private var warmupStarted = false

    override fun drawComposeBackground() = drawRect(0, 0, width, height, 0xFF000000.toInt())

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        super.drawScreen(mouseX, mouseY, partialTicks)
        if (!warmupStarted && !composeFailed) {
            warmupStarted = true
            val style = MenuStyle.current()
            ComposePrewarm.start(MenuStylePalette.read(style == MenuStyle.ANDROID), style)
        }
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) = Unit

    override fun handleMouseInput() = Unit

    override fun updateScreen() {
        if (mc.currentScreen === this && (finished || composeFailed)) {
            mc.displayGuiScreen(titleScreen)
        }
    }

    @Composable
    override fun Content() {
        val elapsed = remember { mutableStateOf(0L) }
        val fade = remember { mutableStateOf(0f) }
        LaunchedEffect(Unit) {
            val first = withFrameNanos { it }
            var frame: Long
            do {
                frame = withFrameNanos { it }
                elapsed.value = frame - first
            } while (elapsed.value < MAX_HOLD_NANOS &&
                (elapsed.value < MIN_HOLD_NANOS || !ComposePrewarm.finished))

            val fadeStart = frame
            do {
                frame = withFrameNanos { it }
                elapsed.value = frame - first
                fade.value = ((frame - fadeStart).toFloat() / FADE_NANOS).coerceIn(0f, 1f)
            } while (fade.value < 1f)
            finished = true
        }

        MorphingLoadingIndicator(Modifier.fillMaxSize(), { elapsed.value }) {
            1f - FastOutSlowInEasing.transform(fade.value)
        }
    }

    private companion object {
        const val MIN_HOLD_NANOS = 5_000_000_000L
        const val MAX_HOLD_NANOS = 7_000_000_000L
        const val FADE_NANOS = 300_000_000L
    }
}
