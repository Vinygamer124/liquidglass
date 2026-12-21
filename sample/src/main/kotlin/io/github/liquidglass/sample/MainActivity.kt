package io.github.liquidglass.sample

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.liquidglass.LiquidGlass
import io.github.liquidglass.LiquidGlassDefaults
import io.github.liquidglass.LiquidGlassEngine
import io.github.liquidglass.LiquidGlassStyle
import io.github.liquidglass.components.LiquidGlassButton
import io.github.liquidglass.components.LiquidGlassNavigationBar
import io.github.liquidglass.components.LiquidGlassNavigationItem
import io.github.liquidglass.components.LiquidGlassSlider
import io.github.liquidglass.components.LiquidGlassSwitch
import io.github.liquidglass.liquidGlassSource
import io.github.liquidglass.rememberLiquidGlassState
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // adb extras: --es engine OpenGl|Haze|Tint, --ez autoplay true (used by the recording workflow).
        val engine = intent.getStringExtra("engine")
            ?.let { name -> LiquidGlassEngine.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } }
            ?: LiquidGlassEngine.Auto
        val autoplay = intent.getBooleanExtra("autoplay", false)
        setContent { Showcase(engine, autoplay) }
    }
}

private fun label(text: String, size: Int = 15, color: Color = Color.White): @Composable () -> Unit = {
    BasicText(text, style = TextStyle(color = color, fontSize = size.sp, fontWeight = FontWeight.SemiBold))
}

@Composable
private fun Showcase(initialEngine: LiquidGlassEngine, autoplay: Boolean) {
    var requested by remember { mutableStateOf(initialEngine) }
    val state = rememberLiquidGlassState(requested)
    val scroll = rememberScrollState()
    var enabled by remember { mutableStateOf(true) }
    var amount by remember { mutableFloatStateOf(0.6f) }
    var tab by remember { mutableIntStateOf(0) }
    var lens by remember { mutableStateOf(Offset(120f, 700f)) }

    if (autoplay) Autoplay(scroll) { lens = it }

    Box(Modifier.fillMaxSize()) {
        Wallpaper(scroll, Modifier.fillMaxSize().liquidGlassSource(state))

        Column(
            Modifier.statusBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LiquidGlass(state, Modifier.fillMaxWidth().height(96.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    label("Liquid Glass", 24)()
                    label("Android ${Build.VERSION.RELEASE} · engine ${state.engine}", 13)()
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (engine in listOf(LiquidGlassEngine.Auto, LiquidGlassEngine.OpenGl, LiquidGlassEngine.Tint)) {
                    LiquidGlassButton(
                        state = state,
                        onClick = { requested = engine },
                        style = if (engine == requested) LiquidGlassStyle.tinted(Color(0xFF0A84FF))
                        else LiquidGlassStyle.Regular,
                    ) { label(engine.name)() }
                }
            }
            LiquidGlass(state, Modifier.fillMaxWidth().height(124.dp), style = LiquidGlassStyle.Dark) {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { label("Glass switch")() }
                        LiquidGlassSwitch(state, enabled, { enabled = it })
                    }
                    LiquidGlassSlider(state, amount, { amount = it }, enabled = enabled)
                }
            }
        }

        LiquidGlass(
            state = state,
            modifier = Modifier
                .offset { IntOffset(lens.x.roundToInt(), lens.y.roundToInt()) }
                .size(150.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, delta ->
                        change.consume()
                        lens += delta
                    }
                },
            style = LiquidGlassStyle.Clear,
            cornerRadius = LiquidGlassDefaults.Capsule,
            interactive = true,
        ) { label("Drag me")() }

        LiquidGlassNavigationBar(
            state = state,
            items = listOf("Home", "Search", "Library", "Profile").mapIndexed { index, name ->
                LiquidGlassNavigationItem(name) { tint -> label(listOf("⌂", "⌕", "▤", "◉")[index], 20, tint)() }
            },
            selectedIndex = tab,
            onSelect = { tab = it },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
        )
    }
}

/** A deterministic, colourful scrolling backdrop that needs no image assets. */
@Composable
private fun Wallpaper(scroll: ScrollState, modifier: Modifier) {
    val colors = listOf(0xFFFF375F, 0xFFFF9F0A, 0xFFFFD60A, 0xFF30D158, 0xFF64D2FF, 0xFFBF5AF2).map { Color(it) }
    Box(modifier.verticalScroll(scroll)) {
        Canvas(Modifier.fillMaxWidth().height(1800.dp)) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF101436), Color(0xFF3A1C71), Color(0xFF0F5E6E))))
            val unit = size.width / 8f
            repeat(36) { i ->
                val x = (i * 3 % 8) * unit
                val y = i * unit * 0.9f
                if (i % 3 == 0) {
                    drawRect(colors[i % colors.size], Offset(0f, y), Size(size.width, unit * 0.16f))
                } else {
                    drawCircle(colors[i % colors.size], unit * (0.7f + i % 4 * 0.25f), Offset(x + unit / 2, y))
                }
            }
        }
    }
}

@Composable
private fun Autoplay(scroll: ScrollState, moveLens: (Offset) -> Unit) {
    LaunchedEffect(Unit) {
        while (true) {
            scroll.animateScrollTo(900, tween(3500, easing = LinearEasing))
            scroll.animateScrollTo(0, tween(3500, easing = LinearEasing))
        }
    }
    LaunchedEffect(Unit) {
        val start = androidx.compose.runtime.withFrameMillis { it }
        while (true) {
            val t = (androidx.compose.runtime.withFrameMillis { it } - start) / 1000f
            moveLens(Offset(300f + 260f * kotlin.math.sin(t * 0.9f), 900f + 320f * kotlin.math.cos(t * 0.7f)))
        }
    }
}
