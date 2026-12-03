@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vishalnursery.cashmemo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.NurseryColors

data class StatPillItem(
    val label: String,
    val value: String,
    val accentColor: Color,
    val backgroundColor: Color,
    val icon: ImageVector? = null
)

@Composable
fun CompactTabHeader(
    tabs: List<String>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val safeSelected = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))

    if (isLargeScale) {
        ScrollableTabRow(
            selectedTabIndex = safeSelected,
            containerColor = NurseryColors.PaperSurface,
            contentColor = NurseryColors.Maroon,
            edgePadding = 8.dp,
            indicator = { tabPositions ->
                if (safeSelected in tabPositions.indices) {
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[safeSelected]),
                        color = NurseryColors.Maroon
                    )
                }
            },
            modifier = modifier.fillMaxWidth()
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = safeSelected == idx,
                    onClick = { onSelectTab(idx) },
                    modifier = Modifier.heightIn(min = CompactTokens.TabBarMinHeight),
                    text = {
                        Text(
                            text = title,
                            fontSize = CompactTokens.TabTextSize,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    } else {
        TabRow(
            selectedTabIndex = safeSelected,
            containerColor = NurseryColors.PaperSurface,
            contentColor = NurseryColors.Maroon,
            indicator = { tabPositions ->
                if (safeSelected in tabPositions.indices) {
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[safeSelected]),
                        color = NurseryColors.Maroon
                    )
                }
            },
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = CompactTokens.TabBarMinHeight)
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = safeSelected == idx,
                    onClick = { onSelectTab(idx) },
                    modifier = Modifier.heightIn(min = CompactTokens.TabBarMinHeight),
                    text = {
                        Text(
                            text = title,
                            fontSize = CompactTokens.TabTextSize,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val clearBtnSize = if (isLargeScale) CompactTokens.ScaledIconButtonSize else 30.dp

    Surface(
        shape = RoundedCornerShape(CompactTokens.SearchCornerRadius),
        color = NurseryColors.CreamBackground,
        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = CompactTokens.SearchMinHeight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = CompactTokens.SearchInnerHorizontalPadding,
                    vertical = CompactTokens.SearchInnerVerticalPadding
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = NurseryColors.MutedInk,
                modifier = Modifier.size(CompactTokens.SearchIconSize)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = NurseryColors.MutedInk,
                        maxLines = if (isLargeScale) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = NurseryColors.InkDark),
                    cursorBrush = SolidColor(NurseryColors.Maroon),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(clearBtnSize)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear Search",
                        modifier = Modifier.size(CompactTokens.SearchClearIconSize),
                        tint = NurseryColors.MutedInk
                    )
                }
            }
            trailingAction?.invoke()
        }
    }
}

@Composable
fun CompactCard(
    modifier: Modifier = Modifier,
    containerColor: Color = NurseryColors.PaperSurface,
    borderColor: Color = NurseryColors.OutlineSoft,
    startAccentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = CompactTokens.CardHorizontalPadding,
        vertical = CompactTokens.CardVerticalPadding
    ),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(CompactTokens.CardCornerRadius)
    Surface(
        shape = cardShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (startAccentColor != null) {
                        Modifier.drawBehind {
                            drawRect(
                                color = startAccentColor,
                                topLeft = Offset.Zero,
                                size = Size(3.dp.toPx(), size.height)
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(CompactTokens.CardContentSpacing),
            content = content
        )
    }
}

@Composable
fun StatPill(
    label: String,
    value: String,
    accentColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    KpiSummaryPill(
        label = label,
        value = value,
        accentColor = accentColor,
        backgroundColor = backgroundColor,
        modifier = modifier,
        icon = icon
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScaleSafeKpiRow(
    items: List<StatPillItem>,
    modifier: Modifier = Modifier
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    if (!isLargeScale) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CompactTokens.KpiGap)
        ) {
            items.forEach { item ->
                StatPill(
                    label = item.label,
                    value = item.value,
                    accentColor = item.accentColor,
                    backgroundColor = item.backgroundColor,
                    icon = item.icon,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        FlowRow(
            modifier = modifier.fillMaxWidth(),
            maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(CompactTokens.KpiGap),
            verticalArrangement = Arrangement.spacedBy(CompactTokens.KpiGap)
        ) {
            items.forEach { item ->
                StatPill(
                    label = item.label,
                    value = item.value,
                    accentColor = item.accentColor,
                    backgroundColor = item.backgroundColor,
                    icon = item.icon,
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .defaultMinSize(minWidth = 128.dp)
                )
            }
        }
    }
}

@Composable
fun CompactChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = NurseryColors.MaroonLight,
    selectedLabelColor: Color = NurseryColors.Maroon
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = if (isLargeScale) 2 else 1,
                softWrap = isLargeScale,
                overflow = TextOverflow.Ellipsis
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = selectedContainerColor,
            selectedLabelColor = selectedLabelColor
        ),
        modifier = modifier.heightIn(min = CompactTokens.ChipMinHeight)
    )
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NurseryColors.Maroon
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = color,
        modifier = modifier
    )
}

