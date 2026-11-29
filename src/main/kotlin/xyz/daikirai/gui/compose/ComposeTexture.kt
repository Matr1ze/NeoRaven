package xyz.daikirai.gui.compose

import androidx.compose.ui.geometry.Offset
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.lwjgl.BufferUtils
import org.lwjgl.MemoryUtil
import org.lwjgl.opengl.GL11.*
import org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE
import org.lwjgl.opengl.GL13.GL_TEXTURE0
import org.lwjgl.opengl.GL13.glActiveTexture

/** Skia draws into the same direct buffer that LWJGL uploads to the game. */
internal class ComposeTexture(private val width: Int, private val height: Int) : AutoCloseable {
    private val pixels = BufferUtils.createByteBuffer(width * height * 4)
    private val surface = Surface.makeRasterDirect(
        ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL),
        MemoryUtil.getAddress(pixels), width * 4
    )
    private var texture = 0

    fun matches(width: Int, height: Int) = width == this.width && height == this.height

    fun draw(origin: Offset, scaleX: Float, scaleY: Float, dirty: Boolean, render: (Canvas) -> Unit) {
        val upload = dirty || texture == 0
        if (upload) {
            surface.canvas.clear(0)
            render(surface.canvas)
        }

        // Use raw GL inside the saved state so Minecraft's GlStateManager cache stays in sync.
        glPushAttrib(GL_ENABLE_BIT or GL_TEXTURE_BIT or GL_CURRENT_BIT or GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        try {
            glActiveTexture(GL_TEXTURE0)
            glEnable(GL_TEXTURE_2D)
            glEnable(GL_BLEND)
            glDisable(GL_ALPHA_TEST)
            glDisable(GL_DEPTH_TEST)
            glDepthMask(false)
            glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
            if (texture == 0) {
                texture = glGenTextures()
                glBindTexture(GL_TEXTURE_2D, texture)
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, pixels)
            } else {
                glBindTexture(GL_TEXTURE_2D, texture)
                if (upload) glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, pixels)
            }
            glColor4f(1f, 1f, 1f, 1f)
            val left = origin.x * scaleX
            val top = origin.y * scaleY
            val right = (origin.x + width) * scaleX
            val bottom = (origin.y + height) * scaleY
            glBegin(GL_QUADS)
            glTexCoord2f(0f, 0f)
            glVertex2f(left, top)
            glTexCoord2f(0f, 1f)
            glVertex2f(left, bottom)
            glTexCoord2f(1f, 1f)
            glVertex2f(right, bottom)
            glTexCoord2f(1f, 0f)
            glVertex2f(right, top)
            glEnd()
        } finally {
            glPopAttrib()
        }
    }

    override fun close() {
        surface.close()
        if (texture != 0) glDeleteTextures(texture)
    }
}
