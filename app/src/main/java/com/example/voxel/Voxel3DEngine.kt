package com.example.voxel

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.model.VoxelBlockType
import com.example.data.model.VoxelCoord
import com.example.data.model.VoxelWorldState
import kotlin.math.*

object Voxel3DEngine {

    /**
     * Generates terrain for specific biomes: Plains, Lava Cavern, Floating Island, Flat Sandbox.
     */
    fun generateBiome(biome: String, sizeX: Int = 12, sizeY: Int = 10, sizeZ: Int = 12, seed: Long = 42L): Map<VoxelCoord, VoxelBlockType> {
        val blocks = mutableMapOf<VoxelCoord, VoxelBlockType>()
        val random = java.util.Random(seed)

        when (biome) {
            "Lava Cavern" -> {
                for (x in 0 until sizeX) {
                    for (z in 0 until sizeZ) {
                        blocks[VoxelCoord(x, 0, z)] = VoxelBlockType.BEDROCK
                        blocks[VoxelCoord(x, 1, z)] = if ((x + z) % 3 == 0) VoxelBlockType.LAVA else VoxelBlockType.STONE
                        for (y in 2 until sizeY - 2) {
                            val r = random.nextFloat()
                            if (r < 0.25f && (x in 1..2 || x in sizeX-3..sizeX-2)) {
                                blocks[VoxelCoord(x, y, z)] = VoxelBlockType.BRICK
                            } else if (r < 0.08f) {
                                blocks[VoxelCoord(x, y, z)] = VoxelBlockType.GLOWSTONE
                            }
                        }
                        blocks[VoxelCoord(x, sizeY - 1, z)] = VoxelBlockType.STONE
                    }
                }
                return blocks
            }
            "Floating Island" -> {
                val cx = sizeX / 2
                val cz = sizeZ / 2
                for (x in 0 until sizeX) {
                    for (z in 0 until sizeZ) {
                        val dx = (x - cx).toFloat()
                        val dz = (z - cz).toFloat()
                        val dist = kotlin.math.sqrt(dx * dx + dz * dz)
                        if (dist <= 4.5f) {
                            val thickness = (5.0f - dist).toInt().coerceAtLeast(1)
                            for (ty in 0 until thickness) {
                                val y = 4 - ty
                                if (y >= 0) {
                                    val block = if (ty == 0) VoxelBlockType.GRASS else if (ty == 1) VoxelBlockType.DIRT else VoxelBlockType.STONE
                                    blocks[VoxelCoord(x, y, z)] = block
                                }
                            }
                        }
                    }
                }
                // Center diamond crystal
                blocks[VoxelCoord(cx, 5, cz)] = VoxelBlockType.DIAMOND
                blocks[VoxelCoord(cx, 6, cz)] = VoxelBlockType.GLOWSTONE
                return blocks
            }
            "Flat Sandbox" -> {
                for (x in 0 until sizeX) {
                    for (z in 0 until sizeZ) {
                        blocks[VoxelCoord(x, 0, z)] = VoxelBlockType.BEDROCK
                        blocks[VoxelCoord(x, 1, z)] = VoxelBlockType.STONE
                        blocks[VoxelCoord(x, 2, z)] = VoxelBlockType.DIRT
                        blocks[VoxelCoord(x, 3, z)] = VoxelBlockType.GRASS
                    }
                }
                return blocks
            }
            else -> return generateWorld(sizeX, sizeY, sizeZ, seed)
        }
    }

