package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProjectFile
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun CodeEditorView(
    openFiles: List<ProjectFile>,
    activeFile: ProjectFile?,
    onSelectTab: (ProjectFile) -> Unit,
    onCloseTab: (ProjectFile) -> Unit,
    onContentChange: (String) -> Unit,
    onSaveFile: () -> Unit,
    onSwitchViewMode: (String) -> Unit,
    currentViewMode: String, // "Code", "Split", "Design"
    isAutoSaveEnabled: Boolean = true,
    fontSize: Float = 12f,
    onToggleAutoSave: (Boolean) -> Unit = {},
    highlightedLine: Int? = null,
    modifier: Modifier = Modifier
) {
    if (activeFile == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(StudioDarkEditorBg),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                    tint = Color.DarkGray,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Select a file from Project Explorer to edit",
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }
        }
        return
    }

    // Local editor text state for 120 FPS latency-free typing
    var localTextFieldValue by remember(activeFile.path) {
        mutableStateOf(TextFieldValue(activeFile.content))
    }

    // Undo / Redo history stacks
    val undoStack = remember(activeFile.path) { mutableStateListOf<String>() }
    val redoStack = remember(activeFile.path) { mutableStateListOf<String>() }

    // Editor settings
    var fontSizeSp by remember(fontSize) { mutableFloatStateOf(fontSize) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var isReplacing by remember { mutableStateOf(false) }

    // Auto-sync debounced to ViewModel: 1200ms debounce ensures continuous typing is NEVER interrupted
    LaunchedEffect(localTextFieldValue.text) {
        if (localTextFieldValue.text != activeFile.content) {
            delay(1200)
            onContentChange(localTextFieldValue.text)
        }
    }

    // Keep local synced if external file changes (e.g. reload or template switch)
    LaunchedEffect(activeFile.content, activeFile.lastModified) {
        if (localTextFieldValue.text != activeFile.content) {
            localTextFieldValue = TextFieldValue(activeFile.content)
        }
    }

    val editorScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()

    // Scroll and position cursor at highlighted error line from problem inspector
    LaunchedEffect(highlightedLine, activeFile.path) {
        if (highlightedLine != null && highlightedLine > 0) {
            val lines = localTextFieldValue.text.lines()
            if (highlightedLine <= lines.size) {
                var charIdx = 0
                for (i in 0 until (highlightedLine - 1)) {
                    charIdx += lines[i].length + 1
                }
                val lineLen = lines[highlightedLine - 1].length
                localTextFieldValue = localTextFieldValue.copy(
                    selection = TextRange(charIdx, (charIdx + lineLen).coerceAtMost(localTextFieldValue.text.length))
                )
                val targetScroll = ((highlightedLine - 3).coerceAtLeast(0) * 44)
                editorScrollState.animateScrollTo(targetScroll)
            }
        }
    }

    // High-performance derivedStateOf: only recalculates lineCount integer when newlines change
    val lineCount by remember {
        derivedStateOf {
            var count = 1
            val text = localTextFieldValue.text
            for (i in 0 until text.length) {
                if (text[i] == '\n') count++
            }
            count
        }
    }

    // Gutter text only allocates when lineCount integer actually changes (Zero typing stutter)
    val gutterText by remember {
        derivedStateOf {
            val total = lineCount
            val sb = StringBuilder(total * 4)
            for (i in 1..total) {
                sb.append(i).append('\n')
            }
            sb.toString()
        }
    }

    fun updateContentWithUndo(newText: String) {
        if (newText != localTextFieldValue.text) {
            undoStack.add(localTextFieldValue.text)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
            localTextFieldValue = TextFieldValue(newText, TextRange(newText.length))
        }
    }

    fun handleUndo() {
        if (undoStack.isNotEmpty()) {
            val previous = undoStack.removeAt(undoStack.size - 1)
            redoStack.add(localTextFieldValue.text)
            localTextFieldValue = TextFieldValue(previous, TextRange(previous.length))
        }
    }

    fun handleRedo() {
        if (redoStack.isNotEmpty()) {
            val next = redoStack.removeAt(redoStack.size - 1)
            undoStack.add(localTextFieldValue.text)
            localTextFieldValue = TextFieldValue(next, TextRange(next.length))
        }
    }

    fun insertSymbol(symbol: String) {
        val currentText = localTextFieldValue.text
        val selection = localTextFieldValue.selection
        val newText = if (selection.collapsed) {
            val idx = selection.start.coerceIn(0, currentText.length)
            currentText.substring(0, idx) + symbol + currentText.substring(idx)
        } else {
            val start = selection.min.coerceIn(0, currentText.length)
            val end = selection.max.coerceIn(0, currentText.length)
            currentText.substring(0, start) + symbol + currentText.substring(end)
        }
        val insertPos = selection.min.coerceIn(0, currentText.length)
        val newCursor = (insertPos + symbol.length).coerceAtMost(newText.length)
        updateContentWithUndo(newText)
        localTextFieldValue = TextFieldValue(newText, TextRange(newCursor))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioDarkEditorBg)
    ) {
        // Tab Bar with isolated recomposition scope
        EditorTabsRow(
            openFiles = openFiles,
            activeFilePath = activeFile.path,
            onSelectTab = onSelectTab,
            onCloseTab = onCloseTab,
            currentViewMode = currentViewMode,
            onSwitchViewMode = onSwitchViewMode
        )

        // Offline Problem Inspector Indicator Banner
        if (highlightedLine != null) {
            Surface(
                color = StudioRed.copy(alpha = 0.18f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Error pointer",
                        tint = StudioRed,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Problem Pinpointed: Line $highlightedLine in ${activeFile.name}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (activeFile.isImageFile) {
            ImageViewerView(file = activeFile, modifier = Modifier.weight(1f).fillMaxWidth())
        } else if (activeFile.isNonImageBinary) {
            BinaryFileInspectorView(file = activeFile, modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
            val isLargeFile = localTextFieldValue.text.length > 180_000

            // Action Toolbar with isolated recomposition scope (Typing does NOT recompose toolbar)
            EditorToolbarRow(
                isDirty = activeFile.isDirty,
                isAutoSaveEnabled = isAutoSaveEnabled,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                showSearch = showSearch,
                fontSizeSp = fontSizeSp,
                onSaveFile = {
                    onContentChange(localTextFieldValue.text)
                    onSaveFile()
                },
                onToggleAutoSave = onToggleAutoSave,
                onUndo = { handleUndo() },
                onRedo = { handleRedo() },
                onToggleSearch = { showSearch = !showSearch },
                onAutoFormat = {
                    if (!isLargeFile) {
                        val formatted = formatCodeLines(localTextFieldValue.text)
                        updateContentWithUndo(formatted)
                    }
                },
                onFontSizeMinus = { fontSizeSp = (fontSizeSp - 1f).coerceAtLeast(9f) },
                onFontSizePlus = { fontSizeSp = (fontSizeSp + 1f).coerceAtMost(22f) },
                onInsertSymbol = { insertSymbol(it) }
            )

            if (isLargeFile) {
                Surface(
                    color = StudioBlue.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Large file (${localTextFieldValue.text.length / 1024} KB): syntax highlighting paused to keep editor responsive.",
                        color = StudioBlueLight,
                        fontFamily = StudioSansFontFamily,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Search & Replace Panel (only recomposes when active)
            if (showSearch) {
                EditorSearchPanel(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    replaceQuery = replaceQuery,
                    onReplaceChange = { replaceQuery = it },
                    isReplacing = isReplacing,
                    onToggleReplacing = { isReplacing = !isReplacing },
                    onCloseSearch = { showSearch = false },
                    onReplaceAll = {
                        if (searchQuery.isNotEmpty()) {
                            val replaced = localTextFieldValue.text.replace(searchQuery, replaceQuery)
                            updateContentWithUndo(replaced)
                        }
                    }
                )
            }

            // Code Editor Body: Synchronized line gutter + direct code editing field
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Line numbers gutter - isolated recomposition, only runs when lines change
                EditorGutterView(
                    gutterText = gutterText,
                    fontSizeSp = fontSizeSp,
                    scrollState = editorScrollState
                )

                // Direct code editing field with LRU cached syntax visual transformation (bypassed for huge files)
                val syntaxVisualTransformation = remember(activeFile.language, activeFile.path, isLargeFile) {
                    if (isLargeFile) {
                        VisualTransformation.None
                    } else {
                        VisualTransformation { text ->
                            try {
                                val highlighted = CodeSyntaxHighlighter.highlightCode(text.text, activeFile.language)
                                androidx.compose.ui.text.input.TransformedText(
                                    highlighted,
                                    androidx.compose.ui.text.input.OffsetMapping.Identity
                                )
                            } catch (_: Throwable) {
                                androidx.compose.ui.text.input.TransformedText(
                                    text,
                                    androidx.compose.ui.text.input.OffsetMapping.Identity
                                )
                            }
                        }
                    }
                }

                EditorTextArea(
                    textFieldValue = localTextFieldValue,
                    onValueChange = { localTextFieldValue = it },
                    visualTransformation = syntaxVisualTransformation,
                    fontSizeSp = fontSizeSp,
                    editorScrollState = editorScrollState,
                    horizontalScrollState = horizontalScrollState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun BinaryFileInspectorView(
    file: ProjectFile,
    modifier: Modifier = Modifier
) {
    val decodedBytes = remember(file.path, file.content) {
        com.example.compiler.RealApkBuilder.decodeBinaryContent(file.content)
    }
    val hexPreview = remember(decodedBytes, file.content) {
        val sample = decodedBytes ?: file.content.take(256).toByteArray(Charsets.UTF_8)
        sample.take(192).chunked(16).mapIndexed { rowIdx, row ->
            val offsetStr = "%04X".format(rowIdx * 16)
            val hexStr = row.joinToString(" ") { "%02X".format(it) }.padEnd(47, ' ')
            val asciiStr = row.map { b ->
                val c = b.toInt() and 0xFF
                if (c in 32..126) c.toChar() else '.'
            }.joinToString("")
            "$offsetStr  $hexStr  $asciiStr"
        }.joinToString("\n")
    }
    val magicLabel = remember(decodedBytes, file.name) {
        val b = decodedBytes
        when {
            b != null && b.size >= 4 && b[0] == 'd'.code.toByte() && b[1] == 'e'.code.toByte() && b[2] == 'x'.code.toByte() ->
                "Dalvik Executable (DEX) Bytecode"
            b != null && b.size >= 4 && b[0] == 0x7F.toByte() && b[1] == 'E'.code.toByte() && b[2] == 'L'.code.toByte() && b[3] == 'F'.code.toByte() ->
                "ELF Native Shared Library (.so)"
            b != null && b.size >= 2 && b[0] == 0x50.toByte() && b[1] == 0x4B.toByte() ->
                "ZIP / Java Archive (.jar / .aar)"
            else -> "Compiled Binary Artifact (.${file.name.substringAfterLast('.', "bin")})"
        }
    }

    Column(
        modifier = modifier
            .background(StudioDarkEditorBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = StudioDarkPanelBg,
            shape = RoundedCornerShape(10.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioPurple.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = StudioPurpleLight,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        color = Color.White,
                        fontFamily = StudioSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "$magicLabel • ${decodedBytes?.size ?: file.content.length} bytes",
                        color = StudioBlueLight,
                        fontFamily = StudioMonoFontFamily,
                        fontSize = 11.sp
                    )
                    Text(
                        text = file.path,
                        color = Color.Gray,
                        fontFamily = StudioMonoFontFamily,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Text(
            text = "Binary Hex Preview (Read-Only)",
            color = Color.LightGray,
            fontFamily = StudioSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )

        Surface(
            color = Color.Black,
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = hexPreview.ifBlank { "(No binary header bytes available)" },
                color = StudioGreenLight,
                fontFamily = StudioMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
    }
}

/**
 * Isolated Tab Bar: Keystrokes in editor NEVER cause this bar to recompose.
 */
@Composable
private fun EditorTabsRow(
    openFiles: List<ProjectFile>,
    activeFilePath: String,
    onSelectTab: (ProjectFile) -> Unit,
    onCloseTab: (ProjectFile) -> Unit,
    currentViewMode: String,
    onSwitchViewMode: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioDarkPanelBg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            openFiles.forEach { file ->
                val isActive = file.path == activeFilePath
                Row(
                    modifier = Modifier
                        .background(
                            if (isActive) StudioDarkEditorBg else StudioDarkPanelBg,
                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                        )
                        .clickable { onSelectTab(file) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${file.name}${if (file.isDirty) " *" else ""}",
                        color = if (isActive) Color.White else Color.Gray,
                        fontSize = 12.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Tab",
                        tint = Color.Gray,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { onCloseTab(file) }
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
        }

        if (openFiles.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(18.dp)
                    .background(StudioDarkBorder)
            )
        }

        // Compact View Mode switcher: Code | Split | Design right beside open tabs
        Row(
            modifier = Modifier
                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                .background(StudioDarkSurface, RoundedCornerShape(4.dp))
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Code", "Split", "Design").forEach { mode ->
                val isModeSelected = currentViewMode == mode
                Box(
                    modifier = Modifier
                        .background(
                            if (isModeSelected) StudioBlue else Color.Transparent,
                            RoundedCornerShape(3.dp)
                        )
                        .clickable { onSwitchViewMode(mode) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = mode,
                        color = if (isModeSelected) Color.White else Color.Gray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Isolated Toolbar: Typing characters inside the editor NEVER triggers recomposition of buttons or chips.
 */
@Composable
private fun EditorToolbarRow(
    isDirty: Boolean,
    isAutoSaveEnabled: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    showSearch: Boolean,
    fontSizeSp: Float,
    onSaveFile: () -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleSearch: () -> Unit,
    onAutoFormat: () -> Unit,
    onFontSizeMinus: () -> Unit,
    onFontSizePlus: () -> Unit,
    onInsertSymbol: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioDarkSurface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Save Button
        IconButton(
            onClick = onSaveFile,
            modifier = Modifier.testTag("save_file_button")
        ) {
            Icon(
                imageVector = Icons.Default.Save,
                contentDescription = "Save File",
                tint = if (isDirty) StudioGreen else Color.Gray,
                modifier = Modifier.size(16.dp)
            )
        }

        // Auto-Save Status Badge
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isAutoSaveEnabled) StudioGreen.copy(alpha = 0.15f) else StudioOrange.copy(alpha = 0.15f))
                .clickable { onToggleAutoSave(!isAutoSaveEnabled) }
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("editor_autosave_badge")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isAutoSaveEnabled) StudioGreen else StudioOrange)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isAutoSaveEnabled) "AUTO-SAVE ON" else "MANUAL SAVE",
                    color = if (isAutoSaveEnabled) StudioGreenLight else StudioOrange,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))

        // Undo Button
        IconButton(
            onClick = onUndo,
            enabled = canUndo
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Undo,
                contentDescription = "Undo",
                tint = if (canUndo) Color.White else Color.DarkGray,
                modifier = Modifier.size(16.dp)
            )
        }

        // Redo Button
        IconButton(
            onClick = onRedo,
            enabled = canRedo
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Redo,
                contentDescription = "Redo",
                tint = if (canRedo) Color.White else Color.DarkGray,
                modifier = Modifier.size(16.dp)
            )
        }

        // Search & Replace Toggle
        IconButton(
            onClick = onToggleSearch
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Find & Replace",
                tint = if (showSearch) StudioBlue else Color.Gray,
                modifier = Modifier.size(16.dp)
            )
        }

        // Auto-format / Indent button
        IconButton(
            onClick = onAutoFormat
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.FormatAlignLeft,
                contentDescription = "Auto Format",
                tint = StudioBlueHover,
                modifier = Modifier.size(16.dp)
            )
        }

        // Font size controls
        IconButton(
            onClick = onFontSizeMinus
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Font -", tint = Color.Gray, modifier = Modifier.size(13.dp))
        }
        Text("${fontSizeSp.toInt()}sp", color = Color.Gray, fontSize = 10.sp)
        IconButton(
            onClick = onFontSizePlus
        ) {
            Icon(Icons.Default.Add, contentDescription = "Font +", tint = Color.Gray, modifier = Modifier.size(13.dp))
        }

        VerticalDivider(modifier = Modifier.height(14.dp).padding(horizontal = 4.dp), color = StudioDarkBorder)

        // Quick Code Keypad: { }, ( ), [ ], ", ;, ->, =
        val quickSymbols = listOf("{ }", "( )", "[ ]", "\"", ";", " = ", "->", "fun ", "val ", "class ")
        quickSymbols.forEach { sym ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .background(StudioDarkPanelBg, RoundedCornerShape(3.dp))
                    .clickable { onInsertSymbol(sym) }
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(sym, color = StudioGreenLight, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

/**
 * Isolated Search & Replace Panel
 */
@Composable
private fun EditorSearchPanel(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    replaceQuery: String,
    onReplaceChange: (String) -> Unit,
    isReplacing: Boolean,
    onToggleReplacing: () -> Unit,
    onCloseSearch: () -> Unit,
    onReplaceAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioDarkPanelBg)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                cursorBrush = SolidColor(StudioBlue),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (searchQuery.isEmpty()) Text("Find in file...", color = Color.Gray, fontSize = 11.sp)
                    inner()
                }
            )
            IconButton(onClick = onToggleReplacing) {
                Icon(Icons.Default.FindReplace, contentDescription = "Replace", tint = if (isReplacing) StudioGreen else Color.Gray, modifier = Modifier.size(14.dp))
            }
            IconButton(onClick = onCloseSearch) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray, modifier = Modifier.size(14.dp))
            }
        }

        if (isReplacing) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = replaceQuery,
                    onValueChange = onReplaceChange,
                    textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                    cursorBrush = SolidColor(StudioGreen),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (replaceQuery.isEmpty()) Text("Replace with...", color = Color.Gray, fontSize = 11.sp)
                        inner()
                    }
                )
                Button(
                    onClick = onReplaceAll,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Replace All", fontSize = 10.sp)
                }
            }
        }
    }
}

