package com.vishalnursery.cashmemo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SecurityUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.NurseryColors

/**
 * Informative bottom sheet shown right before launching Android's APK package installer,
 * preparing the user for Google Play Protect's standard "App scan recommended" prompt
 * on GitHub release installs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeforeYouInstallSheet(
    onContinue: (dontShowAgain: Boolean) -> Unit,
    onCancel: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onCancel,
        sheetState = sheetState,
        containerColor = NurseryColors.PaperSurface,
        contentColor = NurseryColors.DarkInk
    ) {
        BeforeYouInstallSheetContent(
            onContinue = onContinue,
            onCancel = onCancel
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BeforeYouInstallSheetContent(
    onContinue: (dontShowAgain: Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dontShowAgain by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SecurityUpdate,
                contentDescription = null,
                tint = NurseryColors.Maroon
            )
            Text(
                text = "Before You Install",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NurseryColors.Maroon
            )
        }

        Text(
            text = "Because app updates install directly outside the Play Store, Google Play Protect may show \"App scan recommended\".",
            style = MaterialTheme.typography.bodyMedium,
            color = NurseryColors.DarkInk
        )

        Text(
            text = "When that dialog appears, tap \"Scan app\" or \"Install without scanning\" to continue installing this update.",
            style = MaterialTheme.typography.bodyMedium,
            color = NurseryColors.MutedInk
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = dontShowAgain,
                    role = Role.Checkbox,
                    onValueChange = { dontShowAgain = it }
                )
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = dontShowAgain,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = NurseryColors.Maroon,
                    uncheckedColor = NurseryColors.MutedInk
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Don't Show Again",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = NurseryColors.DarkInk
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Cancel", fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = { onContinue(dontShowAgain) },
                modifier = Modifier.heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NurseryColors.Maroon,
                    contentColor = Color.White
                )
            ) {
                Text("Continue", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.0f)
@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f)
@Preview(showBackground = true, widthDp = 320, fontScale = 2.0f)
@Composable
private fun PreviewBeforeYouInstallSheet() {
    CashmemoTheme {
        BeforeYouInstallSheetContent(
            onContinue = {},
            onCancel = {}
        )
    }
}
