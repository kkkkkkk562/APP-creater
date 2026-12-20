package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.StudioBlue
import com.example.ui.theme.StudioBlueLight
import com.example.ui.theme.StudioDarkBg
import com.example.ui.theme.StudioDarkBorder
import com.example.ui.theme.StudioDarkHeader
import com.example.ui.theme.StudioDarkPanelBg
import com.example.ui.theme.StudioDarkSurface
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.StudioGreenLight
import com.example.ui.theme.StudioOrange
import com.example.ui.theme.StudioRed

@Immutable
data class PrivacyPolicySection(
    val number: String,
    val title: String,
    val tag: String,
    val paragraphs: List<String>
)

object PrivacyPolicyContent {
    const val POLICY_VERSION = "1.0"
    const val EFFECTIVE_DATE = "December 19, 2026"

    val sections: List<PrivacyPolicySection> = listOf(
        PrivacyPolicySection(
            number = "01",
            title = "Overview, Scope & Data Controller Notice",
            tag = "SCOPE",
            paragraphs = listOf(
                "This Privacy Policy governs your use of KotlinDroid (\"the App\"), an offline-first Android IDE, code editor, 3D voxel workspace, and on-device APK/DEX build environment. It applies across all supported form factors including phones, foldables, tablets, and ChromeOS.",
                "KotlinDroid is architected under Privacy-by-Design and Data-Minimization principles. By reading and accepting this Privacy Policy, you confirm that you understand how local workspace files, optional SDK downloads, and Android system permissions operate on your device.",
                "You must scroll through all sections of this Privacy Policy to the final line before accepting. If you choose Reject, KotlinDroid will close immediately and ask again the next time you open the App."
            )
        ),
        PrivacyPolicySection(
            number = "02",
            title = "Zero-Collection Commitment (What We Do NOT Collect)",
            tag = "ZERO TELEMETRY",
            paragraphs = listOf(
                "KotlinDroid does NOT collect, rent, sell, broker, or transmit personal identifiers (such as your name, email address, phone number, home address, or government ID), Android Advertising ID (AAID), device fingerprints, SIM/IMEI identifiers, or precise/coarse geolocation.",
                "KotlinDroid contains NO third-party advertising SDKs, NO behavioral analytics trackers, NO crash reporting telemetry SDKs, NO social login trackers, and NO hidden background uploaders. All diagnostics and Air-Gap audits execute solely inside your device memory.",
                "Your source code, Kotlin/Java/C++/Rust files, Gradle build scripts, 3D voxel scenes, signing artifacts, and compiled APKs are never uploaded to developer servers or third-party AI/analytics endpoints."
            )
        ),
        PrivacyPolicySection(
            number = "03",
            title = "Local On-Device Storage & Workspace Processing",
            tag = "LOCAL SANDBOX",
            paragraphs = listOf(
                "All project workspaces, settings, and build caches remain strictly inside your Android OS private Linux application sandbox unless you explicitly export an APK or ZIP archive.",
                "Specifically, KotlinDroid stores locally on-device: (a) workspace source files and module metadata in local Room SQLite storage (droid_studio_db); (b) editor preferences, auto-save state, and Privacy Policy consent status/version in private SharedPreferences (kotlindroid_preferences); (c) local Git/VCS snapshots inside your sandbox directory; and (d) staged Android SDK tools and compiled debug/release artifacts.",
                "Compilation tasks (ECJ Java compilation, Kotlin compilation, D8 dexing, AAPT2 resource packaging, and APK v1/v2 signing) execute locally on your CPU without remote build servers."
            )
        ),
        PrivacyPolicySection(
            number = "04",
            title = "Optional Network Connections (Official Android SDK Manager)",
            tag = "EXPLICIT HTTPS",
            paragraphs = listOf(
                "KotlinDroid makes zero network requests on launch and operates cleanly offline. Network access occurs ONLY when you explicitly review and confirm the Android SDK License Agreement and tap Download inside the Official SDK Manager.",
                "When triggered by your affirmative action, KotlinDroid connects strictly over encrypted HTTPS to: (a) dl.google.com to fetch official Google Android SDK repository metadata, Android API Level 35 platform files, and Android Build-Tools; and (b) github.com/ReVanced/aapt2 to download the ARM64 Bionic aapt2 resource compiler binary.",
                "No personal user profiles, source files, or project contents are sent in these HTTPS requests. You may inspect or audit network egress at any time using the built-in Kernel Network & Air-Gap Proof inspector."
            )
        ),
        PrivacyPolicySection(
            number = "05",
            title = "Android Permissions & Scoped System Pickers",
            tag = "LEAST PRIVILEGE",
            paragraphs = listOf(
                "KotlinDroid adheres to the principle of least privilege and declares only the minimum permissions required for IDE operation:",
                "• INTERNET & ACCESS_NETWORK_STATE: Used exclusively when you manually check connectivity or download official Android SDK components in the SDK Manager.",
                "• REQUEST_INSTALL_PACKAGES: Used solely when you tap Install on an APK you compiled, launching the standard Android Package Installer via scoped FileProvider URIs.",
                "• Zero-Permission Photo Picker (PickVisualMedia) & Storage Access Framework (SAF): When importing images, AAR/JAR libraries, SDK ZIP packages, or external project folders, KotlinDroid uses system-managed PickVisualMedia and SAF document pickers. Broad storage permissions such as READ_EXTERNAL_STORAGE, READ_MEDIA_IMAGES, or MANAGE_EXTERNAL_STORAGE are NOT requested."
            )
        ),
        PrivacyPolicySection(
            number = "06",
            title = "Google Play Developer Program & User Data Policy",
            tag = "PLAY POLICY",
            paragraphs = listOf(
                "In accordance with Google Play User Data Policy requirements, KotlinDroid provides this prominent in-app disclosure prior to any optional network or storage interaction and obtains affirmative opt-in consent before entering the application workspace.",
                "KotlinDroid does not perform unauthorized Dynamic Code Loading (DCL) from remote ad or tracking networks. Bundled compiler JARs inside the app package and user-triggered official SDK components are verified locally on-device solely for user-initiated software compilation."
            )
        ),
        PrivacyPolicySection(
            number = "07",
            title = "GDPR, UK GDPR & Swiss FADP (European & UK Rights)",
            tag = "GDPR / UK",
            paragraphs = listOf(
                "For users in the European Economic Area (EEA), the United Kingdom, and Switzerland, KotlinDroid processes local preference and consent data on the lawful bases of your explicit consent (GDPR Art. 6(1)(a)) and technical necessity to deliver the offline IDE functionality you request (Art. 6(1)(b)/(f)).",
                "Because all data resides exclusively on your device, you exercise your statutory rights directly without waiting for remote support:",
                "• Right of Access & Data Portability (Art. 15 & 20): Browse any file directly in the workspace explorer or export projects/APKs as standard ZIP and APK files.",
                "• Right to Rectification & Erasure (Art. 16 & 17): Modify or delete any project, file, or cached SDK artifact at any time, or clear App Storage / uninstall KotlinDroid to permanently erase all local records.",
                "• Right to Withdraw Consent & Lodge a Complaint (Art. 7 & 77): Clearing app data resets consent immediately, and you retain the right to lodge a complaint with your local Data Protection Supervisory Authority (e.g., EU DPA, UK ICO, or Swiss FDPIC)."
            )
        ),
        PrivacyPolicySection(
            number = "08",
            title = "CCPA / CPRA & U.S. State Privacy Laws",
            tag = "US PRIVACY",
            paragraphs = listOf(
                "Under the California Consumer Privacy Act as amended by the California Privacy Rights Act (CCPA/CPRA), and applicable U.S. state privacy statutes (including Virginia VCDPA, Colorado CPA, Connecticut CTDPA, Texas TDPSA, and Utah UCPA):",
                "• Categories of Personal Information Collected or Disclosed for a Business Purpose in the preceding 12 months: None (zero personal data collected by the developer).",
                "• Categories Sold or Shared for Cross-Context Behavioral Advertising: None. KotlinDroid does not \"sell\" or \"share\" personal information as defined by law.",
                "• Sensitive Personal Information: Not collected, inferred, or processed for profiling.",
                "• Non-Discrimination: KotlinDroid provides identical offline IDE capabilities to every user who accepts this Privacy Policy, with zero paywalls or tracking penalties."
            )
        ),
        PrivacyPolicySection(
            number = "09",
            title = "Children's Privacy (COPPA & Global Digital Consent)",
            tag = "COPPA",
            paragraphs = listOf(
                "KotlinDroid is a software development IDE and is not directed to children under the age of 13 (or under the applicable age of digital consent under GDPR, typically 13–16 depending on jurisdiction).",
                "KotlinDroid does not knowingly collect personal information from children. Because the App maintains no remote user accounts, telemetry, or analytics, no child profile or behavioral record is ever created. Parents or legal guardians may inspect or erase all local workspace data at any time through Android System Settings -> Apps -> KotlinDroid -> Clear Storage or by uninstalling the App."
            )
        ),
        PrivacyPolicySection(
            number = "10",
            title = "International Frameworks (LGPD, PIPEDA, DPDP, APPI)",
            tag = "GLOBAL LAW",
            paragraphs = listOf(
                "KotlinDroid is designed to honor global privacy principles under Brazil's Lei Geral de Proteção de Dados (LGPD, Law No. 13.709/2018), Canada's Personal Information Protection and Electronic Documents Act (PIPEDA), India's Digital Personal Data Protection Act (DPDP Act, 2023), and Japan's Act on the Protection of Personal Information (APPI).",
                "Notice, purpose limitation, strict data minimization, user-controlled deletion, and absence of cross-border personal data transfers by the developer apply equally to all users worldwide."
            )
        ),
        PrivacyPolicySection(
            number = "11",
            title = "Security, Retention & Export Responsibility",
            tag = "SECURITY",
            paragraphs = listOf(
                "Local workspace files are isolated by Android's application UID sandbox and FileProvider content URI security boundaries. Data retention lasts strictly until you delete a project, wipe app data, or uninstall KotlinDroid.",
                "When you build or export an APK or ZIP archive into Downloads or share it externally, you are responsible for ensuring that the applications you author comply with applicable privacy laws, permissions rules, and distribution store policies."
            )
        ),
        PrivacyPolicySection(
            number = "12",
            title = "Changes, Consent Confirmation & Rejection Behavior",
            tag = "CONSENT",
            paragraphs = listOf(
                "If this Privacy Policy is materially updated due to new features or regulatory requirements, KotlinDroid will increment the policy version and prompt you to review and accept the updated policy before continuing.",
                "• If you tap Reject & Exit: No acceptance is saved, KotlinDroid closes immediately, and this Privacy Policy will appear again when you reopen the App.",
                "• If you tap Accept & Continue: Your local acceptance (Version $POLICY_VERSION) is stored strictly on-device so you will not be prompted again on normal restarts, and KotlinDroid opens immediately."
            )
        )
    )
}

