package com.dynobyte.mindscroll.debug

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.data.AllData
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.util.TimeFormat
import com.google.gson.GsonBuilder
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExportBundle(
    val exportedAt: Long,
    val appVersion: String,
    val packageName: String,
    val watchedApps: List<String>,
    val scrollEvents: List<com.dynobyte.mindscroll.data.ScrollEvent>,
    val clickEvents: List<com.dynobyte.mindscroll.data.ClickEvent>,
    val textSnapshots: List<com.dynobyte.mindscroll.data.TextSnapshot>,
    val appSessions: List<com.dynobyte.mindscroll.data.AppSession>,
    val ocrSnapshots: List<com.dynobyte.mindscroll.data.OcrSnapshot>,
    val reelViews: List<com.dynobyte.mindscroll.data.ReelView>,
    val reelDigests: List<com.dynobyte.mindscroll.data.ReelDigestEntity>,
    val modelStates: List<com.dynobyte.mindscroll.data.ModelStateEntity>,
    val wordStats: List<com.dynobyte.mindscroll.data.WordStatEntity>,
    val wordAuthors: List<com.dynobyte.mindscroll.data.WordAuthorEntity>,
    val wordPairs: List<com.dynobyte.mindscroll.data.WordPairEntity>,
    val savedReels: List<com.dynobyte.mindscroll.data.SavedReelEntity>,
    val logs: List<LogLine>,
    val dailySummaries: List<com.dynobyte.mindscroll.data.DailySummary> = emptyList()
)

object Exporter {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun exportJson(context: Context, repository: Repository): File =
        withContext(Dispatchers.IO) {
            val all = repository.snapshotAll()
            val reelDigests = repository.getAllReelDigests()
            val modelStates = repository.getAllModelStates()
            val wordStats = repository.getAllWordStats()
            val wordAuthors = repository.getAllWordAuthors()
            val wordPairs = repository.getAllWordPairs()
            val savedReels = repository.getAllSavedReels()

            val bundle = ExportBundle(
                exportedAt = System.currentTimeMillis(),
                appVersion = BuildConfig.VERSION_NAME,
                packageName = BuildConfig.APPLICATION_ID,
                watchedApps = WatchedApps.enabled.value.toList(),
                scrollEvents = all.scrollEvents,
                clickEvents = all.clickEvents,
                textSnapshots = all.textSnapshots,
                appSessions = all.appSessions,
                ocrSnapshots = all.ocrSnapshots,
                reelViews = all.reelViews,
                reelDigests = reelDigests,
                modelStates = modelStates,
                wordStats = wordStats,
                wordAuthors = wordAuthors,
                wordPairs = wordPairs,
                savedReels = savedReels,
                logs = DebugLog.lines.value,
                dailySummaries = all.dailySummaries
            )
            val file = File(
                exportsDir(context),
                "mindscroll_export_${TimeFormat.exportStamp()}.json"
            )
            file.writeText(gson.toJson(bundle))
            DebugLog.i("MS_UI", "Exported JSON: ${file.absolutePath}")
            file
        }

