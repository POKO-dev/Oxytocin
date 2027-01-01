/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Adapted from Mochy Music by realidkroo and contributors.
 * https://github.com/realidkroo/Mochy-Music/tree/7e1d6c9e6de81d745830981c0d85fb1330230d2f
 */

package chromahub.rhythm.app.shared.presentation.components.lyrics

import kotlin.math.abs
import kotlin.math.exp

private const val SnapMs = 250.0
private const val PullTimeMs = 60.0
private const val StaleMs = 200L
private const val CarryMaxMs = 2000L

/** Mochy's interpolation of the active player's position at display-frame time. */
internal class MochyLyricsPlaybackClock {
    private var frameMs = Long.MIN_VALUE
    private var smoothed = 0.0

    // the last position the player reported, and about when that was true
    private var reportedMs = Long.MIN_VALUE
    private var reportedAtMs = 0L

    fun position(now: Long, readPositionMs: () -> Long?, readIsPlaying: () -> Boolean, readSpeed: () -> Float): Long {
        if (now != frameMs) {
            readPositionMs()?.let { advance(now, it.coerceAtLeast(0L), readIsPlaying(), readSpeed()) }
        }
        return smoothed.toLong()
    }

    fun reset(positionMs: Long = 0L) {
        frameMs = Long.MIN_VALUE
        smoothed = positionMs.toDouble()
    }

    private fun advance(now: Long, positionMs: Long, playing: Boolean, speed: Float) {
        val fresh = frameMs == Long.MIN_VALUE || now - frameMs !in 1..StaleMs
        val elapsed = (now - frameMs).toDouble()
        frameMs = now
        val heard = carried(positionMs, now, elapsed, fresh, playing, speed)
        if (fresh) {
            smoothed = heard
            return
        }
        // move on by the frame's own time, then ease out the little jitter in what the player reports
        val predicted = if (playing) smoothed + elapsed * speed else smoothed
        val gap = heard - predicted
        smoothed = if (abs(gap) > SnapMs) heard else predicted + gap * (1.0 - exp(-elapsed / PullTimeMs))
    }

    // the player's position only moves when its playback loop wakes, so it's carried on by the time since; held as is, the lyrics stalled and jumped with every wake
    private fun carried(reported: Long, now: Long, elapsed: Double, fresh: Boolean, playing: Boolean, speed: Float): Double {
        if (fresh || reported != reportedMs) {
            reportedMs = reported
            // it changed somewhere between the last frame and this one, so call it halfway
            reportedAtMs = if (fresh) now else now - (elapsed / 2.0).toLong()
        }
        if (!playing) {
            // paused, it holds still, and the carry starts over the moment it plays again
            reportedAtMs = now
            return reported.toDouble()
        }
        return reported + (now - reportedAtMs).coerceAtMost(CarryMaxMs) * speed.toDouble()
    }
}
