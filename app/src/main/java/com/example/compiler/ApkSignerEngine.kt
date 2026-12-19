package com.example.compiler

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Pure-Kotlin 4-byte ZipAlign + APK v1 (JAR) + APK Signature Scheme v2 Signer.
 * Zero external binaries or Android SDK tools required.
 */
object ApkSignerEngine {

    private const val APK_SIG_BLOCK_MAGIC_LO = 0x20676953204B5041L // "APK Sig " little-endian
    private const val APK_SIG_BLOCK_MAGIC_HI = 0x3234206B636F6C42L // "Block 42" little-endian
    private const val APK_SIGNATURE_SCHEME_V2_BLOCK_ID = 0x7109871a
    private const val V2_SIG_ALG_RSA_PKCS1_V1_5_SHA256 = 0x0103
    private const val CHUNK_SIZE_BYTES = 1024 * 1024 // 1 MiB

    data class SigningIdentity(
        val keyPair: KeyPair,
        val certDer: ByteArray,
        val serialNumber: BigInteger,
        val commonName: String
    )

    data class ApkEntryInput(
        val path: String,
        val data: ByteArray,
        val compress: Boolean = true
    )

    /**
     * Loads or generates a persistent RSA-2048 signing keypair + X.509 v3 cert for debug/release.
     * Persisting in filesDir ensures repeated builds of the user's app share the same certificate
     * so Android allows updating the installed app cleanly.
     */
    fun getOrCreateSigningIdentity(context: Context?, isRelease: Boolean): SigningIdentity {
        val cn = if (isRelease) "KotlinDroid Release" else "Android Debug"
        val prefix = if (isRelease) "release" else "debug"

        if (context != null) {
            try {
                val keyDir = File(context.filesDir, "signing_keys").apply { mkdirs() }
                val privFile = File(keyDir, "${prefix}_priv.pk8")
                val pubFile = File(keyDir, "${prefix}_pub.x509")
                val certFile = File(keyDir, "${prefix}_cert.der")
                val serialFile = File(keyDir, "${prefix}_serial.txt")

                if (privFile.exists() && pubFile.exists() && certFile.exists() && serialFile.exists()) {
                    val kf = KeyFactory.getInstance("RSA")
                    val priv: PrivateKey = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                    val pub: PublicKey = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                    val certDer = certFile.readBytes()
                    val serial = BigInteger(serialFile.readText().trim())
                    return SigningIdentity(KeyPair(pub, priv), certDer, serial, cn)
                }

                val generated = generateNewIdentity(cn)
                privFile.writeBytes(generated.keyPair.private.encoded)
                pubFile.writeBytes(generated.keyPair.public.encoded)
                certFile.writeBytes(generated.certDer)
                serialFile.writeText(generated.serialNumber.toString())
                return generated
            } catch (_: Exception) {
                // Fall through to ephemeral generation
            }
        }
        return generateNewIdentity(cn)
    }

    fun generateNewIdentity(commonName: String = "Android Debug"): SigningIdentity {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val kp = kpg.generateKeyPair()
        val serial = BigInteger.valueOf((System.currentTimeMillis() and 0x7FFFFFFFL).coerceAtLeast(1L))
        val certDer = DerAsn1Builder.generateSelfSignedX509Cert(kp, commonName, serial)
        return SigningIdentity(kp, certDer, serial, commonName)
    }

