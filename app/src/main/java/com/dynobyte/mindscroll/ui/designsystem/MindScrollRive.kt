package com.dynobyte.mindscroll.ui.designsystem

import android.annotation.SuppressLint
import androidx.annotation.RawRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.rive.ViewModelInstance
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rive.Fit
import app.rive.RenderBackend
import app.rive.Result
import app.rive.Rive
import app.rive.RiveFileSource
import app.rive.ViewModelSource
import app.rive.rememberArtboardResult
import app.rive.rememberRiveFile
import app.rive.rememberRiveWorkerOrNull
import app.rive.rememberViewModelInstanceResult
import java.util.Calendar
import kotlinx.coroutines.delay

object MindScrollRiveArtboards {
    const val SPLASH = "Splash"
    const val LOADING = "Loading"
    const val SCROLL_STOPPER = "ScrollStopper"
    const val DIZZY_COUNTER = "DizzyCounter"
    const val PEEK_A_BOO = "PeekABoo"

    // Phase 2 Mindy Motion Rive contracts
    const val PILL = "Pill"
    const val MINDY = "Mindy"
    const val MINDY_AVATAR = "MindyAvatar"
    const val BREAK_MINDY = "BreakMindy"
    const val REWARD = "Reward"
    const val UI_LOCK_UNLOCK = "LockUnlock"
    const val UI_MOON_STARS = "MoonStars"
    const val UI_CHECK_POP = "CheckPop"
    const val UI_SPARK_BURST = "SparkBurst"
    const val UI_REFRESH_MINDY = "RefreshMindy"
    const val UI_SLEEPING_MINI = "SleepingMini"
}

private const val SHARED_VIEW_MODEL_NAME = "MindScrollVM"

/**
 * Reusable Rive host for Mindy Motion `.riv` files resolved dynamically from `res/raw/<rawResName>`.
 * Falls back cleanly to [fallbackContent] in Previews, if the `.riv` is unpublished, or on GL error.
 */
@Composable
fun MindScrollRiveAsset(
    rawResName: String,
    artboardName: String,
    viewModelName: String,
    modifier: Modifier = Modifier,
    playing: Boolean = true,
    replayKey: Int = 0,
    onVmiReady: (ViewModelInstance) -> Unit = {},
    bindContent: @Composable (ViewModelInstance) -> Unit = {},
    fallbackContent: @Composable () -> Unit
) {
    if (LocalInspectionMode.current) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { fallbackContent() }
        return
    }
    val context = LocalContext.current
    @SuppressLint("DiscouragedApi")
    val rawResId = remember(context, rawResName) {
        context.resources.getIdentifier(rawResName, "raw", context.packageName)
    }
    if (rawResId == 0) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { fallbackContent() }
        return
    }
    val workerError = remember(rawResName) { mutableStateOf<Throwable?>(null) }
    val riveWorker = rememberRiveWorkerOrNull(
        errorState = workerError,
        renderBackend = RenderBackend.OpenGL
    )
    if (riveWorker == null) {
        LaunchedEffect(workerError.value) {
            workerError.value?.let { DebugLog.e("MS_UI", "Rive worker unavailable: $rawResName", it) }
        }
        Box(modifier = modifier, contentAlignment = Alignment.Center) { fallbackContent() }
        return
    }
    val fileResult = rememberRiveFile(
        source = RiveFileSource.RawRes.from(rawResId),
        riveWorker = riveWorker
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (fileResult) {
            is Result.Success -> {
                val file = fileResult.value
                key(rawResName, artboardName, replayKey) {
                    val abResult = rememberArtboardResult(file = file, artboardName = artboardName)
                    val vmiResult = rememberViewModelInstanceResult(
                        file = file,
                        source = ViewModelSource.Named(viewModelName).defaultInstance()
                    )
                    if (abResult is Result.Success && vmiResult is Result.Success) {
                        val vmi = vmiResult.value
                        LaunchedEffect(vmi) { onVmiReady(vmi) }
                        bindContent(vmi)
                        Rive(
                            file = file,
                            artboard = abResult.value,
                            viewModelInstance = vmi,
                            playing = playing,
                            fit = Fit.Contain(),
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        fallbackContent()
                    }
                }
            }
            else -> fallbackContent()
        }
    }
}

