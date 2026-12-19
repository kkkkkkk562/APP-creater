package com.example.compiler

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin encoder for Android's binary `resources.arsc` (ResTable) resource table.
 * Encodes UTF-16LE StringPools, package 0x7f, mipmap (type 1), and string (type 2) entries
 * so Android's PackageManager & Launcher resolve the user's `app_name` and `ic_launcher`.
 */
object ResourcesArscEncoder {

    const val RES_ID_MIPMAP_IC_LAUNCHER = 0x7f010000
    const val RES_ID_STRING_APP_NAME = 0x7f020000

    private const val RES_STRING_POOL_TYPE: Short = 0x0001
    private const val RES_TABLE_TYPE: Short = 0x0002
    private const val RES_TABLE_PACKAGE_TYPE: Short = 0x0200
    private const val RES_TABLE_TYPE_TYPE: Short = 0x0201
    private const val RES_TABLE_TYPE_SPEC_TYPE: Short = 0x0202

    fun encode(
        packageName: String,
        appName: String,
        extraStrings: Map<String, String> = emptyMap(),
        iconPath: String = "res/mipmap-xxxhdpi/ic_launcher.png"
    ): ByteArray {
        // Order string entries: app_name MUST be entry 0 (0x7f020000)
        val stringEntries = LinkedHashMap<String, String>()
        stringEntries["app_name"] = appName
        for ((k, v) in extraStrings) {
            if (k != "app_name" && k.isNotBlank()) {
                stringEntries[k] = v
            }
        }

        // Global StringPool: index 0 = iconPath, index 1 = appName, index 2.. = extra values
        val globalStrings = mutableListOf(iconPath)
        globalStrings.addAll(stringEntries.values)
        val globalPoolBytes = encodeStringPoolUtf16(globalStrings)

        // Package TypeStrings: "mipmap" (typeId=1), "string" (typeId=2)
        val typeStringsPool = encodeStringPoolUtf16(listOf("mipmap", "string"))

        // Package KeyStrings: "ic_launcher" (0), "app_name" (1), ...
        val keyStrings = mutableListOf("ic_launcher")
        keyStrings.addAll(stringEntries.keys)
        val keyStringsPool = encodeStringPoolUtf16(keyStrings)

        // Type 1: mipmap (1 entry: ic_launcher -> globalStrings[0])
        val mipmapTypeSpec = encodeTypeSpec(typeId = 1, entryCount = 1)
        val mipmapTypeChunk = encodeTypeChunk(
            typeId = 1,
            entries = listOf(0 to 0) // keyIdx=0 ("ic_launcher"), globalStrIdx=0 (iconPath)
        )

        // Type 2: string (N entries: app_name -> globalStrings[1], ...)
        val stringTypeSpec = encodeTypeSpec(typeId = 2, entryCount = stringEntries.size)
        val stringChunkEntries = stringEntries.keys.mapIndexed { index, _ ->
            // keyIdx = 1 + index, globalStrIdx = 1 + index
            (1 + index) to (1 + index)
        }
        val stringTypeChunk = encodeTypeChunk(
            typeId = 2,
            entries = stringChunkEntries
        )

        // Package chunk (headerSize = 288)
        val packageHeaderSize = 288
        val typeStringsOffset = packageHeaderSize
        val keyStringsOffset = typeStringsOffset + typeStringsPool.size
        val packageBodySize = typeStringsPool.size + keyStringsPool.size +
            mipmapTypeSpec.size + mipmapTypeChunk.size +
            stringTypeSpec.size + stringTypeChunk.size
        val packageTotalSize = packageHeaderSize + packageBodySize

        val pkgBuf = ByteBuffer.allocate(packageTotalSize).order(ByteOrder.LITTLE_ENDIAN)
        pkgBuf.putShort(RES_TABLE_PACKAGE_TYPE)
        pkgBuf.putShort(packageHeaderSize.toShort())
        pkgBuf.putInt(packageTotalSize)
        pkgBuf.putInt(0x7f) // Package ID

        // Name: 128 UTF-16LE chars (256 bytes)
        val nameBytes = ByteArray(256)
        val pkgChars = packageName.take(127)
        for (i in pkgChars.indices) {
            val code = pkgChars[i].code
            nameBytes[i * 2] = (code and 0xFF).toByte()
            nameBytes[i * 2 + 1] = ((code ushr 8) and 0xFF).toByte()
        }
        pkgBuf.put(nameBytes)
        pkgBuf.putInt(typeStringsOffset)
        pkgBuf.putInt(0) // lastPublicType
        pkgBuf.putInt(keyStringsOffset)
        pkgBuf.putInt(0) // lastPublicKey
        pkgBuf.putInt(0) // typeIdOffset

        pkgBuf.put(typeStringsPool)
        pkgBuf.put(keyStringsPool)
        pkgBuf.put(mipmapTypeSpec)
        pkgBuf.put(mipmapTypeChunk)
        pkgBuf.put(stringTypeSpec)
        pkgBuf.put(stringTypeChunk)

        val packageChunk = pkgBuf.array()

        // ResTable header (12 bytes)
        val totalTableSize = 12 + globalPoolBytes.size + packageChunk.size
        val tableBuf = ByteBuffer.allocate(totalTableSize).order(ByteOrder.LITTLE_ENDIAN)
        tableBuf.putShort(RES_TABLE_TYPE)
        tableBuf.putShort(12)
        tableBuf.putInt(totalTableSize)
        tableBuf.putInt(1) // packageCount = 1
        tableBuf.put(globalPoolBytes)
        tableBuf.put(packageChunk)

        return tableBuf.array()
    }