/**
 * Renders leading info and trailing action/amount side by side on normal text scales,
 * stacking cleanly into a Column at large scales so amounts and actions never clip or overlap.
 */
@Composable
fun ScaleSafeSplitRow(
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    leading: @Composable RowScope.() -> Unit,
    trailing: @Composable () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    if (!isLargeScale) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = verticalAlignment
        ) {
            leading()
            trailing()
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), content = leading)
            Box(modifier = Modifier.fillMaxWidth()) {
                trailing()
            }
        }
    }
}

@Composable
fun CompactStickyHeaderContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = NurseryColors.PaperSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
            HorizontalDivider(color = NurseryColors.OutlineSoft)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewCompactShowcase() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactStickyHeaderContainer {
            CompactTabHeader(
                tabs = listOf("Customers (48)", "Plant Rates (182)"),
                selectedIndex = 0,
                onSelectTab = {}
            )
            CompactSearchBar(
                query = "",
                onQueryChange = {},
                placeholder = "Search customer or village...",
                modifier = Modifier.padding(
                    horizontal = CompactTokens.SearchOuterHorizontalPadding,
                    vertical = CompactTokens.SearchOuterVerticalPadding
                )
            )
        }
        Column(
            modifier = Modifier.padding(
                horizontal = CompactTokens.ListHorizontalPadding,
                vertical = CompactTokens.ListVerticalPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CompactTokens.ListItemSpacing)
        ) {
            ScaleSafeKpiRow(
                items = listOf(
                    StatPillItem("Total", "₹1,42,800", NurseryColors.Maroon, NurseryColors.MaroonLight),
                    StatPillItem("Collected", "₹1,18,000", NurseryColors.BotanicalGreen, NurseryColors.BotanicalGreenLight),
                    StatPillItem("Due", "₹24,800", NurseryColors.DueRed, NurseryColors.DueRedContainer)
                )
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompactChip(label = "All", selected = true, onClick = {})
                CompactChip(label = "Due Only", selected = false, onClick = {})
                CompactChip(label = "Wholesale", selected = false, onClick = {})
            }
            CompactCard {
                ScaleSafeSplitRow(
                    leading = {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionLabel(text = "CUSTOMER LEDGER")
                            Text(
                                text = "Ramesh Patel (ग्राहक)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    trailing = {
                        Text(
                            text = "₹12,450",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = NurseryColors.DueRed
                        )
                    }
                )
            }
        }
    }
}

@Preview(name = "Compact 360dp - 1.0x", showBackground = true, widthDp = 360)
@Composable
private fun PreviewCompactScale10() {
    CashmemoTheme(
        appearance = AppearanceSettings(scaleOverride = 1.0f)
    ) { PreviewCompactShowcase() }
}

@Preview(name = "Compact 360dp - 1.5x", showBackground = true, widthDp = 360)
@Composable
private fun PreviewCompactScale15() {
    CashmemoTheme(
        appearance = AppearanceSettings(scaleOverride = 1.5f)
    ) { PreviewCompactShowcase() }
}

@Preview(name = "Compact 320dp - 2.0x", showBackground = true, widthDp = 320)
@Composable
private fun PreviewCompactScale20Narrow() {
    CashmemoTheme(
        appearance = AppearanceSettings(scaleOverride = 2.0f)
    ) { PreviewCompactShowcase() }
}
