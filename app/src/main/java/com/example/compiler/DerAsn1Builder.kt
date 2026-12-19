package com.example.compiler

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyPair
import java.security.PrivateKey
import java.security.Signature
import java.util.Date
import java.util.TimeZone
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Pure-Kotlin ASN.1 DER encoder for generating valid X.509 v3 self-signed certificates
 * and PKCS#7 SignedData blobs (META-INF/CERT.RSA) without relying on internal sun.security APIs.
 */
object DerAsn1Builder {

    fun tag(tagByte: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tagByte)
        writeLength(out, content.size)
        out.write(content)
        return out.toByteArray()
    }

    fun sequence(vararg items: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        items.forEach { body.write(it) }
        return tag(0x30, body.toByteArray())
    }

    fun set(vararg items: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        items.forEach { body.write(it) }
        return tag(0x31, body.toByteArray())
    }

    fun explicitTag(tagNumber: Int, content: ByteArray): ByteArray {
        return tag(0xA0 or (tagNumber and 0x1F), content)
    }

    fun integer(value: BigInteger): ByteArray = tag(0x02, value.toByteArray())

    fun integer(value: Long): ByteArray = integer(BigInteger.valueOf(value))

    fun bitString(bytes: ByteArray, unusedBits: Int = 0): ByteArray {
        val out = ByteArrayOutputStream(bytes.size + 1)
        out.write(unusedBits)
        out.write(bytes)
        return tag(0x03, out.toByteArray())
    }

    fun octetString(bytes: ByteArray): ByteArray = tag(0x04, bytes)

    fun nullValue(): ByteArray = byteArrayOf(0x05, 0x00)

    fun oid(vararg arcs: Int): ByteArray {
        require(arcs.size >= 2)
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            writeBase128(out, arcs[i])
        }
        return tag(0x06, out.toByteArray())
    }

    fun utf8String(s: String): ByteArray = tag(0x0C, s.toByteArray(Charsets.UTF_8))

    fun printableString(s: String): ByteArray = tag(0x13, s.toByteArray(Charsets.US_ASCII))

    fun utcTime(date: Date): ByteArray {
        val sdf = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return tag(0x17, sdf.format(date).toByteArray(Charsets.US_ASCII))
    }

    fun generalizedTime(date: Date): ByteArray {
        val sdf = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return tag(0x18, sdf.format(date).toByteArray(Charsets.US_ASCII))
    }

    fun x509Time(date: Date): ByteArray {
        val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            time = date
        }
        return if (cal.get(java.util.Calendar.YEAR) < 2050) {
            utcTime(date)
        } else {
            generalizedTime(date)
        }
    }

    private fun writeLength(out: ByteArrayOutputStream, len: Int) {
        if (len < 128) {
            out.write(len)
        } else {
            val bytes = mutableListOf<Int>()
            var n = len
            while (n > 0) {
                bytes.add(0, n and 0xFF)
                n = n ushr 8
            }
            out.write(0x80 or bytes.size)
            bytes.forEach { out.write(it) }
        }
    }

    private fun writeBase128(out: ByteArrayOutputStream, value: Int) {
        if (value == 0) {
            out.write(0)
            return
        }
        val stack = mutableListOf<Int>()
        var v = value
        while (v > 0) {
            stack.add(0, v and 0x7F)
            v = v ushr 7
        }
        for (i in stack.indices) {
            val b = if (i < stack.lastIndex) stack[i] or 0x80 else stack[i]
            out.write(b)
        }
    }

    // Standard OIDs
    val OID_SHA256_WITH_RSA = oid(1, 2, 840, 113549, 1, 1, 11)
    val OID_RSA_ENCRYPTION = oid(1, 2, 840, 113549, 1, 1, 1)
    val OID_SHA256 = oid(2, 16, 840, 1, 101, 3, 4, 2, 1)
    val OID_PKCS7_DATA = oid(1, 2, 840, 113549, 1, 7, 1)
    val OID_PKCS7_SIGNED_DATA = oid(1, 2, 840, 113549, 1, 7, 2)
    val OID_CN = oid(2, 5, 4, 3)
    val OID_O = oid(2, 5, 4, 10)
    val OID_OU = oid(2, 5, 4, 11)

    fun buildX509Name(commonName: String, org: String = "KotlinDroid"): ByteArray {
        val cnRdn = set(sequence(OID_CN, utf8String(commonName)))
        val orgRdn = set(sequence(OID_O, utf8String(org)))
        return sequence(orgRdn, cnRdn)
    }

    /**
     * Generates a valid DER-encoded X.509 v3 self-signed certificate for the given RSA KeyPair.
     */
    fun generateSelfSignedX509Cert(
        keyPair: KeyPair,
        commonName: String = "Android Debug",
        serialNumber: BigInteger = BigInteger.valueOf(System.currentTimeMillis() and 0x7FFFFFFFL)
    ): ByteArray {
        val now = Date(System.currentTimeMillis() - 86_400_000L) // 1 day back for clock skew
        val notAfter = Date(now.time + 365L * 25L * 86_400_000L) // +25 years

        val algId = sequence(OID_SHA256_WITH_RSA, nullValue())
        val issuer = buildX509Name(commonName)
        val validity = sequence(x509Time(now), x509Time(notAfter))
        val subjectPublicKeyInfo = keyPair.public.encoded // Already DER SubjectPublicKeyInfo

        val tbsCert = sequence(
            explicitTag(0, integer(2)), // v3 (2)
            integer(serialNumber),
            algId,
            issuer,
            validity,
            issuer, // self-signed: subject == issuer
            subjectPublicKeyInfo
        )

        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(keyPair.private)
            update(tbsCert)
        }.sign()

        return sequence(tbsCert, algId, bitString(sig))
    }

    /**
     * Generates a valid DER-encoded PKCS#7 SignedData block (for META-INF/CERT.RSA)
     * signing [certSfBytes] with [privateKey] and embedding [x509CertDer].
     */
    fun generatePkcs7SignedData(
        certSfBytes: ByteArray,
        privateKey: PrivateKey,
        x509CertDer: ByteArray,
        issuerCommonName: String = "Android Debug",
        serialNumber: BigInteger
    ): ByteArray {
        val sha256AlgId = sequence(OID_SHA256, nullValue())
        val rsaEncryptionAlgId = sequence(OID_RSA_ENCRYPTION, nullValue())

        val signatureBytes = Signature.getInstance("SHA256withRSA").apply {
            initSign(privateKey)
            update(certSfBytes)
        }.sign()

        val issuerAndSerial = sequence(
            buildX509Name(issuerCommonName),
            integer(serialNumber)
        )

        val signerInfo = sequence(
            integer(1), // version 1
            issuerAndSerial,
            sha256AlgId,
            rsaEncryptionAlgId,
            octetString(signatureBytes)
        )

        val signedData = sequence(
            integer(1), // version 1
            set(sha256AlgId),
            sequence(OID_PKCS7_DATA), // detached contentInfo
            explicitTag(0, x509CertDer),
            set(signerInfo)
        )

        return sequence(
            OID_PKCS7_SIGNED_DATA,
            explicitTag(0, signedData)
        )
    }
}
