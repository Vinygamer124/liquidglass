package io.github.liquidglass.internal

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import io.github.liquidglass.LiquidGlassState
import io.github.liquidglass.LiquidGlassStyle

/**
 * Android 13+: Haze supplies the blurred backdrop at full resolution and an AGSL RuntimeShader on
 * the enclosing layer turns it into glass, entirely on the render thread.
 */
@RequiresApi(33)
@Composable
internal fun HazeGlassLayer(
    state: LiquidGlassState,
    style: LiquidGlassStyle,
    cornerRadius: Dp,
    touch: () -> Triple<Float, Float, Float>,
    modifier: Modifier,
) {
    val shader = remember { RuntimeShader(Shaders.agsl) }
    val blurStyle = remember(style.blurRadius) {
        val radius = max(style.blurRadius, 0.5.dp)
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(radius)
            noiseFactor(0f)
            colorEffects(emptyList())
            backgroundColor(Color.Transparent)
        }
    }

    Box(
        modifier
            .graphicsLayer {
                if (size.width < 1f || size.height < 1f) return@graphicsLayer
                val (x, y, strength) = touch()
                val uniforms = OpticsUniforms.from(
                    style, size.width, size.height, density, cornerRadius.toPx(), x, y, strength,
                )
                uniforms.forEach { name, values -> shader.setFloatUniform(name, values) }
                shader.setFloatUniform("uSize_", size.width, size.height)
                renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
                    .asComposeRenderEffect()
            }
            .hazeBlur(
                input = HazeInput.Sources(state.hazeState),
                style = blurStyle,
                performanceMode = HazePerformanceMode.Quality,
                expandLayerBounds = false,
            ),
    )
}