    suspend fun exportCsv(context: Context, repository: Repository): List<File> =
        withContext(Dispatchers.IO) {
            val all = repository.snapshotAll()
            val dir = File(exportsDir(context), "csv_${TimeFormat.exportStamp()}")
            dir.mkdirs()

            val scrollFile = File(dir, "scroll_events.csv")
            writeCsv(
                scrollFile,
                listOf(
                    "id", "timestamp", "packageName", "gapMs", "scrollDeltaY",
                    "fromIndex", "toIndex", "itemCount", "countedAsReel", "rawScrollSeq",
                    "reelId"
                ),
                all.scrollEvents.map {
                    listOf(
                        it.id, it.timestamp, it.packageName, it.gapMs, it.scrollDeltaY,
                        it.fromIndex, it.toIndex, it.itemCount, it.countedAsReel,
                        it.rawScrollSeq, it.reelId
                    )
                }
            )

            val clickFile = File(dir, "click_events.csv")
            writeCsv(
                clickFile,
                listOf(
                    "id", "timestamp", "packageName", "contentDescription", "text",
                    "viewId", "isEngagement", "reelId"
                ),
                all.clickEvents.map {
                    listOf(
                        it.id, it.timestamp, it.packageName, it.contentDescription,
                        it.text, it.viewId, it.isEngagement, it.reelId
                    )
                }
            )

            val textFile = File(dir, "text_snapshots.csv")
            writeCsv(
                textFile,
                listOf(
                    "id", "timestamp", "packageName", "itemCount", "hash",
                    "hashtags", "caption", "itemsJson", "reelId"
                ),
                all.textSnapshots.map {
                    listOf(
                        it.id, it.timestamp, it.packageName, it.itemCount, it.hash,
                        it.hashtags, it.caption, it.itemsJson, it.reelId
                    )
                }
            )

            val sessionFile = File(dir, "app_sessions.csv")
            writeCsv(
                sessionFile,
                listOf("id", "packageName", "startTime", "endTime", "durationMs", "isWatched"),
                all.appSessions.map {
                    listOf(
                        it.id, it.packageName, it.startTime, it.endTime,
                        it.durationMs, it.isWatched
                    )
                }
            )

            val ocrFile = File(dir, "ocr_snapshots.csv")
            writeCsv(
                ocrFile,
                listOf(
                    "id", "timestamp", "packageName", "lineCount", "processingMs",
                    "bitmapWidth", "bitmapHeight", "linesJson",
                    "reelId", "checkpointIndex", "checkpointElapsedMs"
                ),
                all.ocrSnapshots.map {
                    listOf(
                        it.id, it.timestamp, it.packageName, it.lineCount,
                        it.processingMs, it.bitmapWidth, it.bitmapHeight, it.linesJson,
                        it.reelId, it.checkpointIndex, it.checkpointElapsedMs
                    )
                }
            )

            val reelFile = File(dir, "reel_views.csv")
            writeCsv(
                reelFile,
                listOf(
                    "id", "packageName", "reelKey", "author", "startEpoch", "endEpoch",
                    "dwellMs", "dwellClass", "likeCountText", "indexAtStart", "direction",
                    "commentsOpen", "engaged", "reelSessionId", "reelId"
                ),
                all.reelViews.map {
                    listOf(
                        it.id, it.packageName, it.reelKey, it.author, it.startEpoch,
                        it.endEpoch, it.dwellMs, it.dwellClass, it.likeCountText,
                        it.indexAtStart, it.direction, it.commentsOpen, it.engaged,
                        it.reelSessionId, it.reelId
                    )
                }
            )

            val logsFile = File(dir, "logs.csv")
            writeCsv(
                logsFile,
                listOf("timestamp", "level", "tag", "message"),
                DebugLog.lines.value.map {
                    listOf(
                        TimeFormat.formatClock(it.timestamp),
                        it.level.name,
                        it.tag,
                        it.message
                    )
                }
            )

            val reelDigestFile = File(dir, "reel_digest.csv")
            val reelDigests = repository.getAllReelDigests()
            writeCsv(
                reelDigestFile,
                listOf(
                    "id", "reelId", "packageName", "author", "topic", "place",
                    "hashtags", "topPhrases", "wantedWeight", "topicConfidence",
                    "rawWords", "keptWords", "createdAt"
                ),
                reelDigests.map { it ->
                    listOf(
                        it.id, it.reelId, it.packageName, it.author, it.topic, it.place,
                        it.hashtags, it.topPhrases, it.wantedWeight,
                        it.topicConfidence, it.rawWords, it.keptWords,
                        it.createdAt
                    )
                }
            )

            val modelStateFile = File(dir, "model_state.csv")
            val modelStates = repository.getAllModelStates()
            writeCsv(
                modelStateFile,
                listOf(
                    "key", "version", "weightsJson", "muJson", "sdJson",
                    "samples", "updatedAt", "prevWeightsJson"
                ),
                modelStates.map { it ->
                    listOf(
                        it.key, it.version, it.weightsJson, it.muJson, it.sdJson,
                        it.samples, it.updatedAt, it.prevWeightsJson
                    )
                }
            )

            val wordStatFile = File(dir, "word_stat.csv")
            val wordStats = repository.getAllWordStats()
            writeCsv(
                wordStatFile,
                listOf(
                    "word", "df", "stayHits", "skipHits", "users", "firstSeen",
                    "lastSeen", "score", "decision", "modelVersion"
                ),
                wordStats.map { it ->
                    listOf(
                        it.word, it.df, it.stayHits, it.skipHits, it.users,
                        it.firstSeen, it.lastSeen, it.score, it.decision,
                        it.modelVersion
                    )
                }
            )

            val wordAuthorFile = File(dir, "word_author.csv")
            val wordAuthors = repository.getAllWordAuthors()
            writeCsv(
                wordAuthorFile,
                listOf("word", "author", "count"),
                wordAuthors.map { it -> listOf(it.word, it.author, it.count) }
            )

            val wordPairFile = File(dir, "word_pair.csv")
            val wordPairs = repository.getAllWordPairs()
            writeCsv(
                wordPairFile,
                listOf("wordA", "wordB", "count"),
                wordPairs.map { it -> listOf(it.wordA, it.wordB, it.count) }
            )

            val savedReelFile = File(dir, "saved_reel.csv")
            val savedReels = repository.getAllSavedReels()
            writeCsv(
                savedReelFile,
                listOf(
                    "id", "reelId", "packageName", "author", "topic",
                    "topPhrases", "savedAt"
                ),
                savedReels.map { it ->
                    listOf(
                        it.id, it.reelId, it.packageName, it.author, it.topic,
                        it.topPhrases, it.savedAt
                    )
                }
            )

            val summaryFile = File(dir, "daily_summary.csv")
            writeCsv(
                summaryFile,
                listOf(
                    "dayStartMs", "packageName", "sessionCount", "sessionDurationMs",
                    "reelCount", "reelDwellMs", "scrollCount", "engagementClickCount",
                    "lateNightDurationMs", "updatedAtMs"
                ),
                all.dailySummaries.map {
                    listOf(
                        it.dayStartMs, it.packageName, it.sessionCount, it.sessionDurationMs,
                        it.reelCount, it.reelDwellMs, it.scrollCount, it.engagementClickCount,
                        it.lateNightDurationMs, it.updatedAtMs
                    )
                }
            )

            val files = listOf(
                scrollFile, clickFile, textFile, sessionFile, ocrFile, reelFile,
                logsFile, reelDigestFile, modelStateFile,
                wordStatFile, wordAuthorFile, wordPairFile, savedReelFile, summaryFile
            )
            DebugLog.i("MS_UI", "Exported CSV files to ${dir.absolutePath}")
            files
        }

