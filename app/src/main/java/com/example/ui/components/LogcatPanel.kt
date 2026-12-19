package com.example.ui.components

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
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BuildLog
import com.example.data.model.LogLevel
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogcatPanel(
    logs: List<BuildLog>,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedLevel by remember { mutableStateOf<LogLevel?>(null) }
    var filterText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val filteredLogs = remember(logs, selectedLevel, filterText) {
        logs.filter { log ->
            (selectedLevel == null || log.level == selectedLevel) &&
                    (filterText.isBlank() || log.message.contains(filterText, ignoreCase = true) || log.tag.contains(filterText, ignoreCase = true))
        }
    }

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.scrollToItem(filteredLogs.size - 1)
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF161719))
    ) {
        // Logcat Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkPanelBg)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = null,
                tint = StudioBlue,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))

            // Search filter box
            Surface(
                color = StudioDarkSurface,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.weight(1f).height(26.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    BasicTextField(
                        value = filterText,
                        onValueChange = { filterText = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                        cursorBrush = SolidColor(StudioBlue),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (filterText.isEmpty()) Text("Filter tag / message...", color = Color.Gray, fontSize = 11.sp)
                            inner()
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Log Level Dropdown/Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(null, LogLevel.VERBOSE, LogLevel.DEBUG, LogLevel.INFO, LogLevel.SUCCESS, LogLevel.WARN, LogLevel.ERROR).forEach { level ->
                    val isSelected = selectedLevel == level
                    val label = level?.name ?: "ALL"
                    Surface(
                        color = if (isSelected) StudioBlue else StudioDarkSurface,
                        shape = RoundedCornerShape(3.dp),
                        modifier = Modifier
                            .clickable { selectedLevel = level }
                            .padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else Color.Gray,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Clear logs
            IconButton(
                onClick = onClearLogs,
                modifier = Modifier.testTag("clear_logs_button")
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Logs", tint = Color.Gray, modifier = Modifier.size(18.dp))
            }
        }

        // Logs Output
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            items(filteredLogs) { log ->
                val (levelColor, levelPrefix) = when (log.level) {
                    LogLevel.VERBOSE -> Pair(Color.Gray, "V")
                    LogLevel.DEBUG -> Pair(StudioBlue, "D")
                    LogLevel.INFO -> Pair(StudioGreen, "I")
                    LogLevel.WARN -> Pair(StudioYellow, "W")
                    LogLevel.ERROR -> Pair(StudioRed, "E")
                    LogLevel.SUCCESS -> Pair(StudioGreenLight, "S")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = timeFormat.format(Date(log.timestamp)),
                        color = Color(0xFF6C707E),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = levelPrefix,
                        color = levelColor,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = log.tag,
                        color = Color(0xFFA6ACCD),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        modifier = Modifier.width(90.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = log.message,
                        color = if (log.level == LogLevel.ERROR) StudioRed else Color(0xFFD6DEEB),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
