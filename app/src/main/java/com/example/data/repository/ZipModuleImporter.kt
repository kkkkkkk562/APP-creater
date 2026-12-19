package com.example.data.repository

import com.example.compiler.RealApkBuilder
import com.example.compiler.RealDexCompiler
import com.example.data.model.ModuleType
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ImportedModuleResult(
    val module: ProjectModule,
    val extractedFiles: List<ProjectFile>,
    val logs: List<String>
)

object ZipModuleImporter {

    /**
     * Unzips an InputStream representing a .zip, .aar, or .jar offline
     * and constructs a ProjectModule along with its extracted code/asset files.
     */
    fun importArchive(
        archiveName: String,
        inputStream: InputStream,
        customModuleName: String? = null
    ): ImportedModuleResult {
        val extractedFiles = mutableListOf<ProjectFile>()
        val logs = mutableListOf<String>()

        val rawArchiveBytes = try {
            inputStream.readBytes()
        } catch (e: Exception) {
            ByteArray(0)
        }

        val cleanName = (customModuleName ?: archiveName.substringBeforeLast('.'))
            .replace("[^a-zA-Z0-9_-]".toRegex(), "_")
            .ifBlank { "imported_module" }
        val extension = archiveName.substringAfterLast('.', "").lowercase()
            .ifBlank { "zip" }

        var hasManifest = false
        var hasCargo = false
        var hasCMake = false
        var hasVoxel = false
        var hasJava = false
        var hasJar = false
        var hasClass = false
        var hasKotlin = false
        var totalBytes = 0L

        logs.add("Opening archive: $archiveName (${extension.uppercase()})")

        try {
            ZipInputStream(ByteArrayInputStream(rawArchiveBytes)).use { zipIn ->
            var entry = zipIn.nextEntry
            val buffer = ByteArray(4096)

            while (entry != null) {
                val rawName = entry.name
                val entryName = rawName.replace('\\', '/').trimStart('/')
                val isSafeEntry = entryName.isNotBlank() &&
                    !entryName.endsWith("/") &&
                    entryName.split('/').none { it == ".." }
                if (!entry.isDirectory && isSafeEntry) {
                    val byteStream = java.io.ByteArrayOutputStream()
                    var read: Int
                    while (zipIn.read(buffer).also { read = it } != -1) {
                        byteStream.write(buffer, 0, read)
                        totalBytes += read
                    }
                    val rawBytes = byteStream.toByteArray()

                    if (entryName.endsWith("AndroidManifest.xml")) hasManifest = true
                    if (entryName.endsWith("Cargo.toml")) hasCargo = true
                    if (entryName.endsWith("CMakeLists.txt")) hasCMake = true
                    if (entryName.endsWith("voxel_config.json") || entryName.contains("VoxelGameEngine")) hasVoxel = true
                    if (entryName.endsWith(".java", ignoreCase = true)) hasJava = true
                    if (entryName.endsWith(".kt", ignoreCase = true)) hasKotlin = true
                    if (entryName.endsWith(".jar", ignoreCase = true)) hasJar = true
                    if (entryName.endsWith(".class", ignoreCase = true)) hasClass = true

                    val isText = isTextFile(entryName)
                    val isDexOrElf = entryName.endsWith(".dex", ignoreCase = true) ||
                        (entryName.endsWith(".so", ignoreCase = true) && isElfHeader(rawBytes))
                    val contentString = when {
                        isDexOrElf -> RealApkBuilder.encodeBinaryContent(rawBytes)
                        isText -> try {
                            String(rawBytes, Charsets.UTF_8)
                        } catch (e: Exception) {
                            "// Binary content: ${rawBytes.size} bytes"
                        }
                        else -> "// Binary module asset (${rawBytes.size} bytes)"
                    }

                    val filePath = "modules/$cleanName/$entryName"
                    extractedFiles.add(
                        ProjectFile(
                            path = filePath,
                            name = entryName.substringAfterLast('/'),
                            content = contentString,
                            isFolder = false,
                            module = cleanName,
                            isBinary = !isText
                        )
                    )
                    logs.add("  -> Extracted: $entryName (${rawBytes.size} bytes)")
                }
                zipIn.closeEntry()
                entry = zipIn.nextEntry
            }
            }
        } catch (e: Exception) {
            logs.add("[WARN] Zip parser warning: ${e.message}")
        }

        // If not a standard zip or single file (e.g. standalone .dex or .so)
        if (extractedFiles.isEmpty() && rawArchiveBytes.isNotEmpty()) {
            val isText = isTextFile(archiveName)
            val isDexOrElf = archiveName.endsWith(".dex", ignoreCase = true) ||
                isDexHeader(rawArchiveBytes) ||
                (archiveName.endsWith(".so", ignoreCase = true) && isElfHeader(rawArchiveBytes))
            val contentString = when {
                isDexOrElf -> RealApkBuilder.encodeBinaryContent(rawArchiveBytes)
                isText -> try { String(rawArchiveBytes, Charsets.UTF_8) } catch (_: Exception) { "// Binary file" }
                else -> "// Binary module asset (${rawArchiveBytes.size} bytes)"
            }
            extractedFiles.add(
                ProjectFile(
                    path = "modules/$cleanName/$archiveName",
                    name = archiveName,
                    content = contentString,
                    isFolder = false,
                    module = cleanName,
                    isBinary = !isText
                )
            )
            totalBytes = rawArchiveBytes.size.toLong()
            logs.add("  -> Direct file imported: $archiveName ($totalBytes bytes)")
        }

        val hasDex = extractedFiles.any { it.name.endsWith(".dex", ignoreCase = true) }
        val detectedType = when {
            extension == "aar" || hasManifest -> ModuleType.ANDROID_LIBRARY
            hasCargo -> ModuleType.RUST_CRATE
            hasCMake -> ModuleType.CPP_NDK
            hasVoxel -> ModuleType.VOXEL_3D_GAME
            extension == "dex" || hasDex || extension == "jar" || hasJar || hasClass || hasJava || hasKotlin -> ModuleType.JAVA_KOTLIN_LIB
            else -> ModuleType.JAVA_KOTLIN_LIB
        }

        val projectModule = ProjectModule(
            id = "mod_${cleanName.lowercase()}",
            name = cleanName,
            type = detectedType,
            version = "1.0.0",
            description = "Imported from $archiveName (${extractedFiles.size} files, ${totalBytes / 1024} KB)",
            isPreinstalled = false,
            isEnabled = true,
            sourceFormat = ".$extension",
            sizeBytes = if (totalBytes > 0) totalBytes else rawArchiveBytes.size.toLong()
        )

        logs.add("[OK] Imported module '$cleanName' as ${detectedType.displayName}")
        return ImportedModuleResult(projectModule, extractedFiles, logs)
    }

    private fun isDexHeader(bytes: ByteArray): Boolean =
        bytes.size >= 8 && bytes[0] == 'd'.code.toByte() && bytes[1] == 'e'.code.toByte() &&
            bytes[2] == 'x'.code.toByte() && bytes[3] == '\n'.code.toByte()

    private fun isElfHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x7F.toByte() && bytes[1] == 'E'.code.toByte() &&
            bytes[2] == 'L'.code.toByte() && bytes[3] == 'F'.code.toByte()

