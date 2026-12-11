package com.dynobyte.mindscroll.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.debug.Exporter
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollConfirmDialog
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.PackageLabels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class DevScreenEntry(
    val route: String,
    val title: String,
    val description: String,
    val icon: ImageVector
)

val DevDiagnosticEntries: List<DevScreenEntry> = listOf(
    DevScreenEntry(
        route = "dev/status",
        title = "Status",
        description = "Master switch, Android permissions, watched apps, OCR & overlay controls",
        icon = Icons.Filled.Info
    ),
    DevScreenEntry(
        route = "dev/reels",
        title = "Reels",
        description = "Live reel session counter, dwell metrics, mood & ground truth",
        icon = Icons.Filled.PlayArrow
    ),
    DevScreenEntry(
        route = "dev/feed",
        title = "Live Feed",
        description = "Real-time scroll, click, text, OCR & reel stream",
        icon = Icons.Filled.List
    ),
    DevScreenEntry(
        route = "dev/text",
        title = "Text Inspector",
        description = "Latest accessibility & ML Kit OCR snapshots per watched app",
        icon = Icons.Filled.Search
    ),
    DevScreenEntry(
        route = "dev/sessions",
        title = "Sessions",
        description = "UsageStats totals and captured foreground sessions",
        icon = Icons.Filled.DateRange
    ),
    DevScreenEntry(
        route = "dev/matrix",
        title = "Test Matrix",
        description = "24-hour event coverage matrix and manual verification checklist",
        icon = Icons.Filled.CheckCircle
    ),
    DevScreenEntry(
        route = "dev/logs",
        title = "Logs & Export",
        description = "In-app MS_* logs, Discovery Mode, JSON/CSV export & clear data",
        icon = Icons.Filled.Menu
    )
)

