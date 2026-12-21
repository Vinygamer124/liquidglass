package consumer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.liquidglass.LiquidGlass
import io.github.liquidglass.liquidGlassSource
import io.github.liquidglass.rememberLiquidGlassState

/** Uses only the published public API, exactly as the README describes. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val glass = rememberLiquidGlassState()
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .liquidGlassSource(glass)
                        .background(Brush.linearGradient(listOf(Color.Magenta, Color.Cyan))),
                )
                LiquidGlass(glass, Modifier.size(240.dp, 120.dp)) { BasicText("Integrated") }
            }
        }
    }
}
