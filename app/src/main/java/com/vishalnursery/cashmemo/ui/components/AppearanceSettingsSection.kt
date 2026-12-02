@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vishalnursery.cashmemo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.model.AppearanceFonts
import com.vishalnursery.cashmemo.domain.model.AppearanceScaleMath
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.FontDescriptor
import com.vishalnursery.cashmemo.ui.theme.FontRegistry
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import kotlin.math.roundToInt

@Composable
fun AppearanceSettingsSection(
    appearance: AppearanceSettings,
    activeDescriptor: FontDescriptor?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onChangeCustomScale: (Float) -> Unit,
    onOpenFontPicker: () -> Unit,
    onResetToDefault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val systemScale = LocalDensity.current.fontScale
    val activePercent = appearance.effectiveScalePercent(systemScale)
    val summaryFontName = appearance.resolvedFontName()

    SettingsSection(
        title = stringResource(R.string.appearance_title),
        summary = "$activePercent% • $summaryFontName",
        icon = Icons.Default.FormatSize,
        expanded = expanded,
        onToggle = onToggleExpanded,
        modifier = modifier
    ) {
        // Device-local notice
        Surface(
            color = NurseryColors.BotanicalGreenLight,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, NurseryColors.BotanicalGreen.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = NurseryColors.BotanicalGreen,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.appearance_device_local_note),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NurseryColors.BotanicalGreen
                )
            }
        }

        // Custom slider (80% - 200%, 5% steps) + - / + buttons
        val sliderScale = appearance.initialSliderScale(systemScale)
        val sliderPercent = (sliderScale * 100f).roundToInt()

        Surface(
            color = NurseryColors.CreamBackground,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ScaleSafeSplitRow(
                    leading = {
                        Text(
                            text = stringResource(R.string.appearance_custom_size_label, sliderPercent),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = NurseryColors.InkDark
                        )
                    },
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedIconButton(
                                onClick = {
                                    onChangeCustomScale(AppearanceScaleMath.stepCustomScale(sliderScale, -1))
                                },
                                enabled = sliderScale > AppearanceScaleMath.MIN_SCALE + 0.001f,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.appearance_decrease_size_desc),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            OutlinedIconButton(
                                onClick = {
                                    onChangeCustomScale(AppearanceScaleMath.stepCustomScale(sliderScale, +1))
                                },
                                enabled = sliderScale < AppearanceScaleMath.MAX_SCALE - 0.001f,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.appearance_increase_size_desc),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                )

                Slider(
                    value = sliderScale,
                    onValueChange = { raw ->
                        onChangeCustomScale(AppearanceScaleMath.snapCustomScale(raw))
                    },
                    valueRange = AppearanceScaleMath.MIN_SCALE..AppearanceScaleMath.MAX_SCALE,
                    steps = 23,
                    colors = SliderDefaults.colors(
                        thumbColor = NurseryColors.Maroon,
                        activeTrackColor = NurseryColors.Maroon,
                        inactiveTrackColor = NurseryColors.OutlineSoft
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        HorizontalDivider(color = NurseryColors.OutlineSoft)

        // Single "Font" row opening the full-screen font picker dialog
        val currentFontFamily = FontRegistry.previewFontFamily(appearance.fontId, activeDescriptor)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = NurseryColors.CreamBackground,
            border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onOpenFontPicker)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.appearance_font_label),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = NurseryColors.InkDark
                )
                Spacer(Modifier.width(12.dp))
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = summaryFontName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = currentFontFamily,
                        color = NurseryColors.Maroon,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = NurseryColors.MutedInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Reset To Default button
        val isModifiedFromDefault = appearance.scaleOverride != null ||
            appearance.fontId != AppearanceFonts.SYSTEM_DEFAULT_ID
        OutlinedButton(
            onClick = onResetToDefault,
            enabled = isModifiedFromDefault,
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CompactTokens.PrimaryPillButtonMinHeight)
        ) {
            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.appearance_reset_default),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PreviewAppearanceContent(
    appearance: AppearanceSettings = AppearanceSettings(
        scaleOverride = 1.15f,
        fontId = AppearanceFonts.POPPINS_ID,
        fontDisplayName = "Poppins"
    )
) {
    Column(modifier = Modifier.padding(10.dp)) {
        AppearanceSettingsSection(
            appearance = appearance,
            activeDescriptor = null,
            expanded = true,
            onToggleExpanded = {},
            onChangeCustomScale = {},
            onOpenFontPicker = {},
            onResetToDefault = {}
        )
    }
}

@Preview(name = "Appearance 1.0x @ 320dp", showBackground = true, widthDp = 320, fontScale = 1.0f)
@Preview(name = "Appearance 1.5x @ 320dp", showBackground = true, widthDp = 320, fontScale = 1.5f)
@Preview(name = "Appearance 2.0x @ 320dp", showBackground = true, widthDp = 320, fontScale = 2.0f)
@Composable
private fun PreviewAppearanceSectionMatrix() {
    CashmemoTheme {
        PreviewAppearanceContent()
    }
}