@Composable
fun PrivacyPolicyScreen(
    onAccept: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
    isReadOnlyViewer: Boolean = false,
    onCloseViewer: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    var hasReachedBottom by remember { mutableStateOf(false) }

    val scrollProgress by remember {
        derivedStateOf {
            val max = scrollState.maxValue
            when {
                max == Int.MAX_VALUE -> 0f
                max <= 0 -> 1f
                else -> (scrollState.value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    val isAtBottom by remember {
        derivedStateOf {
            val max = scrollState.maxValue
            max != Int.MAX_VALUE && (max == 0 || scrollState.value >= (max - 24).coerceAtLeast(0))
        }
    }

    LaunchedEffect(isAtBottom) {
        if (isAtBottom) {
            hasReachedBottom = true
        }
    }

    BackHandler {
        if (isReadOnlyViewer) onCloseViewer() else onReject()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioDarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header & Legal Metadata Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioDarkSurface,
                border = BorderStroke(1.dp, StudioDarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioBlue.copy(alpha = 0.16f))
                                .border(1.dp, StudioBlue.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = StudioBlueLight,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.privacy_policy_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF1F5F9)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "KotlinDroid IDE • Version ${PrivacyPolicyContent.POLICY_VERSION} • Effective ${PrivacyPolicyContent.EFFECTIVE_DATE}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = StudioGreenLight
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.privacy_policy_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8),
                        lineHeight = 18.sp
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (hasReachedBottom) "READ PROGRESS: COMPLETE" else "READ PROGRESS",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (hasReachedBottom) StudioGreen else StudioBlueLight
                            )
                            Text(
                                text = "${(scrollProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (hasReachedBottom) StudioGreen else Color(0xFFE2E8F0)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { if (hasReachedBottom) 1f else scrollProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (hasReachedBottom) StudioGreen else StudioBlue,
                            trackColor = StudioDarkHeader
                        )
                    }
                }
            }

            // Scrollable Full Legal Policy Text
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioDarkPanelBg,
                border = BorderStroke(1.dp, StudioDarkBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                PrivacyPolicyDocumentBody(
                    scrollState = scrollState,
                    hasReachedBottom = hasReachedBottom,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom Sticky Consent Footer
            if (isReadOnlyViewer) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioDarkSurface,
                    border = BorderStroke(1.dp, StudioDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Privacy Policy accepted (Version ${PrivacyPolicyContent.POLICY_VERSION})",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioGreenLight,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = onCloseViewer,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("privacy_viewer_close_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StudioBlue)
                        ) {
                            Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                PrivacyConsentActionBar(
                    hasReachedBottom = hasReachedBottom,
                    onAccept = onAccept,
                    onReject = onReject
                )
            }
        }
    }
}

