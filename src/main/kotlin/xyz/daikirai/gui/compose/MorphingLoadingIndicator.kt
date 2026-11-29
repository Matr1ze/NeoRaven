package xyz.daikirai.gui.compose

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.google.gson.Gson

/** Shared by the startup transition, the preview, and the offscreen warmup. */
@Composable
internal fun MorphingLoadingIndicator(
    modifier: Modifier,
    elapsedNanos: () -> Long,
    opacity: () -> Float = { 1f }
) {
    val artwork = indicatorArtwork
    val path = remember { Path() }
    val morphAnimation = remember {
        TargetBasedAnimation(
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 200f, visibilityThreshold = 0.1f),
            typeConverter = Float.VectorConverter,
            initialValue = 0f,
            targetValue = 1f
        )
    }
    Canvas(modifier) {
        val alpha = opacity()
        if (alpha <= 0f) return@Canvas

        val time = elapsedNanos()
        val step = (time / MORPH_NANOS % artwork.morphs.size).toInt()
        val progress = morphAnimation.getValueFromNanos(time % MORPH_NANOS)
        val pathScale = size.minDimension * artwork.scale * (38f / 48f)
        artwork.morphs[step].writePath(path, progress, pathScale)
        val offset = center - path.getBounds().center
        val turn = (time / MORPH_NANOS % 4).toInt()
        val rotation = (turn + 1 + progress) * 90f + (time % ROTATION_NANOS) * (360f / ROTATION_NANOS)
        rotate(rotation % 360f) {
            translate(offset.x, offset.y) {
                drawPath(path, Color(0xFFD0BCFF), alpha = alpha)
            }
        }
    }
}

private const val MORPH_NANOS = 650_000_000L
private const val ROTATION_NANOS = 4_666_000_000L
private class IndicatorArtwork(val scale: Float, val morphs: List<IndicatorMorph>)

private class IndicatorMorph(private val start: FloatArray, private val end: FloatArray) {
    fun writePath(path: Path, progress: Float, scale: Float) {
        fun coordinate(index: Int) = (start[index] + (end[index] - start[index]) * progress) * scale

        path.rewind()
        path.moveTo(coordinate(0), coordinate(1))
        for (i in 2 until start.size step 6) {
            path.cubicTo(
                coordinate(i), coordinate(i + 1), coordinate(i + 2),
                coordinate(i + 3), coordinate(i + 4), coordinate(i + 5)
            )
        }
        path.close()
    }
}

private val indicatorArtwork by lazy {
    // AndroidX Graphics Shapes supplies the matched cubic segments ahead of time.
    // The desktop library used to generate them targets Java 11.
    val stream = checkNotNull(IndicatorArtwork::class.java.getResourceAsStream(
        "/assets/clickgui/compose/loading-indicator-morphs.json"
    ))
    stream.bufferedReader(Charsets.UTF_8).use {
        Gson().fromJson(it, IndicatorArtwork::class.java)
    }
}
