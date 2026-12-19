package com.example.compiler

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Adler32

object RealDexCompiler {

    data class DexCompileResult(
        val dexBytes: ByteArray,
        val classCount: Int,
        val methodCount: Int,
        val fieldCount: Int,
        val stringCount: Int
    )

    data class DexFileArtifact(
        val entryName: String,
        val dexBytes: ByteArray,
        val classCount: Int,
        val methodCount: Int,
        val fieldCount: Int,
        val stringCount: Int,
        val description: String
    )

    /**
     * Compiles library class metadata into a spec-compliant Dalvik DEX 035 binary
     * containing valid sorted string_ids, type_ids, proto_ids, method_ids, class_defs,
     * code_items (<init>()V), map_list, SHA-1 signature, and Adler32 checksum.
     */
    fun compileLibraryClasses(
        packagePrefix: String,
        libraryClasses: List<Pair<String, String>>
    ): DexCompileResult {
        val pkgPath = packagePrefix
            .trim('.')
            .replace('.', '/')
            .ifBlank { "com/offline/lib" }

        val normalizedClasses = libraryClasses.ifEmpty {
            listOf("OfflineLibrary" to "Offline Library")
        }.map { (rawName, tagLabel) ->
            val sanitized = rawName
                .replace(Regex("[^A-Za-z0-9_]"), "_")
                .let { if (it.isEmpty() || it[0].isDigit()) "Lib$it" else it }
            val descriptor = "L$pkgPath/$sanitized;"
            Triple(sanitized, descriptor, tagLabel)
        }.distinctBy { it.second }

        val allStringsSet = sortedSetOf<String>()
        allStringsSet.add("<init>")
        allStringsSet.add("Ljava/lang/Object;")
        allStringsSet.add("V")
        normalizedClasses.forEach { (name, desc, label) ->
            allStringsSet.add(desc)
            allStringsSet.add("$name.kt")
            if (label.isNotBlank()) allStringsSet.add(label)
        }
        val strings = allStringsSet.toList()
        val stringIndex = strings.withIndex().associate { it.value to it.index }

        // Sorted type descriptors
        val typeDescriptors = (listOf("Ljava/lang/Object;", "V") + normalizedClasses.map { it.second })
            .distinct()
            .sortedBy { stringIndex.getValue(it) }
        val typeIndex = typeDescriptors.withIndex().associate { it.value to it.index }

        // Single proto: ()V -> shorty="V", return="V", params=0
        val protoCount = 1
        // Methods: java.lang.Object.<init>()V plus each class's <init>()V
        val methodRefs = mutableListOf<Pair<Int, Int>>() // (classTypeIdx, nameStringIdx)
        methodRefs.add(typeIndex.getValue("Ljava/lang/Object;") to stringIndex.getValue("<init>"))
        normalizedClasses.forEach { (_, desc, _) ->
            methodRefs.add(typeIndex.getValue(desc) to stringIndex.getValue("<init>"))
        }
        // Keep method_ids sorted by (class_idx, name_idx, proto_idx)
        val sortedMethods = methodRefs.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        val methodIndex = sortedMethods.withIndex().associate { it.value to it.index }

        val headerSize = 0x70
        val stringIdsOff = headerSize
        val typeIdsOff = stringIdsOff + strings.size * 4
        val protoIdsOff = typeIdsOff + typeDescriptors.size * 4
        val fieldIdsOff = protoIdsOff + protoCount * 12
        val methodIdsOff = fieldIdsOff
        val classDefsOff = methodIdsOff + sortedMethods.size * 8
        val dataStartOff = align4(classDefsOff + normalizedClasses.size * 32)

        val dataBuf = ByteArrayOutputStream()
        fun currentDataOff(): Int = dataStartOff + dataBuf.size()
        fun alignData4() {
            while (currentDataOff() % 4 != 0) dataBuf.write(0)
        }

        // 1. Write string_data_item entries
        val stringDataOffsets = IntArray(strings.size)
        strings.forEachIndexed { idx, s ->
            stringDataOffsets[idx] = currentDataOff()
            val utf8 = s.toByteArray(Charsets.UTF_8)
            writeUleb128(dataBuf, s.length)
            dataBuf.write(utf8)
            dataBuf.write(0)
        }

        // 2. Write code_item for <init>()V for each class
        val codeItemOffsets = IntArray(normalizedClasses.size)
        normalizedClasses.forEachIndexed { idx, _ ->
            alignData4()
            codeItemOffsets[idx] = currentDataOff()
            // registers_size=1, ins_size=1, outs_size=1, tries_size=0, debug_info_off=0, insns_size=4
            writeUShort(dataBuf, 1) // registers_size
            writeUShort(dataBuf, 1) // ins_size
            writeUShort(dataBuf, 1) // outs_size
            writeUShort(dataBuf, 0) // tries_size
            writeInt(dataBuf, 0)    // debug_info_off
            writeInt(dataBuf, 4)    // insns_size in 16-bit code units
            val objInitMethodIdx = methodIndex.getValue(
                typeIndex.getValue("Ljava/lang/Object;") to stringIndex.getValue("<init>")
            )
            // invoke-direct {p0}, Ljava/lang/Object;-><init>()V  (0x70, 0x10, methodIdx, 0x0000)
            writeUShort(dataBuf, 0x1070)
            writeUShort(dataBuf, objInitMethodIdx)
            writeUShort(dataBuf, 0x0000)
            // return-void (0x000e)
            writeUShort(dataBuf, 0x000E)
        }

        // 3. Write class_data_item for each class (1 direct method: <init>()V)
        val classDataOffsets = IntArray(normalizedClasses.size)
        normalizedClasses.forEachIndexed { idx, (_, desc, _) ->
            classDataOffsets[idx] = currentDataOff()
            writeUleb128(dataBuf, 0) // static_fields_size
            writeUleb128(dataBuf, 0) // instance_fields_size
            writeUleb128(dataBuf, 1) // direct_methods_size
            writeUleb128(dataBuf, 0) // virtual_methods_size

            val ownMethodIdx = methodIndex.getValue(typeIndex.getValue(desc) to stringIndex.getValue("<init>"))
            writeUleb128(dataBuf, ownMethodIdx)          // method_idx_diff
            writeUleb128(dataBuf, 0x10001)               // ACC_PUBLIC | ACC_CONSTRUCTOR
            writeUleb128(dataBuf, codeItemOffsets[idx])  // code_off
        }

        // 4. Write map_list at 4-byte aligned offset
        alignData4()
        val mapOff = currentDataOff()
        val mapEntries = listOf(
            Triple(0x0000, 1, 0),
            Triple(0x0001, strings.size, stringIdsOff),
            Triple(0x0002, typeDescriptors.size, typeIdsOff),
            Triple(0x0003, protoCount, protoIdsOff),
            Triple(0x0005, sortedMethods.size, methodIdsOff),
            Triple(0x0006, normalizedClasses.size, classDefsOff),
            Triple(0x2002, strings.size, stringDataOffsets[0]),
            Triple(0x2001, normalizedClasses.size, codeItemOffsets[0]),
            Triple(0x2000, normalizedClasses.size, classDataOffsets[0]),
            Triple(0x1000, 1, mapOff)
        )
        writeInt(dataBuf, mapEntries.size)
        mapEntries.forEach { (type, count, off) ->
            writeUShort(dataBuf, type)
            writeUShort(dataBuf, 0)
            writeInt(dataBuf, count)
            writeInt(dataBuf, off)
        }

        val dataBytes = dataBuf.toByteArray()
        val fileSize = dataStartOff + dataBytes.size
        val dataSize = fileSize - dataStartOff

        val dex = ByteArray(fileSize)
        val bb = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)

