package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VoxelBlockType
import com.example.data.model.VoxelCoord
import com.example.data.model.VoxelWorldState
import com.example.ui.theme.*
import com.example.voxel.Voxel3DEngine
import kotlinx.coroutines.delay

@Composable
fun VoxelStudioView(
    worldState: VoxelWorldState,
    onWorldStateChange: (VoxelWorldState) -> Unit,
    isActiveTab: Boolean = true,
    modifier: Modifier = Modifier
) {
    var isPlacingMode by remember { mutableStateOf(false) } // false = Mine, true = Place
    var statusMessage by remember { mutableStateOf("Ready: Drag to rotate, tap blocks to mine/place") }
    var isAutoOrbiting by remember { mutableStateOf(false) }
    var showBiomeMenu by remember { mutableStateOf(false) }
    var selectedBiomeName by remember { mutableStateOf("Plains & Forest") }

    val currentWorldState by rememberUpdatedState(worldState)
    val currentPlacingMode by rememberUpdatedState(isPlacingMode)

    // Smooth auto-orbit camera loop (only runs when active tab is Voxel)
    LaunchedEffect(isAutoOrbiting, isActiveTab) {
        while (isAutoOrbiting && isActiveTab) {
            delay(60)
            val st = currentWorldState
            onWorldStateChange(st.copy(cameraYaw = (st.cameraYaw + 1.2f) % 360f))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101216))
    ) {
        // Voxel Studio Top Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkPanelBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mode toggle (Mine vs Place)
            Surface(
                color = if (!isPlacingMode) StudioRed.copy(alpha = 0.35f) else StudioDarkSurface,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .clickable { isPlacingMode = false }
                    .padding(end = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = StudioRed, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mine Block", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                color = if (isPlacingMode) StudioGreen.copy(alpha = 0.35f) else StudioDarkSurface,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .clickable { isPlacingMode = true }
                    .padding(end = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AddBox, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Place Block", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Auto-Orbit Camera Button
            Surface(
                color = if (isAutoOrbiting) StudioBlue else StudioDarkSurface,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .clickable { isAutoOrbiting = !isAutoOrbiting }
                    .padding(end = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isAutoOrbiting) "Orbiting" else "Auto Orbit", color = Color.White, fontSize = 11.sp)
                }
            }

            // Biome Dropdown Selector
            Box {
                Surface(
                    color = StudioDarkSurface,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .clickable { showBiomeMenu = true }
                        .padding(end = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Terrain, contentDescription = null, tint = StudioGreenLight, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(selectedBiomeName, color = Color.White, fontSize = 11.sp)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                    }
                }

                DropdownMenu(
                    expanded = showBiomeMenu,
                    onDismissRequest = { showBiomeMenu = false },
                    modifier = Modifier.background(StudioDarkSurface)
                ) {
                    listOf("Plains & Forest", "Lava Cavern", "Floating Island", "Flat Sandbox").forEach { biome ->
                        DropdownMenuItem(
                            text = { Text(biome, color = Color.White, fontSize = 11.sp) },
                            onClick = {
                                selectedBiomeName = biome
                                showBiomeMenu = false
                                val newBlocks = Voxel3DEngine.generateBiome(biome, seed = System.currentTimeMillis())
                                onWorldStateChange(worldState.copy(blocks = newBlocks))
                                statusMessage = "Loaded $biome terrain successfully"
                            }
                        )
                    }
                }
            }

            VerticalDivider(modifier = Modifier.height(16.dp).padding(horizontal = 4.dp), color = StudioDarkBorder)

            // Day / Night cycle slider
            Icon(Icons.Default.WbSunny, contentDescription = null, tint = StudioYellow, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Slider(
                value = worldState.dayNightCycle,
                onValueChange = { onWorldStateChange(worldState.copy(dayNightCycle = it)) },
                valueRange = 0.1f..1.0f,
                modifier = Modifier.width(90.dp),
                colors = SliderDefaults.colors(thumbColor = StudioYellow, activeTrackColor = StudioYellow)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Wireframe toggle
            IconButton(
                onClick = { onWorldStateChange(worldState.copy(showWireframe = !worldState.showWireframe)) }
            ) {
                Icon(
                    imageVector = Icons.Default.GridOn,
                    contentDescription = "Wireframe",
                    tint = if (worldState.showWireframe) StudioBlue else Color.Gray,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Camera Perspective Presets (Top View, Bottom View, Isometric, Reset)
            Surface(
                color = StudioDarkSurface,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .clickable {
                        isAutoOrbiting = false
                        onWorldStateChange(worldState.copy(cameraPitch = 85f, cameraYaw = 0f))
                        statusMessage = "Switched to Top-Down Bird's Eye View"
                    }
                    .padding(end = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VerticalAlignTop, contentDescription = "Top View", tint = StudioGreenLight, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Top View", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Surface(
                color = StudioDarkSurface,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .clickable {
                        isAutoOrbiting = false
                        onWorldStateChange(worldState.copy(cameraPitch = -55f, cameraYaw = 45f))
                        statusMessage = "Switched to Underneath / Bottom Bedrock View"
                    }
                    .padding(end = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VerticalAlignBottom, contentDescription = "Bottom View", tint = StudioBlue, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Bottom View", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Surface(
                color = StudioDarkSurface,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .clickable {
                        isAutoOrbiting = false
                        onWorldStateChange(worldState.copy(cameraPitch = 32f, cameraYaw = 45f))
                        statusMessage = "Switched to Isometric 3D View"
                    }
                    .padding(end = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ViewInAr, contentDescription = "Isometric", tint = StudioYellow, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Iso 3D", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Regenerate random seed
            Button(
                onClick = {
                    val newSeed = System.currentTimeMillis()
                    val newBlocks = Voxel3DEngine.generateBiome(selectedBiomeName, seed = newSeed)
                    onWorldStateChange(worldState.copy(blocks = newBlocks))
                    statusMessage = "Generated new random seed: $newSeed"
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioDarkSurface),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.padding(start = 2.dp).testTag("regenerate_terrain_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = StudioGreenLight, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Seed", color = Color.White, fontSize = 11.sp)
            }
        }

        // Main 3D Voxel Interactive Canvas with Touch Navigation
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            var canvasWidth by remember { mutableFloatStateOf(0f) }
            var canvasHeight by remember { mutableFloatStateOf(0f) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            isAutoOrbiting = false
                            val st = currentWorldState
                            val newYaw = ((st.cameraYaw + dragAmount.x * 0.45f) % 360f + 360f) % 360f
                            val newPitch = (st.cameraPitch + dragAmount.y * 0.35f).coerceIn(-85f, 85f)
                            onWorldStateChange(st.copy(cameraYaw = newYaw, cameraPitch = newPitch))
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val st = currentWorldState
                            val placing = currentPlacingMode
                            val clickedCoord = Voxel3DEngine.findBlockAtScreen(
                                offset.x,
                                offset.y,
                                st,
                                canvasWidth,
                                canvasHeight
                            )

                            if (clickedCoord != null) {
                                val currentBlocks = st.blocks.toMutableMap()
                                if (placing) {
                                    val targetY = (clickedCoord.y + 1).coerceAtMost(st.sizeY - 1)
                                    val placeCoord = VoxelCoord(clickedCoord.x, targetY, clickedCoord.z)
                                    currentBlocks[placeCoord] = st.selectedBlockType
                                    onWorldStateChange(st.copy(blocks = currentBlocks))
                                    statusMessage = "Placed ${st.selectedBlockType.title} at ($placeCoord)"
                                } else {
                                    currentBlocks.remove(clickedCoord)
                                    onWorldStateChange(st.copy(blocks = currentBlocks))
                                    statusMessage = "Mined block at ($clickedCoord)"
                                }
                            }
                        }
                    }
            ) {
                canvasWidth = size.width
                canvasHeight = size.height

                // Render dynamic 3D voxel world with zero object allocation
                Voxel3DEngine.renderWorld(
                    drawScope = this,
                    worldState = worldState,
                    canvasWidth = size.width,
                    canvasHeight = size.height
                )
            }

            // Modern HUD Telemetry
            val perspectiveDesc = when {
                worldState.cameraPitch > 55f -> "Top-Down (Bird's Eye)"
                worldState.cameraPitch < -15f -> "Low Angle (Bottom View)"
                else -> "Isometric 3D View"
            }

            Surface(
                color = Color.Black.copy(alpha = 0.80f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF2C3038)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Column(modifier = Modifier.padding(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(6.dp).background(StudioGreen, CircleShape))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("3D Voxel Engine v2.0 (True 3D)", color = StudioGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("Perspective: $perspectiveDesc", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    Text("Blocks: ${worldState.blocks.size} | Yaw: ${worldState.cameraYaw.toInt()}° | Pitch: ${worldState.cameraPitch.toInt()}° | Zoom: ${(worldState.zoom * 100).toInt()}%", color = Color(0xFFB0B8C4), fontSize = 8.5.sp)
                }
            }

            // On-screen Navigation D-Pad for easy handheld camera control
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Tilt Up towards Top View
                    Surface(
                        color = Color.Black.copy(alpha = 0.7f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFF3A3F4B)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clickable {
                                isAutoOrbiting = false
                                onWorldStateChange(worldState.copy(cameraPitch = (worldState.cameraPitch + 10f).coerceAtMost(85f)))
                            }
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Tilt to Top", tint = Color.White, modifier = Modifier.padding(6.dp))
                    }

                    Row {
                        // Rotate Left
                        Surface(
                            color = Color.Black.copy(alpha = 0.7f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFF3A3F4B)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clickable {
                                    isAutoOrbiting = false
                                    onWorldStateChange(worldState.copy(cameraYaw = ((worldState.cameraYaw - 15f) % 360f + 360f) % 360f))
                                }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Turn Left", tint = Color.White, modifier = Modifier.padding(6.dp))
                        }

                        Spacer(modifier = Modifier.width(32.dp))

                        // Rotate Right
                        Surface(
                            color = Color.Black.copy(alpha = 0.7f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFF3A3F4B)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clickable {
                                    isAutoOrbiting = false
                                    onWorldStateChange(worldState.copy(cameraYaw = ((worldState.cameraYaw + 15f) % 360f + 360f) % 360f))
                                }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Turn Right", tint = Color.White, modifier = Modifier.padding(6.dp))
                        }
                    }

                    // Tilt Down towards Underneath / Bottom View
                    Surface(
                        color = Color.Black.copy(alpha = 0.7f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFF3A3F4B)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clickable {
                                isAutoOrbiting = false
                                onWorldStateChange(worldState.copy(cameraPitch = (worldState.cameraPitch - 10f).coerceAtLeast(-85f)))
                            }
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Tilt to Bottom", tint = Color.White, modifier = Modifier.padding(6.dp))
                    }
                }
            }

            // Zoom Floating Buttons
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
            ) {
                IconButton(
                    onClick = { onWorldStateChange(worldState.copy(zoom = (worldState.zoom + 0.15f).coerceAtMost(2.5f))) },
                    modifier = Modifier.background(StudioDarkSurface, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.height(6.dp))
                IconButton(
                    onClick = { onWorldStateChange(worldState.copy(zoom = (worldState.zoom - 0.15f).coerceAtLeast(0.4f))) },
                    modifier = Modifier.background(StudioDarkSurface, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Bottom Block Palette Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkHeader)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(statusMessage, color = StudioGreenLight, fontSize = 10.sp, maxLines = 1)
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val availableBlocks = listOf(
                    VoxelBlockType.GRASS,
                    VoxelBlockType.DIRT,
                    VoxelBlockType.STONE,
                    VoxelBlockType.WOOD,
                    VoxelBlockType.LEAVES,
                    VoxelBlockType.WATER,
                    VoxelBlockType.LAVA,
                    VoxelBlockType.GOLD,
                    VoxelBlockType.DIAMOND,
                    VoxelBlockType.BRICK,
                    VoxelBlockType.GLOWSTONE,
                    VoxelBlockType.GLASS
                )

                availableBlocks.forEach { blockType ->
                    val isSelected = worldState.selectedBlockType == blockType
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(38.dp)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else StudioDarkBorder,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .background(blockType.topColor, RoundedCornerShape(6.dp))
                            .clickable {
                                onWorldStateChange(worldState.copy(selectedBlockType = blockType))
                                statusMessage = "Selected: ${blockType.title}"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = blockType.title.take(2).uppercase(),
                            color = Color.Black.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
