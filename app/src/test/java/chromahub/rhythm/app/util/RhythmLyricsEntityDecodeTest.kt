/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class RhythmLyricsEntityDecodeTest {

    @Test
    fun decodesNamedAndNumericEntitiesSinglePass() {
        assertEquals(
            "If I ain't got nothing",
            RhythmLyricsParser.decodeLyricsEntities("If I ain&apos;t got nothing"),
        )
        assertEquals(
            "\"Rock & Roll\" <live> 'now' \u0027here\u0027  end",
            RhythmLyricsParser.decodeLyricsEntities(
                "&quot;Rock &amp; Roll&quot; &lt;live&gt; &#39;now&#39; &#x27;here&#x27; &nbsp;end"
            ),
        )
        // Must not double-decode escaped entity literals
        assertEquals(
            "&apos;",
            RhythmLyricsParser.decodeLyricsEntities("&amp;apos;"),
        )
    }

    @Test
    fun parseTtmlFallbackDecodesEntitiesInLinesAndSpans() {
        val ttml = """
            <tt xmlns="http://www.w3.org/ns/ttml" itunes:timing="Word">
              <body>
                <div>
                  <p begin="00:01.000" end="00:03.000">
                    <span begin="00:01.000" end="00:01.500">If</span>
                    <span begin="00:01.500" end="00:02.000"> I</span>
                    <span begin="00:02.000" end="00:02.600"> ain&apos;t</span>
                    <span begin="00:02.600" end="00:03.000"> got</span>
                  </p>
                </div>
              </body>
            </tt>
        """.trimIndent()
        val parsed = RhythmLyricsParser.parseTtmlFallback(ttml)
        assertEquals(1, parsed.size)
        val joined = parsed.first().text?.joinToString(" ") { it.text.orEmpty() }
        assertEquals("If I ain't got", joined)
    }

    @Test
    fun parseWordByWordLyricsDecodesEntities() {
        val json = """
            [
              {
                "text": [
                  { "text": "ain&apos;t", "part": false, "timestamp": 1000, "endtime": 1400 },
                  { "text": "&amp;", "part": false, "timestamp": 1400, "endtime": 1600 }
                ],
                "backgroundText": ["(&quot;no&quot;)"],
                "timestamp": 1000,
                "endtime": 1600
              }
            ]
        """.trimIndent()
        val parsed = RhythmLyricsParser.parseWordByWordLyrics(json)
        assertEquals(1, parsed.size)
        assertEquals("ain't", parsed.first().words[0].text)
        assertEquals("&", parsed.first().words[1].text)
        assertEquals("\"no\"", parsed.first().translation)
    }
}
