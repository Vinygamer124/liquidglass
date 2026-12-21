package io.github.liquidglass.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.liquidglass.LiquidGlass
import io.github.liquidglass.LiquidGlassDefaults
import io.github.liquidglass.LiquidGlassState
import io.github.liquidglass.LiquidGlassStyle

/** A capsule button made of glass. */
@Composable
public fun LiquidGlassButton(
    state: LiquidGlassState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LiquidGlassStyle = LiquidGlassStyle.Regular,
    content: @Composable RowScope.() -> Unit,
) {
    LiquidGlass(
        state = state,
        modifier = modifier.defaultMinSize(minWidth = 64.dp, minHeight = 48.dp),
        style = style,
        cornerRadius = LiquidGlassDefaults.Capsule,
        interactive = true,
        onClick = onClick,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** A glass-tracked switch. */
@Composable
public fun LiquidGlassSwitch(
    state: LiquidGlassState,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedColor: Color = Color(0xFF30D158),
) {
    val position by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "switch",
    )
    LiquidGlass(
        state = state,
        modifier = modifier
            .size(width = 64.dp, height = 32.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        style = if (checked) LiquidGlassStyle.tinted(checkedColor).copy(tint = checkedColor.copy(alpha = 0.9f))
        else LiquidGlassStyle.Clear.copy(tint = Color.Gray.copy(alpha = 0.45f)),
        cornerRadius = LiquidGlassDefaults.Capsule,
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(2.dp)
                .offset(x = 22.dp * position)
                .size(width = 38.dp, height = 28.dp)
                .shadow(3.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** A continuous slider with a glass track. */
@Composable
public fun LiquidGlassSlider(
    state: LiquidGlassState,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    activeColor: Color = Color(0xFF0A84FF),
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val span = valueRange.endInclusive - valueRange.start
    require(span > 0f) { "valueRange must not be empty" }
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    val range by rememberUpdatedState(valueRange)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var dragging by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (dragging) 1f else 0f, label = "thumb")

    fun valueAt(x: Float, width: Float, inset: Float): Float {
        val raw = ((x - inset) / (width - inset * 2).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val directed = if (rtl) 1f - raw else raw
        return range.start + directed * (range.endInclusive - range.start)
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                if (!enabled) disabled()
                setProgress {
                    if (!enabled) return@setProgress false
                    change(it.coerceIn(range.start, range.endInclusive))
                    finished?.invoke()
                    true
                }
            }
            .pointerInput(enabled, rtl) {
                if (!enabled) return@pointerInput
                detectTapGestures {
                    change(valueAt(it.x, size.width.toFloat(), 18.dp.toPx()))
                    finished?.invoke()
                }
            }
            .pointerInput(enabled, rtl) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        finished?.invoke()
                    },
                    onDragCancel = { dragging = false },
                ) { pointer, _ ->
                    pointer.consume()
                    change(valueAt(pointer.position.x, size.width.toFloat(), 18.dp.toPx()))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb: Dp = 36.dp
        val travel = (maxWidth - thumb).coerceAtLeast(0.dp)
        LiquidGlass(
            state = state,
            modifier = Modifier.fillMaxWidth().height(10.dp),
            style = LiquidGlassStyle.Clear.copy(shadowRadius = 0.dp, tint = Color.Gray.copy(alpha = 0.4f)),
            cornerRadius = LiquidGlassDefaults.Capsule,
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.width(thumb / 2 + travel * fraction).height(10.dp).background(activeColor, CircleShape))
        }
        Box(
            Modifier
                .offset(x = travel * fraction)
                .size(width = thumb, height = 24.dp + 4.dp * grow)
                .shadow(4.dp, CircleShape)
                .background(Color.White.copy(alpha = 1f - 0.35f * grow), CircleShape),
        )
    }
}

/** One destination of a [LiquidGlassNavigationBar]. */
@Immutable
public data class LiquidGlassNavigationItem(
    val label: String,
    val icon: @Composable (tint: Color) -> Unit,
)

/** A floating tab bar with a highlight that slides between destinations. */
@Composable
public fun LiquidGlassNavigationBar(
    state: LiquidGlassState,
    items: List<LiquidGlassNavigationItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: LiquidGlassStyle = LiquidGlassStyle.Regular,
    selectedColor: Color = Color(0xFF64D2FF),
) {
    require(items.isNotEmpty()) { "items must not be empty" }
    val selected by animateFloatAsState(
        targetValue = selectedIndex.coerceIn(0, items.lastIndex).toFloat(),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 380f),
        label = "tab",
    )
    LiquidGlass(
        state = state,
        modifier = modifier.fillMaxWidth().height(68.dp),
        style = style,
        cornerRadius = LiquidGlassDefaults.Capsule,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight().padding(5.dp)) {
            val itemWidth = maxWidth / items.size
            Box(
                Modifier
                    .offset(x = itemWidth * selected)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.18f), CircleShape),
            )
            Row(Modifier.fillMaxWidth().fillMaxHeight().selectableGroup()) {
                items.forEachIndexed { index, item ->
                    val tint = if (index == selectedIndex) selectedColor else style.contentColor
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = index == selectedIndex,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(index) },
                            ),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        item.icon(tint)
                        BasicText(item.label, style = TextStyle(color = tint, fontSize = 11.sp))
                    }
                }
            }
        }
    }
}