/**
 * Hosts one of MindScroll's compiled Rive artboards (`res/raw/mindscroll_splash.riv`) with
 * local-first ViewModel data binding (`hour`, `reducedMotion`, `splashFinished`).
 *
 * Falls back to [fallbackContent] in Compose Previews, while loading, on runtime errors, or when
 * `res/raw/mindscroll_splash.riv` has not yet been published locally via `rive --publish=local`.
 */
@Composable
fun MindScrollRiveStage(
    artboardName: String,
    modifier: Modifier = Modifier,
    hour: Int = rememberCurrentHourOfDay(),
    replayKey: Int = 0,
    fallbackTimeoutMs: Long = 0L,
    onFirstFrameReady: () -> Unit = {},
    onFinished: (() -> Unit)? = null,
    fallbackContent: @Composable () -> Unit = {}
) {
    if (LocalInspectionMode.current) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            fallbackContent()
        }
        return
    }

    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()

    // WHY: Resolve res/raw/mindscroll_splash dynamically so Kotlin builds cleanly before the user
    // runs `rive login` + `rive mindscroll-splash\rive --publish=local` and copies the .riv file.
    @SuppressLint("DiscouragedApi")
    val rawResId = remember(context) {
        context.resources.getIdentifier("mindscroll_splash", "raw", context.packageName)
    }

    var signaledReady by remember(artboardName, replayKey) { mutableStateOf(false) }
    val signalReadyOnce = remember(artboardName, replayKey, onFirstFrameReady) {
        {
            if (!signaledReady) {
                signaledReady = true
                onFirstFrameReady()
            }
        }
    }

    var signaledFinish by remember(artboardName, replayKey) { mutableStateOf(false) }
    val signalFinishOnce = remember(artboardName, replayKey, onFinished) {
        {
            if (!signaledFinish) {
                signaledFinish = true
                onFinished?.invoke()
            }
        }
    }

    if (onFinished != null && fallbackTimeoutMs > 0L) {
        val effectiveTimeout = if (reducedMotion) minOf(450L, fallbackTimeoutMs) else fallbackTimeoutMs
        LaunchedEffect(artboardName, replayKey, effectiveTimeout) {
            delay(effectiveTimeout)
            signalReadyOnce()
            signalFinishOnce()
        }
    }

    if (rawResId == 0) {
        LaunchedEffect(artboardName, replayKey) {
            signalReadyOnce()
            if (onFinished != null) {
                if (fallbackTimeoutMs > 0L) delay(350L)
                signalFinishOnce()
            }
        }
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            fallbackContent()
        }
        return
    }

    MindScrollRiveLoaded(
        rawResId = rawResId,
        artboardName = artboardName,
        hour = hour,
        reducedMotion = reducedMotion,
        replayKey = replayKey,
        modifier = modifier,
        onReady = signalReadyOnce,
        onFinished = if (onFinished != null) signalFinishOnce else null,
        fallbackContent = fallbackContent
    )
}

