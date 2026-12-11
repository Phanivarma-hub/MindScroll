package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.ui.CodeText
import com.dynobyte.mindscroll.ui.SectionCard
import com.dynobyte.mindscroll.ui.theme.StatusGreen

@Composable
fun OnboardingScreen(onAccept: () -> Unit) {
    var understood by remember { mutableStateOf(false) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "MindScroll Base",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Local-only feasibility prototype",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionCard("What this build does") {
                Bullet("Captures scroll, click, and visible-text events from the apps you explicitly watch.")
                Bullet("Uses Android UsageStats to record foreground sessions and today's totals.")
                Bullet("Runs on-device ML Kit OCR on silent in-memory screenshots at reel checkpoints.")
                Bullet("Keeps all data on this device for 24 hours, then deletes it automatically.")
            }

            SectionCard("What it never does") {
                Bullet("No INTERNET permission. Nothing leaves the device unless you export and share it.")
                Bullet("No screenshots or frames are written to disk. OCR reads memory only.")
                Bullet("Password fields, keyboard windows, and MindScroll itself are skipped.")
                Bullet("No analytics, ads, accounts, or cloud sync.")
            }

            SectionCard("Your controls") {
                Bullet("Tracking is armed automatically after setup and sleeps outside watched apps.")
                Bullet("A master switch on Status pauses or resumes everything.")
                Bullet("A persistent notification is shown while tracking is armed.")
                Bullet("You can clear all data or export JSON/CSV at any time from Logs & Export.")
                Bullet("Accessibility and Usage Access are requested separately.")
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = understood,
                        onCheckedChange = { understood = it }
                    )
                    Text(
                        "I understand how this prototype collects and stores data on this device.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Button(
                onClick = onAccept,
                enabled = understood,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("I consent — continue to setup")
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "By continuing you agree to enable the accessibility service yourself. " +
                    "Capture starts only while a watched app is open.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CodeText(
                "Privacy guardrail: manifest removes INTERNET and AD_ID; backups are disabled."
            )
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            "•",
            style = MaterialTheme.typography.bodyLarge,
            color = StatusGreen,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
