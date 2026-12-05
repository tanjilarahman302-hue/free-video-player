package com.example.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

object SubtitleParser {

    suspend fun parseFromUri(context: Context, uri: Uri): Result<Pair<String, List<SubtitleCue>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                var displayName = uri.lastPathSegment ?: "subtitles.srt"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
                    }
                }
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                } ?: error("Unable to read subtitle file")

                val cues = if (displayName.endsWith(".vtt", ignoreCase = true) ||
                    content.trimStart().startsWith("WEBVTT", ignoreCase = true)
                ) {
                    parseVtt(content)
                } else {
                    parseSrt(content)
                }
                displayName to cues
            }
        }

    fun parseSrt(raw: String): List<SubtitleCue> {
        val normalized = raw.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n")
        val blocks = normalized.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.trim().lines().filter { it.isNotBlank() }
            if (lines.size < 2) continue
            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex < 0) continue
            val times = parseTimeRange(lines[timeLineIndex]) ?: continue
            val text = lines.drop(timeLineIndex + 1).joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(SubtitleCue(times.first, times.second, text))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    fun parseVtt(raw: String): List<SubtitleCue> {
        val normalized = raw.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n")
        val blocks = normalized.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.trim().lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("WEBVTT", ignoreCase = true) ||
                lines.first().startsWith("NOTE", ignoreCase = true) ||
                lines.first().startsWith("STYLE", ignoreCase = true)
            ) continue
            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex < 0) continue
            val times = parseTimeRange(lines[timeLineIndex]) ?: continue
            val text = lines.drop(timeLineIndex + 1).joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(SubtitleCue(times.first, times.second, text))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseTimeRange(line: String): Pair<Long, Long>? {
        val parts = line.split("-->")
        if (parts.size < 2) return null
        val start = parseTimestamp(parts[0].trim()) ?: return null
        val endPart = parts[1].trim().split(Regex("\\s+")).firstOrNull() ?: return null
        val end = parseTimestamp(endPart) ?: return null
        return start to end
    }

    private fun parseTimestamp(raw: String): Long? {
        val cleaned = raw.replace(',', '.')
        val segs = cleaned.split(":")
        return try {
            when (segs.size) {
                3 -> {
                    val h = segs[0].toLong()
                    val m = segs[1].toLong()
                    val secParts = segs[2].split(".")
                    val s = secParts[0].toLong()
                    val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
                    ((h * 3600) + (m * 60) + s) * 1000L + ms
                }
                2 -> {
                    val m = segs[0].toLong()
                    val secParts = segs[1].split(".")
                    val s = secParts[0].toLong()
                    val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
                    (m * 60 + s) * 1000L + ms
                }
                else -> null
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun activeTextAt(cues: List<SubtitleCue>, positionMs: Long, delayMs: Long): String {
        if (cues.isEmpty()) return ""
        val effectivePos = positionMs - delayMs
        return cues.filter { effectivePos in it.startMs..it.endMs }
            .joinToString("\n") { it.text }
    }
}