    suspend fun writeLogsTxt(context: Context): File = withContext(Dispatchers.IO) {
        val file = File(
            exportsDir(context),
            "mindscroll_logs_${TimeFormat.exportStamp()}.txt"
        )
        file.writeText(DebugLog.asText())
        DebugLog.i("MS_UI", "Wrote logs: ${file.absolutePath}")
        file
    }

    suspend fun clearExports(context: Context) = withContext(Dispatchers.IO) {
        File(context.cacheDir, "exports").deleteRecursively()
    }

    fun shareIntent(context: Context, files: List<File>, mimeType: String): Intent {
        val uris = files.map {
            FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                it
            )
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return intent
    }

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        dir.mkdirs()
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { child ->
            if (child.lastModified() < cutoff) {
                child.deleteRecursively()
            }
        }
        return dir
    }

    private fun writeCsv(file: File, header: List<String>, rows: List<List<Any?>>) {
        file.bufferedWriter().use { writer ->
            writer.appendLine(header.joinToString(","))
            rows.forEach { row ->
                writer.appendLine(row.joinToString(",") { csv(it) })
            }
        }
    }

    private fun csv(value: Any?): String {
        val text = value?.toString() ?: ""
        return if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${text.replace("\"", "\"\"")}\""
        } else {
            text
        }
    }
}
