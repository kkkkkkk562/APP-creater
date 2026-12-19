package com.example.ui.components

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProjectFile
import com.example.data.util.SampleImageHelper
import com.example.ui.theme.*

/**
 * 100% Offline Photo & Image Drawable Viewer for PNG, JPEG, and WebP assets.
 * Displays high-resolution bitmap preview, image metadata, and copyable Android Compose & XML snippets.
 */
@Composable
fun ImageViewerView(
    file: ProjectFile,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    // Decode Bitmap safely offline
    val bitmap: Bitmap? = remember(file.content, file.path) {
        SampleImageHelper.decodeBase64ToBitmap(file.content)
    }

    var backgroundMode by remember { mutableStateOf("Checkered") } // "Checkered", "Dark", "Light"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioDarkEditorBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Top Info Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = StudioDarkSurface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioBlue.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = StudioBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = file.name,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (bitmap != null) "${bitmap.width} × ${bitmap.height} px • ${file.extension.uppercase()} Photo" else "Drawable Image Resource",
                            color = StudioGreenLight,
                            fontSize = 11.sp
                        )
                    }
                }

                // Background toggle
                Row(
                    modifier = Modifier
                        .background(StudioDarkBg, RoundedCornerShape(8.dp))
                        .padding(2.dp)
                ) {
                    listOf("Checkered", "Dark", "Light").forEach { mode ->
                        val isSelected = backgroundMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) StudioBlue else Color.Transparent)
                                .clickable { backgroundMode = mode }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = mode,
                                color = if (isSelected) Color.White else Color.Gray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Canvas / Image Preview Container
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp, max = 340.dp),
            colors = CardDefaults.cardColors(
                containerColor = when (backgroundMode) {
                    "Dark" -> Color(0xFF0D1117)
                    "Light" -> Color(0xFFF0F2F5)
                    else -> Color.Transparent
                }
            ),
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (backgroundMode == "Checkered") {
                    // Checkered pattern for transparency
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val squareSize = 16.dp.toPx()
                        val cols = (size.width / squareSize).toInt() + 1
                        val rows = (size.height / squareSize).toInt() + 1
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val isEven = (r + c) % 2 == 0
                                drawRect(
                                    color = if (isEven) Color(0xFF161B22) else Color(0xFF0F141C),
                                    topLeft = Offset(c * squareSize, r * squareSize),
                                    size = Size(squareSize, squareSize)
                                )
                            }
                        }
                    }
                }

                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = file.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .testTag("photo_preview_image")
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.BrokenImage, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Image binary loaded (${file.content.length} chars)", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Code Snippets Section: How to use this photo in Android
        Text(
            text = "USAGE IN ANDROID APP",
            color = Color.LightGray,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        val safeResName = remember(file.nameWithoutExtension) {
            val normalized = file.nameWithoutExtension
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .trim('_')
                .ifBlank { "image_asset" }
            if (normalized.first().isDigit()) "img_$normalized" else normalized
        }

        // 1. Jetpack Compose Code Snippet
        val composeSnippet = "Image(\n    painter = painterResource(id = R.drawable.$safeResName),\n    contentDescription = \"$safeResName\",\n    modifier = Modifier.size(64.dp)\n)"
        CodeSnippetCard(
            title = "Jetpack Compose",
            code = composeSnippet,
            onCopy = {
                clipboardManager.setText(AnnotatedString(composeSnippet))
                Toast.makeText(context, "Copied Compose snippet!", Toast.LENGTH_SHORT).show()
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 2. XML Layout Snippet
        val xmlSnippet = "<ImageView\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:src=\"@drawable/$safeResName\"\n    android:contentDescription=\"$safeResName\" />"
        CodeSnippetCard(
            title = "XML Layout",
            code = xmlSnippet,
            onCopy = {
                clipboardManager.setText(AnnotatedString(xmlSnippet))
                Toast.makeText(context, "Copied XML snippet!", Toast.LENGTH_SHORT).show()
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Kotlin Bitmap Decoding Snippet
        val kotlinSnippet = "val bitmap = BitmapFactory.decodeResource(resources, R.drawable.$safeResName)"
        CodeSnippetCard(
            title = "Kotlin Bitmap (Native/Canvas)",
            code = kotlinSnippet,
            onCopy = {
                clipboardManager.setText(AnnotatedString(kotlinSnippet))
                Toast.makeText(context, "Copied Kotlin snippet!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun CodeSnippetCard(
    title: String,
    code: String,
    onCopy: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioDarkSurface),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    color = StudioGreenLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy code",
                        tint = StudioBlueLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B0E14), RoundedCornerShape(6.dp))
                    .padding(8.dp)
            ) {
                Text(
                    text = code,
                    color = Color(0xFFD4D4D4),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
