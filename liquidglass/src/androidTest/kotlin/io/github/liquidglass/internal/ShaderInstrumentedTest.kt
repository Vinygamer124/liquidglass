package io.github.liquidglass.internal

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RuntimeShader
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import io.github.liquidglass.LiquidGlassStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer

@RunWith(AndroidJUnit4::class)
class ShaderInstrumentedTest {

    @SdkSuppress(minSdkVersion = 33)
    @Test
    fun agslCompiles() {
        assertNotNull(RuntimeShader(Shaders.agsl))
    }

    /** Runs the real pipeline, including the wide-blur path, on the device's GL driver. */
    @Test
    fun openGlPipelineRendersGlass() = withPbuffer(200, 100) {
        val backdrop = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val programs = GlPrograms()
        val pipeline = GlPipeline(programs)
        pipeline.upload(backdrop)
        for (density in floatArrayOf(1f, 6f)) {
            val style = LiquidGlassStyle.Regular.copy(tint = androidx.compose.ui.graphics.Color.Transparent)
            val uniforms = OpticsUniforms.from(style, 200f, 100f, density, 40f)
            assertTrue(pipeline.draw(uniforms, 0f, 0f))
            val centre = pixel(100, 50)
            assertEquals(255, centre[3])
            assertTrue("centre should stay red", centre[0] > 200 && centre[2] < 60)
            assertEquals("corner is outside the shape", 0, pixel(0, 0)[3])
        }
        assertEquals(GLES20.GL_NO_ERROR, GLES20.glGetError())
        pipeline.release()
        programs.release()
    }

    private fun pixel(x: Int, y: Int): IntArray {
        val buffer = ByteBuffer.allocateDirect(4)
        GLES20.glReadPixels(x, y, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        return IntArray(4) { buffer.get(it).toInt() and 0xFF }
    }

    private fun withPbuffer(width: Int, height: Int, block: () -> Unit) {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        assertTrue(EGL14.eglInitialize(display, version, 0, version, 1))
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val attributes = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE,
        )
        assertTrue(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0))
        val context = EGL14.eglCreateContext(
            display, configs[0], EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        val surface = EGL14.eglCreatePbufferSurface(
            display, configs[0],
            intArrayOf(EGL14.EGL_WIDTH, width, EGL14.EGL_HEIGHT, height, EGL14.EGL_NONE), 0,
        )
        assertTrue(EGL14.eglMakeCurrent(display, surface, surface, context))
        try {
            block()
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, context)
        }
    }
}