    /**
     * Packages all [entries], applies 4-byte ZipAlignment, adds v1 JAR signatures (MANIFEST.MF,
     * CERT.SF, CERT.RSA), and injects a valid APK Signature Scheme v2 block.
     */
    fun packageAndSignApk(
        entries: List<ApkEntryInput>,
        identity: SigningIdentity
    ): ByteArray {
        // 1. Build v1 JAR signature files
        val manifestSb = StringBuilder()
        manifestSb.append("Manifest-Version: 1.0\r\n")
        manifestSb.append("Created-By: KotlinDroid Offline APK Builder 2.0\r\n\r\n")

        val certSfEntries = StringBuilder()
        val mdSha256 = MessageDigest.getInstance("SHA-256")

        val uniqueEntries = entries.associateBy { it.path }.values.toList()
        for (entry in uniqueEntries) {
            val entryDigest = base64NoWrap(mdSha256.digest(entry.data))
            val section = "Name: ${entry.path}\r\nSHA-256-Digest: $entryDigest\r\n\r\n"
            manifestSb.append(section)

            val sectionDigest = base64NoWrap(mdSha256.digest(section.toByteArray(Charsets.UTF_8)))
            certSfEntries.append("Name: ${entry.path}\r\nSHA-256-Digest: $sectionDigest\r\n\r\n")
        }

        val manifestBytes = manifestSb.toString().toByteArray(Charsets.UTF_8)
        val manifestDigest = base64NoWrap(mdSha256.digest(manifestBytes))

        // Compute SHA-256-Digest-Manifest-Main-Attributes
        val mainAttrs = "Manifest-Version: 1.0\r\nCreated-By: KotlinDroid Offline APK Builder 2.0\r\n\r\n"
        val mainAttrsDigest = base64NoWrap(mdSha256.digest(mainAttrs.toByteArray(Charsets.UTF_8)))

        val certSfSb = StringBuilder()
        certSfSb.append("Signature-Version: 1.0\r\n")
        certSfSb.append("Created-By: KotlinDroid ApkSigner\r\n")
        certSfSb.append("SHA-256-Digest-Manifest: $manifestDigest\r\n")
        certSfSb.append("SHA-256-Digest-Manifest-Main-Attributes: $mainAttrsDigest\r\n\r\n")
        certSfSb.append(certSfEntries)
        val certSfBytes = certSfSb.toString().toByteArray(Charsets.UTF_8)

        val certRsaBytes = DerAsn1Builder.generatePkcs7SignedData(
            certSfBytes = certSfBytes,
            privateKey = identity.keyPair.private,
            x509CertDer = identity.certDer,
            issuerCommonName = identity.commonName,
            serialNumber = identity.serialNumber
        )

        val allEntries = uniqueEntries + listOf(
            ApkEntryInput("META-INF/MANIFEST.MF", manifestBytes, compress = true),
            ApkEntryInput("META-INF/CERT.SF", certSfBytes, compress = true),
            ApkEntryInput("META-INF/CERT.RSA", certRsaBytes, compress = true)
        )

        // 2. Write 4-byte aligned ZIP layout
        val zipLayout = buildAlignedZip(allEntries)

        // 3. Compute APK Signature Scheme v2 digests over:
        //    [0 .. cdOffset), [cdOffset .. eocdOffset), [eocdOffset .. end)
        val contentDigest = computeV2ContentDigest(
            zipBytes = zipLayout.zipBytes,
            cdOffset = zipLayout.cdOffset,
            eocdOffset = zipLayout.eocdOffset
        )

        // 4. Build APK Signing Block
        val sigBlock = buildV2SigningBlock(contentDigest, identity)

        // 5. Splice Signing Block before Central Directory & patch EOCD.centralDirOffset
        val finalOut = ByteArrayOutputStream(zipLayout.zipBytes.size + sigBlock.size)
        // Part 1: Entries [0 .. cdOffset)
        finalOut.write(zipLayout.zipBytes, 0, zipLayout.cdOffset)
        // Part 2: APK Signing Block
        finalOut.write(sigBlock)
        // Part 3: Central Directory
        val cdSize = zipLayout.eocdOffset - zipLayout.cdOffset
        finalOut.write(zipLayout.zipBytes, zipLayout.cdOffset, cdSize)
        // Part 4: Patched EOCD with updated centralDirOffset = cdOffset + sigBlock.size
        val patchedEocd = zipLayout.zipBytes.copyOfRange(zipLayout.eocdOffset, zipLayout.zipBytes.size)
        val newCdOffset = zipLayout.cdOffset + sigBlock.size
        ByteBuffer.wrap(patchedEocd, 16, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(newCdOffset)
        finalOut.write(patchedEocd)

        return finalOut.toByteArray()
    }

    private data class ZipLayout(
        val zipBytes: ByteArray,
        val cdOffset: Int,
        val eocdOffset: Int
    )

    private data class WrittenEntryMeta(
        val nameBytes: ByteArray,
        val method: Int,
        val crc: Long,
        val compressedSize: Int,
        val uncompressedSize: Int,
        val localHeaderOffset: Int
    )

    private fun buildAlignedZip(entries: List<ApkEntryInput>): ZipLayout {
        val out = ByteArrayOutputStream()
        val metas = mutableListOf<WrittenEntryMeta>()

        for (entry in entries) {
            val nameBytes = entry.path.toByteArray(Charsets.UTF_8)
            val crc32 = CRC32().apply { update(entry.data) }.value

            val compressedData: ByteArray
            val method: Int
            if (entry.compress && entry.data.size > 64) {
                val deflated = rawDeflate(entry.data)
                if (deflated.size < entry.data.size) {
                    compressedData = deflated
                    method = 8 // DEFLATED
                } else {
                    compressedData = entry.data
                    method = 0 // STORED
                }
            } else {
                compressedData = entry.data
                method = 0 // STORED
            }

            val localOffset = out.size()
            // Ensure 4-byte alignment for STORED entries (critical for resources.arsc & native libs on Android 11+)
            val extraLen = if (method == 0) {
                val dataStartWithoutExtra = localOffset + 30 + nameBytes.size
                (4 - (dataStartWithoutExtra % 4)) % 4
            } else {
                0
            }

            // Local File Header (30 bytes)
            val lfh = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN)
            lfh.putInt(0x04034b50) // Signature
            lfh.putShort(20) // Version needed to extract (2.0)
            lfh.putShort(0x0800.toShort()) // UTF-8 filename flag (bit 11)
            lfh.putShort(method.toShort())
            lfh.putShort(0) // Mod time
            lfh.putShort(0x5421.toShort()) // Mod date
            lfh.putInt(crc32.toInt())
            lfh.putInt(compressedData.size)
            lfh.putInt(entry.data.size)
            lfh.putShort(nameBytes.size.toShort())
            lfh.putShort(extraLen.toShort())
            out.write(lfh.array())
            out.write(nameBytes)
            if (extraLen > 0) {
                out.write(ByteArray(extraLen))
            }
            out.write(compressedData)

            metas.add(
                WrittenEntryMeta(
                    nameBytes = nameBytes,
                    method = method,
                    crc = crc32,
                    compressedSize = compressedData.size,
                    uncompressedSize = entry.data.size,
                    localHeaderOffset = localOffset
                )
            )
        }

        val cdOffset = out.size()
        for (m in metas) {
            val cdh = ByteBuffer.allocate(46).order(ByteOrder.LITTLE_ENDIAN)
            cdh.putInt(0x02014b50) // Central File Header signature
            cdh.putShort(20) // Version made by
            cdh.putShort(20) // Version needed
            cdh.putShort(0x0800.toShort()) // UTF-8 flag
            cdh.putShort(m.method.toShort())
            cdh.putShort(0) // Mod time
            cdh.putShort(0x5421.toShort()) // Mod date
            cdh.putInt(m.crc.toInt())
            cdh.putInt(m.compressedSize)
            cdh.putInt(m.uncompressedSize)
            cdh.putShort(m.nameBytes.size.toShort())
            cdh.putShort(0) // Extra len
            cdh.putShort(0) // Comment len
            cdh.putShort(0) // Disk start
            cdh.putShort(0) // Internal attrs
            cdh.putInt(0) // External attrs
            cdh.putInt(m.localHeaderOffset)
            out.write(cdh.array())
            out.write(m.nameBytes)
        }

        val eocdOffset = out.size()
        val cdSize = eocdOffset - cdOffset
        val eocd = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
        eocd.putInt(0x06054b50) // EOCD signature
        eocd.putShort(0) // Disk number
        eocd.putShort(0) // Start disk
        eocd.putShort(metas.size.toShort())
        eocd.putShort(metas.size.toShort())
        eocd.putInt(cdSize)
        eocd.putInt(cdOffset)
        eocd.putShort(0) // Comment len
        out.write(eocd.array())

        return ZipLayout(out.toByteArray(), cdOffset, eocdOffset)
    }

