package com.dynobyte.mindscroll.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.debug.Exporter
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollConfirmDialog
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.UiLockUnlockFallback
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralLip
import com.dynobyte.mindscroll.ui.theme.MindScrollErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollOnErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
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
    val reducedMotion = rememberReducedMotion()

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
            message = "Permanently deletes all local sessions, reels, scrolls, OCR snapshots, daily summaries, and your personal baseline while keeping your onboarding settings.",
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

    val backInteraction = remember { MutableInteractionSource() }
    val readyCount = listOf(
        readiness.usageAccessEnabled,
        readiness.accessibilityEnabled,
        readiness.overlayEnabled,
        readiness.batteryUnrestricted
    ).count { it }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.lg,
            vertical = MindScrollSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
    ) {
        // 1. Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .mindScrollStaggerEnter(0, reducedMotion),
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
                        text = "On-Device",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MindScrollOnLimeContainer,
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.md,
                            vertical = MindScrollSpacing.xs
                        )
                    )
                }
            }
        }

        // 2. Mindy Honest Privacy Stage
        item {
            MindScrollCard(
                modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion),
                elevated = true,
                shape = RoundedCornerShape(MindScrollRadii.xxl),
                borderColor = MindScrollLime.copy(alpha = 0.45f),
                contentPadding = PaddingValues(MindScrollSpacing.lg)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MindyMascot(
                        expression = if (readyCount == 4) MindyExpression.PROUD else MindyExpression.CURIOUS,
                        size = 76.dp,
                        showAccentRing = true,
                        ambientFloat = true
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                    ) {
                        Text(
                            text = "App-private storage",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MindScrollLime
                        )
                        Text(
                            text = "Raw logs stay in app-private storage on this phone. Only short aggregated topic hints are sent for optional 10-reel break suggestions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextPrimary
                        )
                    }
                }
            }
        }

        // 3. Visual Storage & What/Why/Where Pillars
        item {
            Column(
                modifier = Modifier.mindScrollStaggerEnter(2, reducedMotion),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                PrivacyPillarCard(
                    icon = Icons.Filled.CheckCircle,
                    iconTint = MindScrollAmber,
                    title = "What is collected",
                    body = "App open/close times, session lengths, and scroll-pace patterns for apps you choose. Never messages, passwords, or private typing."
                )
                PrivacyPillarCard(
                    icon = Icons.Filled.Info,
                    iconTint = MindScrollCoral,
                    title = "Why it is used",
                    body = "To compute your Mindless Scroll Score, personal baseline, late-night overlap, and in-Reels pause breaks."
                )
                PrivacyPillarCard(
                    icon = Icons.Filled.Lock,
                    iconTint = MindScrollLime,
                    title = "Local storage ($dbSizeLabel)",
                    body = "${tableCounts.sessions} sessions · ${tableCounts.reels} reels stored in Android app sandbox. Raw rows auto-purge after 24h."
                )
            }
        }

        // 4. Visual Permission Readiness Meter + Rows
        item {
            Column(
                modifier = Modifier.mindScrollStaggerEnter(3, reducedMotion),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Permissions",
                        style = MaterialTheme.typography.titleLarge,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = "$readyCount / 4 ready",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (readyCount == 4) MindScrollLime else MindScrollAmber
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    repeat(4) { step ->
                        val active = step < readyCount
                        val segScale = remember { Animatable(1f) }
                        LaunchedEffect(active, reducedMotion) {
                            if (active && !reducedMotion) {
                                kotlinx.coroutines.delay(step * 65L)
                                segScale.snapTo(1.16f)
                                segScale.animateTo(1f, MindScrollSprings.Pop)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .graphicsLayer {
                                    scaleX = segScale.value
                                    scaleY = segScale.value
                                }
                                .clip(RoundedCornerShape(MindScrollRadii.pill))
                                .background(if (active) MindScrollLime else MindScrollBorder)
                        )
                    }
                }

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
                        HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                        PrivacyPermissionRow(
                            title = "Accessibility Service",
                            subtitle = "Detects Reels pace & scroll loops",
                            granted = readiness.accessibilityEnabled,
                            onClick = {
                                Permissions.safeStart(context, Permissions.accessibilitySettingsIntent())
                            }
                        )
                        HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                        PrivacyPermissionRow(
                            title = "Display Over Apps",
                            subtitle = "Optional fallback for floating counter",
                            granted = readiness.overlayEnabled,
                            onClick = {
                                Permissions.safeStart(context, Permissions.overlaySettingsIntent(context))
                            }
                        )
                        HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                        PrivacyPermissionRow(
                            title = "Battery Unrestricted",
                            subtitle = "Prevents OS from killing collector",
                            granted = readiness.batteryUnrestricted,
                            onClick = {
                                Permissions.safeStart(context, Permissions.batteryOptimizationSettingsIntent())
                            }
                        )
                    }
                }
            }
        }

        // 5. Tactile 3D Export & Delete Pair
        item {
            Column(
                modifier = Modifier.mindScrollStaggerEnter(4, reducedMotion),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                val busy = busyExportKind != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                ) {
                    MindScrollPrimaryButton(
                        text = "Export JSON",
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
                        loading = busyExportKind == "json",
                        modifier = Modifier.weight(1f)
                    )
                    MindScrollSecondaryButton(
                        text = if (busyExportKind == "csv") "Exporting..." else "Export CSV",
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
                        modifier = Modifier.weight(1f)
                    )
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
                                vertical = MindScrollSpacing.sm
                            )
                        )
                    }
                }

                MindScrollPrimaryButton(
                    text = "Delete all usage data",
                    onClick = { showDeleteDataDialog = true },
                    containerColor = MindScrollCoral,
                    contentColor = MindScrollOnCoral,
                    lipColor = MindScrollCoralLip,
                    modifier = Modifier.fillMaxWidth()
                )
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
        contentPadding = PaddingValues(MindScrollSpacing.md)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MindScrollTextPrimary
            )
        }
        Spacer(Modifier.height(MindScrollSpacing.xxs))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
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
    val reducedMotion = rememberReducedMotion()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(MindScrollSpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = MindScrollSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MindScrollRiveAsset(
                rawResName = "mindy_ui",
                artboardName = MindScrollRiveArtboards.UI_LOCK_UNLOCK,
                viewModelName = "UiIconsVM",
                playing = !reducedMotion,
                modifier = Modifier.size(24.dp),
                bindContent = { vmi ->
                    LaunchedEffect(vmi, granted, reducedMotion) {
                        vmi.setBoolean("unlocked", granted)
                        vmi.setBoolean("reducedMotion", reducedMotion)
                    }
                },
                fallbackContent = {
                    UiLockUnlockFallback(unlocked = granted, size = 22.dp)
                }
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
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
        }

        Surface(
            shape = RoundedCornerShape(MindScrollRadii.pill),
            color = if (granted) MindScrollLimeContainer else MindScrollAmberContainer
        ) {
            Text(
                text = if (granted) "Granted" else "Needed",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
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