    /**
     * Generates a rich default 3D voxel terrain with hills, trees, water, and ores.
     */
    fun generateWorld(sizeX: Int = 12, sizeY: Int = 10, sizeZ: Int = 12, seed: Long = 42L): Map<VoxelCoord, VoxelBlockType> {
        val blocks = mutableMapOf<VoxelCoord, VoxelBlockType>()
        val random = java.util.Random(seed)

        // Generate heightmap terrain
        for (x in 0 until sizeX) {
            for (z in 0 until sizeZ) {
                // Multi-octave wave heightmap
                val nx = x * 0.45f
                val nz = z * 0.45f
                val elevation = (sin(nx.toDouble()) * cos(nz.toDouble()) * 2.2 + 3.8).toInt().coerceIn(1, sizeY - 4)

                // Bedrock layer
                blocks[VoxelCoord(x, 0, z)] = VoxelBlockType.BEDROCK

                // Stone & Ore layers
                for (y in 1 until elevation) {
                    val oreRoll = random.nextFloat()
                    val block = when {
                        oreRoll < 0.05f -> VoxelBlockType.DIAMOND
                        oreRoll < 0.12f -> VoxelBlockType.GOLD
                        else -> VoxelBlockType.STONE
                    }
                    blocks[VoxelCoord(x, y, z)] = block
                }

                // Dirt layer & Top Grass
                if (elevation > 0) {
                    val surfaceY = elevation
                    // Water level at y=3
                    if (surfaceY <= 2) {
                        blocks[VoxelCoord(x, surfaceY, z)] = VoxelBlockType.DIRT
                        blocks[VoxelCoord(x, 3, z)] = VoxelBlockType.WATER
                    } else {
                        blocks[VoxelCoord(x, surfaceY - 1, z)] = VoxelBlockType.DIRT
                        blocks[VoxelCoord(x, surfaceY, z)] = VoxelBlockType.GRASS
                    }
                }
            }
        }

        // Add a few voxel trees
        val treePositions = listOf(
            Pair(3, 4),
            Pair(8, 7),
            Pair(4, 9)
        )

        for ((tx, tz) in treePositions) {
            if (tx in 1 until sizeX - 1 && tz in 1 until sizeZ - 1) {
                // Find surface height
                var surfaceY = 0
                for (y in sizeY - 1 downTo 1) {
                    val b = blocks[VoxelCoord(tx, y, tz)]
                    if (b != null && b != VoxelBlockType.WATER && b != VoxelBlockType.AIR) {
                        surfaceY = y
                        break
                    }
                }

                if (surfaceY in 2 until sizeY - 5) {
                    val trunkHeight = 3
                    // Wood trunk
                    for (ty in 1..trunkHeight) {
                        blocks[VoxelCoord(tx, surfaceY + ty, tz)] = VoxelBlockType.WOOD
                    }
                    // Leaves foliage
                    val topY = surfaceY + trunkHeight + 1
                    for (lx in tx - 1..tx + 1) {
                        for (lz in tz - 1..tz + 1) {
                            for (ly in topY - 1..topY) {
                                if (lx in 0 until sizeX && lz in 0 until sizeZ && ly < sizeY) {
                                    if (lx != tx || lz != tz || ly == topY) {
                                        blocks[VoxelCoord(lx, ly, lz)] = VoxelBlockType.LEAVES
                                    }
                                }
                            }
                        }
                    }
                    blocks[VoxelCoord(tx, topY + 1, tz)] = VoxelBlockType.LEAVES
                }
            }
        }

        return blocks
    }

    /**
     * Renders visible voxel faces sorted back-to-front (Painter's algorithm)
     * using dynamic isometric 3D projection on Compose Canvas.
     */
    /**
     * Renders visible voxel faces sorted back-to-front (Painter's algorithm)
     * with true 3D Pitch and Yaw rotation, enabling complete top and bottom viewing.
     */
    fun renderWorld(
        drawScope: DrawScope,
        worldState: VoxelWorldState,
        canvasWidth: Float,
        canvasHeight: Float
    ) {
        val blocks = worldState.blocks
        if (blocks.isEmpty()) return

        val centerX = canvasWidth / 2f
        val centerY = canvasHeight / 2f

        val daylight = worldState.dayNightCycle.coerceIn(0.15f, 1.0f)

        // 1. Modern Procedural Atmosphere / Skybox Backdrop
        val skyTopColor = Color(
            red = (0.04f + 0.10f * daylight).coerceIn(0f, 1f),
            green = (0.06f + 0.20f * daylight).coerceIn(0f, 1f),
            blue = (0.12f + 0.45f * daylight).coerceIn(0f, 1f)
        )
        val skyBottomColor = Color(
            red = (0.08f + 0.20f * daylight).coerceIn(0f, 1f),
            green = (0.10f + 0.30f * daylight).coerceIn(0f, 1f),
            blue = (0.16f + 0.40f * daylight).coerceIn(0f, 1f)
        )

        // Draw sky gradient
        drawScope.drawRect(
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(skyTopColor, skyBottomColor)
            )
        )

