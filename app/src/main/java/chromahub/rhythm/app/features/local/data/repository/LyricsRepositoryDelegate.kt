/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.data.repository

import android.content.Context
import android.util.Log
import chromahub.rhythm.app.shared.data.model.LyricsData
import com.google.gson.Gson
import java.io.File
import java.util.Collections
import java.util.UUID
import kotlinx.coroutines.CancellationException

internal fun lyricsDurationDifference(expectedMs: Long?, candidateMs: Long?): Long {
    if (expectedMs == null || expectedMs <= 0L) return 0L
    if (candidateMs == null || candidateMs <= 0L) return Long.MAX_VALUE
    return kotlin.math.abs(expectedMs - candidateMs)
}

internal fun plausibleLyricsDuration(expectedMs: Long?, candidateMs: Long?): Boolean =
    expectedMs == null || candidateMs == null || expectedMs <= 0L || candidateMs <= 0L ||
        lyricsDurationDifference(expectedMs, candidateMs) <= 5_000L

private val recordingEdition = Regex(
    """\b(live|acoustic|remix|demo|instrumental|karaoke|sped up|slowed)\b""",
    RegexOption.IGNORE_CASE,
)

internal fun sameLyricsEdition(requested: String, result: String): Boolean =
    recordingEdition.findAll(requested).map { it.value.lowercase() }.toSet() ==
        recordingEdition.findAll(result).map { it.value.lowercase() }.toSet()

internal fun lyricsNamesMatch(requested: String, result: String): Boolean =
    requested.isNotBlank() && result.isNotBlank() &&
        (requested.contains(result) || result.contains(requested))

internal fun LyricsData?.lyricsTimingRank(): Int = when {
    this == null || isErrorMessage() -> 0
    !wordByWordLyrics.isNullOrBlank() -> 3
    !syncedLyrics.isNullOrBlank() -> 2
    !plainLyrics.isNullOrBlank() -> 1
    else -> 0
}

internal suspend fun bestProviderLyrics(
    sources: List<suspend () -> LyricsData?>,
    allowFallback: Boolean,
    onError: (Exception) -> Unit,
): LyricsData? {
    var best: LyricsData? = null
    for (fetch in if (allowFallback) sources else sources.take(1)) {
        val candidate = try {
            fetch()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onError(error)
            null
        }
        if (candidate.lyricsTimingRank() > best.lyricsTimingRank()) best = candidate
        if (best.lyricsTimingRank() == 3) break
    }
    return best
}

/**
 * Cohesive in-memory LRU + on-disk JSON lyrics cache coordinator extracted from
 * [MusicRepositoryImpl].
 */
class LyricsRepositoryDelegate(
    private val context: Context,
    maxInMemoryEntries: Int = 150
) {
    companion object {
        private const val TAG = "LyricsRepoDelegate"
        private val SAFE_CHARS = Regex("[^a-zA-Z0-9._-]")

        fun cacheFileName(artist: String, title: String, songId: String? = null): String {
            if (songId.isNullOrBlank()) return "${artist}_${title}.json".replace(SAFE_CHARS, "_")
            return "${UUID.nameUUIDFromBytes(songId.toByteArray(Charsets.UTF_8))}.json"
        }
    }

    private val gson = Gson()
    private val cache = Collections.synchronizedMap(
        object : LinkedHashMap<String, LyricsData>(50, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LyricsData>?): Boolean {
                return size > maxInMemoryEntries
            }
        }
    )

    val size: Int
        get() = synchronized(cache) { cache.size }

    fun getCached(key: String): LyricsData? = synchronized(cache) { cache[key] }

    fun putCached(key: String, lyrics: LyricsData) {
        synchronized(cache) { cache[key] = lyrics }
    }

    fun updateForSong(artist: String, title: String, songId: String?, lyrics: LyricsData) {
        synchronized(cache) {
            if (songId != null) {
                cache["$songId:$artist:$title".lowercase()] = lyrics
            }
            cache["$artist:$title".lowercase()] = lyrics
        }
    }

    @Synchronized
    fun readFromDisk(artist: String, title: String, songId: String?): LyricsData? = runCatching {
        val path = File(File(context.filesDir, "lyrics"), cacheFileName(artist, title, songId))
        val file = android.util.AtomicFile(path)
        file.openRead().bufferedReader().use { gson.fromJson(it, LyricsData::class.java) }
    }.getOrNull()

    @Synchronized
    fun saveToDisk(artist: String, title: String, songId: String?, lyricsData: LyricsData): Boolean {
        if (!lyricsData.userEdited && readFromDisk(artist, title, songId)?.userEdited == true) return false
        return runCatching {
            val lyricsDir = File(context.filesDir, "lyrics").apply { mkdirs() }
            val file = android.util.AtomicFile(File(lyricsDir, cacheFileName(artist, title, songId)))
            val stream = file.startWrite()
            try {
                stream.write(gson.toJson(lyricsData.copy(recordingId = songId)).toByteArray(Charsets.UTF_8))
                file.finishWrite(stream)
            } catch (e: Exception) {
                file.failWrite(stream)
                throw e
            }
        }.onFailure { e ->
            Log.e(TAG, "Error saving lyrics to local file: ${e.message}", e)
        }.isSuccess
    }

    @Synchronized
    fun clearSong(artist: String, title: String, songId: String?) {
        synchronized(cache) {
            if (songId != null) cache.remove("$songId:$artist:$title".lowercase())
            cache.remove("$artist:$title".lowercase())
        }
        runCatching {
            val file = File(File(context.filesDir, "lyrics"), cacheFileName(artist, title, songId))
            if (file.exists()) file.delete()
        }.onFailure { e ->
            Log.w(TAG, "Error deleting saved lyrics file for $artist - $title: ${e.message}")
        }
    }

    fun clearMemory() {
        synchronized(cache) { cache.clear() }
    }

    fun clearAll() {
        clearMemory()
        runCatching {
            val lyricsDir = File(context.filesDir, "lyrics")
            if (lyricsDir.exists() && lyricsDir.isDirectory) {
                lyricsDir.listFiles()?.forEach { it.delete() }
            }
        }.onFailure { e ->
            Log.w(TAG, "Error deleting saved lyrics files: ${e.message}")
        }
    }
}