/**
 * Isolated Gutter: Only recomposes when newlines are added or removed (NOT during standard letter typing).
 */
@Composable
private fun EditorGutterView(
    gutterText: String,
    fontSizeSp: Float,
    scrollState: androidx.compose.foundation.ScrollState
) {
    Box(
        modifier = Modifier
            .width(42.dp)
            .fillMaxHeight()
            .background(StudioDarkGutterBg)
            .verticalScroll(scrollState)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.TopEnd
    ) {
        Text(
            text = gutterText,
            color = Color(0xFF606366),
            fontSize = fontSizeSp.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = (fontSizeSp + 6f).sp
        )
    }
}

/**
 * Isolated Text Area: The only scope that re-evaluates cursor and character input for 120 FPS typing.
 */
@Composable
private fun EditorTextArea(
    textFieldValue: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    visualTransformation: VisualTransformation,
    fontSizeSp: Float,
    editorScrollState: androidx.compose.foundation.ScrollState,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .verticalScroll(editorScrollState)
            .horizontalScroll(horizontalScrollState)
            .padding(8.dp)
    ) {
        BasicTextField(
            value = textFieldValue,
            onValueChange = onValueChange,
            visualTransformation = visualTransformation,
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = fontSizeSp.sp,
                color = Color(0xFFDFE1E5),
                lineHeight = (fontSizeSp + 6f).sp
            ),
            cursorBrush = SolidColor(StudioBlue),
            modifier = Modifier
                .fillMaxSize()
                .testTag("code_editor_textarea")
        )
    }
}

// Simple fast auto-indent formatter
private fun formatCodeLines(text: String): String {
    val lines = text.split("\n")
    val result = StringBuilder()
    var indentLevel = 0

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("}") || trimmed.startsWith(")") || trimmed.startsWith("]")) {
            indentLevel = (indentLevel - 1).coerceAtLeast(0)
        }

        val indentStr = "    ".repeat(indentLevel)
        result.append(indentStr).append(trimmed).append("\n")

        if (trimmed.endsWith("{") || trimmed.endsWith("(") || trimmed.endsWith("[")) {
            indentLevel++
        }
    }

    return result.toString().trimEnd()
}
