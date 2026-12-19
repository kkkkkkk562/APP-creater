package com.example.compiler

import com.example.data.model.FileLanguage
import com.example.data.model.ProjectFile

data class CompiledStateVar(
    val name: String,
    val isInt: Boolean,
    val initialInt: Int = 0,
    val initialString: String = ""
)

sealed class CompiledClickAction {
    data class IncrementVar(val varName: String, val delta: Int = 1) : CompiledClickAction()
    data class SetIntVar(val varName: String, val value: Int) : CompiledClickAction()
    data class SetStringVar(val varName: String, val value: String) : CompiledClickAction()
    data class ShowToast(val message: String) : CompiledClickAction()
}

sealed class CompiledUiElement {
    data class TextElement(
        val rawTemplate: String, // May contain $varName or ${varName}
        val fontSizeSp: Float = 16f,
        val colorArgb: Int = 0xFFE2E8F0.toInt(),
        val isBold: Boolean = false
    ) : CompiledUiElement()

    data class ButtonElement(
        val labelTemplate: String,
        val actions: List<CompiledClickAction> = emptyList(),
        val bgColorArgb: Int = 0xFF6366F1.toInt(),
        val textColorArgb: Int = 0xFFFFFFFF.toInt()
    ) : CompiledUiElement()

    data class InputElement(
        val hint: String,
        val boundVarName: String? = null
    ) : CompiledUiElement()

    data class SpacerElement(val heightDp: Int = 12) : CompiledUiElement()
    data object DividerElement : CompiledUiElement()
}

data class CompiledUserClass(
    val packageName: String,
    val simpleName: String,
    val methodNames: List<String>,
    val stringLiterals: List<String>
)

data class CompiledProjectSpec(
    val applicationId: String,
    val appName: String,
    val versionCode: Int,
    val versionName: String,
    val minSdk: Int,
    val targetSdk: Int,
    val launcherActivityFqcn: String,
    val permissions: List<String>,
    val extraStrings: Map<String, String>,
    val backgroundColorArgb: Int,
    val stateVars: List<CompiledStateVar>,
    val uiElements: List<CompiledUiElement>,
    val consolePrintLines: List<String>,
    val logMessages: List<Pair<String, String>>,
    val userClasses: List<CompiledUserClass>,
    val xmlLayouts: Map<String, String>, // layoutName -> titleText
    val assetEntries: Map<String, ByteArray> // assetPath -> bytes
)

object ProjectCompilerParser {

