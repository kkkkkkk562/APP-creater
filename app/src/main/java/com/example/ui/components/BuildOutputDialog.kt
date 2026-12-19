package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.theme.StudioDarkSurface

@Composable
fun BuildOutputDialog(
    selectedTask: BuildTaskType,
    onSelectTask: (BuildTaskType) -> Unit,
    report: BuildOutputReport?,
    issues: List<BuildIssue>,
    isBuilding: Boolean,
    onRunBuild: (BuildTaskType) -> Unit,
    onScanIssues: () -> Unit,
    onJumpToIssue: (BuildIssue) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler {
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(12.dp),
            color = StudioDarkSurface
        ) {
            BuildOutputPanel(
                selectedTask = selectedTask,
                onSelectTask = onSelectTask,
                report = report,
                issues = issues,
                isBuilding = isBuilding,
                onRunBuild = onRunBuild,
                onScanIssues = onScanIssues,
                onJumpToIssue = onJumpToIssue,
                onClose = onDismiss,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
