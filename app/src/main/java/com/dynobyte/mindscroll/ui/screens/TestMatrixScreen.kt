package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.ScreenScaffold
import com.dynobyte.mindscroll.ui.SectionCard
import com.dynobyte.mindscroll.ui.theme.StatusGreen
import com.dynobyte.mindscroll.util.PackageLabels

@Composable
fun TestMatrixScreen(viewModel: MindScrollViewModel) {
    val matrix by viewModel.matrixCounts.collectAsStateWithLifecycle()
    val watched by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val collectionEnabled by viewModel.collectionEnabled.collectAsStateWithLifecycle()

    val packages = remember(watched) {
        watched.sortedBy { PackageLabels.label(it) }
    }

    ScreenScaffold(title = "Test Matrix", tracking = collectionEnabled) {
        LazyColumn(
            modifier = Modifier
                .padding(it)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionCard("Coverage in the last 24 hours") {
                    Text(
                        "Counts are rows captured in the last 24 hours. Swipe the table " +
                            "sideways if it does not fit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HeaderCell("App", 170.dp, TextAlign.Start)
                            HeaderCell("Any", 54.dp)
                            HeaderCell("Scroll", 58.dp)
                            HeaderCell("Text", 54.dp)
                            HeaderCell("Caption", 64.dp)
                            HeaderCell("Tag", 48.dp)
                            HeaderCell("Engage", 64.dp)
                            HeaderCell("OCR", 48.dp)
                            HeaderCell("Reels", 48.dp)
                            HeaderCell("OCR ckpt", 58.dp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        if (packages.isEmpty()) {
                            Text(
                                "No watched apps yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        packages.forEach { packageName ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.width(170.dp)) {
                                    Text(
                                        PackageLabels.label(packageName),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MatrixCell(matrix.anyEvent[packageName] ?: 0, 54.dp)
                                MatrixCell(matrix.scroll[packageName] ?: 0, 58.dp)
                                MatrixCell(matrix.text[packageName] ?: 0, 54.dp)
                                MatrixCell(matrix.caption[packageName] ?: 0, 64.dp)
                                MatrixCell(matrix.hashtags[packageName] ?: 0, 48.dp)
                                MatrixCell(matrix.engagement[packageName] ?: 0, 64.dp)
                                MatrixCell(matrix.ocr[packageName] ?: 0, 48.dp)
                                MatrixCell(matrix.reels[packageName] ?: 0, 48.dp)
                                MatrixCell(matrix.ocrCheckpoints[packageName] ?: 0, 58.dp)
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }

            item {
                SectionCard("How to read it") {
                    Bullet("Any = at least one row of any collector for that package.")
                    Bullet("Scroll = accessibility scroll events; Text = deduped tree dumps.")
                    Bullet("Caption = snapshot whose longest text passed 15 chars.")
                    Bullet("Tag = snapshot containing a hashtag; Engage = like/comment/share-style clicks.")
                    Bullet("OCR = at least one OCR snapshot with a non-empty line.")
                    Bullet("Reels = at least one confirmed reel view (Instagram).")
                    Bullet("OCR ckpt = at least one OCR checkpoint snapshot (lines > 0).")
                }
            }

            item {
                SectionCard("5-minute manual test") {
                    Bullet("1. Grant Accessibility and Usage Access, then turn Collection ON.")
                    Bullet("2. Open YouTube Shorts or Instagram Reels and scroll for 30 seconds.")
                    Bullet("3. Tap Like or open a comment sheet, then return to MindScroll.")
                    Bullet("4. Start OCR, accept capture consent, and stay in the watched app 10 seconds.")
                    Bullet("5. Return here: Any, Scroll, Text, and (if started) OCR should be non-zero.")
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(
    text: String,
    width: Dp,
    textAlign: TextAlign = TextAlign.Center
) {
    Text(
        text,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        textAlign = textAlign
    )
}

@Composable
private fun MatrixCell(value: Int, width: Dp) {
    Text(
        text = if (value > 0) value.toString() else "—",
        modifier = Modifier
            .width(width)
            .padding(horizontal = 2.dp),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (value > 0) FontWeight.Bold else FontWeight.Normal,
        color = if (value > 0) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun Bullet(text: String) {
    Row {
        Text("•", color = StatusGreen)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
