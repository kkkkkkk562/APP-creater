package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

data class ManifestPermissionItem(
    val permission: String,
    val description: String,
    val isEnabled: Boolean
)

@Composable
fun ManifestPermissionDialog(
    onDismiss: () -> Unit,
    onSaveManifest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val permissions = remember {
        mutableStateListOf(
            ManifestPermissionItem("android.permission.INTERNET", "Access network resources (Optional - disabled for 100% offline)", false),
            ManifestPermissionItem("android.permission.ACCESS_NETWORK_STATE", "Inspect network connectivity state (Optional)", false),
            ManifestPermissionItem("android.permission.VIBRATE", "Haptic feedback for buttons & voxel block mining", true),
            ManifestPermissionItem("android.permission.WAKE_LOCK", "Keep screen on during game/render execution", true),
            ManifestPermissionItem("android.permission.CAMERA", "Camera access for AR & barcode scanning", false),
            ManifestPermissionItem("android.permission.RECORD_AUDIO", "Microphone audio recording for voice features", false),
            ManifestPermissionItem("android.permission.ACCESS_FINE_LOCATION", "GPS high-accuracy device location", false),
            ManifestPermissionItem("android.permission.POST_NOTIFICATIONS", "Post background notifications in Android 13+", false)
        )
    }

    var allowBackup by remember { mutableStateOf(true) }
    var supportsRtl by remember { mutableStateOf(true) }

    fun generateManifestXml(): String {
        val permLines = permissions.filter { it.isEnabled }.joinToString("\n") {
            "    <uses-permission android:name=\"${it.permission}\" />"
        }
        return """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

$permLines

    <application
        android:allowBackup="$allowBackup"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="$supportsRtl"
        android:theme="@style/Theme.MyApplication">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
        """.trimIndent()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioDarkSurface,
        modifier = modifier.widthIn(max = 660.dp).fillMaxWidth(0.96f).fillMaxHeight(0.85f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = StudioGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Manifest & Permissions Studio", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Configure AndroidManifest.xml visually", color = Color.Gray, fontSize = 10.sp)
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Text("App Permissions (<uses-permission>):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))

                permissions.forEachIndexed { index, item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.permission.substringAfterLast('.'), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(item.description, color = Color.Gray, fontSize = 10.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = item.isEnabled,
                                onCheckedChange = { checked ->
                                    permissions[index] = item.copy(isEnabled = checked)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = StudioGreen)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Application Flags (<application>):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("android:allowBackup", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            Switch(checked = allowBackup, onCheckedChange = { allowBackup = it })
                        }
                        HorizontalDivider(color = StudioDarkBorder, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("android:supportsRtl", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            Switch(checked = supportsRtl, onCheckedChange = { supportsRtl = it })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveManifest(generateManifestXml())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioGreen)
            ) {
                Text("Save to Manifest", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.Gray)
            }
        }
    )
}
