package com.example.compiler

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater
import kotlin.math.sqrt

/**
 * Generates a real, standard RGBA PNG launcher icon (`res/mipmap-xxxhdpi/ic_launcher.png`)
 * purely in Kotlin with zero external dependencies, customized with the user's app name initials
 * and Icon Studio theme colors.
 */
object AppIconPngGenerator {

    fun generateLauncherIconPng(
        appName: String,
        bgHex: String = "#121826",
        foregroundStyle: String = "Android Robot",
        size: Int = 96
    ): ByteArray {
        val safeSize = size.coerceIn(16, 1024)
        val bgArgb = parseHexColor(bgHex, 0xFF1A233A.toInt())
        val bgR = (bgArgb ushr 16) and 0xFF
        val bgG = (bgArgb ushr 8) and 0xFF
        val bgB = bgArgb and 0xFF

        // Accent color derived from appName hash so each user app has a distinct identity
        val hash = appName.hashCode()
        val accentPalette = listOf(
            0xFF3DDC84.toInt(), // Emerald
            0xFF6366F1.toInt(), // Indigo
            0xFF06B6D4.toInt(), // Cyan
            0xFFF59E0B.toInt(), // Amber
            0xFFEC4899.toInt()  // Pink
        )
        val accent = accentPalette[(hash and 0x7FFFFFFF) % accentPalette.size]
        val acR = (accent ushr 16) and 0xFF
        val acG = (accent ushr 8) and 0xFF
        val acB = accent and 0xFF

        val rawScanlines = ByteArray(safeSize * (1 + safeSize * 4))
        val center = safeSize / 2.0
        val cornerRadius = safeSize * 0.22
        val maxDist = safeSize * 0.46

        val ch = appName.trim().firstOrNull()?.uppercaseChar() ?: 'A'
        val glyph = get5x7Glyph(ch)

        for (y in 0 until safeSize) {
            val rowOffset = y * (1 + safeSize * 4)
            rawScanlines[rowOffset] = 0 // PNG filter type 0 (None)

            for (x in 0 until safeSize) {
                val pxOffset = rowOffset + 1 + x * 4

                // Squircle / rounded square mask
                val dx = kotlin.math.abs(x - center) - (maxDist - cornerRadius)
                val dy = kotlin.math.abs(y - center) - (maxDist - cornerRadius)
                val outDist = if (dx > 0 && dy > 0) sqrt(dx * dx + dy * dy) - cornerRadius
                else maxOf(dx, dy) - cornerRadius

                if (outDist > 1.0) {
                    // Transparent outside rounded icon
                    rawScanlines[pxOffset] = 0
                    rawScanlines[pxOffset + 1] = 0
                    rawScanlines[pxOffset + 2] = 0
                    rawScanlines[pxOffset + 3] = 0
                    continue
                }

                val alpha = if (outDist > 0.0) ((1.0 - outDist) * 255.0).toInt().coerceIn(0, 255) else 255

                // Subtle radial highlight gradient
                val distFromCenter = sqrt((x - center) * (x - center) + (y - center) * (y - center)) / (safeSize * 0.6)
                val shade = (1.15 - distFromCenter * 0.35).coerceIn(0.7, 1.15)
                var r = (bgR * shade).toInt().coerceIn(0, 255)
                var g = (bgG * shade).toInt().coerceIn(0, 255)
                var b = (bgB * shade).toInt().coerceIn(0, 255)

                // Inner glowing accent ring
                val ringDist = kotlin.math.abs(sqrt((x - center) * (x - center) + (y - center) * (y - center)) - safeSize * 0.33)
                if (ringDist < 2.2) {
                    r = (r * 0.3 + acR * 0.7).toInt()
                    g = (g * 0.3 + acG * 0.7).toInt()
                    b = (b * 0.3 + acB * 0.7).toInt()
                }

                // Draw crisp 5x7 character glyph of app initial in center
                val glyphScale = safeSize / 14.0
                val gx = ((x - (center - 2.5 * glyphScale)) / glyphScale).toInt()
                val gy = ((y - (center - 3.5 * glyphScale)) / glyphScale).toInt()
                if (gx in 0..4 && gy in 0..6) {
                    val rowStr = glyph[gy]
                    if (rowStr[gx] == '#') {
                        r = 255
                        g = 255
                        b = 255
                    }
                }

                rawScanlines[pxOffset] = r.toByte()
                rawScanlines[pxOffset + 1] = g.toByte()
                rawScanlines[pxOffset + 2] = b.toByte()
                rawScanlines[pxOffset + 3] = alpha.toByte()
            }
        }

        // Compress scanlines with zlib Deflate
        val idatStream = ByteArrayOutputStream()
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION)
        try {
            deflater.setInput(rawScanlines)
            deflater.finish()
            val buf = ByteArray(4096)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n == 0) break
                idatStream.write(buf, 0, n)
            }
        } finally {
            deflater.end()
        }

        val out = ByteArrayOutputStream()
        // PNG Signature
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))

        // IHDR
        val ihdr = ByteBuffer.allocate(13).order(ByteOrder.BIG_ENDIAN)
        ihdr.putInt(safeSize)
        ihdr.putInt(safeSize)
        ihdr.put(8) // bit depth
        ihdr.put(6) // color type RGBA
        ihdr.put(0) // compression
        ihdr.put(0) // filter
        ihdr.put(0) // interlace
        writePngChunk(out, "IHDR", ihdr.array())

        // IDAT
        writePngChunk(out, "IDAT", idatStream.toByteArray())

        // IEND
        writePngChunk(out, "IEND", ByteArray(0))

        return out.toByteArray()
    }

    private fun writePngChunk(out: ByteArrayOutputStream, type: String, data: ByteArray) {
        val lenBuf = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(data.size)
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply {
            update(typeBytes)
            update(data)
        }.value
        val crcBuf = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc.toInt())

        out.write(lenBuf.array())
        out.write(typeBytes)
        out.write(data)
        out.write(crcBuf.array())
    }

    private fun parseHexColor(hex: String, fallback: Int): Int {
        return try {
            val clean = hex.trim().removePrefix("#")
            if (!clean.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) {
                return fallback
            }
            when (clean.length) {
                6 -> (0xFF000000L or clean.toLong(16)).toInt()
                8 -> clean.toLong(16).toInt()
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun get5x7Glyph(c: Char): List<String> = when (c) {
        'A' -> listOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#")
        'B' -> listOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.")
        'C' -> listOf(".####", "#....", "#....", "#....", "#....", "#....", ".####")
        'D' -> listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.")
        'E' -> listOf("#####", "#....", "#....", "####.", "#....", "#....", "#####")
        'F' -> listOf("#####", "#....", "#....", "####.", "#....", "#....", "#....")
        'G' -> listOf(".####", "#....", "#....", "#..##", "#...#", "#...#", ".####")
        'H' -> listOf("#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#")
        'I' -> listOf(".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###.")
        'J' -> listOf("..###", "...#.", "...#.", "...#.", "#..#.", "#..#.", ".##..")
        'K' -> listOf("#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#")
        'L' -> listOf("#....", "#....", "#....", "#....", "#....", "#....", "#####")
        'M' -> listOf("#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#")
        'N' -> listOf("#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#")
        'O' -> listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.")
        'P' -> listOf("####.", "#...#", "#...#", "####.", "#....", "#....", "#....")
        'Q' -> listOf(".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#")
        'R' -> listOf("####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#")
        'S' -> listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####.")
        'T' -> listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..")
        'U' -> listOf("#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.")
        'V' -> listOf("#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#..")
        'W' -> listOf("#...#", "#...#", "#...#", "#...#", "#.#.#", "##.##", "#...#")
        'X' -> listOf("#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#")
        'Y' -> listOf("#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..")
        'Z' -> listOf("#####", "....#", "...#.", "..#..", ".#...", "#....", "#####")
        else -> listOf(".###.", "#...#", "..#..", ".#...", "#....", "#####", ".....")
    }
}
