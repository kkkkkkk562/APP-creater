package com.example.data.model

import androidx.compose.ui.graphics.Color

data class VoxelCoord(
    val x: Int,
    val y: Int,
    val z: Int
)

enum class VoxelBlockType(
    val title: String,
    val topColor: Color,
    val sideColor: Color,
    val bottomColor: Color,
    val isTransparent: Boolean = false
) {
    AIR(
        title = "Air",
        topColor = Color.Transparent,
        sideColor = Color.Transparent,
        bottomColor = Color.Transparent,
        isTransparent = true
    ),
    GRASS(
        title = "Grass",
        topColor = Color(0xFF4CAF50),
        sideColor = Color(0xFF795548),
        bottomColor = Color(0xFF5D4037)
    ),
    DIRT(
        title = "Dirt",
        topColor = Color(0xFF795548),
        sideColor = Color(0xFF6D4C41),
        bottomColor = Color(0xFF5D4037)
    ),
    STONE(
        title = "Stone",
        topColor = Color(0xFF90A4AE),
        sideColor = Color(0xFF78909C),
        bottomColor = Color(0xFF607D8B)
    ),
    BEDROCK(
        title = "Bedrock",
        topColor = Color(0xFF37474F),
        sideColor = Color(0xFF263238),
        bottomColor = Color(0xFF1C2428)
    ),
    WOOD(
        title = "Wood",
        topColor = Color(0xFFA1887F),
        sideColor = Color(0xFF6D4C41),
        bottomColor = Color(0xFF4E342E)
    ),
    LEAVES(
        title = "Leaves",
        topColor = Color(0xFF66BB6A),
        sideColor = Color(0xFF43A047),
        bottomColor = Color(0xFF2E7D32),
        isTransparent = true
    ),
    WATER(
        title = "Water",
        topColor = Color(0xB329B6F6),
        sideColor = Color(0xB30288D1),
        bottomColor = Color(0xB301579B),
        isTransparent = true
    ),
    LAVA(
        title = "Lava",
        topColor = Color(0xFFFF7043),
        sideColor = Color(0xFFF4511E),
        bottomColor = Color(0xFFD84315)
    ),
    GOLD(
        title = "Gold Ore",
        topColor = Color(0xFFFFD54F),
        sideColor = Color(0xFFFFB300),
        bottomColor = Color(0xFFFF8F00)
    ),
    DIAMOND(
        title = "Diamond",
        topColor = Color(0xFF4DD0E1),
        sideColor = Color(0xFF00ACC1),
        bottomColor = Color(0xFF00838F)
    ),
    BRICK(
        title = "Brick",
        topColor = Color(0xFFE57373),
        sideColor = Color(0xFFC62828),
        bottomColor = Color(0xFF8E0000)
    ),
    GLOWSTONE(
        title = "Glowstone",
        topColor = Color(0xFFFFF176),
        sideColor = Color(0xFFFDD835),
        bottomColor = Color(0xFFF9A825)
    ),
    GLASS(
        title = "Glass",
        topColor = Color(0x66B2EBF2),
        sideColor = Color(0x5580DEEA),
        bottomColor = Color(0x554DD0E1),
        isTransparent = true
    )
}

data class VoxelWorldState(
    val blocks: Map<VoxelCoord, VoxelBlockType> = emptyMap(),
    val sizeX: Int = 12,
    val sizeY: Int = 10,
    val sizeZ: Int = 12,
    val cameraYaw: Float = 45f,
    val cameraPitch: Float = 32f,
    val zoom: Float = 1.0f,
    val dayNightCycle: Float = 0.85f,
    val showWireframe: Boolean = false,
    val selectedBlockType: VoxelBlockType = VoxelBlockType.GRASS
)
