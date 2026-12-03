package com.vishalnursery.cashmemo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import com.vishalnursery.cashmemo.ui.theme.rememberAnimationsEnabled

/**
 * Shared compact chevron toggle button used for collapsible header/filter panels
 * in Ledger and History screens.
 *
 * Matches [CompactSearchBar]'s height, corner radius, fill, and border while
 * maintaining a >= 48dp touch area and growing proportionally at large font scales.
 */
@Composable
fun PanelToggleButton(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasActiveFilter: Boolean = false,
    targetHeight: Dp? = null,
    expandContentDescription: String = "Show Filters",
    collapseContentDescription: String = "Hide Filters"
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val fontScale = LocalAppFontScale.current
    val density = LocalDensity.current
    val effectiveScale = maxOf(fontScale, density.fontScale).coerceAtLeast(1f)
    val pillMinHeight = (CompactTokens.SearchMinHeight.value * effectiveScale.coerceAtMost(1.35f)).dp

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 200 else 0),
        label = "panelToggleChevron"
    )

    val actionLabel = if (expanded) collapseContentDescription else expandContentDescription
    val stateLabel = if (expanded) "Expanded" else "Collapsed"
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(CompactTokens.SearchCornerRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                contentDescription = actionLabel
                stateDescription = stateLabel
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .defaultMinSize(
                    minWidth = pillMinHeight,
                    minHeight = pillMinHeight
                )
                .then(if (targetHeight != null) Modifier.height(targetHeight) else Modifier),
            shape = RoundedCornerShape(CompactTokens.SearchCornerRadius),
            color = NurseryColors.CreamBackground,
            border = BorderStroke(1.dp, NurseryColors.OutlineSoft)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = NurseryColors.InkDark,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
                if (hasActiveFilter && !expanded) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 1.dp, end = 0.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(NurseryColors.Maroon)
                    )
                }
            }
        }
    }
}

/**
 * Shared animated reveal container for collapsible Ledger and History panels.
 */
@Composable
fun CollapsibleHeaderPanel(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val enterTransition = if (animationsEnabled) {
        expandVertically(
            animationSpec = tween(durationMillis = 220),
            expandFrom = Alignment.Top
        ) + fadeIn(animationSpec = tween(durationMillis = 220))
    } else {
        EnterTransition.None
    }
    val exitTransition = if (animationsEnabled) {
        shrinkVertically(
            animationSpec = tween(durationMillis = 200),
            shrinkTowards = Alignment.Top
        ) + fadeOut(animationSpec = tween(durationMillis = 200))
    } else {
        ExitTransition.None
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enterTransition,
        exit = exitTransition,
        content = content
    )
}

@Composable
private fun PanelTogglePreviewRow() {
    Row(
        modifier = Modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PanelToggleButton(expanded = false, hasActiveFilter = false, onClick = {})
        PanelToggleButton(expanded = false, hasActiveFilter = true, onClick = {})
        PanelToggleButton(expanded = true, hasActiveFilter = true, onClick = {})
    }
}

@Preview(name = "Panel Toggle 320dp 1.0x", showBackground = true, widthDp = 320)
@Composable
private fun PreviewPanelToggle10() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
        PanelTogglePreviewRow()
    }
}

@Preview(name = "Panel Toggle 320dp 1.5x", showBackground = true, widthDp = 320)
@Composable
private fun PreviewPanelToggle15() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.5f)) {
        PanelTogglePreviewRow()
    }
}

@Preview(name = "Panel Toggle 320dp 2.0x", showBackground = true, widthDp = 320)
@Composable
private fun PreviewPanelToggle20() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 2.0f)) {
        PanelTogglePreviewRow()
    }
}
