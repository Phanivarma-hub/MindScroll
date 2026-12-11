package com.dynobyte.mindscroll.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.debug.Exporter
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollConfirmDialog
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.Permissions
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PrivacyCenterScreen(
    viewModel: MindScrollViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val tableCounts by viewModel.tableCounts.collectAsStateWithLifecycle()

    val dbSizeLabel by produceState(initialValue = "Measuring...", tableCounts) {
        val totalBytes = withContext(Dispatchers.IO) {
            listOf("mindscroll.db", "mindscroll.db-wal", "mindscroll.db-shm")
                .sumOf { name ->
                    val file = context.getDatabasePath(name)
                    if (file.exists()) file.length() else 0L
                }
        }
        value = formatStorageSize(totalBytes)
    }

    var busyExportKind by remember { mutableStateOf<String?>(null) }
    var exportToast by remember { mutableStateOf<String?>(null) }
    var exportIsError by remember { mutableStateOf(false) }
    var showDeleteDataDialog by remember { mutableStateOf(false) }

    if (showDeleteDataDialog) {
        MindScrollConfirmDialog(
            title = "Delete all local usage data?",
            message = "Permanently deletes all local sessions, reels, scrolls, OCR snapshots, nudge history, daily summaries, and your personal baseline while keeping your onboarding settings.",
            confirmLabel = "Delete usage data",
            destructive = true,
            onConfirm = {
                showDeleteDataDialog = false
                viewModel.deleteBaselineAndUsageData()
                exportIsError = false
                exportToast = "All local usage tables cleared from on-device storage."
            },
            onDismiss = { showDeleteDataDialog = false }
        )
    }

    fun launchShare(files: List<java.io.File>, mimeType: String, title: String) {
        val intent = Exporter.shareIntent(context, files, mimeType)
        context.startActivity(Intent.createChooser(intent, title))
    }

    val reducedMotion = rememberReducedMotion()
    val backInteraction = remember { MutableInteractionSource() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.lg,
            vertical = MindScrollSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
    ) {
        // 1. Contextual Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .mindScrollPressScale(backInteraction, reducedMotion = reducedMotion)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = backInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Back to Profile",
                            onClick = onBack
                        ),
                    shape = CircleShape,
                    color = MindScrollSurface,
                    border = BorderStroke(1.dp, MindScrollBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "←",
                            style = MaterialTheme.typography.titleLarge,
                            color = MindScrollTextPrimary
                        )
                    }
                }

                Text(
                    text = "Privacy Center",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MindScrollTextPrimary
                )

                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollLimeContainer
                ) {
                    Text(
                        text = "Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollOnLimeContainer,
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.md,
                            vertical = MindScrollSpacing.xs
                        )
                    )
                }
            }
        }

        // 2. Mindy as Transparent Guide
        item {
            MindScrollCard(
                shape = RoundedCornerShape(MindScrollRadii.xxl),
                contentPadding = PaddingValues(MindScrollSpacing.lg)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                    verticalAlignment = Alignment.Top
                ) {
                    MindyMascot(expression = MindyExpression.CURIOUS, size = 64.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                    ) {
                        Text(
                            text = "Zero cloud. Zero trackers.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollLime
                        )
                        Text(
                            text = "\"Everything I learn about your scrolling lives in app-private storage right here on your Android phone. Nothing ever leaves unless you export it.\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MindScrollTextPrimary
                        )
                    }
                }
            }
        }

        // 3. What / Why / Where Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                PrivacyPillarCard(
                    icon = Icons.Filled.CheckCircle,
                    iconTint = MindScrollAmber,
                    title = "What MindScroll collects",
                    body = "App open/close timestamps, session durations, and scroll-velocity patterns for apps you explicitly choose to track. Never messages, passwords, or private keystrokes."
                )
                PrivacyPillarCard(
                    icon = Icons.Filled.Info,
                    iconTint = MindScrollCoral,
                    title = "Why data is collected",
                    body = "Solely to compute your Mindless Scroll Score, calibrate your personal baseline, spot late-night drift, and trigger timely interventions and Exit Moments."
                )
                PrivacyPillarCard(
                    icon = Icons.Filled.Lock,
                    iconTint = MindScrollLime,
                    title = "Where data is stored",
                    body = "100% on-device local database ($dbSizeLabel on disk · ${tableCounts.sessions} sessions, ${tableCounts.reels} reels). Raw logs purge after 24 hours; zero server sync."
                )
            }
        }

        // 4. Live Android Permission Status
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Text(
                    text = "Permission status",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MindScrollTextPrimary
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    color = MindScrollSurface,
                    border = BorderStroke(1.dp, MindScrollBorder)
                ) {
                    Column {
                        PrivacyPermissionRow(
                            title = "Usage Access",
                            subtitle = "Reads daily watched app durations",
                            granted = readiness.usageAccessEnabled,
                            onClick = {
                                Permissions.safeStart(context, Permissions.usageAccessSettingsIntent(context))
                            }
                        )
                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)
                        PrivacyPermissionRow(
                            title = "Accessibility Service",
                            subtitle = "Detects Reels pace & shows Exit Moments",
                            granted = readiness.accessibilityEnabled,
                            onClick = {
                                Permissions.safeStart(context, Permissions.accessibilitySettingsIntent())
                            }
                        )
                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)
                        PrivacyPermissionRow(
                            title = "Display Over Apps",
                            subtitle = "Shows Exit Moments & overlay popups",
                            granted = readiness.overlayEnabled,
                            onClick = {
                                Permissions.safeStart(context, Permissions.overlaySettingsIntent(context))
                            }
                        )
                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)
                        PrivacyPermissionRow(
                            title = "Notifications",
                            subtitle = "Delivers gentle break nudges",
                            granted = readiness.notificationsEnabled,
                            onClick = {
                                Permissions.safeStart(context, Permissions.notificationSettingsIntent(context))
                            }
                        )
                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)
                        PrivacyPermissionRow(
                            title = "Battery Unrestricted",
                            subtitle = "Prevents OS from pausing collector",
                            granted = readiness.batteryUnrestricted,
                            onClick = {
                                Permissions.safeStart(context, Permissions.batteryOptimizationSettingsIntent())
                            }
                        )
                    }
                }
            }
        }

        // 5. Data Control Actions (Real JSON/CSV Exports & Delete Data)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                ) {
                    val busy = busyExportKind != null
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busyExportKind = "json"
                                exportToast = null
                                exportIsError = false
                                try {
                                    val file = viewModel.exportJson()
                                    launchShare(listOf(file), "application/json", "Share MindScroll JSON")
                                    exportToast = "Prepared ${file.name} locally on your device."
                                } catch (t: Throwable) {
                                    if (t is CancellationException) throw t
                                    exportIsError = true
                                    exportToast = "JSON export failed: ${t.message ?: "unknown error"}"
                                } finally {
                                    busyExportKind = null
                                }
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        border = BorderStroke(1.dp, MindScrollBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MindScrollSurfaceElevated,
                            contentColor = MindScrollTextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        if (busyExportKind == "json") {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MindScrollAmber
                            )
                        } else {
                            Text("Export JSON", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busyExportKind = "csv"
                                exportToast = null
                                exportIsError = false
                                try {
                                    val files = viewModel.exportCsv()
                                    launchShare(files, "text/csv", "Share MindScroll CSV")
                                    exportToast = "Prepared ${files.size} CSV file(s) locally on your device."
                                } catch (t: Throwable) {
                                    if (t is CancellationException) throw t
                                    exportIsError = true
                                    exportToast = "CSV export failed: ${t.message ?: "unknown error"}"
                                } finally {
                                    busyExportKind = null
                                }
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        border = BorderStroke(1.dp, MindScrollBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MindScrollSurfaceElevated,
                            contentColor = MindScrollTextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        if (busyExportKind == "csv") {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MindScrollAmber
                            )
                        } else {
                            Text("Export CSV", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                if (exportToast != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(MindScrollRadii.xl),
                        color = if (exportIsError) MindScrollErrorContainer else MindScrollLimeContainer,
                        border = BorderStroke(1.dp, MindScrollBorder)
                    ) {
                        Text(
                            text = exportToast.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (exportIsError) MindScrollOnErrorContainer else MindScrollOnLimeContainer,
                            modifier = Modifier.padding(
                                horizontal = MindScrollSpacing.lg,
                                vertical = MindScrollSpacing.md
                            )
                        )
                    }
                }

                Button(
                    onClick = { showDeleteDataDialog = true },
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MindScrollErrorContainer,
                        contentColor = MindScrollOnErrorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(MindScrollSpacing.xs))
                    Text("Delete all data", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PrivacyPillarCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    body: String
) {
    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary
            )
        }
        Spacer(Modifier.size(MindScrollSpacing.xxs))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MindScrollTextSecondary
        )
    }
}

@Composable
private fun PrivacyPermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(MindScrollSpacing.lg),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
        }

        Surface(
            shape = RoundedCornerShape(MindScrollRadii.pill),
            color = if (granted) MindScrollLimeContainer else MindScrollAmberContainer
        ) {
            Text(
                text = if (granted) "Granted" else "Needed",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) MindScrollOnLimeContainer else MindScrollOnAmberContainer,
                modifier = Modifier.padding(
                    horizontal = MindScrollSpacing.md,
                    vertical = MindScrollSpacing.xxs
                )
            )
        }
    }
}

private fun formatStorageSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