@Composable
private fun MindScrollRiveLoaded(
    @RawRes rawResId: Int,
    artboardName: String,
    hour: Int,
    reducedMotion: Boolean,
    replayKey: Int,
    modifier: Modifier,
    onReady: () -> Unit,
    onFinished: (() -> Unit)?,
    fallbackContent: @Composable () -> Unit
) {
    val workerError = remember { mutableStateOf<Throwable?>(null) }
    val riveWorker = rememberRiveWorkerOrNull(
        errorState = workerError,
        renderBackend = RenderBackend.OpenGL
    )
    if (riveWorker == null) {
        LaunchedEffect(workerError.value) {
            workerError.value?.let { error ->
                DebugLog.e("MS_UI", "Rive worker unavailable for $artboardName", error)
            }
            onReady()
            onFinished?.invoke()
        }
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            fallbackContent()
        }
        return
    }
    val riveFileResult = rememberRiveFile(
        source = RiveFileSource.RawRes.from(rawResId),
        riveWorker = riveWorker
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (riveFileResult) {
            is Result.Loading -> fallbackContent()
            is Result.Error -> {
                LaunchedEffect(riveFileResult) {
                    onReady()
                    onFinished?.invoke()
                }
                fallbackContent()
            }
            is Result.Success -> {
                val riveFile = riveFileResult.value
                key(artboardName, replayKey) {
                    val artboardResult = rememberArtboardResult(
                        file = riveFile,
                        artboardName = artboardName
                    )
                    val vmiResult = rememberViewModelInstanceResult(
                        file = riveFile,
                        source = ViewModelSource.Named(SHARED_VIEW_MODEL_NAME).defaultInstance()
                    )

                    if (artboardResult is Result.Success && vmiResult is Result.Success) {
                        val artboard = artboardResult.value
                        val vmi = vmiResult.value
                        var isPlaying by remember(vmi) { mutableStateOf(false) }

                        LaunchedEffect(vmi, hour, reducedMotion) {
                            vmi.setNumber("hour", hour.coerceIn(0, 23).toFloat())
                            vmi.setBoolean("reducedMotion", reducedMotion)
                            isPlaying = true
                            onReady()
                        }

                        if (onFinished != null) {
                            val splashDone by vmi.getBooleanFlow("splashFinished")
                                .collectAsStateWithLifecycle(initialValue = false)
                            LaunchedEffect(splashDone) {
                                if (splashDone) onFinished()
                            }
                        }

                        Rive(
                            file = riveFile,
                            artboard = artboard,
                            viewModelInstance = vmi,
                            playing = isPlaying,
                            fit = Fit.Contain(),
                            modifier = Modifier.matchParentSize()
                        )
                    } else if (artboardResult is Result.Error || vmiResult is Result.Error) {
                        LaunchedEffect(artboardName, replayKey) {
                            onReady()
                            onFinished?.invoke()
                        }
                        fallbackContent()
                    } else {
                        fallbackContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberCurrentHourOfDay(): Int = remember {
    Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
}

/**
 * Interactive preview card showcasing the `ScrollStopper` (5s pause) and `DizzyCounter`
 * (10-reel spiral break) Rive animations inside Onboarding and Reels screens.
 */
@Composable
fun MindScrollNudgeShowcase(
    modifier: Modifier = Modifier,
    initialDizzySelected: Boolean = false
) {
    var selectedArtboard by remember(initialDizzySelected) {
        mutableStateOf(
            if (initialDizzySelected) MindScrollRiveArtboards.DIZZY_COUNTER
            else MindScrollRiveArtboards.SCROLL_STOPPER
        )
    }
    var replayKey by remember { mutableIntStateOf(0) }

    MindScrollCard(modifier = modifier, elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                MindScrollChip(
                    label = "5s Pause",
                    selected = selectedArtboard == MindScrollRiveArtboards.SCROLL_STOPPER,
                    accentColor = MindScrollAmber,
                    onClick = {
                        selectedArtboard = MindScrollRiveArtboards.SCROLL_STOPPER
                        replayKey++
                    }
                )
                MindScrollChip(
                    label = "10-Reel Break",
                    selected = selectedArtboard == MindScrollRiveArtboards.DIZZY_COUNTER,
                    accentColor = MindScrollLime,
                    onClick = {
                        selectedArtboard = MindScrollRiveArtboards.DIZZY_COUNTER
                        replayKey++
                    }
                )
            }
            TextButton(onClick = { replayKey++ }) {
                Text("Replay", color = MindScrollAmber)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(MindScrollRadii.lg)),
            color = MindScrollBackground,
            border = BorderStroke(1.dp, MindScrollBorderSubtle),
            shape = RoundedCornerShape(MindScrollRadii.lg)
        ) {
            MindScrollRiveStage(
                artboardName = selectedArtboard,
                replayKey = replayKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MindScrollSpacing.xs),
                fallbackContent = {
                    val expr = if (selectedArtboard == MindScrollRiveArtboards.DIZZY_COUNTER) {
                        MindyExpression.CURIOUS
                    } else {
                        MindyExpression.EXCITED
                    }
                    MindyMascot(expression = expr, size = 84.dp)
                }
            )
        }

        val caption = if (selectedArtboard == MindScrollRiveArtboards.DIZZY_COUNTER) {
            "Counts watched reels to 10, spots dizzy scroll spirals around 8–9, and flips to a break card."
        } else {
            "Spots rapid reel scrolling and pauses the feed with a calm 5-second breathing ring."
        }
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MindScrollTextSecondary
        )
    }
}