@Composable
private fun PrivacyPolicyDocumentBody(
    scrollState: ScrollState,
    hasReachedBottom: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .testTag("privacy_policy_scroll_container")
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PrivacyPolicyContent.sections.forEach { section ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioDarkSurface,
                border = BorderStroke(1.dp, StudioDarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(StudioBlue.copy(alpha = 0.16f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = section.number,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = StudioBlueLight
                            )
                        }

                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF8FAFC),
                            modifier = Modifier.weight(1f)
                        )

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(StudioDarkHeader)
                                .border(1.dp, StudioDarkBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = section.tag,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    HorizontalDivider(color = StudioDarkBorder.copy(alpha = 0.7f))

                    section.paragraphs.forEach { paragraph ->
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        // End-of-document acknowledgment marker
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (hasReachedBottom) StudioGreen.copy(alpha = 0.10f) else StudioDarkHeader,
            border = BorderStroke(
                1.dp,
                if (hasReachedBottom) StudioGreen.copy(alpha = 0.45f) else StudioDarkBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("privacy_policy_end_marker")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (hasReachedBottom) StudioGreen else StudioBlueLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "End of Privacy Policy (Version ${PrivacyPolicyContent.POLICY_VERSION} • KotlinDroid). " +
                        "Please select Accept & Continue or Reject & Exit below.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (hasReachedBottom) StudioGreenLight else Color(0xFFE2E8F0),
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun PrivacyConsentActionBar(
    hasReachedBottom: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val statusColor by animateColorAsState(
        targetValue = if (hasReachedBottom) StudioGreenLight else StudioOrange,
        animationSpec = tween(250),
        label = "privacy_status_color"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioDarkSurface,
        border = BorderStroke(1.dp, StudioDarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (hasReachedBottom) Icons.Default.CheckCircle else Icons.Default.ArrowDownward,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (hasReachedBottom) {
                        stringResource(R.string.privacy_policy_scroll_complete)
                    } else {
                        stringResource(R.string.privacy_policy_scroll_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("privacy_reject_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioRed.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = StudioRed
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.privacy_policy_reject),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onAccept,
                    enabled = hasReachedBottom,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("privacy_accept_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioGreen,
                        contentColor = Color(0xFF071A10),
                        disabledContainerColor = StudioDarkHeader,
                        disabledContentColor = Color(0xFF64748B)
                    )
                ) {
                    Icon(
                        imageVector = if (hasReachedBottom) Icons.Default.CheckCircle else Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.privacy_policy_accept),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
