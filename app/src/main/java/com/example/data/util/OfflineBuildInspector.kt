package com.example.data.util

import com.example.data.model.BuildIssue
import com.example.data.model.DiagnosticSeverity
import com.example.data.model.FileLanguage
import com.example.data.model.ProjectFile
import org.xml.sax.InputSource
import org.xml.sax.SAXParseException
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

object OfflineBuildInspector {

    fun inspectProject(files: List<ProjectFile>): List<BuildIssue> {
        val issues = mutableListOf<BuildIssue>()
        for (file in files) {
            if (file.isFolder || file.isBinary || file.isImageFile) continue
            when (file.language) {
                FileLanguage.XML -> inspectXmlFile(file, issues)
                FileLanguage.KOTLIN, FileLanguage.JAVA -> inspectBraceBalance(file, issues)
                else -> Unit
            }
        }
        return issues
    }

    private fun inspectXmlFile(file: ProjectFile, issues: MutableList<BuildIssue>) {
        val trimmed = file.content.trim()
        if (trimmed.isEmpty()) {
            issues.add(
                BuildIssue(
                    severity = DiagnosticSeverity.ERROR,
                    tool = "AAPT2 XML",
                    filePath = file.path,
                    fileName = file.name,
                    lineNumber = 1,
                    columnNumber = 1,
                    message = "XML resource file is empty.",
                    suggestion = "Add a valid root XML element (e.g., <resources> or <manifest>)."
                )
            )
            return
        }

        try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isValidating = false
                isXIncludeAware = false
                isExpandEntityReferences = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
            }
            val builder = factory.newDocumentBuilder()
            builder.setErrorHandler(null)
            builder.parse(InputSource(StringReader(trimmed)))
        } catch (e: SAXParseException) {
            val line = e.lineNumber.coerceAtLeast(1)
            val col = e.columnNumber.coerceAtLeast(1)
            val snippet = file.content.lines().getOrNull(line - 1)
            issues.add(
                BuildIssue(
                    severity = DiagnosticSeverity.ERROR,
                    tool = "AAPT2 XML",
                    filePath = file.path,
                    fileName = file.name,
                    lineNumber = line,
                    columnNumber = col,
                    message = e.message ?: "Malformed XML syntax.",
                    codeSnippet = snippet,
                    suggestion = "Verify matching opening/closing XML tags and properly quoted attributes."
                )
            )
        } catch (e: Exception) {
            issues.add(
                BuildIssue(
                    severity = DiagnosticSeverity.ERROR,
                    tool = "AAPT2 XML",
                    filePath = file.path,
                    fileName = file.name,
                    lineNumber = 1,
                    columnNumber = 1,
                    message = e.message ?: "Unable to parse XML resource.",
                    codeSnippet = file.content.lines().firstOrNull()
                )
            )
        }
    }

    private fun inspectBraceBalance(file: ProjectFile, issues: MutableList<BuildIssue>) {
        val src = file.content
        var depth = 0
        var line = 1
        var col = 0
        var i = 0
        var inLineComment = false
        var blockCommentDepth = 0
        var inDoubleQuote = false
        var inTripleQuote = false
        var inChar = false
        var lastOpenLine = 1

        while (i < src.length) {
            val c = src[i]
            val next = if (i + 1 < src.length) src[i + 1] else '\u0000'
            if (c == '\n') {
                line++
                col = 0
                inLineComment = false
                i++
                continue
            }
            col++

            if (inLineComment) {
                i++
                continue
            }
            if (blockCommentDepth > 0) {
                if (file.language == FileLanguage.KOTLIN && c == '/' && next == '*') {
                    blockCommentDepth++
                    i += 2
                    col++
                    continue
                }
                if (c == '*' && next == '/') {
                    blockCommentDepth--
                    i += 2
                    col++
                    continue
                }
                i++
                continue
            }
            if (inTripleQuote) {
                if (c == '"' && next == '"' && i + 2 < src.length && src[i + 2] == '"') {
                    // Consume any run of 3+ quotes so """" closes the raw string cleanly instead of starting a new double-quoted string.
                    var quoteEnd = i + 3
                    while (quoteEnd < src.length && src[quoteEnd] == '"') quoteEnd++
                    val consumed = quoteEnd - i
                    inTripleQuote = false
                    i = quoteEnd
                    col += (consumed - 1)
                    continue
                }
                i++
                continue
            }
            if (inDoubleQuote) {
                if (c == '\\') {
                    i += 2
                    col++
                    continue
                }
                if (c == '"') inDoubleQuote = false
                i++
                continue
            }
            if (inChar) {
                if (c == '\\') {
                    i += 2
                    col++
                    continue
                }
                if (c == '\'') inChar = false
                i++
                continue
            }

            if (c == '/' && next == '/') {
                inLineComment = true
                i += 2
                col++
                continue
            }
            if (c == '/' && next == '*') {
                blockCommentDepth = 1
                i += 2
                col++
                continue
            }
            if (c == '"' && next == '"' && i + 2 < src.length && src[i + 2] == '"') {
                inTripleQuote = true
                i += 3
                col += 2
                continue
            }
            if (c == '"') {
                inDoubleQuote = true
                i++
                continue
            }
            if (c == '\'') {
                inChar = true
                i++
                continue
            }

            if (c == '{') {
                if (depth == 0) lastOpenLine = line
                depth++
            } else if (c == '}') {
                depth--
                if (depth < 0) {
                    issues.add(
                        BuildIssue(
                            severity = DiagnosticSeverity.ERROR,
                            tool = if (file.language == FileLanguage.KOTLIN) "Kotlinc" else "Javac",
                            filePath = file.path,
                            fileName = file.name,
                            lineNumber = line,
                            columnNumber = col.coerceAtLeast(1),
                            message = "Unexpected closing brace '}'.",
                            codeSnippet = src.lines().getOrNull(line - 1),
                            suggestion = "Remove extra '}' or add matching opening '{'."
                        )
                    )
                    return
                }
            }
            i++
        }

        if (depth > 0) {
            issues.add(
                BuildIssue(
                    severity = DiagnosticSeverity.ERROR,
                    tool = if (file.language == FileLanguage.KOTLIN) "Kotlinc" else "Javac",
                    filePath = file.path,
                    fileName = file.name,
                    lineNumber = lastOpenLine,
                    columnNumber = 1,
                    message = "Unclosed '{' block ($depth missing closing brace(s)).",
                    codeSnippet = src.lines().getOrNull(lastOpenLine - 1),
                    suggestion = "Add the missing '}' before the end of ${file.name}."
                )
            )
        }
    }
}
