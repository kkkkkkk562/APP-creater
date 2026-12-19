package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

data class LocalCommit(
    val hash: String,
    val message: String,
    val timestamp: Long,
    val author: String = "Developer <offline@local>",
    val filesChangedCount: Int = 1
)

@Composable
fun LocalVcsDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var commitMessage by remember { mutableStateOf("") }
    var currentBranch by remember { mutableStateOf("main") }
    var showBranchMenu by remember { mutableStateOf(false) }

    val commits = remember {
        mutableStateListOf(
            LocalCommit("a1b2c3d", "Initial project creation with Kotlin, Java, C++, Rust, Voxel", System.currentTimeMillis() - 3600000 * 2, filesChangedCount = 14),
            LocalCommit("f4e5d6c", "Optimized 3D Voxel rendering engine and cached drawing paths", System.currentTimeMillis() - 3600000, filesChangedCount = 3),
            LocalCommit("7890abc", "Enabled debug APK output pipeline and direct compilation", System.currentTimeMillis() - 600000, filesChangedCount = 5)
        )
    }

    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioDarkSurface,
        modifier = modifier.widthIn(max = 660.dp).fillMaxWidth(0.96f).fillMaxHeight(0.85f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Commit,
                        contentDescription = null,
                        tint = StudioOrange,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Local Version Control (Git)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("100% Offline repository on device", color = StudioGreenLight, fontSize = 10.sp)
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Branch bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioDarkPanelBg, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountTree, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Active Branch:", color = Color.Gray, fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(currentBranch, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Box {
                        TextButton(
                            onClick = { showBranchMenu = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Switch Branch ▾",
                                color = StudioBlue,
                                fontSize = 11.sp
                            )
                        }

                        DropdownMenu(
                            expanded = showBranchMenu,
                            onDismissRequest = { showBranchMenu = false },
                            modifier = Modifier.background(StudioDarkSurface)
                        ) {
                            listOf("main", "dev-voxel", "feature/cxx-simd", "release-v1").forEach { b ->
                                DropdownMenuItem(
                                    text = { Text(b, color = Color.White, fontSize = 12.sp) },
                                    onClick = {
                                        currentBranch = b
                                        showBranchMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // New Commit Box
                OutlinedTextField(
                    value = commitMessage,
                    onValueChange = { commitMessage = it },
                    label = { Text("Commit Message (e.g. Added voxel biomes)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = StudioBlue,
                        unfocusedBorderColor = StudioDarkBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        if (commitMessage.isNotBlank()) {
                            val newHash = java.util.UUID.randomUUID().toString().take(7)
                            commits.add(0, LocalCommit(newHash, commitMessage.trim(), System.currentTimeMillis()))
                            commitMessage = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Commit Changes Locally", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Local Commit History (${commits.size}):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))

                // Commits list
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(commits, key = { it.hash }) { commit ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = commit.message,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(color = StudioDarkSurface, shape = RoundedCornerShape(4.dp)) {
                                        Text(commit.hash, color = StudioYellow, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(commit.author, color = Color.Gray, fontSize = 10.sp)
                                    Text(dateFormat.format(Date(commit.timestamp)), color = Color.Gray, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = StudioDarkPanelBg)
            ) {
                Text("Close", color = Color.White)
            }
        }
    )
}