@Composable
fun ProfileScreen(
    viewModel: MindScrollViewModel,
    onOpenGoals: () -> Unit,
    onOpenPrivacyCenter: () -> Unit = {},
    onOpenDevRoute: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val displayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val watchedEnabled by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val interventionsEnabled by viewModel.interventionsEnabled.collectAsStateWithLifecycle()
    val exitMomentsEnabled by viewModel.exitMomentsEnabled.collectAsStateWithLifecycle()
    val personalBaseline by viewModel.personalBaseline.collectAsStateWithLifecycle()
    val logoutBusy by viewModel.logoutInProgress.collectAsStateWithLifecycle()

    var editingNickname by remember { mutableStateOf(false) }
    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    var nameSavedMessage by remember { mutableStateOf<String?>(null) }
    var privacyExpanded by remember { mutableStateOf(false) }
    var showDevTools by remember { mutableStateOf(false) }

    var busyExportKind by remember { mutableStateOf<String?>(null) }
    var exportToast by remember { mutableStateOf<String?>(null) }
    var exportIsError by remember { mutableStateOf(false) }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showResetBaselineDialog by remember { mutableStateOf(false) }
    var showDeleteAllUsageDialog by remember { mutableStateOf(false) }

    if (showResetBaselineDialog) {
        MindScrollConfirmDialog(
            title = "Reset personal baseline?",
            message = "Clears your learned baseline calibration and restarts observation from right now without deleting your logged sessions.",
            confirmLabel = "Reset baseline",
            onConfirm = {
                showResetBaselineDialog = false
                viewModel.resetPersonalBaseline()
            },
            onDismiss = { showResetBaselineDialog = false }
        )
    }

    if (showDeleteAllUsageDialog) {
        MindScrollConfirmDialog(
            title = "Delete baseline and all usage data?",
            message = "Permanently deletes all local sessions, reels, scrolls, OCR snapshots, nudge history, daily summaries, and your personal baseline while keeping your preferences.",
            confirmLabel = "Delete data",
            destructive = true,
            onConfirm = {
                showDeleteAllUsageDialog = false
                viewModel.deleteBaselineAndUsageData()
            },
            onDismiss = { showDeleteAllUsageDialog = false }
        )
    }

    if (showLogoutDialog) {
        MindScrollConfirmDialog(
            title = "Log out and wipe local data?",
            message = "Active collection will stop, and all local sessions, reels, scrolls, OCR snapshots, logs, cached exports, watched apps, and preferences will be permanently deleted.",
            confirmLabel = "Delete all & reset",
            destructive = true,
            onConfirm = {
                showLogoutDialog = false
                viewModel.logoutAndClearLocalData()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    fun launchShare(files: List<java.io.File>, mimeType: String, title: String) {
        val intent = Exporter.shareIntent(context, files, mimeType)
        context.startActivity(Intent.createChooser(intent, title))
    }

    val trackedPreview = remember(watchedEnabled) {
        if (watchedEnabled.isEmpty()) {
            "None enabled"
        } else {
            watchedEnabled.take(4).joinToString(", ") { PackageLabels.label(it) }
        }
    }
    val reducedMotion = rememberReducedMotion()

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
        // 1. Local Profile Identity Hero Header
        item {
            MindScrollCard(
                shape = RoundedCornerShape(MindScrollRadii.xxl),
                contentPadding = PaddingValues(MindScrollSpacing.lg)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(64.dp),
                            shape = CircleShape,
                            color = MindScrollBackground,
                            border = BorderStroke(1.dp, MindScrollBorderSubtle)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                MindyMascot(expression = MindyExpression.HAPPY, size = 54.dp)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = displayName.ifBlank { "Local Profile" },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MindScrollTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Local profile · $language",
                                style = MaterialTheme.typography.bodySmall,
                                color = MindScrollTextSecondary
                            )
                        }
                    }

                    TextButton(onClick = { editingNickname = !editingNickname }) {
                        Text(
                            text = if (editingNickname) "Done" else "Edit",
                            style = MaterialTheme.typography.labelMedium,
                            color = MindScrollAmber
                        )
                    }
                }

                AnimatedVisibility(visible = editingNickname) {
                    Column(modifier = Modifier.padding(top = MindScrollSpacing.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = {
                                    nameDraft = it.take(32)
                                    nameSavedMessage = null
                                },
                                singleLine = true,
                                label = { Text("Nickname") },
                                placeholder = { Text("Optional") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MindScrollAmber,
                                    unfocusedBorderColor = MindScrollBorder,
                                    focusedLabelColor = MindScrollAmber,
                                    unfocusedLabelColor = MindScrollTextSecondary,
                                    focusedTextColor = MindScrollTextPrimary,
                                    unfocusedTextColor = MindScrollTextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            MindScrollSecondaryButton(
                                text = "Save",
                                onClick = {
                                    viewModel.setUserDisplayName(nameDraft)
                                    nameSavedMessage = "Saved locally"
                                    editingNickname = false
                                }
                            )
                        }
                    }
                }

                if (nameSavedMessage != null) {
                    Spacer(Modifier.height(MindScrollSpacing.xxs))
                    Text(
                        text = nameSavedMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollLime
                    )
                }
            }
        }

        // 2. Mindy & Personalization Group Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Text(
                    text = "Mindy & personalization",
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClick = onOpenGoals)
                                .padding(MindScrollSpacing.lg),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = MindScrollSpacing.sm)
                            ) {
                                Text(
                                    text = "Reminder personality",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MindScrollTextPrimary
                                )
                                Text(
                                    text = "Adjust tone, daily cap & redirections",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = MindScrollAmberContainer
                            ) {
                                Text(
                                    text = personality,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MindScrollOnAmberContainer,
                                    modifier = Modifier.padding(
                                        horizontal = MindScrollSpacing.md,
                                        vertical = MindScrollSpacing.xxs
                                    )
                                )
                            }
                        }

                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClick = onOpenGoals)
                                .padding(MindScrollSpacing.lg),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = MindScrollSpacing.sm)
                            ) {
                                Text(
                                    text = "Exit Moment language",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MindScrollTextPrimary
                                )
                                Text(
                                    text = "Roasts & offline feed card copy",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary
                                )
                            }
                            Text(
                                text = language,
                                style = MaterialTheme.typography.labelMedium,
                                color = MindScrollAmber
                            )
                        }

                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClick = onOpenGoals)
                                .padding(MindScrollSpacing.lg),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = MindScrollSpacing.sm)
                            ) {
                                Text(
                                    text = "Tracked apps",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MindScrollTextPrimary
                                )
                                Text(
                                    text = trackedPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${watchedEnabled.size} ON",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MindScrollTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 3. App Behavior Switches
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Text(
                    text = "App behavior",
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
                        ProfileSwitchRow(
                            title = "Local capture enabled",
                            subtitle = if (readiness.serviceRunning) {
                                "Foreground collector running on-device"
                            } else {
                                "Collector paused · turn ON to track usage"
                            },
                            checked = readiness.collectionEnabled,
                            onCheckedChange = viewModel::setCollectionEnabled
                        )
                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)
                        ProfileSwitchRow(
                            title = "Intervention nudges",
                            subtitle = "Gentle session & rapid Reels check-ins",
                            checked = interventionsEnabled,
                            onCheckedChange = viewModel::setInterventionsEnabled
                        )
                        HorizontalDivider(color = MindScrollBorder, thickness = 1.dp)
                        ProfileSwitchRow(
                            title = "Home-screen Exit Popups",
                            subtitle = "Show roast popup when closing app to Home",
                            checked = exitMomentsEnabled,
                            onCheckedChange = viewModel::setExitMomentsEnabled
                        )
                    }
                }
            }
        }

        // 4. Privacy Center, Permissions, Export & Data Hygiene
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Text(
                    text = "Your data & privacy",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MindScrollTextPrimary
                )

                val privacyInteraction = remember { MutableInteractionSource() }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mindScrollPressScale(privacyInteraction, reducedMotion = reducedMotion)
                        .clip(RoundedCornerShape(MindScrollRadii.xl))
                        .clickable(
                            interactionSource = privacyInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenPrivacyCenter
                        ),
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    color = MindScrollLimeContainer,
                    border = BorderStroke(1.dp, MindScrollBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(MindScrollSpacing.lg),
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
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MindScrollLime
                            )
                            Column {
                                Text(
                                    text = "Privacy Center",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MindScrollOnLimeContainer
                                )
                                val readyCount = listOf(
                                    readiness.accessibilityEnabled,
                                    readiness.usageAccessEnabled,
                                    readiness.overlayEnabled,
                                    readiness.notificationsEnabled,
                                    readiness.batteryUnrestricted
                                ).count { it }
                                Text(
                                    text = "$readyCount / 5 permissions ready · local storage & transparency",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollOnLimeContainer.copy(alpha = 0.88f)
                                )
                            }
                        }
                        Text(
                            text = "›",
                            style = MaterialTheme.typography.titleLarge,
                            color = MindScrollOnLimeContainer
                        )
                    }
                }

                MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = MindScrollSpacing.sm)
                        ) {
                            Text(
                                text = "Baseline & Onboarding",
                                style = MaterialTheme.typography.titleMedium,
                                color = MindScrollTextPrimary
                            )
                            Text(
                                text = "Baseline: ${personalBaseline.status.label} (${personalBaseline.observationDays}/${personalBaseline.requiredDays}d, ${personalBaseline.totalSessionsObserved} sessions)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MindScrollTextSecondary
                            )
                        }
                        TextButton(onClick = { privacyExpanded = !privacyExpanded }) {
                            Text(
                                text = if (privacyExpanded) "Less" else "Manage",
                                style = MaterialTheme.typography.labelMedium,
                                color = MindScrollAmber
                            )
                        }
                    }

                    AnimatedVisibility(visible = privacyExpanded) {
                        Column(
                            modifier = Modifier.padding(top = MindScrollSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                            ) {
                                MindScrollSecondaryButton(
                                    text = "Reset baseline",
                                    onClick = { showResetBaselineDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                                MindScrollSecondaryButton(
                                    text = "Delete usage data",
                                    borderColor = MindScrollCoral,
                                    contentColor = MindScrollCoral,
                                    onClick = { showDeleteAllUsageDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            MindScrollSecondaryButton(
                                text = "Replay Onboarding",
                                onClick = viewModel::replayOnboarding,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 2-Column Pill Export Actions matching Stitch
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

                // Isolated Destructive Full Wipe / Logout Pill
                Button(
                    onClick = { showLogoutDialog = true },
                    enabled = !logoutBusy,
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
                    Text(
                        text = if (logoutBusy) "Clearing all local data..." else "Delete all local data & log out",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Text(
                    text = "MindScroll v${BuildConfig.VERSION_NAME} · Built for Android",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MindScrollTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MindScrollSpacing.xs)
                )
            }
        }

        // 5. Developer Diagnostics Toggle + All 7 Preserved Tools
        item {
            MindScrollCard(
                shape = RoundedCornerShape(MindScrollRadii.xl),
                onClick = { showDevTools = !showDevTools }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Developer Diagnostics",
                            style = MaterialTheme.typography.titleMedium,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = "7 real-time capture, OCR, session & export diagnostic tools",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                    Text(
                        text = if (showDevTools) "Hide" else "Show",
                        style = MaterialTheme.typography.labelMedium,
                        color = MindScrollAmber
                    )
                }
            }
        }

        if (showDevTools) {
            items(DevDiagnosticEntries, key = { it.route }) { entry ->
                MindScrollCard(
                    elevated = true,
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    onClick = { onOpenDevRoute(entry.route) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = entry.title,
                            tint = MindScrollAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MindScrollTextPrimary
                            )
                            Text(
                                text = entry.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MindScrollTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
                color = MindScrollTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MindScrollOnAmber,
                checkedTrackColor = MindScrollAmber,
                uncheckedThumbColor = MindScrollTextSecondary,
                uncheckedTrackColor = MindScrollSurfaceHighest,
                uncheckedBorderColor = MindScrollBorder
            )
        )
    }
}