    private fun isTextFile(filename: String): Boolean {
        val ext = filename.substringAfterLast('.', "").lowercase()
        return ext in listOf("kt", "java", "xml", "gradle", "kts", "cpp", "c", "h", "hpp", "rs", "toml", "txt", "md", "glsl", "json", "properties")
    }

    /**
     * Creates a synthetic offline sample archive bytes for one-click testing
     * Generates complete, functional daily-use modules for Java, Kotlin, Rust, and Native C++.
     */
    fun createSampleArchive(type: ModuleType, name: String): ByteArray {
        val outStream = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(outStream).use { zipOut ->
        val normalized = name.lowercase().replace("_", "-")

        when {
            // === JAVA DAILY MODULES ===
            normalized.contains("json") -> {
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins {
                        `java-library`
                    }
                    java {
                        sourceCompatibility = JavaVersion.VERSION_17
                        targetCompatibility = JavaVersion.VERSION_17
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/java/com/offline/json/SimpleJson.java", """
                    package com.offline.json;

                    import java.util.*;

                    /**
                     * Pure Java JSON parser & serializer (100% offline, zero external dependencies).
                     * Daily utility for parsing, serializing, and inspecting JSON data structures.
                     */
                    public class SimpleJson {
                        public static Map<String, Object> parseObject(String json) {
                            Map<String, Object> map = new LinkedHashMap<>();
                            if (json == null) return map;
                            String trimmed = json.trim();
                            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return map;
                            String body = trimmed.substring(1, trimmed.length() - 1).trim();
                            if (body.isEmpty()) return map;

                            String[] pairs = body.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");
                            for (String pair : pairs) {
                                String[] kv = pair.split(":(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", 2);
                                if (kv.length == 2) {
                                    String k = kv[0].trim().replace("\"", "");
                                    String v = kv[1].trim();
                                    if (v.startsWith("\"") && v.endsWith("\"")) {
                                        map.put(k, v.substring(1, v.length() - 1));
                                    } else if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false")) {
                                        map.put(k, Boolean.parseBoolean(v));
                                    } else {
                                        try {
                                            map.put(k, Long.parseLong(v));
                                        } catch (Exception e) {
                                            map.put(k, v);
                                        }
                                    }
                                }
                            }
                            return map;
                        }

                        public static String toJson(Map<String, Object> map) {
                            StringBuilder sb = new StringBuilder("{");
                            boolean first = true;
                            for (Map.Entry<String, Object> entry : map.entrySet()) {
                                if (!first) sb.append(", ");
                                first = false;
                                sb.append("\"").append(entry.getKey()).append("\": ");
                                Object val = entry.getValue();
                                if (val instanceof String) {
                                    sb.append("\"").append(val).append("\"");
                                } else {
                                    sb.append(val);
                                }
                            }
                            sb.append("}");
                            return sb.toString();
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/java/com/offline/json/JsonObject.java", """
                    package com.offline.json;

                    import java.util.LinkedHashMap;
                    import java.util.Map;

                    public class JsonObject {
                        private final Map<String, Object> data = new LinkedHashMap<>();

                        public JsonObject put(String key, Object value) {
                            data.put(key, value);
                            return this;
                        }

                        public String getString(String key, String def) {
                            Object v = data.get(key);
                            return v != null ? v.toString() : def;
                        }

                        public long getLong(String key, long def) {
                            Object v = data.get(key);
                            if (v instanceof Number) return ((Number) v).longValue();
                            return def;
                        }

                        @Override
                        public String toString() {
                            return SimpleJson.toJson(data);
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Java JSON Parser\n100% offline lightweight JSON parser and serializer with zero external APIs.")
            }

            normalized.contains("date") -> {
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins { `java-library` }
                    java { sourceCompatibility = JavaVersion.VERSION_17 }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/java/com/offline/datetime/DateHelper.java", """
                    package com.offline.datetime;

                    import java.text.SimpleDateFormat;
                    import java.util.Date;
                    import java.util.Locale;
                    import java.util.TimeZone;

                    /**
                     * Pure Java Date & Time utility for daily operations:
                     * ISO-8601 formatting, relative time calculation, leap years, and duration formatting.
                     */
                    public class DateHelper {
                        public static String formatIso8601(long epochMillis) {
                            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
                            return sdf.format(new Date(epochMillis));
                        }

                        public static String getRelativeTime(long timestamp) {
                            long now = System.currentTimeMillis();
                            long diff = now - timestamp;
                            if (diff < 60_000L) return "Just now";
                            if (diff < 3600_000L) return (diff / 60_000L) + " minutes ago";
                            if (diff < 86400_000L) return (diff / 3600_000L) + " hours ago";
                            if (diff < 172800_000L) return "Yesterday";
                            return (diff / 86400_000L) + " days ago";
                        }

                        public static String formatDuration(long millis) {
                            long sec = (millis / 1000) % 60;
                            long min = (millis / (1000 * 60)) % 60;
                            long hrs = (millis / (1000 * 60 * 60));
                            if (hrs > 0) {
                                return String.format(Locale.US, "%02d:%02d:%02d", hrs, min, sec);
                            } else {
                                return String.format(Locale.US, "%02d:%02d", min, sec);
                            }
                        }

                        public static boolean isLeapYear(int year) {
                            return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0);
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Java Date Formatter\nDaily date/time utility module: ISO-8601, relative time, timestamps, and formatting.")
            }

            normalized.contains("crypto") || normalized.contains("aes") -> {
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins { `java-library` }
                    java { sourceCompatibility = JavaVersion.VERSION_17 }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/java/com/offline/crypto/AesSecurity.java", """
                    package com.offline.crypto;

                    import java.security.MessageDigest;
                    import java.security.SecureRandom;
                    import java.util.Base64;
                    import javax.crypto.Cipher;
                    import javax.crypto.spec.IvParameterSpec;
                    import javax.crypto.spec.SecretKeySpec;

                    /**
                     * Pure Java AES-256 Symmetric Security Utility.
                     * 100% offline, zero paid API, uses standard javax.crypto.
                     */
                    public class AesSecurity {
                        private static final String ALGORITHM = "AES/CBC/PKCS5Padding";

                        public static String encrypt(String plainText, String password) throws Exception {
                            byte[] key = MessageDigest.getInstance("SHA-256").digest(password.getBytes("UTF-8"));
                            SecretKeySpec keySpec = new SecretKeySpec(key, "AES");

                            byte[] iv = new byte[16];
                            new SecureRandom().nextBytes(iv);
                            IvParameterSpec ivSpec = new IvParameterSpec(iv);

                            Cipher cipher = Cipher.getInstance(ALGORITHM);
                            cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec);
                            byte[] encrypted = cipher.doFinal(plainText.getBytes("UTF-8"));

                            byte[] combined = new byte[iv.length + encrypted.length];
                            System.arraycopy(iv, 0, combined, 0, iv.length);
                            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);

                            return Base64.getEncoder().encodeToString(combined);
                        }

                        public static String decrypt(String base64Combined, String password) throws Exception {
                            byte[] combined = Base64.getDecoder().decode(base64Combined);
                            byte[] iv = new byte[16];
                            byte[] encrypted = new byte[combined.length - 16];
                            System.arraycopy(combined, 0, iv, 0, 16);
                            System.arraycopy(combined, 16, encrypted, 0, encrypted.length);

                            byte[] key = MessageDigest.getInstance("SHA-256").digest(password.getBytes("UTF-8"));
                            SecretKeySpec keySpec = new SecretKeySpec(key, "AES");
                            IvParameterSpec ivSpec = new IvParameterSpec(iv);

                            Cipher cipher = Cipher.getInstance(ALGORITHM);
                            cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec);
                            return new String(cipher.doFinal(encrypted), "UTF-8");
                        }

                        public static String sha256(String input) throws Exception {
                            MessageDigest md = MessageDigest.getInstance("SHA-256");
                            byte[] hash = md.digest(input.getBytes("UTF-8"));
                            StringBuilder hex = new StringBuilder();
                            for (byte b : hash) {
                                hex.append(String.format("%02x", b));
                            }
                            return hex.toString();
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Java AES Security Module\n100% offline AES-256-CBC symmetric encryption and SHA-256 hashing.")
            }

            normalized.contains("csv") -> {
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins { `java-library` }
                    java { sourceCompatibility = JavaVersion.VERSION_17 }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/java/com/offline/csv/CsvToolkit.java", """
                    package com.offline.csv;

                    import java.util.*;

                    /**
                     * Pure Java CSV parsing and formatting utility for daily table and data handling.
                     * Supports quotes, commas inside fields, and header extraction.
                     */
                    public class CsvToolkit {
                        public static List<List<String>> parseCsv(String content) {
                            List<List<String>> rows = new ArrayList<>();
                            if (content == null || content.isEmpty()) return rows;

                            String[] lines = content.split("\\r?\\n");
                            for (String line : lines) {
                                if (line.trim().isEmpty()) continue;
                                List<String> cells = new ArrayList<>();
                                StringBuilder sb = new StringBuilder();
                                boolean inQuotes = false;
                                for (char c : line.toCharArray()) {
                                    if (c == '\"') {
                                        inQuotes = !inQuotes;
                                    } else if (c == ',' && !inQuotes) {
                                        cells.add(sb.toString().trim());
                                        sb.setLength(0);
                                    } else {
                                        sb.append(c);
                                    }
                                }
                                cells.add(sb.toString().trim());
                                rows.add(cells);
                            }
                            return rows;
                        }

                        public static String toCsvString(List<List<String>> rows) {
                            StringBuilder sb = new StringBuilder();
                            for (List<String> row : rows) {
                                for (int i = 0; i < row.size(); i++) {
                                    if (i > 0) sb.append(",");
                                    String cell = row.get(i);
                                    if (cell.contains(",") || cell.contains("\"")) {
                                        sb.append("\"").append(cell.replace("\"", "\"\"")).append("\"");
                                    } else {
                                        sb.append(cell);
                                    }
                                }
                                sb.append("\n");
                            }
                            return sb.toString();
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Java CSV Toolkit\nLightweight CSV/TSV data processing library for Android.")
            }

            // === KOTLIN DAILY MODULES ===
            normalized.contains("validation") || normalized.contains("validator") -> {
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins { kotlin("jvm") }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/validation/ValidationResult.kt", """
                    package com.offline.validation

                    sealed class ValidationResult {
                        data object Valid : ValidationResult()
                        data class Invalid(val errors: List<String>) : ValidationResult() {
                            val firstError: String get() = errors.firstOrNull() ?: "Validation error"
                        }
                    }

                    data class PasswordScore(
                        val score: Int,
                        val strength: String,
                        val feedback: List<String>
                    )
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/validation/FormValidator.kt", """
                    package com.offline.validation

                    /**
                     * Kotlin daily form validation toolkit.
                     * Validates emails, phones, password entropy, credit cards, and URL formats.
                     */
                    object FormValidator {
                        private val EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}${'$'}".toRegex()
                        private val PHONE_REGEX = "^[+]?[0-9]{9,15}${'$'}".toRegex()

                        fun validateEmail(email: String): ValidationResult {
                            val trimmed = email.trim()
                            return when {
                                trimmed.isEmpty() -> ValidationResult.Invalid(listOf("Email cannot be empty"))
                                !EMAIL_REGEX.matches(trimmed) -> ValidationResult.Invalid(listOf("Invalid email address format"))
                                else -> ValidationResult.Valid
                            }
                        }

                        fun validatePhone(phone: String): ValidationResult {
                            val cleaned = phone.replace("[\\s()-]".toRegex(), "")
                            return when {
                                cleaned.isEmpty() -> ValidationResult.Invalid(listOf("Phone number cannot be empty"))
                                !PHONE_REGEX.matches(cleaned) -> ValidationResult.Invalid(listOf("Invalid phone number format"))
                                else -> ValidationResult.Valid
                            }
                        }

                        fun validatePassword(password: String): PasswordScore {
                            var score = 0
                            val feedback = mutableListOf<String>()

                            if (password.length >= 8) score += 25 else feedback.add("Use at least 8 characters")
                            if (password.any { it.isUpperCase() }) score += 25 else feedback.add("Include an uppercase letter")
                            if (password.any { it.isDigit() }) score += 25 else feedback.add("Include at least one number")
                            if (password.any { !it.isLetterOrDigit() }) score += 25 else feedback.add("Include a special character")

                            val label = when {
                                score >= 100 -> "Strong"
                                score >= 50 -> "Medium"
                                else -> "Weak"
                            }
                            return PasswordScore(score, label, feedback)
                        }

                        fun validateCreditCardLuhn(number: String): Boolean {
                            val digits = number.filter { it.isDigit() }.map { it.digitToInt() }
                            if (digits.size < 13) return false
                            val checksum = digits.reversed().mapIndexed { index, d ->
                                if (index % 2 == 1) {
                                    val doubled = d * 2
                                    if (doubled > 9) doubled - 9 else doubled
                                } else d
                            }.sum()
                            return checksum % 10 == 0
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Kotlin Validation Kit\nDaily form input validation toolkit for Kotlin Android apps.")
            }

            normalized.contains("cache") || normalized.contains("network-cache") -> {
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins { kotlin("jvm") }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/cache/DataResource.kt", """
                    package com.offline.cache

                    sealed interface DataResource<out T> {
                        data class Success<T>(val data: T, val isFromCache: Boolean = false) : DataResource<T>
                        data class Error(val message: String, val cause: Throwable? = null) : DataResource<Nothing>
                        data object Loading : DataResource<Nothing>
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/cache/LruCacheHelper.kt", """
                    package com.offline.cache

                    import java.util.LinkedHashMap

                    /**
                     * Thread-safe in-memory LRU Cache with Time-To-Live (TTL) support for Kotlin.
                     */
                    class LruCacheHelper<K, V>(
                        private val maxEntries: Int = 100,
                        private val defaultTtlMillis: Long = 300_000L
                    ) {
                        private data class CacheEntry<V>(val value: V, val expireAt: Long)

                        private val map = object : LinkedHashMap<K, CacheEntry<V>>(maxEntries, 0.75f, true) {
                            override fun removeEldestEntry(eldest: Map.Entry<K, CacheEntry<V>>?): Boolean {
                                return size > maxEntries
                            }
                        }

                        @Synchronized
                        fun put(key: K, value: V, ttlMillis: Long = defaultTtlMillis) {
                            val expireAt = System.currentTimeMillis() + ttlMillis
                            map[key] = CacheEntry(value, expireAt)
                        }

                        @Synchronized
                        fun get(key: K): V? {
                            val entry = map[key] ?: return null
                            if (System.currentTimeMillis() > entry.expireAt) {
                                map.remove(key)
                                return null
                            }
                            return entry.value
                        }

                        @Synchronized
                        fun clear() = map.clear()

                        @Synchronized
                        fun size(): Int = map.size
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Kotlin Network & Memory Cache\nThread-safe offline LRU cache with TTL expiration and Resource states.")
            }

            normalized.contains("flow") || normalized.contains("async") -> {
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins { kotlin("jvm") }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/async/FlowUtils.kt", """
                    package com.offline.async

                    import kotlinx.coroutines.delay
                    import kotlinx.coroutines.flow.Flow
                    import kotlinx.coroutines.flow.flow

                    /**
                     * Daily reactive coroutine flow helpers: ticker, debounce, and retry.
                     */
                    object FlowUtils {
                        fun tickerFlow(periodMillis: Long, initialDelayMillis: Long = 0L): Flow<Long> = flow {
                            if (initialDelayMillis > 0) delay(initialDelayMillis)
                            var count = 0L
                            while (true) {
                                emit(count++)
                                delay(periodMillis)
                            }
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Kotlin Async Flow Utilities\nReactive Coroutine Flow helpers for Android apps.")
            }

            // === RUST DAILY MODULES ===
            (type == ModuleType.RUST_CRATE && !normalized.contains("hasher") && !normalized.contains("hash") && !normalized.contains("image") && !normalized.contains("compressor")) || normalized.contains("simd") || normalized.contains("math") -> {
                writeZipEntry(zipOut, "Cargo.toml", """
                    [package]
                    name = "rust_simd_math"
                    version = "0.1.0"
                    edition = "2021"

                    [lib]
                    crate-type = ["cdylib"]

                    [dependencies]
                    jni = "0.21"
                """.trimIndent())
                writeZipEntry(zipOut, "src/lib.rs", """
                    use jni::JNIEnv;
                    use jni::objects::{JClass, JFloatArray};
                    use jni::sys::{jfloat, jint};

                    #[no_mangle]
                    pub extern "system" fn Java_com_offline_rust_RustMath_dotProduct(
                        mut env: JNIEnv,
                        _class: JClass,
                        arr1: JFloatArray,
                        arr2: JFloatArray,
                    ) -> jfloat {
                        let len1 = env.get_array_length(&arr1).unwrap_or(0);
                        let len2 = env.get_array_length(&arr2).unwrap_or(0);
                        let n = std::cmp::min(len1, len2) as usize;

                        let mut v1 = vec![0.0f32; n];
                        let mut v2 = vec![0.0f32; n];
                        let _ = env.get_float_array_region(&arr1, 0, &mut v1);
                        let _ = env.get_float_array_region(&arr2, 0, &mut v2);

                        v1.iter().zip(v2.iter()).map(|(a, b)| a * b).sum()
                    }

                    #[no_mangle]
                    pub extern "system" fn Java_com_offline_rust_RustMath_vectorNorm(
                        mut env: JNIEnv,
                        _class: JClass,
                        arr: JFloatArray,
                    ) -> jfloat {
                        let len = env.get_array_length(&arr).unwrap_or(0) as usize;
                        let mut v = vec![0.0f32; len];
                        let _ = env.get_float_array_region(&arr, 0, &mut v);
                        let sum_sq: f32 = v.iter().map(|x| x * x).sum();
                        sum_sq.sqrt()
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/rust/RustMath.kt", """
                    package com.offline.rust

                    object RustMath {
                        init {
                            try { System.loadLibrary("rust_simd_math") } catch (e: Throwable) {}
                        }
                        external fun dotProduct(a: FloatArray, b: FloatArray): Float
                        external fun vectorNorm(a: FloatArray): Float
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Rust SIMD Math Engine\nHardware accelerated vector arithmetic & matrix algebra with Rust and JNI.")
            }

            normalized.contains("hasher") || normalized.contains("hash") -> {
                writeZipEntry(zipOut, "Cargo.toml", """
                    [package]
                    name = "rust_fast_hasher"
                    version = "0.1.0"
                    edition = "2021"

                    [lib]
                    crate-type = ["cdylib"]

                    [dependencies]
                    jni = "0.21"
                """.trimIndent())
                writeZipEntry(zipOut, "src/lib.rs", """
                    use jni::JNIEnv;
                    use jni::objects::{JClass, JString};
                    use jni::sys::{jlong, jstring};

                    /// High-speed 64-bit FNV-1a non-cryptographic hash in Rust
                    #[no_mangle]
                    pub extern "system" fn Java_com_offline_rust_RustHasher_hash64(
                        mut env: JNIEnv,
                        _class: JClass,
                        input: JString,
                    ) -> jlong {
                        let text: String = env.get_string(&input).map(|s| s.into()).unwrap_or_default();
                        let mut hash: u64 = 0xcbf29ce484222325;
                        for byte in text.bytes() {
                            hash ^= byte as u64;
                            hash = hash.wrapping_mul(0x100000001b3);
                        }
                        hash as jlong
                    }

                    /// Generates a fast UUID v4 token string in Rust
                    #[no_mangle]
                    pub extern "system" fn Java_com_offline_rust_RustHasher_generateUuid(
                        mut env: JNIEnv,
                        _class: JClass,
                    ) -> jstring {
                        let ts = std::time::SystemTime::now()
                            .duration_since(std::time::UNIX_EPOCH)
                            .unwrap()
                            .as_nanos();
                        let uuid_str = format!("rust-{:016x}-{:016x}", ts, ts.rotate_left(16));
                        let out = env.new_string(uuid_str).unwrap();
                        out.into_raw()
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/rust/RustHasher.kt", """
                    package com.offline.rust

                    object RustHasher {
                        init {
                            try { System.loadLibrary("rust_fast_hasher") } catch (e: Throwable) {}
                        }
                        external fun hash64(input: String): Long
                        external fun generateUuid(): String
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Rust Fast Hasher\nHigh-speed FNV-1a checksum and token generation crate for Android.")
            }

            normalized.contains("image") || normalized.contains("compressor") -> {
                writeZipEntry(zipOut, "Cargo.toml", """
                    [package]
                    name = "rust_image_compressor"
                    version = "0.1.0"
                    edition = "2021"

                    [lib]
                    crate-type = ["cdylib"]

                    [dependencies]
                    jni = "0.21"
                """.trimIndent())
                writeZipEntry(zipOut, "src/lib.rs", """
                    use jni::JNIEnv;
                    use jni::objects::{JClass, JIntArray};
                    use jni::sys::{jint, jintArray, jfloat};

                    #[no_mangle]
                    pub extern "system" fn Java_com_offline_rust_RustImage_toGrayscale(
                        mut env: JNIEnv,
                        _class: JClass,
                        pixels: JIntArray,
                    ) -> jintArray {
                        let len = env.get_array_length(&pixels).unwrap_or(0) as usize;
                        let mut buf = vec![0i32; len];
                        let _ = env.get_int_array_region(&pixels, 0, &mut buf);

                        for p in buf.iter_mut() {
                            let a = (*p >> 24) & 0xFF;
                            let r = (*p >> 16) & 0xFF;
                            let g = (*p >> 8) & 0xFF;
                            let b = *p & 0xFF;
                            let gray = ((r * 77 + g * 150 + b * 29) >> 8) as i32;
                            *p = (a << 24) | (gray << 16) | (gray << 8) | gray;
                        }

                        let out = env.new_int_array(len as i32).unwrap();
                        let _ = env.set_int_array_region(&out, 0, &buf);
                        out.into_raw()
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/rust/RustImage.kt", """
                    package com.offline.rust

                    object RustImage {
                        init {
                            try { System.loadLibrary("rust_image_compressor") } catch (e: Throwable) {}
                        }
                        external fun toGrayscale(pixels: IntArray): IntArray
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Rust Image Compressor & Pixel Filter\nFast native pixel manipulation and grayscale filter crate.")
            }

            // === C++ NDK MODULES ===
            type == ModuleType.CPP_NDK || (normalized.contains("physics") && !normalized.contains("rust")) || normalized.contains("box2d") -> {
                writeZipEntry(zipOut, "CMakeLists.txt", """
                    cmake_minimum_required(VERSION 3.22.1)
                    project("$name")
                    add_library($name SHARED $name.cpp)
                    find_library(log-lib log)
                    target_link_libraries($name ${'$'}{log-lib})
                """.trimIndent())
                writeZipEntry(zipOut, "$name.cpp", """
                    #include <jni.h>
                    #include <string>

                    extern "C" JNIEXPORT jstring JNICALL
                    Java_com_offline_cxx_${name}_NativeLib_stringFromJNI(JNIEnv* env, jobject) {
                        return env->NewStringUTF("Hello from $name C++ Module!");
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# C++ NDK Module: $name\nNative C++ library with CMake build configuration.")
            }

            // === VOXEL 3D GAME MODULES ===
            type == ModuleType.VOXEL_3D_GAME || normalized.contains("voxel") -> {
                writeZipEntry(zipOut, "voxel_config.json", """
                    {
                      "engine": "VoxelGL-3D",
                      "chunkSize": 16,
                      "renderDistance": 8,
                      "textures": ["grass", "stone", "water", "lava"]
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "VoxelGameEngine.kt", """
                    package com.offline.voxel

                    class VoxelGameEngine {
                        fun loadWorld(seed: Long) = "Loaded Voxel World seed=${'$'}seed"
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Voxel 3D Biomes Pack\nModular chunk mesher and terrain generator pack.")
            }

            // === 2D GAME ENGINE & PHYSICS ===
            normalized.contains("2d") || (normalized.contains("game") && normalized.contains("physics")) -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.game2d">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/game2d/GameLoop.kt", """
                    package com.offline.game2d

                    import kotlinx.coroutines.*

                    class GameLoop(private val fps: Int = 60, private val onUpdate: (deltaSec: Float) -> Unit) {
                        private var isRunning = false
                        private var job: Job? = null

                        fun start(scope: CoroutineScope) {
                            if (isRunning) return
                            isRunning = true
                            val frameTimeMillis = 1000L / fps
                            job = scope.launch(Dispatchers.Default) {
                                var lastTime = System.nanoTime()
                                while (isActive && isRunning) {
                                    val now = System.nanoTime()
                                    val deltaSec = (now - lastTime) / 1_000_000_000f
                                    lastTime = now
                                    onUpdate(deltaSec)
                                    delay(frameTimeMillis)
                                }
                            }
                        }

                        fun stop() {
                            isRunning = false
                            job?.cancel()
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/game2d/Physics2D.kt", """
                    package com.offline.game2d

                    data class Vec2(var x: Float = 0f, var y: Float = 0f) {
                        fun add(other: Vec2) { x += other.x; y += other.y }
                        fun length(): Float = kotlin.math.sqrt(x * x + y * y)
                    }

                    data class RigidBody2D(
                        val id: String,
                        var position: Vec2 = Vec2(),
                        var velocity: Vec2 = Vec2(),
                        var width: Float = 32f,
                        var height: Float = 32f,
                        var mass: Float = 1.0f,
                        var isStatic: Boolean = false
                    ) {
                        fun collidesWith(other: RigidBody2D): Boolean {
                            return position.x < other.position.x + other.width &&
                                   position.x + width > other.position.x &&
                                   position.y < other.position.y + other.height &&
                                   position.y + height > other.position.y
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# GameEngine 2D Physics\nOffline 2D sprite, rigid-body kinematics and collision engine.")
            }

            // === GAME AUDIO SYNTH ===
            normalized.contains("audio") || normalized.contains("synth") -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.audio">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/audio/ChiptuneSynth.kt", """
                    package com.offline.audio

                    import android.media.AudioAttributes
                    import android.media.SoundPool

                    /**
                     * 100% offline retro chiptune audio synthesizer and SoundPool sound effects manager.
                     */
                    class ChiptuneSynth {
                        private val soundPool: SoundPool = SoundPool.Builder()
                            .setMaxStreams(8)
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build()
                            ).build()

                        private val soundMap = mutableMapOf<String, Int>()

                        fun registerSound(tag: String, soundId: Int) {
                            soundMap[tag] = soundId
                        }

                        fun playSound(tag: String, rate: Float = 1.0f): Int {
                            val id = soundMap[tag] ?: return -1
                            return soundPool.play(id, 1.0f, 1.0f, 1, 0, rate)
                        }

                        fun release() {
                            soundPool.release()
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Game Audio Synthesizer\nOffline chiptune and multi-channel retro SoundPool game audio.")
            }

            // === TILEMAP WORLD ENGINE ===
            normalized.contains("tilemap") -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.tilemap">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/tilemap/TilemapEngine.kt", """
                    package com.offline.tilemap

                    data class Tile(val id: Int, val isSolid: Boolean = false, val colorHex: Long = 0xFF4CAF50)

                    class Tilemap(val widthTiles: Int, val heightTiles: Int, val tileSizePixels: Int = 32) {
                        private val grid = Array(heightTiles) { IntArray(widthTiles) }
                        private val tileRegistry = mutableMapOf<Int, Tile>()

                        init {
                            tileRegistry[0] = Tile(0, isSolid = false)
                            tileRegistry[1] = Tile(1, isSolid = true)
                        }

                        fun setTile(x: Int, y: Int, tileId: Int) {
                            if (x in 0 until widthTiles && y in 0 until heightTiles) {
                                grid[y][x] = tileId
                            }
                        }

                        fun getTile(x: Int, y: Int): Tile? {
                            if (x !in 0 until widthTiles || y !in 0 until heightTiles) return null
                            return tileRegistry[grid[y][x]]
                        }

                        fun isCellSolid(x: Int, y: Int): Boolean = getTile(x, y)?.isSolid ?: true
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Tilemap World Engine\nOffline 2D grid and tile collision system.")
            }

            // === VIRTUAL GAMEPAD JOYSTICK ===
            normalized.contains("joystick") || normalized.contains("gamepad") -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.joystick">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/joystick/VirtualJoystickState.kt", """
                    package com.offline.joystick

                    data class JoystickPosition(val x: Float = 0f, val y: Float = 0f, val angleRad: Float = 0f, val strength: Float = 0f)

                    class VirtualJoystickController {
                        var currentPosition: JoystickPosition = JoystickPosition()
                            private set

                        var isButtonPressedA: Boolean = false
                            private set
                        var isButtonPressedB: Boolean = false
                            private set

                        fun onTouch(deltaX: Float, deltaY: Float, radius: Float) {
                            val dist = kotlin.math.sqrt(deltaX * deltaX + deltaY * deltaY)
                            val clampedDist = dist.coerceAtMost(radius)
                            val strength = (clampedDist / radius).coerceIn(0f, 1f)
                            val angle = kotlin.math.atan2(deltaY, deltaX)
                            val normX = if (dist > 0f) (deltaX / dist) * strength else 0f
                            val normY = if (dist > 0f) (deltaY / dist) * strength else 0f
                            currentPosition = JoystickPosition(normX, normY, angle, strength)
                        }

                        fun release() {
                            currentPosition = JoystickPosition()
                        }

                        fun pressButtonA(pressed: Boolean) { isButtonPressedA = pressed }
                        fun pressButtonB(pressed: Boolean) { isButtonPressedB = pressed }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Virtual Gamepad Joystick\nAnalog dual-axis touch joystick and action button controller.")
            }

            // === GAME PATHFINDING AI ===
            normalized.contains("pathfinding") -> {
                writeZipEntry(zipOut, "build.gradle.kts", "plugins { `java-library` }\n")
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/ai/AStarPathfinder.kt", """
                    package com.offline.ai

                    import java.util.PriorityQueue

                    data class GridPoint(val x: Int, val y: Int)

                    class AStarPathfinder(private val isWalkable: (x: Int, y: Int) -> Boolean) {
                        private data class Node(val point: GridPoint, val gCost: Float, val hCost: Float, val parent: Node?) : Comparable<Node> {
                            val fCost get() = gCost + hCost
                            override fun compareTo(other: Node): Int = fCost.compareTo(other.fCost)
                        }

                        fun findPath(start: GridPoint, target: GridPoint, maxDistance: Int = 100): List<GridPoint> {
                            val openSet = PriorityQueue<Node>()
                            val closedSet = mutableSetOf<GridPoint>()

                            fun heuristic(a: GridPoint, b: GridPoint): Float =
                                kotlin.math.abs(a.x - b.x).toFloat() + kotlin.math.abs(a.y - b.y).toFloat()

                            openSet.add(Node(start, 0f, heuristic(start, target), null))

                            while (openSet.isNotEmpty()) {
                                val current = openSet.poll() ?: break
                                if (current.point == target) {
                                    val path = mutableListOf<GridPoint>()
                                    var curr: Node? = current
                                    while (curr != null) {
                                        path.add(0, curr.point)
                                        curr = curr.parent
                                    }
                                    return path
                                }
                                closedSet.add(current.point)

                                val neighbors = listOf(
                                    GridPoint(current.point.x + 1, current.point.y),
                                    GridPoint(current.point.x - 1, current.point.y),
                                    GridPoint(current.point.x, current.point.y + 1),
                                    GridPoint(current.point.x, current.point.y - 1)
                                )

                                for (neighbor in neighbors) {
                                    if (neighbor in closedSet || !isWalkable(neighbor.x, neighbor.y)) continue
                                    val nextCost = current.gCost + 1f
                                    if (nextCost > maxDistance) continue
                                    openSet.add(Node(neighbor, nextCost, heuristic(neighbor, target), current))
                                }
                            }
                            return emptyList()
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Game Pathfinding AI\nA* grid search and path solver for game entities.")
            }

            // === COMPOSE CANVAS CHARTS ===
            normalized.contains("chart") -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.charts">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/charts/ChartEngine.kt", """
                    package com.offline.charts

                    data class DataPoint(val label: String, val value: Float)

                    class ChartEngine {
                        fun normalize(points: List<DataPoint>, height: Float): List<Float> {
                            val max = points.maxOfOrNull { it.value }?.takeIf { it > 0f } ?: 1f
                            return points.map { (it.value / max) * height }
                        }

                        fun calculateCumulativeAngles(points: List<DataPoint>): List<Float> {
                            val total = points.sumOf { it.value.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
                            return points.map { (it.value / total) * 360f }
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Compose Canvas Charts Engine\nOffline line charts, bar graphs, and donut charts.")
            }

            // === IMAGE FILTER PIPELINE ===
            normalized.contains("filter") -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.imagefilter">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/imagefilter/FilterPipeline.kt", """
                    package com.offline.imagefilter

                    object FilterPipeline {
                        fun applyGrayscale(pixels: IntArray): IntArray {
                            val result = IntArray(pixels.size)
                            for (i in pixels.indices) {
                                val p = pixels[i]
                                val a = (p shr 24) and 0xFF
                                val r = (p shr 16) and 0xFF
                                val g = (p shr 8) and 0xFF
                                val b = p and 0xFF
                                val lum = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
                                result[i] = (a shl 24) or (lum shl 16) or (lum shl 8) or lum
                            }
                            return result
                        }

                        fun applyBrightness(pixels: IntArray, delta: Int): IntArray {
                            val result = IntArray(pixels.size)
                            for (i in pixels.indices) {
                                val p = pixels[i]
                                val a = (p shr 24) and 0xFF
                                val r = (((p shr 16) and 0xFF) + delta).coerceIn(0, 255)
                                val g = (((p shr 8) and 0xFF) + delta).coerceIn(0, 255)
                                val b = ((p and 0xFF) + delta).coerceIn(0, 255)
                                result[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                            }
                            return result
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Image Filter Pipeline\n100% offline software image filter matrix.")
            }

            // === MARKDOWN RICHTEXT PARSER ===
            normalized.contains("markdown") -> {
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/markdown/MarkdownParser.kt", """
                    package com.offline.markdown

                    data class MarkdownToken(val type: TokenType, val text: String, val level: Int = 0)
                    enum class TokenType { HEADING, PARAGRAPH, CODE_BLOCK, BULLET_ITEM }

                    class SimpleMarkdownParser {
                        fun parse(input: String): List<MarkdownToken> {
                            val tokens = mutableListOf<MarkdownToken>()
                            input.lines().forEach { line ->
                                val trimmed = line.trim()
                                when {
                                    trimmed.startsWith("#") -> {
                                        val level = trimmed.takeWhile { it == '#' }.length
                                        tokens.add(MarkdownToken(TokenType.HEADING, trimmed.drop(level).trim(), level))
                                    }
                                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                                        tokens.add(MarkdownToken(TokenType.BULLET_ITEM, trimmed.drop(2).trim()))
                                    }
                                    trimmed.startsWith("```") -> {
                                        tokens.add(MarkdownToken(TokenType.CODE_BLOCK, trimmed.drop(3).trim()))
                                    }
                                    trimmed.isNotEmpty() -> {
                                        tokens.add(MarkdownToken(TokenType.PARAGRAPH, trimmed))
                                    }
                                }
                            }
                            return tokens
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Markdown Parser\nOffline Markdown AST tokenizer.")
            }

            // === HAPTICS VIBRATOR SUITE ===
            normalized.contains("haptic") -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.haptics">
                        <uses-permission android:name="android.permission.VIBRATE" />
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/haptics/HapticController.kt", """
                    package com.offline.haptics

                    import android.content.Context
                    import android.os.Build
                    import android.os.VibrationEffect
                    import android.os.Vibrator

                    class HapticController(context: Context) {
                        private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

                        fun click() {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                            } else {
                                @Suppress("DEPRECATION")
                                vibrator?.vibrate(15L)
                            }
                        }

                        fun heavyImpact() {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
                            } else {
                                @Suppress("DEPRECATION")
                                vibrator?.vibrate(50L)
                            }
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Haptics Vibrator Suite\nOffline vibration feedback patterns.")
            }

            // === PDF INVOICE BUILDER ===
            normalized.contains("pdf") -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.pdf">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/pdf/PdfInvoiceGenerator.kt", """
                    package com.offline.pdf

                    import android.graphics.Color
                    import android.graphics.Paint
                    import android.graphics.pdf.PdfDocument
                    import java.io.OutputStream

                    class PdfInvoiceGenerator {
                        fun generateSampleInvoice(outputStream: OutputStream, invoiceNumber: String, totalAmount: Double) {
                            val document = PdfDocument()
                            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                            val page = document.startPage(pageInfo)
                            val canvas = page.canvas

                            val paint = Paint().apply {
                                color = Color.BLACK
                                textSize = 18f
                                isFakeBoldText = true
                            }

                            canvas.drawText("OFFLINE INVOICE", 50f, 60f, paint)
                            paint.textSize = 12f
                            paint.isFakeBoldText = false
                            canvas.drawText("Invoice #: ${'$'}invoiceNumber", 50f, 90f, paint)
                            canvas.drawText("Total: ${'$'}%.2f".format(totalAmount), 50f, 120f, paint)

                            document.finishPage(page)
                            document.writeTo(outputStream)
                            document.close()
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# PDF Document Builder\nOffline PDF generation using android.graphics.pdf.PdfDocument.")
            }

            // === SECURITY VAULT CRYPTO ===
            normalized.contains("vault") || (normalized.contains("security") && !normalized.contains("aes")) -> {
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.security">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/security/SecureVault.kt", """
                    package com.offline.security

                    import android.util.Base64
                    import javax.crypto.Cipher
                    import javax.crypto.spec.GCMParameterSpec
                    import javax.crypto.spec.SecretKeySpec

                    class SecureVault(keyBytes: ByteArray) {
                        private val secretKey = SecretKeySpec(keyBytes, "AES")

                        fun encrypt(plainText: String, iv: ByteArray): String {
                            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
                            return Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
                        }

                        fun decrypt(cipherBase64: String, iv: ByteArray): String {
                            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                            val rawCipher = Base64.decode(cipherBase64, Base64.NO_WRAP)
                            return String(cipher.doFinal(rawCipher), Charsets.UTF_8)
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Security Vault Crypto\nAES-256-GCM authenticated encryption vault.")
            }

            // === ARCHIVE ZIP TOOLKIT ===
            normalized.contains("zip-toolkit") || (normalized.contains("archive") && !normalized.contains("lib")) -> {
                writeZipEntry(zipOut, "src/main/kotlin/com/offline/archive/ZipToolkit.kt", """
                    package com.offline.archive

                    import java.io.*
                    import java.util.zip.*

                    object ZipToolkit {
                        fun compressBytes(data: ByteArray): ByteArray {
                            val deflater = Deflater(Deflater.BEST_COMPRESSION)
                            deflater.setInput(data)
                            deflater.finish()
                            val out = ByteArrayOutputStream()
                            val buffer = ByteArray(1024)
                            while (!deflater.finished()) {
                                val count = deflater.deflate(buffer)
                                out.write(buffer, 0, count)
                            }
                            deflater.end()
                            return out.toByteArray()
                        }

                        fun decompressBytes(compressed: ByteArray): ByteArray {
                            val inflater = Inflater()
                            inflater.setInput(compressed)
                            val out = ByteArrayOutputStream()
                            val buffer = ByteArray(1024)
                            while (!inflater.finished()) {
                                val count = inflater.inflate(buffer)
                                out.write(buffer, 0, count)
                            }
                            inflater.end()
                            return out.toByteArray()
                        }
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# Archive Zip Toolkit\nPure Java/Kotlin data compression and decompression utilities.")
            }

            // === ANDROID LIBRARY (.AAR) ===
            type == ModuleType.ANDROID_LIBRARY || normalized.contains("toolkit") -> {
                val safePkg = name.lowercase().replace(Regex("[^a-z0-9]"), "")
                val clsName = name.split(Regex("[^a-zA-Z0-9]")).filter { it.isNotBlank() }
                    .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } }.ifBlank { "OfflineAarModule" }
                writeZipEntry(zipOut, "AndroidManifest.xml", """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="com.offline.lib.$safePkg">
                    </manifest>
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/java/com/offline/lib/$safePkg/${clsName}.kt", """
                    package com.offline.lib.$safePkg

                    class $clsName {
                        fun initialize(): String = "Initialized $name AAR Offline"
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "build.gradle.kts", """
                    plugins { id("com.android.library") }
                    android { namespace = "com.offline.lib.$safePkg" }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# $name (.aar)\nOffline reusable Android Library module.")
            }

            // === C++ NDK LIBRARY ===
            type == ModuleType.CPP_NDK -> {
                val safeTarget = name.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "ndk_module" }
                val clsName = name.split(Regex("[^a-zA-Z0-9]")).filter { it.isNotBlank() }
                    .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } }.ifBlank { "NdkBridge" }
                writeZipEntry(zipOut, "CMakeLists.txt", """
                    cmake_minimum_required(VERSION 3.22.1)
                    project("$safeTarget")
                    add_library($safeTarget SHARED src/main/cpp/${safeTarget}.cpp)
                    find_library(log-lib log)
                    target_link_libraries($safeTarget ${'$'}{log-lib})
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/cpp/${safeTarget}.cpp", """
                    #include <jni.h>
                    #include <string>

                    extern "C" JNIEXPORT jstring JNICALL
                    Java_com_offline_nativebridge_${clsName}_getNativeVersion(JNIEnv* env, jobject) {
                        return env->NewStringUTF("$name C++ NDK Offline Runtime");
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "src/main/java/com/offline/nativebridge/${clsName}.kt", """
                    package com.offline.nativebridge

                    class $clsName {
                        fun getLibraryInfo(): String = "$name C++ NDK JNI Bridge"
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# $name (C++ NDK)\n100% offline Android NDK / CMake library.")
            }

            // === RUST CRATE LIBRARY ===
            type == ModuleType.RUST_CRATE -> {
                val crateName = name.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "rust_crate" }
                val clsName = name.split(Regex("[^a-zA-Z0-9]")).filter { it.isNotBlank() }
                    .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } }.ifBlank { "RustFfiBridge" }
                writeZipEntry(zipOut, "Cargo.toml", """
                    [package]
                    name = "$crateName"
                    version = "1.0.0"
                    edition = "2021"

                    [lib]
                    crate-type = ["cdylib"]

                    [dependencies]
                    jni = "0.21"
                """.trimIndent())
                writeZipEntry(zipOut, "src/lib.rs", """
                    use jni::JNIEnv;
                    use jni::objects::JClass;
                    use jni::sys::jstring;

                    #[no_mangle]
                    pub extern "system" fn Java_com_offline_nativebridge_${clsName}_getCrateInfo(
                        env: JNIEnv,
                        _class: JClass,
                    ) -> jstring {
                        env.new_string("$name Rust Crate Offline").unwrap().into_raw()
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# $name (Rust Crate)\n100% offline Cargo crate with Android JNI FFI bindings.")
            }

            else -> {
                val safePkg = name.lowercase().replace(Regex("[^a-z0-9]"), "")
                val clsName = name.split(Regex("[^a-zA-Z0-9]")).filter { it.isNotBlank() }
                    .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } }.ifBlank { "OfflineUtils" }
                writeZipEntry(zipOut, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nCreated-By: KotlinDroid Offline Engine\n")
                writeZipEntry(zipOut, "src/main/java/com/offline/libs/$safePkg/${clsName}.kt", """
                    package com.offline.libs.$safePkg

                    object $clsName {
                        fun getInfo(): String = "$name Offline Library v1.0.0"
                    }
                """.trimIndent())
                writeZipEntry(zipOut, "README.md", "# $name\n100% offline Kotlin/Java library module.")
            }
        }

        // Always bundle precompiled Dalvik classes.dex bytecode inside synthetic module archives
        val modDex = RealDexCompiler.compileLibraryClasses(
            packagePrefix = "com.offline.imported",
            libraryClasses = listOf(name to "$name (${type.displayName})")
        )
        writeZipBytesEntry(zipOut, "classes.dex", modDex.dexBytes)
        }
        return outStream.toByteArray()
    }

    private fun writeZipEntry(zipOut: java.util.zip.ZipOutputStream, name: String, content: String) {
        writeZipBytesEntry(zipOut, name, content.toByteArray(Charsets.UTF_8))
    }

    private fun writeZipBytesEntry(zipOut: java.util.zip.ZipOutputStream, name: String, bytes: ByteArray) {
        val entry = java.util.zip.ZipEntry(name)
        zipOut.putNextEntry(entry)
        zipOut.write(bytes)
        zipOut.closeEntry()
    }

    /**
     * Imports a pre-compiled Rust or C++ native shared object (.so)
     * and links it into jniLibs while generating a Kotlin JNI bridge.
     */
    fun importSharedLibrary(
        soName: String,
        abi: String,
        inputStream: InputStream,
        customModuleName: String? = null
    ): ImportedModuleResult {
        val extractedFiles = mutableListOf<ProjectFile>()
        val logs = mutableListOf<String>()

        val rawBytes = inputStream.readBytes()
        val safeSoName = soName.replace('\\', '/').substringAfterLast('/').trim()
            .takeIf { it.isNotBlank() && it != "." && it != ".." }
            ?: "libnative.so"
        val rawLibName = safeSoName.removePrefix("lib").removeSuffix(".so").ifBlank { "native" }
        val sanitizedBase = (customModuleName ?: rawLibName)
            .replace("[^a-zA-Z0-9_]".toRegex(), "_")
            .trim('_')
            .ifBlank { "native" }
        val cleanName = if (sanitizedBase.first().isDigit()) "lib_$sanitizedBase" else sanitizedBase
        val loadLibName = rawLibName.replace("\\", "\\\\").replace("\"", "\\\"")

        logs.add("[Rust] Importing Native Shared Library: $safeSoName ($abi)")
        logs.add("  -> Byte size: ${rawBytes.size} bytes")

        val normalizedAbi = when (abi.lowercase()) {
            "arm64-v8a", "aarch64" -> "arm64-v8a"
            else -> {
                logs.add("  [ARM64 Policy] Mapping requested ABI '$abi' -> arm64-v8a (ARM64-only workspace)")
                "arm64-v8a"
            }
        }
        val targetAbis = listOf(normalizedAbi)

        val elfMachine = if (isElfHeader(rawBytes) && rawBytes.size >= 20) {
            ((rawBytes[19].toInt() and 0xFF) shl 8) or (rawBytes[18].toInt() and 0xFF)
        } else null
        if (elfMachine != null && elfMachine != 183) {
            logs.add("  [ARM64 Guard] Warning: ELF header machine=$elfMachine is non-AArch64; ARM64 requires e_machine=183.")
        }

        val encodedSoContent = if (isElfHeader(rawBytes)) {
            RealApkBuilder.encodeBinaryContent(rawBytes)
        } else {
            "// Native Binary: ${rawBytes.size} bytes (ABI: $normalizedAbi)"
        }

        // Add to jniLibs for each target ABI
        targetAbis.forEach { targetAbi ->
            val relativePath = "src/main/jniLibs/$targetAbi/$safeSoName"
            extractedFiles.add(
                ProjectFile(
                    path = relativePath,
                    name = safeSoName,
                    content = encodedSoContent,
                    module = cleanName,
                    isBinary = true
                )
            )
            logs.add("  -> Packaged into jniLibs: $relativePath")
        }

        // Generate Kotlin JNI Bridge template code
        val bridgeClassName = cleanName.split("_")
            .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } } + "Bridge"
        val bridgeKotlinContent = """
            package com.example.nativebridge

            import android.util.Log

            /**
             * Auto-generated JNI Bridge for imported Rust/Native library: $soName
             * Target ABI(s): ${targetAbis.joinToString(", ")}
             */
            object $bridgeClassName {
                private const val TAG = "$bridgeClassName"
                var isLoaded = false
                    private set

                init {
                    try {
                        System.loadLibrary("$loadLibName")
                        isLoaded = true
                        Log.i(TAG, "Successfully loaded $safeSoName")
                    } catch (e: UnsatisfiedLinkError) {
                        Log.w(TAG, "Could not load $safeSoName: ${'$'}{e.message}")
                    }
                }

                // Sample external JNI declaration:
                // external fun nativeExecute(input: String): String
            }
        """.trimIndent()

        val bridgePath = "app/src/main/java/com/example/nativebridge/$bridgeClassName.kt"
        extractedFiles.add(
            ProjectFile(
                path = bridgePath,
                name = "$bridgeClassName.kt",
                content = bridgeKotlinContent,
                module = cleanName,
                isBinary = false
            )
        )
        logs.add("  -> Generated JNI Kotlin Bridge: $bridgePath")

        val projectModule = ProjectModule(
            id = "mod_rust_${cleanName}_${System.currentTimeMillis() % 10000}",
            name = cleanName,
            type = ModuleType.RUST_CRATE,
            version = "1.0.0",
            description = "Native Rust library $soName (${targetAbis.joinToString(", ")})",
            isPreinstalled = false,
            isEnabled = true,
            sourceFormat = ".so",
            sizeBytes = rawBytes.size.toLong()
        )

        logs.add("[OK] Linked native library '$soName' as RUST_CRATE")
        return ImportedModuleResult(projectModule, extractedFiles, logs)
    }
}
