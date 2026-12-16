package com.dynobyte.mindscroll.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.R

@DrawableRes
fun MindyMoodBand.logoDrawableRes(): Int = when (this) {
    MindyMoodBand.CHILL -> R.drawable.logo_chill
    MindyMoodBand.AWARE -> R.drawable.logo_aware
    MindyMoodBand.WOBBLY -> R.drawable.logo_wobbly
    MindyMoodBand.TIRED -> R.drawable.logo_tired
    MindyMoodBand.OVERWHELMED -> R.drawable.logo_overwhelmed
}

/**
 * Displays Mindy's mood-reactive WebP logo art matching [band] (used in Profile preview
 * and as the static fallback when Rive `.riv` assets are unavailable).
 */
@Composable
fun MindyLogo(
    band: MindyMoodBand,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = "Mindy ${band.name.lowercase()} mood icon"
) {
    Image(
        painter = painterResource(id = band.logoDrawableRes()),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}
