package xyz.daikirai.gui.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.ComposeScene
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import org.apache.logging.log4j.LogManager
import org.lwjgl.input.Mouse

/** A Compose scene owned by the Minecraft GUI and render thread. */
@OptIn(ExperimentalComposeUiApi::class)
abstract class ComposeGuiScreen : GuiScreen() {
    private var scene: ComposeScene? = null
    private var texture: ComposeTexture? = null
    private var textureOrigin = Offset.Zero
    private var pendingMove: Offset? = null
    private var dispatchedPosition: Offset? = null

    protected open val centeredComposeSize: DpSize? = null
    protected var composeFailed = false
        private set

    @Composable
    protected abstract fun Content()

    override fun initGui() = withCompose {
        val frameWidth = mc.displayWidth.coerceAtLeast(1)
        val frameHeight = mc.displayHeight.coerceAtLeast(1)
        val gameScale = ScaledResolution(mc).scaleFactor.toFloat()
        val viewport = centeredComposeSize
        val density = Density(viewport?.let {
            minOf(gameScale, frameWidth / it.width.value, frameHeight / it.height.value)
        } ?: gameScale)
        val current = scene ?: ComposeScene(density = density).also {
            scene = it
            it.setContent { Content() }
        }
        current.density = density
        val sceneWidth = viewport?.let { with(density) { it.width.roundToPx() }.coerceIn(1, frameWidth) }
            ?: frameWidth
        val sceneHeight = viewport?.let { with(density) { it.height.roundToPx() }.coerceIn(1, frameHeight) }
            ?: frameHeight
        textureOrigin = Offset((frameWidth - sceneWidth) / 2f, (frameHeight - sceneHeight) / 2f)
        pendingMove = null
        dispatchedPosition = null
        // The root fills this area. Independent Compose popups keep their own measured size.
        current.constraints = Constraints(maxWidth = sceneWidth, maxHeight = sceneHeight)
        if (texture?.matches(sceneWidth, sceneHeight) != true) {
            texture?.close()
            texture = null
            texture = ComposeTexture(sceneWidth, sceneHeight)
        }
    }

    protected open fun drawComposeBackground() = drawDefaultBackground()

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        drawComposeBackground()
        withCompose {
            val current = scene ?: return@withCompose
            flushPointerMove(current)
            val scaleX = width.toFloat() / mc.displayWidth.coerceAtLeast(1)
            val scaleY = height.toFloat() / mc.displayHeight.coerceAtLeast(1)
            texture?.draw(textureOrigin, scaleX, scaleY, current.hasInvalidations()) { canvas ->
                current.render(canvas, System.nanoTime())
            }
        }
        if (composeFailed) {
            drawCenteredString(fontRendererObj, "Compose UI is unavailable. See the client log.", width / 2, height / 2, -1)
        }
    }

    override fun handleMouseInput() = withCompose {
        val current = scene ?: return@withCompose
        val position = Offset(Mouse.getEventX().toFloat(), mc.displayHeight - 1f - Mouse.getEventY()) - textureOrigin
        val button = when (Mouse.getEventButton()) {
            0 -> PointerButton.Primary
            1 -> PointerButton.Secondary
            2 -> PointerButton.Tertiary
            else -> null
        }
        val wheel = Mouse.getEventDWheel()
        if (button == null && wheel == 0) {
            // LWJGL may deliver many motion samples between two rendered frames. Compose
            // only needs the newest one unless an intervening button or wheel event needs it.
            pendingMove = position
            return@withCompose
        }
        flushPointerMove(current)
        dispatchedPosition = position
        if (button != null) {
            current.sendPointerEvent(
                if (Mouse.getEventButtonState()) PointerEventType.Press else PointerEventType.Release,
                position, button = button
            )
        } else {
            current.sendPointerEvent(
                PointerEventType.Scroll, position, scrollDelta = Offset(0f, -wheel / 120f)
            )
        }
    }

    private fun flushPointerMove(current: ComposeScene) {
        val position = pendingMove ?: return
        pendingMove = null
        if (position != dispatchedPosition) {
            current.sendPointerEvent(PointerEventType.Move, position)
            dispatchedPosition = position
        }
    }

    override fun handleKeyboardInput() {
        super.handleKeyboardInput()
        withCompose { scene?.sendMinecraftKeyEvent() }
    }

    override fun doesGuiPauseGame() = false

    override fun onGuiClosed() {
        try {
            scene?.close()
        } finally {
            scene = null
            texture?.close()
            texture = null
        }
    }

    private inline fun withCompose(action: () -> Unit) {
        if (composeFailed) return
        try {
            action()
        } catch (error: RuntimeException) {
            fail(error)
        } catch (error: LinkageError) {
            fail(error)
        }
    }

    private fun fail(error: Throwable) {
        composeFailed = true
        try {
            onGuiClosed()
        } catch (cleanup: RuntimeException) {
            error.addSuppressed(cleanup)
        } catch (cleanup: LinkageError) {
            error.addSuppressed(cleanup)
        }
        LogManager.getLogger("NeoRaven").error("Could not use Compose UI", error)
    }
}
