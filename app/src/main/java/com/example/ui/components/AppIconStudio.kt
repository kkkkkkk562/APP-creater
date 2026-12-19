package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.OfflineSdkLibraryEngine
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun AppIconStudio(
    initialForeground: String = "Android Robot",
    initialBgHex: String = "#121826",
    initialShape: String = "Circle",
    initialLauncherXml: String = OfflineSdkLibraryEngine.buildDefaultIcLauncherXml(),
    initialLauncherRoundXml: String = OfflineSdkLibraryEngine.buildDefaultIcLauncherRoundXml(),
    initialForegroundXml: String = OfflineSdkLibraryEngine.buildAdaptiveForegroundVectorXml(initialForeground),
    initialBackgroundXml: String = OfflineSdkLibraryEngine.buildDefaultIcLauncherBackgroundXml(initialBgHex),
    xmlError: String? = null,
    isSdkWired: Boolean = false,
    onDismiss: () -> Unit,
    onApplyIcon: (foreground: String, bgHex: String, shape: String) -> Unit,
    onApplyCustomXml: (
        icLauncherXml: String,
        icLauncherRoundXml: String,
        foregroundXml: String,
        backgroundXml: String
    ) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val parsedInitialColor = remember(initialBgHex) {
        try {
            Color(android.graphics.Color.parseColor(initialBgHex))
        } catch (_: Exception) {
            Color(0xFF121826)
        }
    }

    var studioMode by remember { mutableIntStateOf(0) } // 0 = Visual Designer, 1 = ic_launcher XML Code
    var selectedXmlTab by remember { mutableIntStateOf(0) } // 0=ic_launcher, 1=ic_launcher_round, 2=foreground, 3=background

    var selectedForeground by remember(initialForeground) { mutableStateOf(initialForeground) }
    var selectedBgColor by remember(initialBgHex) { mutableStateOf(parsedInitialColor) }
    var selectedShape by remember(initialShape) { mutableStateOf(initialShape) }
    var parallaxOffset by remember { mutableStateOf(Offset.Zero) }
    var showSuccessBanner by remember { mutableStateOf(false) }

    var launcherXmlText by remember(initialLauncherXml) { mutableStateOf(initialLauncherXml) }
    var launcherRoundXmlText by remember(initialLauncherRoundXml) { mutableStateOf(initialLauncherRoundXml) }
    var foregroundXmlText by remember(initialForegroundXml) { mutableStateOf(initialForegroundXml) }
    var backgroundXmlText by remember(initialBackgroundXml) { mutableStateOf(initialBackgroundXml) }
    var localXmlValidationError by remember(xmlError) { mutableStateOf(xmlError) }

    val activeBgHex = remember(selectedBgColor) {
        String.format("#%06X", 0xFFFFFF and selectedBgColor.toArgb())
    }

    val iconChoices = listOf(
        Pair("Android Robot", Icons.Default.Android),
        Pair("Game Controller", Icons.Default.SportsEsports),
        Pair("3D Voxel Cube", Icons.Default.ViewInAr),
        Pair("Code Brackets", Icons.Default.Code),
        Pair("Rocket Ship", Icons.Default.RocketLaunch),
        Pair("Studio Gear", Icons.Default.Settings)
    )

    val colorChoices = listOf(
        Pair("Studio Dark", Color(0xFF121826)),
        Pair("Android Green", Color(0xFF0F5132)),
        Pair("Google Blue", Color(0xFF0B57D0)),
        Pair("Cyber Indigo", Color(0xFF283593)),
        Pair("Deep Amber", Color(0xFFE65100)),
        Pair("Royal Purple", Color(0xFF4A148C))
    )

    val shapeChoices = listOf("Circle", "Squircle", "Rounded Square", "Full Square")

    fun syncXmlDraftsFromVisualPreset(fg: String, bgHex: String) {
        launcherXmlText = OfflineSdkLibraryEngine.buildDefaultIcLauncherXml(includeMonochrome = true)
        launcherRoundXmlText = OfflineSdkLibraryEngine.buildDefaultIcLauncherRoundXml(includeMonochrome = true)
        foregroundXmlText = OfflineSdkLibraryEngine.buildAdaptiveForegroundVectorXml(fg)
        backgroundXmlText = OfflineSdkLibraryEngine.buildDefaultIcLauncherBackgroundXml(bgHex)
        localXmlValidationError = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioDarkSurface,
        modifier = modifier
            .widthIn(max = 660.dp)
            .fillMaxWidth(0.95f)
            .border(1.dp, StudioDarkBorder, RoundedCornerShape(24.dp)),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioOrange.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = StudioOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Adaptive App Icon Studio",
                            color = Color.White,
                            fontFamily = StudioSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isSdkWired || showSuccessBanner) "SYNCED TO ANDROID SDK" else "READY TO WIRE TO SDK",
                                color = if (isSdkWired || showSuccessBanner) StudioGreenLight else StudioBlueLight,
                                fontFamily = StudioMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            )
                            Text(
                                text = activeBgHex,
                                color = Color.LightGray,
                                fontFamily = StudioMonoFontFamily,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Mode Switcher: Visual Designer vs Android Studio ic_launcher XML Code
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioDarkBg, RoundedCornerShape(10.dp))
                        .border(1.dp, StudioDarkBorder, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Visual Designer", "ic_launcher XML Code").forEachIndexed { idx, label ->
                        val active = studioMode == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) StudioBlue else Color.Transparent)
                                .clickable { studioMode = idx }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                                .testTag("icon_studio_mode_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else Color(0xFFB0B8C4),
                                fontFamily = StudioSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (studioMode == 0) {
                    Text(
                        text = "Configure foreground vector and adaptive background layer. Applying writes standard ic_launcher.xml, ic_launcher_round.xml, vector XMLs, and PNGs into workspace res/ & android-sdk/extras/icons/.",
                        color = Color(0xFFB0B8C4),
                        fontFamily = StudioSansFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val previewShape = when (selectedShape) {
                        "Circle" -> CircleShape
                        "Squircle" -> RoundedCornerShape(32.dp)
                        "Rounded Square" -> RoundedCornerShape(16.dp)
                        else -> RoundedCornerShape(6.dp)
                    }

                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .clip(previewShape)
                            .background(selectedBgColor)
                            .border(1.5.dp, Color.White.copy(alpha = 0.25f), previewShape)
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = { parallaxOffset = Offset.Zero },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val newX = (parallaxOffset.x + dragAmount.x).coerceIn(-24f, 24f)
                                        val newY = (parallaxOffset.y + dragAmount.y).coerceIn(-24f, 24f)
                                        parallaxOffset = Offset(newX, newY)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val currentIcon = iconChoices.find { it.first == selectedForeground }?.second ?: Icons.Default.Android
                        Icon(
                            imageVector = currentIcon,
                            contentDescription = "Foreground Layer",
                            tint = StudioGreen,
                            modifier = Modifier
                                .size(68.dp)
                                .offset { IntOffset(parallaxOffset.x.roundToInt(), parallaxOffset.y.roundToInt()) }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Touch & drag icon to preview adaptive parallax",
                        color = StudioBlueLight,
                        fontFamily = StudioSansFontFamily,
                        fontSize = 10.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Adaptive Mask Shape",
                        color = Color.White,
                        fontFamily = StudioSansFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        shapeChoices.forEach { shape ->
                            val isSelected = selectedShape == shape
                            Surface(
                                color = if (isSelected) StudioBlue else StudioDarkPanelBg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isSelected) StudioBlueLight else StudioDarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clickable { selectedShape = shape }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                                    Text(
                                        text = shape,
                                        color = if (isSelected) Color.White else Color.LightGray,
                                        fontFamily = StudioSansFontFamily,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Foreground Symbol ($selectedForeground)",
                        color = Color.White,
                        fontFamily = StudioSansFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        iconChoices.forEach { (name, icon) ->
                            val isSelected = selectedForeground == name
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) StudioBlue else StudioDarkPanelBg)
                                    .border(1.dp, if (isSelected) StudioBlueLight else StudioDarkBorder, RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedForeground = name
                                        syncXmlDraftsFromVisualPreset(name, activeBgHex)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = name,
                                    tint = if (isSelected) Color.White else Color.LightGray,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Background Color Layer ($activeBgHex)",
                        color = Color.White,
                        fontFamily = StudioSansFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        colorChoices.forEach { (name, color) ->
                            val isSelected = selectedBgColor.toArgb() == color.toArgb()
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else StudioDarkBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedBgColor = color
                                        val hex = String.format("#%06X", 0xFFFFFF and color.toArgb())
                                        syncXmlDraftsFromVisualPreset(selectedForeground, hex)
                                    }
                                    .testTag("icon_color_swatch_${name.lowercase().replace(' ', '_')}")
                            )
                        }
                    }
                } else {
                    // Android Studio Normal ic_launcher XML Code Editor
                    Text(
                        text = "Edit or paste normal Android Studio adaptive icon XMLs below. Wiring saves them directly to android-sdk/extras/icons/ and app/src/main/res/.",
                        color = Color(0xFFB0B8C4),
                        fontFamily = StudioSansFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val xmlTabs = listOf(
                        "ic_launcher.xml",
                        "ic_launcher_round.xml",
                        "foreground.xml",
                        "background.xml"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        xmlTabs.forEachIndexed { idx, fileTitle ->
                            val active = selectedXmlTab == idx
                            Surface(
                                color = if (active) StudioBlue.copy(alpha = 0.25f) else StudioDarkPanelBg,
                                border = BorderStroke(1.dp, if (active) StudioBlueLight else StudioDarkBorder),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 36.dp)
                                    .clickable { selectedXmlTab = idx }
                                    .testTag("ic_launcher_xml_tab_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                                    Text(
                                        text = fileTitle,
                                        color = if (active) StudioBlueLight else Color.LightGray,
                                        fontFamily = StudioMonoFontFamily,
                                        fontSize = 9.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val activePathLabel = when (selectedXmlTab) {
                        0 -> "res/mipmap-anydpi-v26/ic_launcher.xml"
                        1 -> "res/mipmap-anydpi-v26/ic_launcher_round.xml"
                        2 -> "res/drawable/ic_launcher_foreground.xml"
                        else -> "res/drawable/ic_launcher_background.xml"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activePathLabel,
                            color = StudioGreenLight,
                            fontFamily = StudioMonoFontFamily,
                            fontSize = 10.sp
                        )
                        TextButton(
                            onClick = { syncXmlDraftsFromVisualPreset(selectedForeground, activeBgHex) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("reset_ic_launcher_default_button")
                        ) {
                            Text(
                                text = "Reset Android Studio Default",
                                color = StudioBlueLight,
                                fontFamily = StudioSansFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    val activeText = when (selectedXmlTab) {
                        0 -> launcherXmlText
                        1 -> launcherRoundXmlText
                        2 -> foregroundXmlText
                        else -> backgroundXmlText
                    }

                    OutlinedTextField(
                        value = activeText,
                        onValueChange = { updated ->
                            localXmlValidationError = null
                            showSuccessBanner = false
                            when (selectedXmlTab) {
                                0 -> launcherXmlText = updated
                                1 -> launcherRoundXmlText = updated
                                2 -> foregroundXmlText = updated
                                else -> backgroundXmlText = updated
                            }
                        },
                        textStyle = TextStyle(
                            color = Color(0xFFE6EDF3),
                            fontFamily = StudioMonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StudioBlueLight,
                            unfocusedBorderColor = StudioDarkBorder,
                            focusedContainerColor = StudioDarkBg,
                            unfocusedContainerColor = StudioDarkBg
                        ),
                        minLines = 9,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ic_launcher_xml_editor")
                    )

                    if (localXmlValidationError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = StudioRed.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StudioRed.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = localXmlValidationError!!,
                                color = StudioRed,
                                fontFamily = StudioMonoFontFamily,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }

                if (showSuccessBanner && localXmlValidationError == null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = StudioGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioGreen.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (studioMode == 1) {
                                    "Wired Android Studio ic_launcher XMLs to android-sdk/extras/icons/ & workspace res/"
                                } else {
                                    "Icon synced ($selectedForeground on $activeBgHex) to android-sdk & workspace res/"
                                },
                                color = StudioGreenLight,
                                fontFamily = StudioSansFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (studioMode == 1) {
                        try {
                            OfflineSdkLibraryEngine.validateAndroidResourceXml(launcherXmlText, "ic_launcher.xml")
                            OfflineSdkLibraryEngine.validateAndroidResourceXml(launcherRoundXmlText, "ic_launcher_round.xml")
                            OfflineSdkLibraryEngine.validateAndroidResourceXml(foregroundXmlText, "ic_launcher_foreground.xml")
                            OfflineSdkLibraryEngine.validateAndroidResourceXml(backgroundXmlText, "ic_launcher_background.xml")
                            localXmlValidationError = null
                            showSuccessBanner = true
                            onApplyCustomXml(
                                launcherXmlText,
                                launcherRoundXmlText,
                                foregroundXmlText,
                                backgroundXmlText
                            )
                        } catch (e: Exception) {
                            showSuccessBanner = false
                            localXmlValidationError = e.message ?: "Invalid XML"
                        }
                    } else {
                        localXmlValidationError = null
                        showSuccessBanner = true
                        onApplyIcon(selectedForeground, activeBgHex, selectedShape)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("apply_icon_button")
            ) {
                Text(
                    text = if (studioMode == 1) "Wire ic_launcher XML to SDK" else "Save & Wire to SDK",
                    color = Color.Black,
                    fontFamily = StudioSansFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close", color = Color.LightGray, fontFamily = StudioSansFontFamily)
            }
        }
    )
}