        // Draw Sun or Moon based on day/night cycle
        val celestialX = centerX + (worldState.dayNightCycle - 0.5f) * canvasWidth * 0.7f
        val celestialY = (canvasHeight * 0.15f)
        val celestialColor = if (daylight > 0.45f) {
            Color(0xFFFFF275).copy(alpha = (daylight * 0.85f).coerceIn(0.3f, 0.9f))
        } else {
            Color(0xFF80D8FF).copy(alpha = 0.65f)
        }
        drawScope.drawCircle(
            color = celestialColor,
            radius = 24f * worldState.zoom.coerceIn(0.7f, 1.3f),
            center = Offset(celestialX, celestialY)
        )
        drawScope.drawCircle(
            color = celestialColor.copy(alpha = 0.25f),
            radius = 42f * worldState.zoom.coerceIn(0.7f, 1.3f),
            center = Offset(celestialX, celestialY)
        )

        // 2. Full 3D Camera Angles (Yaw + Pitch)
        val yawRad = Math.toRadians(worldState.cameraYaw.toDouble()).toFloat()
        val pitchRad = Math.toRadians(worldState.cameraPitch.toDouble()).toFloat()
        val cosYaw = cos(yawRad)
        val sinYaw = sin(yawRad)
        val cosPitch = cos(pitchRad)
        val sinPitch = sin(pitchRad)

        // Center origin of the voxel world
        val originX = (worldState.sizeX - 1) / 2f
        val originY = (worldState.sizeY - 1) / 2f
        val originZ = (worldState.sizeZ - 1) / 2f

        val baseScale = 22f * worldState.zoom

