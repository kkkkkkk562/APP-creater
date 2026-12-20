package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.FileSearchResult
import com.example.data.model.ProjectFile
import com.example.data.model.SearchMatch
import com.example.ui.theme.*
import java.util.regex.Pattern

@Composable
fun GlobalSearchReplaceDialog(
    files: List<ProjectFile>,
    onDismiss: () -> Unit,
    onJumpToMatch: (filePath: String, lineNumber: Int) -> Unit,
    onReplaceAll: (query: String, replacement: String, matchCase: Boolean, isWholeWord: Boolean, isRegex: Boolean, fileFilter: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var isWholeWord by remember { mutableStateOf(false) }
    var isRegex by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("*.*") }
    var showReplaceMode by remember { mutableStateOf(false) }
    var replaceSuccessMessage by remember { mutableStateOf<String?>(null) }

    val filterOptions = listOf(
        "*.*" to "All Files",
        "*.kt" to "Kotlin (.kt)",
        "*.java" to "Java (.java)",
        "*.xml" to "XML (.xml)",
        "*.gradle" to "Gradle",
        "*.cpp,*.rs" to "C++ / Rust"
    )

    // Compute search matches in real-time
    val searchResults by remember(searchQuery, matchCase, isWholeWord, isRegex, selectedFilter, files) {
        derivedStateOf {
            if (searchQuery.isBlank()) {
                emptyList()
            } else {
                val filteredFiles = files.filter { file ->
                    when (selectedFilter) {
                        "*.kt" -> file.name.endsWith(".kt")
                        "*.java" -> file.name.endsWith(".java")
                        "*.xml" -> file.name.endsWith(".xml")
                        "*.gradle" -> file.name.contains("gradle")
                        "*.cpp,*.rs" -> file.name.endsWith(".cpp") || file.name.endsWith(".rs") || file.name.endsWith(".h")
                        else -> true
                    }
                }

                val pattern: Pattern? = try {
                    val flags = if (matchCase) 0 else Pattern.CASE_INSENSITIVE
                    val regexString = when {
                        isRegex -> searchQuery
                        isWholeWord -> "\\b${Pattern.quote(searchQuery)}\\b"
                        else -> Pattern.quote(searchQuery)
                    }
                    Pattern.compile(regexString, flags)
                } catch (e: Exception) {
                    null
                }

                if (pattern == null) {
                    emptyList()
                } else {
                    filteredFiles.mapNotNull { file ->
                        val matchesInFile = mutableListOf<SearchMatch>()
                        val lines = file.content.lines()
                        for (i in lines.indices) {
                            val line = lines[i]
                            val matcher = pattern.matcher(line)
                            while (matcher.find()) {
                                matchesInFile.add(
                                    SearchMatch(
                                        filePath = file.path,
                                        fileName = file.name,
                                        lineNumber = i + 1,
                                        lineContent = line,
                                        matchStartIndex = matcher.start(),
                                        matchEndIndex = matcher.end()
                                    )
                                )
                            }
                        }
                        if (matchesInFile.isNotEmpty()) {
                            FileSearchResult(file, matchesInFile)
                        } else null
                    }
                }
            }
        }
    }

    val totalMatchesCount = searchResults.sumOf { it.matches.size }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioDarkSurface,
            tonalElevation = 6.dp,
            modifier = modifier
                .fillMaxWidth(0.98f)
                .fillMaxHeight(0.90f)
                .border(1.dp, StudioDarkBorder, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = StudioBlue,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Global Project Search & Grep Engine",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "100% Offline Workspace Full-Text & Regex Scanner",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showReplaceMode = !showReplaceMode }
                        ) {
                            Icon(
                                imageVector = if (showReplaceMode) Icons.Default.FindReplace else Icons.Default.Edit,
                                contentDescription = "Toggle Replace Mode",
                                tint = if (showReplaceMode) StudioOrange else Color.LightGray
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search Input Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        replaceSuccessMessage = null
                    },
                    placeholder = { Text("Find across all project files...", color = Color.Gray, fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = StudioDarkPanelBg,
                        unfocusedContainerColor = StudioDarkPanelBg,
                        focusedBorderColor = StudioBlue,
                        unfocusedBorderColor = StudioDarkBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_search_input")
                )

                // Optional Replace Input Field
                if (showReplaceMode) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = {
                            replaceQuery = it
                            replaceSuccessMessage = null
                        },
                        placeholder = { Text("Replace with...", color = Color.Gray, fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.FindReplace, contentDescription = null, tint = StudioOrange, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (replaceQuery.isNotEmpty()) {
                                IconButton(onClick = { replaceQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = StudioDarkPanelBg,
                            unfocusedContainerColor = StudioDarkPanelBg,
                            focusedBorderColor = StudioOrange,
                            unfocusedBorderColor = StudioDarkBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_replace_input")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Options Row: [Aa] Match Case, [\b] Whole Word, [.*] Regex & Replace Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = matchCase,
                        onClick = { matchCase = !matchCase },
                        label = { Text("Aa Match Case", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioBlue.copy(alpha = 0.3f),
                            selectedLabelColor = StudioBlueLight
                        )
                    )
                    FilterChip(
                        selected = isWholeWord,
                        onClick = { isWholeWord = !isWholeWord },
                        label = { Text("\\b Words", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioBlue.copy(alpha = 0.3f),
                            selectedLabelColor = StudioBlueLight
                        )
                    )
                    FilterChip(
                        selected = isRegex,
                        onClick = { isRegex = !isRegex },
                        label = { Text(".* Regex", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioPurple.copy(alpha = 0.3f),
                            selectedLabelColor = StudioPurpleLight
                        )
                    )

                    // File filter chips
                    filterOptions.forEach { (filterVal, filterLabel) ->
                        FilterChip(
                            selected = selectedFilter == filterVal,
                            onClick = { selectedFilter = filterVal },
                            label = { Text(filterLabel, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioGreen.copy(alpha = 0.3f),
                                selectedLabelColor = StudioGreenLight
                            )
                        )
                    }
                }

                // Replace Action Bar
                if (showReplaceMode && searchQuery.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (totalMatchesCount > 0) "$totalMatchesCount occurrences will be replaced" else "No matches to replace",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )

                        Button(
                            onClick = {
                                onReplaceAll(searchQuery, replaceQuery, matchCase, isWholeWord, isRegex, selectedFilter)
                                replaceSuccessMessage = "Replaced $totalMatchesCount occurrence(s) across ${searchResults.size} file(s)!"
                            },
                            enabled = totalMatchesCount > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = StudioOrange),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("replace_all_button")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Replace All in Project", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Success Message
                if (replaceSuccessMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = StudioGreen.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(replaceSuccessMessage!!, color = StudioGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Results Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            searchQuery.isBlank() -> "Type a query to search across files."
                            searchResults.isEmpty() -> "No occurrences found for '$searchQuery'"
                            else -> "Found $totalMatchesCount match${if (totalMatchesCount > 1) "es" else ""} in ${searchResults.size} file${if (searchResults.size > 1) "s" else ""}:"
                        },
                        color = if (searchResults.isNotEmpty()) StudioBlueLight else Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Results List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(searchResults) { result ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                // File Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                                            contentDescription = null,
                                            tint = when {
                                                result.file.name.endsWith(".kt") -> StudioPurpleLight
                                                result.file.name.endsWith(".java") -> StudioOrange
                                                result.file.name.endsWith(".xml") -> StudioGreenLight
                                                else -> Color.LightGray
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = result.file.name,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = result.file.path,
                                            color = Color.Gray,
                                            fontSize = 10.sp
                                        )
                                    }

                                    Surface(
                                        color = StudioBlue.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "${result.matches.size} match${if (result.matches.size > 1) "es" else ""}",
                                            color = StudioBlueLight,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                HorizontalDivider(color = StudioDarkBorder, thickness = 0.5.dp)
                                Spacer(modifier = Modifier.height(6.dp))

                                // Matches within this file
                                result.matches.forEach { match ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onJumpToMatch(match.filePath, match.lineNumber)
                                            }
                                            .padding(vertical = 4.dp, horizontal = 4.dp)
                                            .testTag("search_match_item"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "L${match.lineNumber}",
                                            color = StudioOrange,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(36.dp)
                                        )

                                        val annotatedLine = buildAnnotatedString {
                                            val line = match.lineContent
                                            val start = match.matchStartIndex.coerceIn(0, line.length)
                                            val end = match.matchEndIndex.coerceIn(start, line.length)

                                            if (start > 0) {
                                                append(line.substring(0, start))
                                            }
                                            withStyle(
                                                style = SpanStyle(
                                                    color = Color.Black,
                                                    background = StudioOrange,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            ) {
                                                append(line.substring(start, end))
                                            }
                                            if (end < line.length) {
                                                append(line.substring(end))
                                            }
                                        }

                                        Text(
                                            text = annotatedLine,
                                            color = Color.LightGray,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Jump to line",
                                            tint = Color.Gray,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
