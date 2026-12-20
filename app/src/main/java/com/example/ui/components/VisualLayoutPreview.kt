package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProjectFile
import com.example.ui.theme.*

data class LayoutComponent(
    val id: String = java.util.UUID.randomUUID().toString(),
    val type: String, // "TextView", "Button", "Switch", "Slider", "Card", "TextField", "VoxelView"
    val label: String,
    val value: String = "",
    val isEnabled: Boolean = true
)

@Composable
fun VisualLayoutPreview(
    activeFile: ProjectFile?,
    onSwitchToVoxelEngine: () -> Unit,
    onSaveXmlLayout: (String) -> Unit = {},
    onSwitchViewMode: (String) -> Unit = {},
    onBackToCode: () -> Unit = { onSwitchViewMode("Code") },
    modifier: Modifier = Modifier
) {
    // Intercept back button to escape back to Code Editor
    BackHandler {
        onBackToCode()
    }

    var zoomLevel by remember { mutableFloatStateOf(1.0f) }
    var selectedComponentIndex by remember { mutableIntStateOf(-1) }
    var isInteractiveTestMode by remember { mutableStateOf(false) }

    // Visual layout elements
    val components = remember {
        mutableStateListOf(
            LayoutComponent(type = "TextView", label = "Welcome to KotlinDroid App", value = "20sp"),
            LayoutComponent(type = "TextView", label = "Offline Kotlin, Java, C++, Rust & Voxel", value = "12sp"),
            LayoutComponent(type = "Button", label = "Primary Action Button", value = "Clicks: 0"),
            LayoutComponent(type = "Switch", label = "Enable C++ SIMD Vector Math", value = "true"),
            LayoutComponent(type = "Slider", label = "Simulation Speed", value = "0.75"),
            LayoutComponent(type = "TextField", label = "Player Name / Input", value = "Developer"),
            LayoutComponent(type = "VoxelView", label = "Voxel 3D World Viewport", value = "EGL Surface")
        )
    }

    // Dynamic click counter for test mode
    var clickCounter by remember { mutableIntStateOf(0) }
    var switchState by remember { mutableStateOf(true) }
    var sliderState by remember { mutableFloatStateOf(0.75f) }
    var inputState by remember { mutableStateOf("KotlinDroid") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioDarkEditorBg)
    ) {
        // Sticky Pinned Navigation Header (Never scrolls away)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkHeader)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Highly prominent Escape to Code Editor Button
            Button(
                onClick = onBackToCode,
                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("escape_to_code_editor_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Back to Code Editor", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            // Right: Fixed Tri-mode switcher: Code | Split | Design
            Row(
                modifier = Modifier
                    .background(StudioDarkSurface, RoundedCornerShape(4.dp))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Code", "Split", "Design").forEach { mode ->
                    val isModeSelected = mode == "Design"
                    Box(
                        modifier = Modifier
                            .background(
                                if (isModeSelected) StudioGreen else Color.Transparent,
                                RoundedCornerShape(3.dp)
                            )
                            .clickable { onSwitchViewMode(mode) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = mode,
                            color = if (isModeSelected) Color.Black else Color.Gray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Secondary Toolbar (Zoom, Palette, Test Mode)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkPanelBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DesignServices, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Visual Layout Preview", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                Spacer(modifier = Modifier.width(10.dp))
                VerticalDivider(modifier = Modifier.height(18.dp), color = StudioDarkBorder)
                Spacer(modifier = Modifier.width(10.dp))

                // Mode toggle: Design / Edit vs Live Interactive Test
                Surface(
                    color = if (isInteractiveTestMode) StudioGreen else StudioDarkSurface,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.clickable { isInteractiveTestMode = !isInteractiveTestMode }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isInteractiveTestMode) Icons.Default.PlayArrow else Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = if (isInteractiveTestMode) Color.Black else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isInteractiveTestMode) "Interactive Mode: ON" else "Test Interaction",
                            color = if (isInteractiveTestMode) Color.Black else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Zoom & Export XML
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val generatedXml = generateXmlFromComponents(components)
                        onSaveXmlLayout(generatedXml)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sync to XML", fontSize = 10.sp)
                }

                IconButton(
                    onClick = { zoomLevel = (zoomLevel - 0.1f).coerceAtLeast(0.6f) }
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
                Text("${(zoomLevel * 100).toInt()}%", color = Color.White, fontSize = 10.sp)
                IconButton(
                    onClick = { zoomLevel = (zoomLevel + 0.1f).coerceAtMost(1.5f) }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Palette Strip: Click to add widget
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Palette +:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(6.dp))

            val paletteItems = listOf(
                Pair("+ Button", "Button"),
                Pair("+ Text", "TextView"),
                Pair("+ Switch", "Switch"),
                Pair("+ Slider", "Slider"),
                Pair("+ Card", "Card"),
                Pair("+ Input", "TextField"),
                Pair("+ 3D Voxel", "VoxelView")
            )

            paletteItems.forEach { (label, type) ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .background(StudioDarkPanelBg, RoundedCornerShape(4.dp))
                        .clickable {
                            components.add(
                                LayoutComponent(
                                    type = type,
                                    label = "New $type #${components.size + 1}",
                                    value = if (type == "Switch") "true" else ""
                                )
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(label, color = StudioGreenLight, fontSize = 10.sp)
                }
            }
        }

        // Main Visual Work Area: Palette/Hierarchy on left, Phone in center, Inspector on right
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxSize()) {

            // Center: Phone Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color(0xFF121417))
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .padding(16.dp)
                        .width((300 * zoomLevel).dp)
                        .height((560 * zoomLevel).dp)
                        .border(3.dp, Color(0xFF33353A), RoundedCornerShape(26.dp)),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F22))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(26.dp))
                    ) {
                        // Phone Status Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0F1012))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("10:00", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Default.BatteryFull, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                            }
                        }

                        // App Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioDarkHeader)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(StudioGreen, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Android, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("KotlinDroid App", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        // Rendered Components List
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                        ) {
                            components.forEachIndexed { index, comp ->
                                val isSelected = selectedComponentIndex == index
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .border(
                                            width = if (isSelected && !isInteractiveTestMode) 2.dp else 0.dp,
                                            color = if (isSelected) StudioBlue else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { selectedComponentIndex = index }
                                        .padding(4.dp)
                                ) {
                                    when (comp.type) {
                                        "TextView" -> {
                                            Text(
                                                text = comp.label,
                                                color = Color.White,
                                                fontSize = if (comp.value == "20sp") 18.sp else 12.sp,
                                                fontWeight = if (comp.value == "20sp") FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                        "Button" -> {
                                            Button(
                                                onClick = {
                                                    if (isInteractiveTestMode) clickCounter++
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(if (isInteractiveTestMode) "${comp.label} (Clicks: $clickCounter)" else comp.label)
                                            }
                                        }
                                        "Switch" -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(comp.label, color = Color.White, fontSize = 12.sp)
                                                Switch(
                                                    checked = if (isInteractiveTestMode) switchState else comp.value.equals("true", ignoreCase = true),
                                                    onCheckedChange = { if (isInteractiveTestMode) switchState = it },
                                                    colors = SwitchDefaults.colors(checkedThumbColor = StudioGreen)
                                                )
                                            }
                                        }
                                        "Slider" -> {
                                            val previewSlider = comp.value.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.75f
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(comp.label, color = Color.White, fontSize = 11.sp)
                                                    Text("${((if (isInteractiveTestMode) sliderState else previewSlider) * 100).toInt()}%", color = StudioGreenLight, fontSize = 11.sp)
                                                }
                                                Slider(
                                                    value = if (isInteractiveTestMode) sliderState else previewSlider,
                                                    onValueChange = { if (isInteractiveTestMode) sliderState = it },
                                                    colors = SliderDefaults.colors(thumbColor = StudioBlue, activeTrackColor = StudioBlue)
                                                )
                                            }
                                        }
                                        "TextField" -> {
                                            OutlinedTextField(
                                                value = if (isInteractiveTestMode) inputState else comp.value,
                                                onValueChange = { if (isInteractiveTestMode) inputState = it },
                                                label = { Text(comp.label, fontSize = 10.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )
                                        }
                                        "Card" -> {
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text(comp.label, color = StudioGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    Text("C++ NDK Matrix accelerator active with SIMD.", color = Color.LightGray, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                        "VoxelView" -> {
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = Color.Black),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onSwitchToVoxelEngine() }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = StudioGreenLight, modifier = Modifier.size(24.dp))
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Column {
                                                        Text("3D Voxel Viewport (Click to Play)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                        Text("Real-time procedural chunk terrain", color = Color.Gray, fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Right: Component Inspector & Attribute Editor
            if (selectedComponentIndex in 0 until components.size) {
                val selectedComp = components[selectedComponentIndex]
                Surface(
                    color = StudioDarkPanelBg,
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .border(1.dp, StudioDarkBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Inspector", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            IconButton(
                                onClick = {
                                    if (selectedComponentIndex in components.indices) {
                                        components.removeAt(selectedComponentIndex)
                                        selectedComponentIndex = -1
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = StudioRed, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Type: ${selectedComp.type}", color = StudioBlue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Text Label:", color = Color.Gray, fontSize = 10.sp)
                        OutlinedTextField(
                            value = selectedComp.label,
                            onValueChange = { newLabel ->
                                if (selectedComponentIndex in components.indices) {
                                    components[selectedComponentIndex] = selectedComp.copy(label = newLabel)
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Value / Config:", color = Color.Gray, fontSize = 10.sp)
                        OutlinedTextField(
                            value = selectedComp.value,
                            onValueChange = { newVal ->
                                if (selectedComponentIndex in components.indices) {
                                    components[selectedComponentIndex] = selectedComp.copy(value = newVal)
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        // Reorder buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Button(
                                onClick = {
                                    if (selectedComponentIndex > 0) {
                                        val item = components.removeAt(selectedComponentIndex)
                                        components.add(selectedComponentIndex - 1, item)
                                        selectedComponentIndex--
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioDarkSurface),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Up", fontSize = 10.sp)
                            }

                            Button(
                                onClick = {
                                    if (selectedComponentIndex < components.size - 1) {
                                        val item = components.removeAt(selectedComponentIndex)
                                        components.add(selectedComponentIndex + 1, item)
                                        selectedComponentIndex++
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioDarkSurface),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Down", fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            }
            // Close workspace Row

            // Always accessible Floating Action Button to escape back to Code Editor
            FloatingActionButton(
                onClick = onBackToCode,
                containerColor = StudioBlue,
                contentColor = Color.White,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("floating_escape_to_code")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.Code, contentDescription = "Edit Code", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Code", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

// Generate valid XML from components list
private fun generateXmlFromComponents(components: List<LayoutComponent>): String {
    val sb = StringBuilder()
    sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
    sb.append("<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n")
    sb.append("    android:layout_width=\"match_parent\"\n")
    sb.append("    android:layout_height=\"match_parent\"\n")
    sb.append("    android:orientation=\"vertical\"\n")
    sb.append("    android:padding=\"16dp\">\n\n")

    components.forEach { comp ->
        val safeLabel = escapeXmlAttr(comp.label)
        val safeValue = escapeXmlAttr(comp.value)
        when (comp.type) {
            "TextView" -> {
                sb.append("    <TextView\n")
                sb.append("        android:layout_width=\"wrap_content\"\n")
                sb.append("        android:layout_height=\"wrap_content\"\n")
                sb.append("        android:text=\"$safeLabel\"\n")
                sb.append("        android:textSize=\"${if (safeValue.isNotBlank()) safeValue else "14sp"}\" />\n\n")
            }
            "Button" -> {
                sb.append("    <Button\n")
                sb.append("        android:layout_width=\"match_parent\"\n")
                sb.append("        android:layout_height=\"wrap_content\"\n")
                sb.append("        android:text=\"$safeLabel\" />\n\n")
            }
            "Switch" -> {
                sb.append("    <com.google.android.material.switchmaterial.SwitchMaterial\n")
                sb.append("        android:layout_width=\"match_parent\"\n")
                sb.append("        android:layout_height=\"wrap_content\"\n")
                sb.append("        android:text=\"$safeLabel\" />\n\n")
            }
            "Slider" -> {
                sb.append("    <com.google.android.material.slider.Slider\n")
                sb.append("        android:layout_width=\"match_parent\"\n")
                sb.append("        android:layout_height=\"wrap_content\"\n")
                sb.append("        android:valueFrom=\"0.0\"\n")
                sb.append("        android:valueTo=\"1.0\" />\n\n")
            }
            "TextField" -> {
                sb.append("    <EditText\n")
                sb.append("        android:layout_width=\"match_parent\"\n")
                sb.append("        android:layout_height=\"wrap_content\"\n")
                sb.append("        android:hint=\"$safeLabel\" />\n\n")
            }
            else -> {
                val safeComment = comp.label.replace("--", "-")
                sb.append("    <!-- Custom Component: $safeComment -->\n")
            }
        }
    }

    sb.append("</LinearLayout>\n")
    return sb.toString()
}

private fun escapeXmlAttr(value: String): String {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
