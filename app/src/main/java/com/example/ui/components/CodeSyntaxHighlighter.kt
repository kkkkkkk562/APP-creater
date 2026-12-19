package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.data.model.FileLanguage
import com.example.ui.theme.*

/**
 * High-performance, crash-proof Regex-based Syntax Highlighting Engine.
 * 100% Offline, Zero AI, Zero Cloud.
 * Fully guarded with safe index clamping, bounds checking, and non-recursive patterns.
 */
object CodeSyntaxHighlighter {

    // =========================================================================
    // 1. KOTLIN REGEX PATTERNS (Linear, Non-Catastrophic)
    // =========================================================================
    private val KOTLIN_KEYWORDS_REGEX = Regex(
        """\b(package|import|class|interface|object|enum|fun|val|var|override|private|public|protected|internal|final|open|abstract|return|if|else|when|for|while|do|try|catch|finally|throw|is|as|in|by|companion|constructor|init|suspend|data|sealed|inline|crossinline|noinline|tailrec|operator|infix|external|const|lateinit|reified|typealias|this|super|true|false|null|expect|actual|where)\b"""
    )
    private val KOTLIN_ANNOTATION_REGEX = Regex("""@[a-zA-Z_]\w*""")
    private val KOTLIN_FUNCTION_DECL_REGEX = Regex("""\bfun\s+([a-zA-Z_]\w*)""")
    private val KOTLIN_FUNCTION_CALL_REGEX = Regex("""\b([a-zA-Z_]\w*)\s*(?=\()""")
    private val KOTLIN_TYPES_REGEX = Regex("""\b(Int|Long|Short|Byte|Float|Double|Boolean|Char|String|Array|List|Set|Map|Any|Unit|Nothing|State|StateFlow|SharedFlow|Modifier|Composable|ViewModel)\b|\b[A-Z][a-zA-Z0-9_]*\b""")
    private val KOTLIN_STRING_REGEX = Regex(""""[^"\r\n]*"""")
    private val KOTLIN_CHAR_REGEX = Regex("""'[^'\r\n]'""")
    private val KOTLIN_NUMBER_REGEX = Regex("""\b\d+[\d_]*(\.[\d_]+)?\b|\b0[xX][0-9a-fA-F]+\b""")
    private val KOTLIN_SINGLE_COMMENT_REGEX = Regex("""//[^\r\n]*""")
    private val KOTLIN_MULTI_COMMENT_REGEX = Regex("""/\*[\s\S]*?\*/""")
    private val KOTLIN_SYMBOLS_REGEX = Regex("""->|::|\?:|\?\.|\.\.|&&|\|\||==|!=|<=|>=|[{}()\[\];,\.]""")

    // =========================================================================
    // 2. JAVA REGEX PATTERNS
    // =========================================================================
    private val JAVA_KEYWORDS_REGEX = Regex(
        """\b(abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|final|finally|float|for|goto|if|implements|import|instanceof|int|interface|long|native|new|package|private|protected|public|return|short|static|strictfp|super|switch|synchronized|this|throw|throws|transient|try|void|volatile|while|record|sealed|permits|yield|var|true|false|null)\b"""
    )
    private val JAVA_ANNOTATION_REGEX = Regex("""@\w+""")
    private val JAVA_TYPES_REGEX = Regex("""\b(String|Integer|Long|Boolean|Double|Float|Character|Byte|Short|Object|Class|List|ArrayList|Map|HashMap|Set|HashSet|Context|Activity|View|Bundle)\b|\b[A-Z][a-zA-Z0-9_]*\b""")
    private val JAVA_FUNCTION_CALL_REGEX = Regex("""\b([a-zA-Z_]\w*)\s*(?=\()""")
    private val JAVA_STRING_REGEX = Regex(""""[^"\r\n]*"""")
    private val JAVA_CHAR_REGEX = Regex("""'[^'\r\n]'""")
    private val JAVA_NUMBER_REGEX = Regex("""\b\d+[\d_]*(\.[\d_]+)?\b|\b0[xX][0-9a-fA-F]+\b""")
    private val JAVA_SINGLE_COMMENT_REGEX = Regex("""//[^\r\n]*""")
    private val JAVA_MULTI_COMMENT_REGEX = Regex("""/\*[\s\S]*?\*/""")

    // =========================================================================
    // 3. RUST REGEX PATTERNS
    // =========================================================================
    private val RUST_KEYWORDS_REGEX = Regex(
        """\b(as|async|await|break|const|continue|crate|dyn|else|enum|extern|false|fn|for|if|impl|in|let|loop|match|mod|move|mut|pub|ref|return|self|Self|static|struct|super|trait|true|type|unsafe|use|where|while|yield)\b"""
    )
    private val RUST_ATTRIBUTES_REGEX = Regex("""#!?\[[^\]]+\]""")
    private val RUST_MACROS_REGEX = Regex("""\b[a-zA-Z_]\w*!""")
    private val RUST_LIFETIMES_REGEX = Regex("""'[a-zA-Z_]\w*\b""")
    private val RUST_TYPES_REGEX = Regex("""\b(bool|char|i8|i16|i32|i64|i128|isize|u8|u16|u32|u64|u128|usize|f32|f64|str|Option|Result|Vec|String|Box|Rc|Arc|JNIEnv|JClass|jint|jstring|jobject)\b|\b[A-Z][a-zA-Z0-9_]*\b""")
    private val RUST_FUNCTION_DECL_REGEX = Regex("""\bfn\s+([a-zA-Z_]\w*)""")
    private val RUST_FUNCTION_CALL_REGEX = Regex("""\b([a-zA-Z_]\w*)\s*(?=\()""")
    private val RUST_STRING_REGEX = Regex(""""[^"\r\n]*"""")
    private val RUST_CHAR_REGEX = Regex("""'[^'\r\n]'""")
    private val RUST_NUMBER_REGEX = Regex("""\b\d+[\d_]*(\.[\d_]+)?\b|\b0[xX][0-9a-fA-F]+\b""")
    private val RUST_DOC_COMMENT_REGEX = Regex("""///[^\r\n]*""")
    private val RUST_SINGLE_COMMENT_REGEX = Regex("""//[^\r\n]*""")
    private val RUST_MULTI_COMMENT_REGEX = Regex("""/\*[\s\S]*?\*/""")
    private val RUST_SYMBOLS_REGEX = Regex("""->|=>|::|&|\*|[{}()\[\];,]""")

    // =========================================================================
    // 4. C++ REGEX PATTERNS
    // =========================================================================
    private val CPP_PREPROCESSOR_REGEX = Regex("""^\s*#\s*(include|define|undef|ifdef|ifndef|if|elif|else|endif|pragma)\b.*""", RegexOption.MULTILINE)
    private val CPP_HEADER_INCLUDE_REGEX = Regex("""<[^>\r\n]+>""")
    private val CPP_KEYWORDS_REGEX = Regex(
        """\b(alignas|alignof|auto|bool|break|case|catch|char|class|concept|const|constexpr|continue|decltype|default|delete|do|double|dynamic_cast|else|enum|explicit|export|extern|false|float|for|friend|goto|if|inline|int|long|mutable|namespace|new|noexcept|nullptr|operator|private|protected|public|register|reinterpret_cast|requires|return|short|signed|sizeof|static|static_cast|struct|switch|template|this|thread_local|throw|true|try|typedef|typeid|typename|union|unsigned|using|virtual|void|volatile|while|JNIEXPORT|JNICALL|JNIEnv|jobject|jclass|jstring|jint|jlong)\b"""
    )
    private val CPP_TYPES_REGEX = Regex("""\b(std::\w+|size_t|int32_t|uint32_t|int64_t|uint64_t|uint8_t|int8_t|string|vector|unique_ptr|shared_ptr)\b|\b[A-Z][a-zA-Z0-9_]*\b""")
    private val CPP_FUNCTION_CALL_REGEX = Regex("""\b([a-zA-Z_]\w*)\s*(?=\()""")
    private val CPP_STRING_REGEX = Regex(""""[^"\r\n]*"""")
    private val CPP_CHAR_REGEX = Regex("""'[^'\r\n]'""")
    private val CPP_NUMBER_REGEX = Regex("""\b\d+[\d_]*(\.[\d_]+)?\b|\b0[xX][0-9a-fA-F]+\b""")
    private val CPP_SINGLE_COMMENT_REGEX = Regex("""//[^\r\n]*""")
    private val CPP_MULTI_COMMENT_REGEX = Regex("""/\*[\s\S]*?\*/""")
    private val CPP_SYMBOLS_REGEX = Regex("""->|::|\*|&|[{}()\[\];,]""")

    // Markdown Fenced Code Blocks
    private val MARKDOWN_CODE_BLOCK_REGEX = Regex("""```([a-zA-Z0-9_\+\-]+)?\n([\s\S]*?)```""")

    private val GLSL_KEYWORDS_REGEX = Regex("""\b(precision|mediump|highp|lowp|attribute|uniform|varying|in|out|inout|layout|void|bool|int|uint|float|vec2|vec3|vec4|mat2|mat3|mat4|sampler2D|if|else|for|return|discard)\b""")
    private val XML_STRING_REGEX = Regex(""""[^"\r\n]*"""")
    private val XML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
    private val XML_TAG_REGEX = Regex("""</?([a-zA-Z0-9_\.:]+)""")
    private val XML_ATTR_REGEX = Regex("""([a-zA-Z0-9_]+:[a-zA-Z0-9_]+)\s*=""")
    private val JSON_STRING_REGEX = Regex(""""[^"\r\n]*"""")
    private val JSON_NUMBER_REGEX = Regex("""\b\d+(\.\d+)?\b""")

    private data class HighlightCacheKey(
        val language: FileLanguage,
        val text: String
    )

    private fun safeAddStyle(builder: AnnotatedString.Builder, textLength: Int, start: Int, end: Int, style: SpanStyle) {
        val s = start.coerceIn(0, textLength)
        val e = end.coerceIn(s, textLength)
        if (e > s) {
            builder.addStyle(style, s, e)
        }
    }

    private val highlightCache = object : java.util.LinkedHashMap<HighlightCacheKey, AnnotatedString>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<HighlightCacheKey, AnnotatedString>?): Boolean {
            return size > 80
        }
    }

    /**
     * High-speed LRU cached syntax highlighting engine (0ms repeated frames, zero lag).
     * 100% Offline, Zero AI, Zero Cloud.
     * Guaranteed crash-proof: catches all Throwables and returns unstyled text on any failure.
     */
    fun highlightCode(text: String, language: FileLanguage): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")
        if (text.length > 50000) return AnnotatedString(text)

        val cacheKey = HighlightCacheKey(language, text)
        synchronized(highlightCache) {
            highlightCache[cacheKey]?.let { return it }
        }

        val result = try {
            buildAnnotatedString {
                append(text)
                val len = text.length

                when (language) {
                    FileLanguage.KOTLIN, FileLanguage.GRADLE -> highlightKotlin(this, text, len)
                    FileLanguage.JAVA -> highlightJava(this, text, len)
                    FileLanguage.RUST -> highlightRust(this, text, len)
                    FileLanguage.CPP -> highlightCpp(this, text, len)
                    FileLanguage.GLSL -> highlightGlsl(this, text, len)
                    FileLanguage.XML -> highlightXml(this, text, len)
                    FileLanguage.JSON, FileLanguage.TOML -> highlightJsonToml(this, text, len)
                    FileLanguage.MARKDOWN -> highlightMarkdownCodeBlocks(this, text, len)
                    else -> {
                        if (text.contains("```")) {
                            highlightMarkdownCodeBlocks(this, text, len)
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            AnnotatedString(text)
        }

        synchronized(highlightCache) {
            highlightCache[cacheKey] = result
        }
        return result
    }

    private fun highlightKotlin(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in KOTLIN_SYMBOLS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxPunctuation))
            }
            for (m in KOTLIN_NUMBER_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxNumber))
            }
            for (m in KOTLIN_TYPES_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxType))
            }
            for (m in KOTLIN_FUNCTION_CALL_REGEX.findAll(text)) {
                val funcRange = m.groups[1]?.range ?: m.range
                safeAddStyle(builder, len, funcRange.first, funcRange.last + 1, SpanStyle(color = SyntaxFunction))
            }
            for (m in KOTLIN_FUNCTION_DECL_REGEX.findAll(text)) {
                val funcName = m.groups[1]?.range
                if (funcName != null) {
                    safeAddStyle(builder, len, funcName.first, funcName.last + 1, SpanStyle(color = SyntaxFunction, fontWeight = FontWeight.Bold))
                }
            }
            for (m in KOTLIN_KEYWORDS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Bold))
            }
            for (m in KOTLIN_ANNOTATION_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxAnnotation, fontWeight = FontWeight.SemiBold))
            }
            for (m in KOTLIN_STRING_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in KOTLIN_CHAR_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in KOTLIN_MULTI_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
            for (m in KOTLIN_SINGLE_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
        } catch (_: Throwable) {}
    }

    private fun highlightJava(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in JAVA_NUMBER_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxNumber))
            }
            for (m in JAVA_TYPES_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxType))
            }
            for (m in JAVA_FUNCTION_CALL_REGEX.findAll(text)) {
                val range = m.groups[1]?.range ?: m.range
                safeAddStyle(builder, len, range.first, range.last + 1, SpanStyle(color = SyntaxFunction))
            }
            for (m in JAVA_KEYWORDS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Bold))
            }
            for (m in JAVA_ANNOTATION_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxAnnotation))
            }
            for (m in JAVA_STRING_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in JAVA_CHAR_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in JAVA_MULTI_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
            for (m in JAVA_SINGLE_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
        } catch (_: Throwable) {}
    }

    private fun highlightRust(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in RUST_SYMBOLS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxPunctuation))
            }
            for (m in RUST_NUMBER_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxNumber))
            }
            for (m in RUST_TYPES_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxType))
            }
            for (m in RUST_LIFETIMES_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxAnnotation))
            }
            for (m in RUST_FUNCTION_CALL_REGEX.findAll(text)) {
                val range = m.groups[1]?.range ?: m.range
                safeAddStyle(builder, len, range.first, range.last + 1, SpanStyle(color = SyntaxFunction))
            }
            for (m in RUST_FUNCTION_DECL_REGEX.findAll(text)) {
                val funcName = m.groups[1]?.range
                if (funcName != null) {
                    safeAddStyle(builder, len, funcName.first, funcName.last + 1, SpanStyle(color = SyntaxFunction, fontWeight = FontWeight.Bold))
                }
            }
            for (m in RUST_MACROS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxMacro, fontWeight = FontWeight.Bold))
            }
            for (m in RUST_KEYWORDS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Bold))
            }
            for (m in RUST_ATTRIBUTES_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxAnnotation, fontWeight = FontWeight.SemiBold))
            }
            for (m in RUST_STRING_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in RUST_CHAR_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in RUST_MULTI_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
            for (m in RUST_DOC_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment, fontWeight = FontWeight.SemiBold))
            }
            for (m in RUST_SINGLE_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
        } catch (_: Throwable) {}
    }

    private fun highlightCpp(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in CPP_SYMBOLS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxPunctuation))
            }
            for (m in CPP_NUMBER_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxNumber))
            }
            for (m in CPP_TYPES_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxType))
            }
            for (m in CPP_FUNCTION_CALL_REGEX.findAll(text)) {
                val range = m.groups[1]?.range ?: m.range
                safeAddStyle(builder, len, range.first, range.last + 1, SpanStyle(color = SyntaxFunction))
            }
            for (m in CPP_KEYWORDS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Bold))
            }
            for (m in CPP_PREPROCESSOR_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxPreprocessor, fontWeight = FontWeight.Bold))
            }
            for (m in CPP_HEADER_INCLUDE_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in CPP_STRING_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in CPP_CHAR_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in CPP_MULTI_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
            for (m in CPP_SINGLE_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
        } catch (_: Throwable) {}
    }

    private fun highlightGlsl(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in GLSL_KEYWORDS_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Bold))
            }
            for (m in CPP_NUMBER_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxNumber))
            }
            for (m in CPP_SINGLE_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
        } catch (_: Throwable) {}
    }

    private fun highlightXml(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in XML_STRING_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in XML_COMMENT_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxComment))
            }
            for (m in XML_TAG_REGEX.findAll(text)) {
                val range = m.groups[1]?.range
                if (range != null) {
                    safeAddStyle(builder, len, range.first, range.last + 1, SpanStyle(color = SyntaxXmlTag, fontWeight = FontWeight.Bold))
                }
            }
            for (m in XML_ATTR_REGEX.findAll(text)) {
                val range = m.groups[1]?.range
                if (range != null) {
                    safeAddStyle(builder, len, range.first, range.last + 1, SpanStyle(color = SyntaxXmlAttr))
                }
            }
        } catch (_: Throwable) {}
    }

    private fun highlightJsonToml(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in JSON_STRING_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxString))
            }
            for (m in JSON_NUMBER_REGEX.findAll(text)) {
                safeAddStyle(builder, len, m.range.first, m.range.last + 1, SpanStyle(color = SyntaxNumber))
            }
        } catch (_: Throwable) {}
    }

    private fun highlightMarkdownCodeBlocks(builder: AnnotatedString.Builder, text: String, len: Int) {
        try {
            for (m in MARKDOWN_CODE_BLOCK_REGEX.findAll(text)) {
                val langTag = m.groups[1]?.value?.lowercase() ?: ""
                val codeGroup = m.groups[2]
                if (codeGroup != null) {
                    val codeText = codeGroup.value
                    val offset = codeGroup.range.first

                    val blockLanguage = when (langTag) {
                        "kotlin", "kt" -> FileLanguage.KOTLIN
                        "java" -> FileLanguage.JAVA
                        "rust", "rs" -> FileLanguage.RUST
                        "cpp", "c++", "cxx", "c", "h", "hpp" -> FileLanguage.CPP
                        "xml" -> FileLanguage.XML
                        "json" -> FileLanguage.JSON
                        else -> FileLanguage.PLAIN
                    }

                    if (blockLanguage != FileLanguage.PLAIN) {
                        val innerAnnotated = highlightCode(codeText, blockLanguage)
                        for (span in innerAnnotated.spanStyles) {
                            safeAddStyle(builder, len, offset + span.start, offset + span.end, span.item)
                        }
                    }
                }
            }
        } catch (_: Throwable) {}
    }
}
