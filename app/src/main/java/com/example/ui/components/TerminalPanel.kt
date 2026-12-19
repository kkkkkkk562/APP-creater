package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BuildTaskType
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import com.example.data.model.SavedProject
import com.example.data.model.TerminalLine
import com.example.ui.theme.*

@Composable
fun TerminalPanel(
    terminalLines: List<TerminalLine> = emptyList(),
    onSendCommand: (String) -> Unit = {},
    onClearTerminal: () -> Unit = {},
    files: List<ProjectFile> = emptyList(),
    modules: List<ProjectModule> = emptyList(),
    savedProjects: List<SavedProject> = emptyList(),
    selectedTarget: String = "app",
    activeFile: ProjectFile? = null,
    onBackToEditor: () -> Unit = {},
    onTriggerBuild: () -> Unit = {},
    onExecuteBuildTask: (BuildTaskType) -> Unit = {},
    onOpenFile: (ProjectFile) -> Unit = {},
    onRenameFile: (oldName: String, newName: String, callback: (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    onCreateFile: (fileName: String, callback: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onDeleteFile: (target: String, callback: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onExportToDownloads: () -> Unit = {},
    onOpenProject: (SavedProject) -> Unit = {},
    onOpenProjectImporter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler {
        onBackToEditor()
    }

    var inputCommand by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(terminalLines.size) {
        if (terminalLines.isNotEmpty()) {
            listState.animateScrollToItem(terminalLines.size - 1)
        }
    }

    fun submitCommand(cmd: String) {
        val trimmed = cmd.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.equals("clear", ignoreCase = true) || trimmed.equals("cls", ignoreCase = true)) {
            onClearTerminal()
        } else {
            onSendCommand(trimmed)
        }
        inputCommand = ""
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF141517))
            .padding(6.dp)
    ) {
        // Top Navigation Header: Prominent Back to Code Editor Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkHeader, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(
                onClick = onBackToEditor,
                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("terminal_back_to_editor_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Back to Code Editor",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = StudioGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Sandbox Shell",
                    color = StudioGreenLight,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick Action Command Chips for Instant Response
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val quickCommands = listOf("help", "build", "tasks", "sdk", "status", "ls", "download", "problems", "output", "sandbox", "clear")
            quickCommands.forEach { cmd ->
                Surface(
                    color = StudioDarkSurface,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.clickable {
                        submitCommand(cmd)
                    }
                ) {
                    Text(
                        text = cmd,
                        color = when (cmd) {
                            "help" -> StudioGreen
                            "build" -> StudioOrange
                            "tasks" -> StudioPurple
                            "sdk" -> StudioGreenLight
                            "download" -> StudioBlue
                            "sandbox" -> StudioGreenLight
                            "problems" -> StudioRed
                            "output" -> StudioBlueLight
                            else -> Color.LightGray
                        },
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Terminal Output History
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(terminalLines, key = { it.id }) { line ->
                Text(
                    text = line.text,
                    color = line.color,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Terminal Prompt Input Line with Send Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkSurface, RoundedCornerShape(4.dp))
                .padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "droidstudio$ ",
                color = StudioGreen,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )

            BasicTextField(
                value = inputCommand,
                onValueChange = { newVal ->
                    if (newVal.contains("\n")) {
                        submitCommand(newVal.replace("\n", ""))
                    } else {
                        inputCommand = newVal
                    }
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                ),
                cursorBrush = SolidColor(StudioGreen),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = { submitCommand(inputCommand) },
                    onDone = { submitCommand(inputCommand) },
                    onGo = { submitCommand(inputCommand) }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_input_field")
            )

            IconButton(
                onClick = { submitCommand(inputCommand) },
                modifier = Modifier.testTag("terminal_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Execute Command",
                    tint = StudioGreen,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
