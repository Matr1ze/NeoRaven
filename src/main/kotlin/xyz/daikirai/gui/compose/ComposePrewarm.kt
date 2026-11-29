package xyz.daikirai.gui.compose

import androidx.compose.ui.ComposeScene
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import org.apache.logging.log4j.LogManager
import org.jetbrains.skia.Surface
import xyz.daikirai.gui.onyx.menu.MenuStyle
import kotlin.concurrent.thread

/** Warms Compose and Skia using a private raster surface on a single worker thread. */
@OptIn(ExperimentalComposeUiApi::class)
internal object ComposePrewarm {
    @Volatile
    var finished = false
        private set

    fun start(palette: MenuStylePalette, style: MenuStyle) {
        thread(isDaemon = true, name = "NeoRaven-Compose-Prewarm") {
            val log = LogManager.getLogger("NeoRaven")
            val start = System.nanoTime()
            try {
                renderGallery(palette, style)
                log.info("Compose prewarm rendered chooser, controls, indicator and dropdown in {} ms",
                    (System.nanoTime() - start) / 1_000_000L)
            } catch (error: Exception) {
                log.warn("Compose prewarm did not complete", error)
            } catch (error: LinkageError) {
                log.warn("Compose prewarm did not complete", error)
            } finally {
                finished = true
            }
        }
    }

    private fun renderGallery(palette: MenuStylePalette, style: MenuStyle) {
        val width = gallerySize.width.value.toInt()
        val height = gallerySize.height.value.toInt()
        val state = ComposeGalleryState(style)
        Surface.makeRasterN32Premul(width, height).use { surface ->
            val scene = ComposeScene(density = Density(1f))
            try {
                scene.constraints = Constraints(maxWidth = width, maxHeight = height)
                scene.setContent { ComposeGallery(state, palette) }
                var frameTime = System.nanoTime()
                fun frame(stepMillis: Long = 16L) {
                    frameTime += stepMillis * 1_000_000L
                    surface.canvas.clear(0)
                    scene.render(surface.canvas, frameTime)
                }

                frame()
                state.open(ComposeDemo.CONTROLS)
                frame()
                state.darkControls = false
                frame()
                state.open(ComposeDemo.INDICATOR)
                frame()
                frame()
                repeat(7) { frame(650) }
                state.open(ComposeDemo.POPUP)
                frame()
                frame()
                frame(250)
            } finally {
                scene.close()
            }
        }
    }
}
