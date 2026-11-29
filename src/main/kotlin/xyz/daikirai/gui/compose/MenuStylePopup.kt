package xyz.daikirai.gui.compose

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import xyz.daikirai.gui.onyx.Icons
import xyz.daikirai.gui.onyx.material.Theme
import xyz.daikirai.gui.onyx.menu.AndroidWallpaper
import xyz.daikirai.gui.onyx.menu.MenuStyle

internal data class MenuStylePalette(
    val dark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val group: Color,
    val text: Color,
    val label: Color,
    val outline: Color,
    val selected: Color,
    val onSelected: Color
) {
    companion object {
        fun read(android: Boolean): MenuStylePalette {
            val dark = Theme.dark()
            if (android) {
                return MenuStylePalette(
                    dark, Color(AndroidWallpaper.primary()), Color(AndroidWallpaper.onPrimary()),
                    if (dark) Color.Black else Color(AndroidWallpaper.card()),
                    Color(AndroidWallpaper.ink()), Color(AndroidWallpaper.onSurfaceVariant()),
                    Color(AndroidWallpaper.outline()), Color(AndroidWallpaper.secondaryContainer()),
                    Color(AndroidWallpaper.onSecondaryContainer())
                )
            }
            val scheme = Theme.scheme()
            return MenuStylePalette(
                dark, Color(scheme.primary), Color(scheme.onPrimary),
                if (dark) Color.Black else Color(scheme.surfaceContainerHigh),
                Color(scheme.onSurface), Color(scheme.onSurfaceVariant), Color(scheme.outline),
                Color(scheme.secondaryContainer), Color(scheme.onSecondaryContainer)
            )
        }
    }
}

/** An anchored Compose popup with the Expressive group and single-choice item treatment. */
@Composable
internal fun MenuStylePopup(
    palette: MenuStylePalette,
    selectedStyle: MenuStyle,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onAnchorPlaced: (Rect) -> Unit,
    onSelect: (MenuStyle) -> Unit
) {
    val colors = remember(palette) {
        if (palette.dark) darkColorScheme(primary = palette.accent, onPrimary = palette.onAccent)
        else lightColorScheme(primary = palette.accent, onPrimary = palette.onAccent)
    }
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = expanded
    val transition = updateTransition(visibility, label = "Menu style popup")
    val scale by transition.animateFloat(
        transitionSpec = { tween(if (targetState) 240 else 115, easing = LinearOutSlowInEasing) },
        label = "Menu scale"
    ) { if (it) 1f else 0.85f }
    val opacity by transition.animateFloat(
        transitionSpec = { tween(if (targetState) 135 else 90) },
        label = "Menu opacity"
    ) { if (it) 1f else 0f }
    val gap = with(LocalDensity.current) { 10.dp.roundToPx() }
    val positionProvider = remember(gap) { AboveEnd(gap) }

    ClientComposeTheme(colors) {
        Box(Modifier.fillMaxSize().padding(end = 14.dp, bottom = 14.dp)) {
            Box(Modifier.align(Alignment.BottomEnd)) {
                FloatingActionButton(
                    onClick = onToggle,
                    modifier = Modifier.size(56.dp)
                        .onGloballyPositioned { onAnchorPlaced(it.boundsInRoot()) }
                        .semantics { contentDescription = "Menu style" },
                    shape = CircleShape,
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                    elevation = FloatingActionButtonDefaults.elevation(3.dp, 3.dp, 5.dp, 5.dp)
                ) {
                    Text(
                        Icons.PALETTE,
                        modifier = Modifier.clearAndSetSemantics {},
                        fontFamily = materialIcons,
                        fontSize = 25.sp,
                        lineHeight = 25.sp
                    )
                }
                if (visibility.currentState || visibility.targetState) {
                    Popup(
                        popupPositionProvider = positionProvider,
                        onDismissRequest = onDismiss,
                        properties = PopupProperties(focusable = expanded, dismissOnClickOutside = expanded)
                    ) {
                        MenuStyleGroup(
                            modifier = Modifier.graphicsLayer {
                                alpha = opacity
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(1f, 1f)
                            },
                            palette = palette,
                            current = selectedStyle,
                            onSelect = onSelect
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuStyleGroup(
    modifier: Modifier,
    palette: MenuStylePalette,
    current: MenuStyle,
    onSelect: (MenuStyle) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val selectedFocus = remember { FocusRequester() }
    val styles = remember { MenuStyle.values() }
    LaunchedEffect(current) { selectedFocus.requestFocus() }

    Surface(
        modifier = modifier.width(248.dp).onPreviewKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (it.key) {
                Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Previous)
                Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Next)
                else -> false
            }
        },
        shape = RoundedCornerShape(24.dp),
        color = palette.group,
        contentColor = palette.text,
        border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.22f)),
        shadowElevation = 8.dp
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(Modifier.height(36.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                Text("Menu style", style = MaterialTheme.typography.labelLarge, color = palette.label)
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                styles.forEachIndexed { index, style ->
                    val selected = style == current
                    val shape = when {
                        selected -> CircleShape
                        index == 0 -> RoundedCornerShape(14.dp, 14.dp, 4.dp, 4.dp)
                        index == styles.lastIndex -> RoundedCornerShape(4.dp, 4.dp, 14.dp, 14.dp)
                        else -> RoundedCornerShape(4.dp)
                    }
                    val interaction = remember { MutableInteractionSource() }
                    val focused by interaction.collectIsFocusedAsState()
                    val hovered by interaction.collectIsHoveredAsState()
                    val text = if (selected) palette.onSelected else palette.text
                    val base = when {
                        selected -> palette.selected
                        palette.dark -> palette.group
                        else -> lerp(palette.group, palette.text, 0.04f)
                    }
                    Row(
                        Modifier.fillMaxWidth().height(48.dp)
                            .then(if (selected) Modifier.focusRequester(selectedFocus) else Modifier)
                            .clip(shape)
                            .background(if (hovered || focused) lerp(base, text, 0.09f) else base)
                            .selectable(
                                selected = selected,
                                onClick = { onSelect(style) },
                                role = Role.RadioButton,
                                interactionSource = interaction,
                                indication = LocalIndication.current
                            )
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(style.label(), Modifier.weight(1f), color = text, style = MaterialTheme.typography.bodyLarge)
                        if (selected) CheckMark(text)
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckMark(color: Color) {
    val path = remember { Path() }
    Canvas(Modifier.size(20.dp)) {
        path.rewind()
        path.moveTo(size.width * 0.22f, size.height * 0.51f)
        path.lineTo(size.width * 0.43f, size.height * 0.72f)
        path.lineTo(size.width * 0.79f, size.height * 0.33f)
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private class AboveEnd(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val start = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right - popupContentSize.width else anchorBounds.left
        return IntOffset(
            start.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            (anchorBounds.top - gap - popupContentSize.height).coerceAtLeast(0)
        )
    }
}