    private fun encodeTypeSpec(typeId: Int, entryCount: Int): ByteArray {
        val headerSize = 16
        val totalSize = headerSize + entryCount * 4
        val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(RES_TABLE_TYPE_SPEC_TYPE)
        buf.putShort(headerSize.toShort())
        buf.putInt(totalSize)
        buf.put(typeId.toByte())
        buf.put(0) // res0
        buf.putShort(0) // res1
        buf.putInt(entryCount)
        repeat(entryCount) { buf.putInt(0) }
        return buf.array()
    }

    private fun encodeTypeChunk(
        typeId: Int,
        entries: List<Pair<Int, Int>> // Pair(keyStringIdx, globalStringIdx)
    ): ByteArray {
        val headerSize = 84 // 8 (chunk) + 12 (type fields) + 64 (ResTable_config)
        val entryCount = entries.size
        val offsetsSize = entryCount * 4
        val entriesStart = headerSize + offsetsSize
        val entryStructSize = 16 // 8 (ResTable_entry) + 8 (Res_value)
        val totalSize = entriesStart + entryCount * entryStructSize

        val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(RES_TABLE_TYPE_TYPE)
        buf.putShort(headerSize.toShort())
        buf.putInt(totalSize)
        buf.put(typeId.toByte())
        buf.put(0) // flags
        buf.putShort(0) // reserved
        buf.putInt(entryCount)
        buf.putInt(entriesStart)

        // ResTable_config (64 bytes)
        buf.putInt(64) // config.size = 64
        buf.put(ByteArray(60))

        // Entry offset table
        for (i in entries.indices) {
            buf.putInt(i * entryStructSize)
        }

        // Entries
        for ((keyIdx, globalStrIdx) in entries) {
            // ResTable_entry (8 bytes)
            buf.putShort(8) // size
            buf.putShort(0) // flags
            buf.putInt(keyIdx)
            // Res_value (8 bytes)
            buf.putShort(8) // size
            buf.put(0) // res0
            buf.put(0x03) // TYPE_STRING
            buf.putInt(globalStrIdx)
        }

        return buf.array()
    }

    /**
     * Encodes a UTF-16LE ResStringPool chunk aligned to 4 bytes.
     */
    fun encodeStringPoolUtf16(strings: List<String>): ByteArray {
        val headerSize = 28
        val offsets = IntArray(strings.size)
        val strData = ByteArrayOutputStream()

        for ((idx, s) in strings.withIndex()) {
            offsets[idx] = strData.size()
            val len = s.length
            if (len >= 0x8000) {
                val high = ((len ushr 16) and 0x7FFF) or 0x8000
                val low = len and 0xFFFF
                strData.write(high and 0xFF)
                strData.write((high ushr 8) and 0xFF)
                strData.write(low and 0xFF)
                strData.write((low ushr 8) and 0xFF)
            } else {
                strData.write(len and 0xFF)
                strData.write((len ushr 8) and 0xFF)
            }
            for (ch in s) {
                val code = ch.code
                strData.write(code and 0xFF)
                strData.write((code ushr 8) and 0xFF)
            }
            // UTF-16 null terminator (2 bytes)
            strData.write(0)
            strData.write(0)
        }

        // Pad string data to 4-byte boundary
        while (strData.size() % 4 != 0) {
            strData.write(0)
        }

        val stringsStart = headerSize + strings.size * 4
        val totalSize = stringsStart + strData.size()

        val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(RES_STRING_POOL_TYPE)
        buf.putShort(headerSize.toShort())
        buf.putInt(totalSize)
        buf.putInt(strings.size)
        buf.putInt(0) // styleCount
        buf.putInt(0) // flags (UTF-16LE)
        buf.putInt(stringsStart)
        buf.putInt(0) // stylesStart
        for (off in offsets) {
            buf.putInt(off)
        }
        buf.put(strData.toByteArray())
        return buf.array()
    }
}
