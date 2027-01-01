package chromahub.rhythm.app.features.local.data.repository

import android.content.ContextWrapper
import chromahub.rhythm.app.shared.data.model.LyricsData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LyricsProviderPolicyTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun requiresMatchingEditionAndNonEmptyNames() {
        assertFalse(sameLyricsEdition("Track (Live)", "Track"))
        assertTrue(sameLyricsEdition("Track (Live)", "Track - Live"))
        assertFalse(lyricsNamesMatch("track", ""))
        assertTrue(lyricsNamesMatch("band", "bandfeaturingartist"))
    }

    @Test
    fun fallbackUsesTimedLyricsAfterFailureAndHonorsOptOut() = runBlocking {
        val lines = LyricsData(plainLyrics = "One", syncedLyrics = "[00:01.00]One")
        val plain = LyricsData(plainLyrics = "One", syncedLyrics = null)
        var errors = 0
        var fallbackCalls = 0
        val sources: List<suspend () -> LyricsData?> = listOf(
            { throw java.io.IOException("offline") },
            { fallbackCalls++; plain },
            { fallbackCalls++; lines },
        )
        assertEquals(lines, bestProviderLyrics(sources, true) { errors++ })
        assertEquals(2, fallbackCalls)
        assertNull(bestProviderLyrics(sources, false) { errors++ })
        assertEquals(2, fallbackCalls)
        assertEquals(2, errors)
    }

    @Test
    fun memoryInvalidationPreservesOfflineLyrics() {
        val directory = temp.newFolder()
        val lyrics = directory.resolve("lyrics").apply { mkdir() }
        val offline = lyrics.resolve("recording.json").apply {
            writeText("""{"syncedLyrics":"[00:01.00]One"}""")
        }
        val original = offline.readBytes()
        val delegate = LyricsRepositoryDelegate(object : ContextWrapper(null) {
            override fun getFilesDir() = directory
        })
        delegate.putCached("recording", LyricsData("One", null))
        delegate.clearMemory()
        assertNull(delegate.getCached("recording"))
        assertArrayEquals(original, offline.readBytes())
    }
}