        // 3. Draw subtle bottom pedestal / horizon grid so the world has grounded presence
        val gridY = -originY - 0.5f
        val gridScale = baseScale * 0.9f
        val gridRadius = (max(worldState.sizeX, worldState.sizeZ) * 0.8f)
        val gridStep = 1.0f
        var gx = -gridRadius
        while (gx <= gridRadius) {
            val zStart = -gridRadius
            val zEnd = gridRadius

            val sx1 = centerX + (gx * cosYaw - zStart * sinYaw) * gridScale
            val sy1 = centerY - (gridY * cosPitch - (gx * sinYaw + zStart * cosYaw) * sinPitch) * gridScale
            val sx2 = centerX + (gx * cosYaw - zEnd * sinYaw) * gridScale
            val sy2 = centerY - (gridY * cosPitch - (gx * sinYaw + zEnd * cosYaw) * sinPitch) * gridScale

            drawScope.drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(sx1, sy1),
                end = Offset(sx2, sy2),
                strokeWidth = 1f
            )
            gx += gridStep * 2
        }

        // 4. Transform and sort visible blocks
        val renderList = ArrayList<RenderBlock>(blocks.size)

        for ((coord, type) in blocks) {
            if (type == VoxelBlockType.AIR) continue

            val surrounded = isSurrounded(blocks, coord)
            if (surrounded) continue

            val rx = coord.x - originX
            val ry = coord.y - originY
            val rz = coord.z - originZ

            // Rotate around Y (Yaw)
            val x1 = rx * cosYaw - rz * sinYaw
            val y1 = ry
            val z1 = rx * sinYaw + rz * cosYaw

            // Rotate around X (Pitch)
            val x2 = x1
            val y2 = y1 * cosPitch - z1 * sinPitch
            val z2 = y1 * sinPitch + z1 * cosPitch

            val sx = centerX + x2 * baseScale
            val sy = centerY - y2 * baseScale
            val depth = z2

            renderList.add(RenderBlock(coord, type, sx, sy, depth, x2, y2, z2))
        }

        // Sort by depth (back to front) for accurate 3D visibility
        renderList.sortBy { it.depth }

        for (rb in renderList) {
            drawVoxelCube3D(
                drawScope = drawScope,
                screenX = rb.screenX,
                screenY = rb.screenY,
                scale = baseScale,
                type = rb.type,
                daylight = daylight,
                cosYaw = cosYaw,
                sinYaw = sinYaw,
                cosPitch = cosPitch,
                sinPitch = sinPitch,
                showWireframe = worldState.showWireframe
            )
        }
    }

    private data class RenderBlock(
        val coord: VoxelCoord,
        val type: VoxelBlockType,
        val screenX: Float,
        val screenY: Float,
        val depth: Float,
        val rotX: Float,
        val rotY: Float,
        val rotZ: Float
    )

    private val cachedFacePath = ThreadLocal.withInitial { Path() }

    private fun isSurrounded(blocks: Map<VoxelCoord, VoxelBlockType>, c: VoxelCoord): Boolean {
        val east = blocks[VoxelCoord(c.x + 1, c.y, c.z)] ?: return false
        if (east.isTransparent || east == VoxelBlockType.AIR) return false

        val west = blocks[VoxelCoord(c.x - 1, c.y, c.z)] ?: return false
        if (west.isTransparent || west == VoxelBlockType.AIR) return false

        val up = blocks[VoxelCoord(c.x, c.y + 1, c.z)] ?: return false
        if (up.isTransparent || up == VoxelBlockType.AIR) return false

        val down = blocks[VoxelCoord(c.x, c.y - 1, c.z)] ?: return false
        if (down.isTransparent || down == VoxelBlockType.AIR) return false

        val south = blocks[VoxelCoord(c.x, c.y, c.z + 1)] ?: return false
        if (south.isTransparent || south == VoxelBlockType.AIR) return false

        val north = blocks[VoxelCoord(c.x, c.y, c.z - 1)] ?: return false
        if (north.isTransparent || north == VoxelBlockType.AIR) return false

        return true
    }

    private fun drawVoxelCube3D(
        drawScope: DrawScope,
        screenX: Float,
        screenY: Float,
        scale: Float,
        type: VoxelBlockType,
        daylight: Float,
        cosYaw: Float,
        sinYaw: Float,
        cosPitch: Float,
        sinPitch: Float,
        showWireframe: Boolean
    ) {
        val hs = scale * 0.5f

        // 8 cube corner offsets in rotated 2D space
        fun projectCorner(dx: Float, dy: Float, dz: Float): Offset {
            val x1 = dx * cosYaw - dz * sinYaw
            val y1 = dy
            val z1 = dx * sinYaw + dz * cosYaw

            val x2 = x1
            val y2 = y1 * cosPitch - z1 * sinPitch
            return Offset(screenX + x2, screenY - y2)
        }

        val c000 = projectCorner(-hs, -hs, -hs)
        val c100 = projectCorner(hs, -hs, -hs)
        val c110 = projectCorner(hs, hs, -hs)
        val c010 = projectCorner(-hs, hs, -hs)

        val c001 = projectCorner(-hs, -hs, hs)
        val c101 = projectCorner(hs, -hs, hs)
        val c111 = projectCorner(hs, hs, hs)
        val c011 = projectCorner(-hs, hs, hs)

        // Shading factors with smooth ambient occlusion
        val topLight = (1.0f * daylight).coerceIn(0.25f, 1.0f)
        val bottomLight = (0.35f * daylight).coerceIn(0.12f, 0.55f)
        val sideLightEast = (0.78f * daylight).coerceIn(0.18f, 0.88f)
        val sideLightWest = (0.58f * daylight).coerceIn(0.14f, 0.72f)
        val sideLightSouth = (0.68f * daylight).coerceIn(0.16f, 0.80f)
        val sideLightNorth = (0.84f * daylight).coerceIn(0.20f, 0.92f)

        // Helper to check 2D screen cross product for front-facing quads
        fun isVisible(p0: Offset, p1: Offset, p2: Offset): Boolean {
            return (p1.x - p0.x) * (p2.y - p0.y) - (p1.y - p0.y) * (p2.x - p0.x) > 0.001f
        }

        val facePath = cachedFacePath.get() ?: Path()

        fun drawFace(p0: Offset, p1: Offset, p2: Offset, p3: Offset, color: Color) {
            facePath.reset()
            facePath.moveTo(p0.x, p0.y)
            facePath.lineTo(p1.x, p1.y)
            facePath.lineTo(p2.x, p2.y)
            facePath.lineTo(p3.x, p3.y)
            facePath.close()
            drawScope.drawPath(facePath, color)

            if (showWireframe) {
                drawScope.drawPath(
                    facePath,
                    Color.White.copy(alpha = 0.22f),
                    style = Stroke(width = 1f)
                )
            }
        }

        // 1. Bottom Face (-Y) - Fully visible when viewing from below!
        if (isVisible(c000, c100, c101)) {
            drawFace(c000, c100, c101, c001, shadeColor(type.bottomColor, bottomLight))
        }

        // 2. South Face (-Z)
        if (isVisible(c010, c110, c100)) {
            drawFace(c010, c110, c100, c000, shadeColor(type.sideColor, sideLightSouth))
        }

        // 3. North Face (+Z)
        if (isVisible(c111, c011, c001)) {
            drawFace(c111, c011, c001, c101, shadeColor(type.sideColor, sideLightNorth))
        }

        // 4. East Face (+X)
        if (isVisible(c110, c111, c101)) {
            drawFace(c110, c111, c101, c100, shadeColor(type.sideColor, sideLightEast))
        }

        // 5. West Face (-X)
        if (isVisible(c011, c010, c000)) {
            drawFace(c011, c010, c000, c001, shadeColor(type.sideColor, sideLightWest))
        }

        // 6. Top Face (+Y) - Fully visible when viewing from above!
        if (isVisible(c010, c110, c111)) {
            drawFace(c010, c110, c111, c011, shadeColor(type.topColor, topLight))
            // Subtle crisp bevel highlight along front-top edge
            drawScope.drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = c011,
                end = c111,
                strokeWidth = 1.2f
            )
        }
    }

    private fun shadeColor(color: Color, factor: Float): Color {
        if (color == Color.Transparent) return color
        return Color(
            red = (color.red * factor).coerceIn(0f, 1f),
            green = (color.green * factor).coerceIn(0f, 1f),
            blue = (color.blue * factor).coerceIn(0f, 1f),
            alpha = color.alpha
        )
    }

    /**
     * Raycasts from a screen touch to find the clicked voxel block
     * using the exact same 3D Pitch and Yaw transformation.
     */
    fun findBlockAtScreen(
        touchX: Float,
        touchY: Float,
        worldState: VoxelWorldState,
        canvasWidth: Float,
        canvasHeight: Float
    ): VoxelCoord? {
        val centerX = canvasWidth / 2f
        val centerY = canvasHeight / 2f

        val yawRad = Math.toRadians(worldState.cameraYaw.toDouble()).toFloat()
        val pitchRad = Math.toRadians(worldState.cameraPitch.toDouble()).toFloat()
        val cosYaw = cos(yawRad)
        val sinYaw = sin(yawRad)
        val cosPitch = cos(pitchRad)
        val sinPitch = sin(pitchRad)

        val originX = (worldState.sizeX - 1) / 2f
        val originY = (worldState.sizeY - 1) / 2f
        val originZ = (worldState.sizeZ - 1) / 2f
        val baseScale = 22f * worldState.zoom

        var bestCoord: VoxelCoord? = null
        var bestDepth = Float.NEGATIVE_INFINITY
        var bestDist = Float.MAX_VALUE
        val radius = baseScale * 0.9f
        val radiusSq = radius * radius

        for ((coord, type) in worldState.blocks) {
            if (type == VoxelBlockType.AIR) continue
            if (isSurrounded(worldState.blocks, coord)) continue

            val rx = coord.x - originX
            val ry = coord.y - originY
            val rz = coord.z - originZ

            val x1 = rx * cosYaw - rz * sinYaw
            val y1 = ry
            val z1 = rx * sinYaw + rz * cosYaw

            val x2 = x1
            val y2 = y1 * cosPitch - z1 * sinPitch
            val z2 = y1 * sinPitch + z1 * cosPitch

            val sx = centerX + x2 * baseScale
            val sy = centerY - y2 * baseScale

            val dx = touchX - sx
            val dy = touchY - sy
            val distSq = dx * dx + dy * dy

            if (distSq < radiusSq) {
                val isFront = z2 > bestDepth + 0.05f
                val isSameDepthCloser = kotlin.math.abs(z2 - bestDepth) <= 0.05f && distSq < bestDist
                if (isFront || isSameDepthCloser) {
                    bestDepth = z2
                    bestDist = distSq
                    bestCoord = coord
                }
            }
        }

        return bestCoord
    }
}
