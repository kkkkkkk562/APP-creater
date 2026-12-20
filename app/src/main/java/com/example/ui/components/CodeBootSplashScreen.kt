package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun CodeBootSplashScreen(
    onFinishBoot: () -> Unit,
    onOpenSavedProjects: () -> Unit,
    onOpenNewProject: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    var currentStep by remember { mutableIntStateOf(0) }
    var codeLinesVisible by remember { mutableIntStateOf(0) }

    // Pulsing neon glow animation
    val infiniteTransition = rememberInfiniteTransition(label = "glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    // Code lines to stream
    val rawCodeLines = remember {
        listOf(
            "package com.kotlindroid.ide.runtime",
            "",
            "import androidx.compose.material3.*",
            "import com.example.voxel.Voxel3DEngine",
            "import com.example.nativebridge.RustBridge",
            "",
            "@Composable",
            "fun KotlinDroidKernel() {",
            "    val sdk = OfficialAndroidSdk.verify(api = 35)",
            "    val engine3D = Voxel3DEngine.initSIMD(depth = 128)",
            "    val rustJni = RustBridge.linkTarget(\"aarch64\")",
            "    println(\"SDK API 35 • NDK • Rust • AAR/JAR Ready\")",
            "}"
        )
    }

    // Step titles
    val bootSteps = listOf(
        "Initializing Android SDK & Gradle Toolchain",
        "Checking Cached Android API 35 Platform (dl.google.com)",
        "Cargo NDK 1.82 & Clang 18.0 Toolchain Linked",
        "Kotlin, Java, C++ NDK, Rust, AAR & JAR Importer Ready",
        "Workspace Indexed • All Systems Ready"
    )

    val context = androidx.compose.ui.platform.LocalContext.current
    val settingsManager = remember { com.example.data.repository.StudioSettingsManager.getInstance(context) }
    var autoCloseBoot by remember { mutableStateOf(settingsManager.isAutoCloseBootEnabled) }

    androidx.activity.compose.BackHandler {
        onFinishBoot()
    }

    LaunchedEffect(Unit) {
        // Run smooth progress animation
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 3500, easing = LinearOutSlowInEasing)
        )
        // Only automatically close if the user explicitly enabled auto-close!
        if (autoCloseBoot) {
            delay(800)
            onFinishBoot()
        }
    }

    // Sync line reveal and step reveal based on progress
    LaunchedEffect(progress.value) {
        val pct = progress.value
        codeLinesVisible = ((pct * (rawCodeLines.size + 1)).toInt()).coerceIn(1, rawCodeLines.size)
        currentStep = ((pct * (bootSteps.size + 1)).toInt()).coerceIn(0, bootSteps.size)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070A0F))
    ) {
        val isTablet = maxWidth >= 768.dp

        // Ambient cyber glow background
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(StudioBlue.copy(alpha = 0.12f * glowAlpha), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.25f),
                    radius = size.width * 0.6f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(StudioGreen.copy(alpha = 0.10f * glowAlpha), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.75f),
                    radius = size.width * 0.5f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = if (isTablet) 32.dp else 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ==========================================
            // TOP BAR: Studio Brand & Skip Button
            // ==========================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "KotlinDroid Studio",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            letterSpacing = 0.5.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(StudioGreen)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "ANDROID SDK ENGINE",
                                color = StudioGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Start a New Project directly from splash
                    Button(
                        onClick = onOpenNewProject,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("boot_new_project_button")
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("New Project", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Open Saved Projects direct shortcut
                    OutlinedButton(
                        onClick = onOpenSavedProjects,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioGreen.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = StudioGreen.copy(alpha = 0.1f)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("boot_open_saved_projects_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Saved Projects", color = StudioGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Skip intro button
                    TextButton(
                        onClick = onFinishBoot,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("boot_skip_button")
                    ) {
                        Text("Skip", color = Color.LightGray, fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(14.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ==========================================
            // CENTER: Code IDE Window & Boot Telemetry
            // ==========================================
            if (isTablet) {
                // Tablet Landscape: side-by-side terminal & diagnostics
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(modifier = Modifier.weight(1.3f)) {
                        TerminalCodeWindow(rawCodeLines, codeLinesVisible, glowAlpha)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        BootDiagnosticsPanel(bootSteps, currentStep, progress.value)
                    }
                }
            } else {
                // Phone Portrait: Stacked Terminal + Diagnostics
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.weight(1.2f)) {
                        TerminalCodeWindow(rawCodeLines, codeLinesVisible, glowAlpha)
                    }
                    Box(modifier = Modifier.weight(0.9f)) {
                        BootDiagnosticsPanel(bootSteps, currentStep, progress.value)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ==========================================
            // BOTTOM: Live Progress Bar & Launch Button
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            progress = { progress.value },
                            modifier = Modifier.size(16.dp),
                            color = StudioGreen,
                            trackColor = StudioDarkBorder,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (progress.value < 1f) "Compiling offline sandbox..." else "Ready! Launching workspace...",
                            color = Color.LightGray,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Text(
                        text = "${(progress.value * 100).toInt()}%",
                        color = StudioGreenLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Glowing progress bar
                LinearProgressIndicator(
                    progress = { progress.value },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = StudioGreen,
                    trackColor = Color(0xFF141A24)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Option: Auto-close animation toggle switch (persisted to settings)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Auto-close when 100% compiled",
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )
                    }

                    Switch(
                        checked = autoCloseBoot,
                        onCheckedChange = { newValue ->
                            autoCloseBoot = newValue
                            settingsManager.isAutoCloseBootEnabled = newValue
                        },
                        modifier = Modifier.testTag("boot_screen_autoclose_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = StudioGreen,
                            uncheckedThumbColor = Color.LightGray,
                            uncheckedTrackColor = StudioDarkBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onFinishBoot,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("launch_editor_boot_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioGreen
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (progress.value >= 1f) "ENTER WORKSPACE" else "LAUNCH CODE STUDIO (SKIP)",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TerminalCodeWindow(
    lines: List<String>,
    visibleCount: Int,
    cursorGlow: Float,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxSize()
            .border(1.dp, StudioDarkBorder, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1017))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Window Header (macOS style dots)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF131922))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFF5F56)))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFFBD2E)))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF27C93F)))
                }

                Text(
                    text = "~/kotlindroid/workspace/BootPipeline.kt",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )

                Text(
                    text = "UTF-8",
                    color = Color.DarkGray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Code Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                lines.take(visibleCount).forEachIndexed { index, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Line number
                        Text(
                            text = String.format("%02d ", index + 1),
                            color = Color(0xFF3B485A),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(28.dp)
                        )
                        // Syntax highlighted code
                        Text(
                            text = highlightKotlinBootSyntax(line),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 16.sp
                        )
                    }
                }

                // Blinking cursor
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format("%02d ", (visibleCount + 1).coerceAtMost(lines.size)),
                        color = Color(0xFF3B485A),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(28.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(7.dp)
                            .height(13.dp)
                            .background(StudioGreen.copy(alpha = cursorGlow))
                    )
                }
            }
        }
    }
}

