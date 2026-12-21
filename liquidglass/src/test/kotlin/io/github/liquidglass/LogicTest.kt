package io.github.liquidglass

import io.github.liquidglass.internal.CaptureRegion
import io.github.liquidglass.internal.OpticsUniforms
import io.github.liquidglass.internal.Shaders
import io.github.liquidglass.internal.blurReduction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test
    fun autoPicksHazeFromAndroid13() {
        assertEquals(LiquidGlassEngine.OpenGl, resolveEngine(LiquidGlassEngine.Auto, 32))
        assertEquals(LiquidGlassEngine.Haze, resolveEngine(LiquidGlassEngine.Auto, 33))
        assertEquals(LiquidGlassEngine.OpenGl, resolveEngine(LiquidGlassEngine.Haze, 31))
        assertEquals(LiquidGlassEngine.OpenGl, resolveEngine(LiquidGlassEngine.OpenGl, 36))
        assertEquals(LiquidGlassEngine.Tint, resolveEngine(LiquidGlassEngine.Tint, 36))
    }

    @Test
    fun blurStaysAtFullResolutionForModerateRadii() {
        assertEquals(1, blurReduction(0f))
        assertEquals(1, blurReduction(16f))
        assertEquals(2, blurReduction(17f))
        assertEquals(4, blurReduction(50f))
        assertEquals(4, blurReduction(500f))
    }

    @Test
    fun captureRegionIsPaddedAndClampedToTheSource() {
        val inner = CaptureRegion.of(100f, 100f, 200, 80, 1080, 2000, 10f)!!
        assertEquals(70, inner.left)
        assertEquals(260, inner.width)
        assertEquals(30f, inner.originX, 0f)
        val corner = CaptureRegion.of(0f, 0f, 200, 80, 1080, 2000, 10f)!!
        assertEquals(0, corner.left)
        assertEquals(0f, corner.originX, 0f)
        assertNull(CaptureRegion.of(2000f, 0f, 200, 80, 1080, 2000, 10f))
    }

    @Test
    fun opticsAreClampedToSmallSurfaces() {
        val uniforms = OpticsUniforms.from(LiquidGlassStyle.Regular, 100f, 40f, 3f, 3000f)
        assertEquals(20f, uniforms.radius, 0f)
        assertTrue(uniforms.bezel <= 20f)
        assertTrue(uniforms.thickness <= 30f)
    }

    @Test
    fun zeroBlurProducesZeroSigma() {
        assertEquals(0f, OpticsUniforms.sigmaFor(0f), 0f)
    }

    @Test
    fun bothShaderDialectsShareTheSameOptics() {
        assertTrue(Shaders.agsl.contains(Shaders.OPTICS))
        assertTrue(Shaders.glsl.contains(Shaders.OPTICS))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidRefractiveIndexIsRejected() {
        LiquidGlassStyle(refractiveIndex = 0.5f)
    }
}