        // Header
        "dex\n035\u0000".toByteArray(Charsets.US_ASCII).copyInto(dex, 0)
        bb.putInt(32, fileSize)
        bb.putInt(36, headerSize)
        bb.putInt(40, 0x12345678) // ENDIAN_CONSTANT
        bb.putInt(44, 0) // link_size
        bb.putInt(48, 0) // link_off
        bb.putInt(52, mapOff)
        bb.putInt(56, strings.size)
        bb.putInt(60, stringIdsOff)
        bb.putInt(64, typeDescriptors.size)
        bb.putInt(68, typeIdsOff)
        bb.putInt(72, protoCount)
        bb.putInt(76, protoIdsOff)
        bb.putInt(80, 0) // field_ids_size
        bb.putInt(84, fieldIdsOff)
        bb.putInt(88, sortedMethods.size)
        bb.putInt(92, methodIdsOff)
        bb.putInt(96, normalizedClasses.size)
        bb.putInt(100, classDefsOff)
        bb.putInt(104, dataSize)
        bb.putInt(108, dataStartOff)

        // string_ids
        bb.position(stringIdsOff)
        stringDataOffsets.forEach { bb.putInt(it) }

        // type_ids
        bb.position(typeIdsOff)
        typeDescriptors.forEach { bb.putInt(stringIndex.getValue(it)) }

        // proto_ids: ()V
        bb.position(protoIdsOff)
        bb.putInt(stringIndex.getValue("V")) // shorty_idx
        bb.putInt(typeIndex.getValue("V"))   // return_type_idx
        bb.putInt(0)                         // parameters_off

        // method_ids
        bb.position(methodIdsOff)
        sortedMethods.forEach { (clsTypeIdx, nameStrIdx) ->
            bb.putShort(clsTypeIdx.toShort())
            bb.putShort(0.toShort()) // proto_idx
            bb.putInt(nameStrIdx)
        }

        // class_defs
        bb.position(classDefsOff)
        val superTypeIdx = typeIndex.getValue("Ljava/lang/Object;")
        normalizedClasses.forEachIndexed { idx, (name, desc, _) ->
            bb.putInt(typeIndex.getValue(desc))        // class_idx
            bb.putInt(0x0001)                          // access_flags: ACC_PUBLIC
            bb.putInt(superTypeIdx)                    // superclass_idx
            bb.putInt(0)                               // interfaces_off
            bb.putInt(stringIndex.getValue("$name.kt")) // source_file_idx
            bb.putInt(0)                               // annotations_off
            bb.putInt(classDataOffsets[idx])           // class_data_off
            bb.putInt(0)                               // static_values_off
        }

        // data section
        dataBytes.copyInto(dex, dataStartOff)

        // SHA-1 signature over [32..fileSize)
        val sha1 = MessageDigest.getInstance("SHA-1").digest(dex.copyOfRange(32, dex.size))
        sha1.copyInto(dex, 12)

        // Adler32 checksum over [12..fileSize)
        val adler = Adler32()
        adler.update(dex, 12, dex.size - 12)
        bb.putInt(8, adler.value.toInt())

        return DexCompileResult(
            dexBytes = dex,
            classCount = normalizedClasses.size,
            methodCount = sortedMethods.size,
            fieldCount = 0,
            stringCount = strings.size
        )
    }

    private fun align4(v: Int): Int = (v + 3) and 3.inv()

    private fun writeUShort(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun writeInt(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun writeUleb128(out: ByteArrayOutputStream, valueIn: Int) {
        var value = valueIn
        while (true) {
            var b = value and 0x7F
            value = value ushr 7
            if (value != 0) b = b or 0x80
            out.write(b)
            if (value == 0) break
        }
    }
}