@Composable
private fun BootDiagnosticsPanel(
    steps: List<String>,
    currentStepIndex: Int,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxSize()
            .border(1.dp, StudioDarkBorder, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1017))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = StudioGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "System Diagnostics & Security Checks",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                steps.forEachIndexed { index, step ->
                    val isDone = index < currentStepIndex || progress >= 1f
                    val isActive = index == currentStepIndex && progress < 1f

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isActive) StudioBlue.copy(alpha = 0.1f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = StudioGreen,
                                modifier = Modifier.size(14.dp)
                            )
                        } else if (isActive) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = StudioBlue,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, Color.DarkGray, CircleShape)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = step,
                            color = if (isDone) Color.White else if (isActive) StudioBlueLight else Color.Gray,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

private fun highlightKotlinBootSyntax(line: String): AnnotatedString {
    return buildAnnotatedString {
        val keywords = listOf("package", "import", "fun", "val", "var", "class", "object")
        val tokens = line.split(" ")

        var isFirst = true
        for (token in tokens) {
            if (!isFirst) append(" ")
            isFirst = false

            when {
                token.startsWith("@") -> {
                    withStyle(SpanStyle(color = StudioYellow, fontWeight = FontWeight.Bold)) {
                        append(token)
                    }
                }
                keywords.contains(token) -> {
                    withStyle(SpanStyle(color = StudioPurpleLight, fontWeight = FontWeight.Bold)) {
                        append(token)
                    }
                }
                token.startsWith("\"") || token.endsWith("\"") -> {
                    withStyle(SpanStyle(color = StudioGreenLight)) {
                        append(token)
                    }
                }
                token == "{" || token == "}" || token == "(" || token == ")" -> {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                        append(token)
                    }
                }
                token.contains("Voxel3DEngine") || token.contains("RustBridge") || token.contains("OfflineSecuritySandbox") -> {
                    withStyle(SpanStyle(color = StudioBlueLight, fontWeight = FontWeight.SemiBold)) {
                        append(token)
                    }
                }
                else -> {
                    withStyle(SpanStyle(color = Color(0xFFD4D4D4))) {
                        append(token)
                    }
                }
            }
        }
    }
}