    fun parse(files: List<ProjectFile>): CompiledProjectSpec {
        val gradleFile = files.find {
            it.path == "app/build.gradle.kts" || it.path == "app/build.gradle" || it.name == "build.gradle.kts"
        }
        val manifestFile = files.find { it.name == "AndroidManifest.xml" }
        val stringsFile = files.find { it.name == "strings.xml" }
        val settingsFile = files.find { it.name == "settings.gradle.kts" || it.name == "settings.gradle" }

        val codeFiles = files.filter {
            it.language == FileLanguage.KOTLIN || it.language == FileLanguage.JAVA
        }
        val mainActivityFile = codeFiles.find {
            it.name.equals("MainActivity.kt", true) || it.name.equals("MainActivity.java", true)
        } ?: codeFiles.find {
            it.content.contains("ComponentActivity") ||
                it.content.contains("extends Activity") ||
                it.content.contains(": Activity") ||
                it.content.contains("AppCompatActivity")
        } ?: codeFiles.firstOrNull()

        // 1. Parse package / applicationId
        val gradleAppId = gradleFile?.content?.let {
            Regex("""applicationId\s*=?\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        }
        val gradleNamespace = gradleFile?.content?.let {
            Regex("""namespace\s*=?\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        }
        val manifestPkg = manifestFile?.content?.let {
            Regex("""package\s*=\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        }
        val mainCodePkg = mainActivityFile?.content?.let {
            Regex("""^\s*package\s+([a-zA-Z0-9_.]+)""", RegexOption.MULTILINE).find(it)?.groupValues?.get(1)
        }

        val rawPkg = gradleAppId ?: manifestPkg ?: gradleNamespace ?: mainCodePkg ?: "com.kotlindroid.userapp"
        val applicationId = sanitizePackageName(rawPkg)

        // 2. Parse appName & strings.xml
        val extraStrings = LinkedHashMap<String, String>()
        stringsFile?.content?.let { xml ->
            Regex("""<string\s+[^>]*\bname\s*=\s*["']([^"']+)["'][^>]*>([^<]*)</string>""").findAll(xml).forEach { m ->
                extraStrings[m.groupValues[1]] = unescapeXml(m.groupValues[2].trim())
            }
        }
        val manifestLabel = manifestFile?.content?.let { xml ->
            Regex("""android:label\s*=\s*["']([^"']+)["']""").find(xml)?.groupValues?.get(1)
                ?.takeIf { !it.startsWith("@") }
        }
        val settingsRootName = settingsFile?.content?.let { s ->
            Regex("""rootProject\.name\s*=\s*["']([^"']+)["']""").find(s)?.groupValues?.get(1)
        }
        val appName = extraStrings["app_name"]?.takeIf { it.isNotBlank() }
            ?: manifestLabel?.takeIf { it.isNotBlank() }
            ?: settingsRootName?.takeIf { it.isNotBlank() }
            ?: "UserApp"

        // 3. Parse versionCode, versionName, minSdk, targetSdk
        val versionCode = gradleFile?.content?.let {
            Regex("""versionCode\s*=?\s*(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: 1
        val versionName = gradleFile?.content?.let {
            Regex("""versionName\s*=?\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        } ?: "1.0"
        val minSdk = (gradleFile?.content?.let {
            Regex("""minSdk\s*=?\s*(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: 24).coerceIn(21, 35)
        val targetSdk = (gradleFile?.content?.let {
            Regex("""targetSdk\s*=?\s*(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: 34).coerceIn(minSdk, 36)

        // 4. Parse launcher activity FQCN
        val manifestActName = manifestFile?.content?.let { xml ->
            val actBlockRegex = Regex("""<activity\b(?:(?!/>)[^>])*\bandroid:name\s*=\s*["']([^"']+)["'](?:(?!/>)[^>])*>([\s\S]*?)</activity>""")
            actBlockRegex.findAll(xml).firstOrNull { match ->
                match.groupValues[2].contains("android.intent.action.MAIN")
            }?.groupValues?.get(1)
        }
        val codeActClassName = mainActivityFile?.content?.let { code ->
            Regex("""class\s+([A-Za-z_][A-Za-z0-9_]*)\s*(?::|\bextends\b)""").find(code)?.groupValues?.get(1)
        } ?: "MainActivity"

        val activityPkg = mainCodePkg?.let { sanitizePackageName(it) } ?: applicationId
        val launcherActivityFqcn = when {
            manifestActName != null && manifestActName.startsWith(".") -> {
                if (mainCodePkg != null) "$activityPkg$manifestActName" else "$applicationId$manifestActName"
            }
            manifestActName != null && manifestActName.contains(".") -> manifestActName
            else -> "$activityPkg.$codeActClassName"
        }

        // 5. Parse permissions
        val permissions = manifestFile?.content?.let { xml ->
            Regex("""<uses-permission\s+android:name\s*=\s*["']([^"']+)["']""")
                .findAll(xml)
                .map { it.groupValues[1] }
                .distinct()
                .toList()
        } ?: emptyList()

        // 6. Parse XML layouts
        val xmlLayouts = LinkedHashMap<String, String>()
        val layoutFiles = files.filter { it.path.contains("res/layout/") && it.name.endsWith(".xml") }
        for (lf in layoutFiles) {
            val layoutName = lf.name.removeSuffix(".xml")
            val firstText = Regex("""android:text\s*=\s*["']([^"']+)["']""").find(lf.content)?.groupValues?.get(1)
                ?: appName
            xmlLayouts[layoutName] = firstText
        }

        // 7. Parse user classes & functions from all Kotlin/Java files
        val userClasses = mutableListOf<CompiledUserClass>()
        for (cf in codeFiles) {
            val pkg = Regex("""^\s*package\s+([a-zA-Z0-9_.]+)""", RegexOption.MULTILINE)
                .find(cf.content)?.groupValues?.get(1)?.let { sanitizePackageName(it) } ?: applicationId
            val classMatches = Regex("""\bclass\s+([A-Za-z_][A-Za-z0-9_]*)""").findAll(cf.content).map { it.groupValues[1] }.toList()
            val className = classMatches.firstOrNull() ?: cf.name.substringBeforeLast(".").replace(Regex("[^A-Za-z0-9_]"), "_")
            val methods = Regex("""\b(?:fun|void|int|String|boolean|double|float)\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(""").findAll(cf.content)
                .map { it.groupValues[1] }
                .filter { it != "onCreate" && it != "if" && it != "for" && it != "while" }
                .distinct()
                .take(24)
                .toList()
            val literals = Regex(""""([^"\n\\]{1,120})"""").findAll(cf.content)
                .map { it.groupValues[1] }
                .distinct()
                .take(32)
                .toList()

            if (className != codeActClassName || pkg != activityPkg) {
                userClasses.add(CompiledUserClass(pkg, className, methods, literals))
            }
        }

        // 8. Parse State variables, Background color, UI Elements, println(), and Log calls
        val allCodeText = codeFiles.joinToString("\n") { it.content }
        val stateVars = parseStateVars(allCodeText)
        val bgColor = parseBackgroundColor(mainActivityFile?.content ?: allCodeText)
        val uiElements = parseUiElements(mainActivityFile, layoutFiles, stateVars, extraStrings)
        val consoleLines = parseConsoleOutputs(allCodeText, stateVars)
        val logMessages = parseLogCalls(allCodeText)

        // 9. Bundle C++/Rust/GLSL/Markdown files as assets inside APK
        val assetEntries = LinkedHashMap<String, ByteArray>()
        for (f in files) {
            if (!f.isBinary && (f.name.endsWith(".glsl") || f.name.endsWith(".cpp") || f.name.endsWith(".h") || f.name.endsWith(".rs") || f.name.endsWith(".md") || f.path.startsWith("assets/"))) {
                val assetName = if (f.path.startsWith("assets/")) f.path else "assets/${f.name}"
                assetEntries[assetName] = f.content.toByteArray(Charsets.UTF_8)
            }
        }

        return CompiledProjectSpec(
            applicationId = applicationId,
            appName = appName,
            versionCode = versionCode,
            versionName = versionName,
            minSdk = minSdk,
            targetSdk = targetSdk,
            launcherActivityFqcn = launcherActivityFqcn,
            permissions = permissions,
            extraStrings = extraStrings,
            backgroundColorArgb = bgColor,
            stateVars = stateVars,
            uiElements = uiElements,
            consolePrintLines = consoleLines,
            logMessages = logMessages,
            userClasses = userClasses,
            xmlLayouts = xmlLayouts,
            assetEntries = assetEntries
        )
    }

    private fun parseStateVars(code: String): List<CompiledStateVar> {
        val result = mutableListOf<CompiledStateVar>()
        val seen = mutableSetOf<String>()

        // Kotlin mutableStateOf(0) / mutableStateOf("...") / mutableIntStateOf(0)
        Regex("""(?:var|val)\s+([a-zA-Z_][a-zA-Z0-9_]*)\s*(?:by\s+remember\s*\{\s*)?(?:mutableIntStateOf|mutableStateOf)\s*\(\s*([^)]+)\s*\)""")
            .findAll(code)
            .forEach { m ->
                val name = m.groupValues[1]
                val rawInit = m.groupValues[2].trim()
                if (seen.add(name)) {
                    val intVal = rawInit.toIntOrNull()
                    if (intVal != null) {
                        result.add(CompiledStateVar(name, isInt = true, initialInt = intVal))
                    } else {
                        val strVal = rawInit.trim('"', '\'')
                        result.add(CompiledStateVar(name, isInt = false, initialString = strVal))
                    }
                }
            }

        // Plain var/int/String declarations (outside imports/packages)
        Regex("""(?:var|val|int|private\s+int|String)\s+([a-zA-Z_][a-zA-Z0-9_]*)\s*=\s*(-?\d+|"[^"\n]*")""")
            .findAll(code)
            .forEach { m ->
                val name = m.groupValues[1]
                val rawInit = m.groupValues[2].trim()
                if (seen.add(name) && name != "versionCode" && name != "minSdk" && name != "targetSdk") {
                    val intVal = rawInit.toIntOrNull()
                    if (intVal != null) {
                        result.add(CompiledStateVar(name, isInt = true, initialInt = intVal))
                    } else {
                        result.add(CompiledStateVar(name, isInt = false, initialString = rawInit.trim('"')))
                    }
                }
            }

        return result.take(12)
    }

    private fun parseBackgroundColor(code: String): Int {
        val hexMatch = Regex("""Color\s*\(\s*0x([0-9A-Fa-f]{8})\s*\)""").find(code)
        if (hexMatch != null) {
            return hexMatch.groupValues[1].toLong(16).toInt()
        }
        val parseColorMatch = Regex("""Color\.parseColor\s*\(\s*["']#([0-9A-Fa-f]{6,8})["']\s*\)""").find(code)
        if (parseColorMatch != null) {
            val h = parseColorMatch.groupValues[1]
            return if (h.length == 6) (0xFF000000L or h.toLong(16)).toInt() else h.toLong(16).toInt()
        }
        return 0xFF0F1117.toInt()
    }

    private fun parseUiElements(
        mainFile: ProjectFile?,
        layoutFiles: List<ProjectFile>,
        stateVars: List<CompiledStateVar>,
        strings: Map<String, String>
    ): List<CompiledUiElement> {
        val elements = mutableListOf<CompiledUiElement>()
        val code = mainFile?.content ?: ""

        // Check if Java/Kotlin uses setContentView(R.layout.xxx)
        val layoutRef = Regex("""R\.layout\.([a-zA-Z0-9_]+)""").find(code)?.groupValues?.get(1)
        val activeXml = if (layoutRef != null) {
            layoutFiles.find { it.name == "$layoutRef.xml" }
        } else {
            layoutFiles.find { it.name == "activity_main.xml" }
        }

        // Scan Kotlin Compose / Java View constructs in order of appearance
        val events = mutableListOf<Pair<Int, CompiledUiElement>>()

        // 1. Compose Button(onClick = { ... }) { ... Text("...") ... }
        val buttonRegex = Regex("""Button\s*\(([\s\S]{0,400}?)\)\s*\{([\s\S]{0,300}?)\}""")
        val buttonRanges = mutableListOf<IntRange>()
        buttonRegex.findAll(code).forEach { m ->
            buttonRanges.add(m.range)
            val args = m.groupValues[1]
            val body = m.groupValues[2]
            val label = Regex("""Text\s*\(\s*(?:text\s*=\s*)?"([^"]*)"""").find(body)?.groupValues?.get(1)
                ?: Regex(""""([^"]+)"""").find(body)?.groupValues?.get(1)
                ?: "Action"
            val actions = parseClickActions(args, stateVars)
            events.add(m.range.first to CompiledUiElement.ButtonElement(label, actions))
        }

        // 2. Compose Text("...") or Text(text = "...") NOT inside a Button body
        val textRegex = Regex("""\bText\s*\(\s*(?:text\s*=\s*)?"([^"\n]*)"([^)]*)\)""")
        textRegex.findAll(code).forEach { m ->
            val pos = m.range.first
            if (buttonRanges.none { pos in it }) {
                val txt = m.groupValues[1]
                val restArgs = m.groupValues[2]
                val sp = Regex("""fontSize\s*=\s*(\d+)\s*\.sp""").find(restArgs)?.groupValues?.get(1)?.toFloatOrNull() ?: 16f
                val isBold = restArgs.contains("Bold") || sp >= 20f
                val color = Regex("""Color\s*\(\s*0x([0-9A-Fa-f]{8})\s*\)""").find(restArgs)
                    ?.groupValues?.get(1)?.toLong(16)?.toInt() ?: 0xFFE2E8F0.toInt()
                events.add(pos to CompiledUiElement.TextElement(txt, fontSizeSp = sp, colorArgb = color, isBold = isBold))
            }
        }

        // 3. Compose OutlinedTextField / TextField
        val fieldRegex = Regex("""(?:Outlined)?TextField\s*\(([\s\S]{0,250}?)\)""")
        fieldRegex.findAll(code).forEach { m ->
            val args = m.groupValues[1]
            val label = Regex("""(?:label|placeholder)\s*=\s*\{\s*Text\s*\(\s*"([^"]*)"""").find(args)?.groupValues?.get(1)
                ?: "Enter text..."
            val boundVar = Regex("""value\s*=\s*([a-zA-Z_][a-zA-Z0-9_]*)""").find(args)?.groupValues?.get(1)
            events.add(m.range.first to CompiledUiElement.InputElement(label, boundVar))
        }

        // 4. Java / Android View TextView.setText("...") / Button.setText("...")
        Regex("""setText\s*\(\s*"([^"]*)"\s*\)""").findAll(code).forEach { m ->
            events.add(m.range.first to CompiledUiElement.TextElement(m.groupValues[1], fontSizeSp = 17f))
        }

        // Sort by source appearance position
        events.sortBy { it.first }
        elements.addAll(events.map { it.second })

        // 5. If no programmatic Compose/View UI elements found, parse XML layout if present
        if (elements.isEmpty() && activeXml != null) {
            elements.addAll(parseXmlLayoutWidgets(activeXml.content, strings))
        }

        return elements
    }

    private fun parseClickActions(onClickBlock: String, stateVars: List<CompiledStateVar>): List<CompiledClickAction> {
        val actions = mutableListOf<CompiledClickAction>()
        val intVarNames = stateVars.filter { it.isInt }.map { it.name }.toSet()

        // var++ or var--
        Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\s*\+\+""").findAll(onClickBlock).forEach { m ->
            val v = m.groupValues[1]
            if (v in intVarNames) actions.add(CompiledClickAction.IncrementVar(v, 1))
        }
        Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\s*--""").findAll(onClickBlock).forEach { m ->
            val v = m.groupValues[1]
            if (v in intVarNames) actions.add(CompiledClickAction.IncrementVar(v, -1))
        }
        // var += N
        Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\s*\+=\s*(\d+)""").findAll(onClickBlock).forEach { m ->
            val v = m.groupValues[1]
            val delta = m.groupValues[2].toIntOrNull() ?: 1
            if (v in intVarNames) actions.add(CompiledClickAction.IncrementVar(v, delta))
        }
        // var = 0 or var = "..."
        Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\s*=\s*(-?\d+)\b""").findAll(onClickBlock).forEach { m ->
            val v = m.groupValues[1]
            val valInt = m.groupValues[2].toIntOrNull()
            if (v in intVarNames && valInt != null) {
                actions.add(CompiledClickAction.SetIntVar(v, valInt))
            }
        }
        Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\s*=\s*"([^"]*)"""").findAll(onClickBlock).forEach { m ->
            actions.add(CompiledClickAction.SetStringVar(m.groupValues[1], m.groupValues[2]))
        }
        // Toast.makeText(..., "...", ...)
        Regex("""Toast\.makeText\s*\([^,]+,\s*"([^"]*)"[^)]*\)""").findAll(onClickBlock).forEach { m ->
            actions.add(CompiledClickAction.ShowToast(m.groupValues[1]))
        }
        // println("...") inside onClick -> show as Toast too so user sees feedback on click!
        Regex("""println\s*\(\s*"([^"]*)"\s*\)""").findAll(onClickBlock).forEach { m ->
            actions.add(CompiledClickAction.ShowToast(m.groupValues[1]))
        }

        return actions
    }

    private fun parseXmlLayoutWidgets(xml: String, strings: Map<String, String>): List<CompiledUiElement> {
        val result = mutableListOf<CompiledUiElement>()
        val tagRegex = Regex("""<(TextView|Button|EditText)\b([\s\S]*?)/>""")
        tagRegex.findAll(xml).forEach { m ->
            val tag = m.groupValues[1]
            val attrs = m.groupValues[2]
            val rawText = Regex("""android:text\s*=\s*["']([^"']*)["']""").find(attrs)?.groupValues?.get(1) ?: ""
            val resolvedText = if (rawText.startsWith("@string/")) {
                strings[rawText.removePrefix("@string/")] ?: rawText
            } else {
                rawText
            }
            val sp = Regex("""android:textSize\s*=\s*["'](\d+)sp["']""").find(attrs)?.groupValues?.get(1)?.toFloatOrNull() ?: 16f

            when (tag) {
                "TextView" -> if (resolvedText.isNotBlank()) {
                    result.add(CompiledUiElement.TextElement(resolvedText, fontSizeSp = sp))
                }
                "Button" -> result.add(
                    CompiledUiElement.ButtonElement(
                        labelTemplate = resolvedText.ifBlank { "Button" },
                        actions = listOf(CompiledClickAction.ShowToast("${resolvedText.ifBlank { "Button" }} clicked!"))
                    )
                )
                "EditText" -> {
                    val hint = Regex("""android:hint\s*=\s*["']([^"']*)["']""").find(attrs)?.groupValues?.get(1) ?: "Input"
                    result.add(CompiledUiElement.InputElement(hint))
                }
            }
        }
        return result
    }

    private fun parseConsoleOutputs(code: String, stateVars: List<CompiledStateVar>): List<String> {
        val lines = mutableListOf<String>()
        Regex("""(?:System\.out\.)?println\s*\(\s*"([^"]*)"\s*\)""").findAll(code).forEach { m ->
            lines.add(resolveInitialTemplate(m.groupValues[1], stateVars))
        }
        return lines.distinct().take(20)
    }

    private fun parseLogCalls(code: String): List<Pair<String, String>> {
        val logs = mutableListOf<Pair<String, String>>()
        Regex("""Log\.[divew]\s*\(\s*"([^"]*)"\s*,\s*"([^"]*)"\s*\)""").findAll(code).forEach { m ->
            logs.add(m.groupValues[1] to m.groupValues[2])
        }
        return logs.take(10)
    }

    fun resolveInitialTemplate(template: String, stateVars: List<CompiledStateVar>): String {
        var out = template
        for (v in stateVars.sortedByDescending { it.name.length }) {
            val replacement = if (v.isInt) v.initialInt.toString() else v.initialString
            val escaped = Regex.escapeReplacement(replacement)
            out = out.replace("\${${v.name}}", replacement)
            out = Regex("\\$" + Regex.escape(v.name) + "(?![A-Za-z0-9_])").replace(out, escaped)
        }
        return out
    }

    fun sanitizePackageName(raw: String): String {
        val segments = raw.trim()
            .lowercase()
            .split(".")
            .map { seg ->
                val cleaned = seg.replace(Regex("[^a-z0-9_]"), "")
                if (cleaned.isEmpty()) "app"
                else if (cleaned[0].isDigit()) "p$cleaned"
                else cleaned
            }
            .filter { it.isNotBlank() }

        return when {
            segments.size >= 2 -> segments.joinToString(".")
            segments.size == 1 -> "com.${segments[0]}"
            else -> "com.kotlindroid.userapp"
        }
    }

    private fun unescapeXml(s: String): String {
        return s.replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    }
}
