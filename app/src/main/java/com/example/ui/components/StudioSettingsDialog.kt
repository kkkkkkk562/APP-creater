package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*

@Composable
fun StudioSettingsDialog(
    initialAutoSave: Boolean,
    initialAutoCloseBoot: Boolean,
    initialFontSize: Float,
    onSaveSettings: (autoSave: Boolean, autoCloseBoot: Boolean, fontSize: Float) -> Unit,
    onDismiss: () -> Unit,
    onViewPrivacyPolicy: () -> Unit = {},
    onReopenPrivacyConsent: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var autoSave by remember(initialAutoSave) { mutableStateOf(initialAutoSave) }
    var autoCloseBoot by remember(initialAutoCloseBoot) { mutableStateOf(initialAutoCloseBoot) }
    var fontSize by remember(initialFontSize) { mutableFloatStateOf(initialFontSize) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = StudioDarkSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioDarkBorder),
            modifier = modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Studio Settings",
                            tint = StudioBlueLight,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "IDE Settings",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                    }
                }

                HorizontalDivider(color = StudioDarkBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Save Editor Files", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Automatically persist workspace edits to local storage.", color = Color.Gray, fontSize = 11.sp)
                    }
                    Switch(
                        checked = autoSave,
                        onCheckedChange = { autoSave = it },
                        modifier = Modifier.testTag("settings_auto_save_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Close Boot Kernel Screen", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Enter IDE workspace automatically after boot diagnostics finish.", color = Color.Gray, fontSize = 11.sp)
                    }
                    Switch(
                        checked = autoCloseBoot,
                        onCheckedChange = { autoCloseBoot = it },
                        modifier = Modifier.testTag("settings_auto_close_boot_switch")
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Editor Font Size", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("${fontSize.toInt()} sp", color = StudioGreenLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 9f..24f,
                        steps = 14,
                        modifier = Modifier.testTag("settings_font_size_slider")
                    )
                }

                HorizontalDivider(color = StudioDarkBorder)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Privacy Policy & Consent",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onViewPrivacyPolicy()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_view_privacy_policy_button"),
                            border = BorderStroke(1.dp, StudioBlue.copy(alpha = 0.6f))
                        ) {
                            Text("View Policy", color = StudioBlueLight, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onReopenPrivacyConsent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_reopen_privacy_gate_button"),
                            border = BorderStroke(1.dp, StudioDarkBorder)
                        ) {
                            Text("Review Prompt", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSaveSettings(autoSave, autoCloseBoot, fontSize) },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                        modifier = Modifier.testTag("settings_save_button")
                    ) {
                        Text("Save Settings", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