    private fun rawDeflate(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(input.size)
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        try {
            deflater.setInput(input)
            deflater.finish()
            val buf = ByteArray(8192)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                if (count == 0) break
                out.write(buf, 0, count)
            }
        } finally {
            deflater.end()
        }
        return out.toByteArray()
    }

    /**
     * Computes the APK Signature Scheme v2 SHA-256 content digest across 1 MiB chunks
     * of: (1) ZIP entries, (2) Central Directory, and (3) EOCD.
     */
    fun computeV2ContentDigest(zipBytes: ByteArray, cdOffset: Int, eocdOffset: Int): ByteArray {
        val sectionRanges = listOf(
            0 until cdOffset,
            cdOffset until eocdOffset,
            eocdOffset until zipBytes.size
        )

        val chunkDigests = mutableListOf<ByteArray>()
        val md = MessageDigest.getInstance("SHA-256")
        val prefix = ByteArray(5)

        for (range in sectionRanges) {
            var pos = range.first
            val end = range.last + 1
            while (pos < end) {
                val chunkLen = minOf(CHUNK_SIZE_BYTES, end - pos)
                md.reset()
                prefix[0] = 0xa5.toByte()
                ByteBuffer.wrap(prefix, 1, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(chunkLen)
                md.update(prefix)
                md.update(zipBytes, pos, chunkLen)
                chunkDigests.add(md.digest())
                pos += chunkLen
            }
        }

        md.reset()
        prefix[0] = 0x5a.toByte()
        ByteBuffer.wrap(prefix, 1, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(chunkDigests.size)
        md.update(prefix)
        for (cd in chunkDigests) {
            md.update(cd)
        }
        return md.digest()
    }

    private fun buildV2SigningBlock(contentDigest: ByteArray, identity: SigningIdentity): ByteArray {
        // digest entry: uint32 sigAlgId, lenPrefixed(digest)
        val digestEntry = ByteArrayOutputStream().apply {
            writeIntLE(V2_SIG_ALG_RSA_PKCS1_V1_5_SHA256)
            writeLenPrefixed(contentDigest)
        }.toByteArray()
        val digestsSeq = lenPrefixed(lenPrefixed(digestEntry))

        // certificates sequence
        val certsSeq = lenPrefixed(lenPrefixed(identity.certDer))

        // additional attributes (empty)
        val attrsSeq = lenPrefixed(ByteArray(0))

        // signedData = digests + certs + additionalAttributes
        val signedData = ByteArrayOutputStream().apply {
            write(digestsSeq)
            write(certsSeq)
            write(attrsSeq)
        }.toByteArray()

        // Sign signedData with SHA256withRSA
        val signatureBytes = Signature.getInstance("SHA256withRSA").apply {
            initSign(identity.keyPair.private)
            update(signedData)
        }.sign()

        val sigEntry = ByteArrayOutputStream().apply {
            writeIntLE(V2_SIG_ALG_RSA_PKCS1_V1_5_SHA256)
            writeLenPrefixed(signatureBytes)
        }.toByteArray()
        val signaturesSeq = lenPrefixed(lenPrefixed(sigEntry))

        val publicKeyBytes = identity.keyPair.public.encoded

        val signer = ByteArrayOutputStream().apply {
            writeLenPrefixed(signedData)
            write(signaturesSeq)
            writeLenPrefixed(publicKeyBytes)
        }.toByteArray()

        val signers = lenPrefixed(lenPrefixed(signer))

        // ID-value pair: uint64 pairSize (4 + signers.size), uint32 id, signers
        val pairSize = 4L + signers.size.toLong()
        // APK Signing Block:
        // uint64 sizeOfBlock (excluding first 8 bytes) = 8 + 4 + signers.size + 8 + 16
        val blockBodySize = 8L + 4L + signers.size.toLong()
        val sizeOfBlockMinusFirst8 = blockBodySize + 8L + 16L

        val block = ByteBuffer.allocate((8L + sizeOfBlockMinusFirst8).toInt()).order(ByteOrder.LITTLE_ENDIAN)
        block.putLong(sizeOfBlockMinusFirst8)
        block.putLong(pairSize)
        block.putInt(APK_SIGNATURE_SCHEME_V2_BLOCK_ID)
        block.put(signers)
        block.putLong(sizeOfBlockMinusFirst8)
        block.putLong(APK_SIG_BLOCK_MAGIC_LO)
        block.putLong(APK_SIG_BLOCK_MAGIC_HI)
        return block.array()
    }

    private fun lenPrefixed(data: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(4 + data.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(data.size)
        buf.put(data)
        return buf.array()
    }

    private fun ByteArrayOutputStream.writeIntLE(v: Int) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v)
        write(buf.array())
    }

    private fun ByteArrayOutputStream.writeLenPrefixed(data: ByteArray) {
        writeIntLE(data.size)
        write(data)
    }

    private fun base64NoWrap(bytes: ByteArray): String {
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val n = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(table[(n ushr 18) and 0x3F])
            sb.append(table[(n ushr 12) and 0x3F])
            sb.append(if (hasB1) table[(n ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) table[n and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }
}
