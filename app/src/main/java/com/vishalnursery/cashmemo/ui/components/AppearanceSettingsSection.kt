@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vishalnursery.cashmemo.ui.components

import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.model.AppFontOption
import com.vishalnursery.cashmemo.domain.model.AppFontScalePreset
import com.vishalnursery.cashmemo.domain.model.AppearanceScaleMath
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.FontRegistry
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsSection(
    appearance: AppearanceSettings,
    customTypeface: Typeface?,
    businessSettings: BusinessSettings,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectScalePreset: (AppFontScalePreset) -> Unit,
    onChangeCustomScale: (Float) -> Unit,
    onSelectFontOption: (AppFontOption) -> Unit,
    onPickCustomFont: () -> Unit,
    onRemoveCustomFont: () -> Unit,
    onResetToDefault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val systemScale = LocalDensity.current.fontScale
    val activePercent = appearance.effectiveScalePercent(systemScale)
    val summaryScaleText = if (appearance.scalePreset == AppFontScalePreset.FOLLOW_PHONE) {
        "${AppFontScalePreset.FOLLOW_PHONE.label} ($activePercent%)"
    } else {
        "${appearance.scalePreset.label} ($activePercent%)"
    }
    val summaryFontText = if (appearance.fontOption == AppFontOption.CUSTOM && appearance.customFontFileName.isNotBlank()) {
        appearance.customFontFileName
    } else {
        appearance.fontOption.label
    }

    SettingsSection(
        title = stringResource(R.string.appearance_title),
        summary = "$summaryScaleText • $summaryFontText",
        icon = Icons.Default.FormatSize,
        expanded = expanded,
        onToggle = onToggleExpanded,
        modifier = modifier
    ) {
        // Device-local indicator pill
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

        // Live preview card driven by user's own BusinessSettings (or string fallbacks if blank)
        AppearanceLivePreviewCard(
            appearance = appearance,
            businessSettings = businessSettings
        )

        // Text Size Presets
        SectionLabel(text = stringResource(R.string.appearance_text_size_label))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap),
            verticalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap)
        ) {
            AppFontScalePreset.entries.forEach { preset ->
                val chipLabel = when {
                    preset.multiplier != null -> "${preset.label} ${(preset.multiplier * 100).roundToInt()}%"
                    preset == AppFontScalePreset.CUSTOM && appearance.scalePreset == AppFontScalePreset.CUSTOM ->
                        "${preset.label} $activePercent%"
                    else -> preset.label
                }
                CompactChip(
                    label = chipLabel,
                    selected = appearance.scalePreset == preset,
                    onClick = { onSelectScalePreset(preset) }
                )
            }
        }

        // Custom slider (80% - 200%, 5% steps) + - / + buttons
        val sliderScale = if (appearance.scalePreset == AppFontScalePreset.CUSTOM) {
            AppearanceScaleMath.clampScale(appearance.customScale)
        } else {
            AppearanceScaleMath.clampScale(appearance.effectiveFontScale(systemScale))
        }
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
                    steps = 23, // 80%..200% in 5% increments (24 intervals -> 23 inner steps)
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

        // Font Picker
        SectionLabel(text = stringResource(R.string.appearance_font_label))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppFontOption.entries.filter { it.isBuiltIn }.forEach { option ->
                val isSelected = appearance.fontOption == option
                val previewFamily = FontRegistry.previewFontFamily(option, customTypeface)
                FontChoiceRow(
                    title = option.label,
                    sampleLine = "${option.subtitle} • हिन्दी 1,250",
                    fontFamily = previewFamily,
                    selected = isSelected,
                    onClick = { onSelectFontOption(option) }
                )
            }

            // Custom Font Picker Row
            val hasCustom = appearance.customFontFileName.isNotBlank() && customTypeface != null
            val isCustomSelected = appearance.fontOption == AppFontOption.CUSTOM && hasCustom
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isCustomSelected) NurseryColors.MaroonLight else NurseryColors.CreamBackground,
                border = BorderStroke(
                    1.dp,
                    if (isCustomSelected) NurseryColors.Maroon else NurseryColors.OutlineSoft
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (hasCustom) {
                            onSelectFontOption(AppFontOption.CUSTOM)
                        } else {
                            onPickCustomFont()
                        }
                    }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.appearance_pick_custom_font),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isCustomSelected) NurseryColors.Maroon else NurseryColors.InkDark,
                                fontFamily = if (hasCustom) FontRegistry.previewFontFamily(AppFontOption.CUSTOM, customTypeface) else FontFamily.Default
                            )
                            Text(
                                text = if (hasCustom) {
                                    stringResource(R.string.appearance_custom_font_saved_label, appearance.customFontFileName)
                                } else {
                                    AppFontOption.CUSTOM.subtitle
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = NurseryColors.MutedInk,
                                fontFamily = if (hasCustom) FontRegistry.previewFontFamily(AppFontOption.CUSTOM, customTypeface) else FontFamily.Default
                            )
                        }
                        if (isCustomSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = NurseryColors.Maroon,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (hasCustom && !appearance.customFontHasDevanagari) {
                        Surface(
                            color = NurseryColors.WarningSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.appearance_custom_font_devanagari_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = NurseryColors.WarningHeader,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickCustomFont,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (hasCustom) {
                                    stringResource(R.string.appearance_replace_custom_font)
                                } else {
                                    stringResource(R.string.appearance_pick_custom_font)
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        if (hasCustom) {
                            TextButton(
                                onClick = onRemoveCustomFont,
                                modifier = Modifier.heightIn(min = 36.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = NurseryColors.DueRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.appearance_remove_custom_font),
                                    color = NurseryColors.DueRed,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reset to default button
        val isModifiedFromDefault = appearance != AppearanceSettings()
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
private fun FontChoiceRow(
    title: String,
    sampleLine: String,
    fontFamily: FontFamily,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NurseryColors.MaroonLight else NurseryColors.CreamBackground,
        border = BorderStroke(
            1.dp,
            if (selected) NurseryColors.Maroon else NurseryColors.OutlineSoft
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) NurseryColors.Maroon else NurseryColors.InkDark,
                    fontFamily = fontFamily
                )
                Text(
                    text = sampleLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = NurseryColors.MutedInk,
                    fontFamily = fontFamily
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = NurseryColors.Maroon,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceLivePreviewCard(
    appearance: AppearanceSettings,
    businessSettings: BusinessSettings
) {
    val shopHindi = businessSettings.shopNameHindi.trim().ifBlank {
        stringResource(R.string.appearance_preview_shop_hindi_fallback)
    }
    val shopEnglish = businessSettings.shopNameEnglish.trim().ifBlank {
        stringResource(R.string.appearance_preview_shop_english_fallback)
    }
    val currency = businessSettings.currencySymbol.trim().ifBlank { "₹" }
    val scalePercent = appearance.effectiveScalePercent(LocalDensity.current.fontScale)
    val isLarge = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = NurseryColors.CreamBackground,
        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ScaleSafeSplitRow(
                leading = {
                    Text(
                        text = stringResource(R.string.appearance_preview_title),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NurseryColors.MutedInk
                    )
                },
                trailing = {
                    Text(
                        text = "$scalePercent%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = NurseryColors.Maroon
                    )
                }
            )

            // Header line preview using user's configured shop name
            Surface(
                color = NurseryColors.Maroon,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = shopHindi,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = if (isLarge) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = shopEnglish,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // History-style mini bill card + chip + button
            CompactCard {
                ScaleSafeSplitRow(
                    leading = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "#1001",
                                fontFamily = FontFamily.Monospace,
                                fontSize = CompactTokens.KeyNumberFontSize,
                                fontWeight = FontWeight.ExtraBold,
                                color = NurseryColors.Maroon
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NurseryColors.BotanicalGreenLight
                            ) {
                                Text(
                                    text = stringResource(R.string.appearance_preview_status_paid),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = NurseryColors.BotanicalGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    },
                    trailing = {
                        Text(
                            text = "${currency}1,250",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = NurseryColors.InkDark
                        )
                    }
                )
                Text(
                    text = stringResource(R.string.appearance_preview_customer_sample),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NurseryColors.InkDark
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    CompactChip(
                        label = stringResource(R.string.appearance_preview_chip),
                        selected = true,
                        onClick = {}
                    )
                    Button(
                        onClick = {},
                        colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.appearance_preview_button),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewAppearanceContent() {
    Column(modifier = Modifier.padding(10.dp)) {
        AppearanceSettingsSection(
            appearance = AppearanceSettings(
                scalePreset = AppFontScalePreset.LARGE,
                fontOption = AppFontOption.POPPINS
            ),
            customTypeface = null,
            businessSettings = BusinessSettings(),
            expanded = true,
            onToggleExpanded = {},
            onSelectScalePreset = {},
            onChangeCustomScale = {},
            onSelectFontOption = {},
            onPickCustomFont = {},
            onRemoveCustomFont = {},
            onResetToDefault = {}
        )
    }
}

@Preview(name = "Appearance 360dp - 0.9x", showBackground = true, widthDp = 360)
@Composable
private fun PreviewAppearance09() {
    CashmemoTheme(
        appearance = AppearanceSettings(scalePreset = AppFontScalePreset.SMALL)
    ) { PreviewAppearanceContent() }
}

@Preview(name = "Appearance 360dp - 1.0x", showBackground = true, widthDp = 360)
@Composable
private fun PreviewAppearance10() {
    CashmemoTheme(
        appearance = AppearanceSettings(scalePreset = AppFontScalePreset.MEDIUM)
    ) { PreviewAppearanceContent() }
}

@Preview(name = "Appearance 360dp - 1.3x", showBackground = true, widthDp = 360)
@Composable
private fun PreviewAppearance13() {
    CashmemoTheme(
        appearance = AppearanceSettings(scalePreset = AppFontScalePreset.EXTRA_LARGE)
    ) { PreviewAppearanceContent() }
}

@Preview(name = "Appearance 360dp - 1.5x", showBackground = true, widthDp = 360)
@Composable
private fun PreviewAppearance15() {
    CashmemoTheme(
        appearance = AppearanceSettings(scalePreset = AppFontScalePreset.HUGE)
    ) { PreviewAppearanceContent() }
}

@Preview(name = "Appearance 320dp - 2.0x", showBackground = true, widthDp = 320)
@Composable
private fun PreviewAppearance20Narrow() {
    CashmemoTheme(
        appearance = AppearanceSettings(scalePreset = AppFontScalePreset.CUSTOM, customScale = 2.0f)
    ) { PreviewAppearanceContent() }
}
