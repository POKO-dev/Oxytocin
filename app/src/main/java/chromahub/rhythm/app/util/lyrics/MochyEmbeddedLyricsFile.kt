/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Adapted from Mochy Music by realidkroo and contributors.
 * https://github.com/realidkroo/Mochy-Music/tree/7e1d6c9e6de81d745830981c0d85fb1330230d2f
 */

package chromahub.rhythm.app.util.lyrics

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Reads only the tag data from a seekable library file. */
internal fun readMochyEmbeddedLyrics(context: Context, uri: Uri): String? = runCatching {
    when (uri.scheme) {
        null -> File(uri.toString()).inputStream().channel.use { MochyEmbeddedLyrics.find(ChannelSource(it)) }
        "content", "file" -> context.contentResolver.openFileDescriptor(uri, "r")?.let { descriptor ->
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).channel.use {
                MochyEmbeddedLyrics.find(ChannelSource(it))
            }
        }
        else -> null
    }
}.getOrNull()

private class ChannelSource(private val channel: FileChannel) : MochyEmbeddedLyrics.Source {
    override val size: Long = channel.size()

    override fun read(position: Long, length: Int): ByteArray {
        if (position < 0 || position >= size || length <= 0) return ByteArray(0)
        val buffer = ByteBuffer.allocate(minOf(length.toLong(), size - position).toInt())
        var at = position
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer, at)
            if (read <= 0) break
            at += read
        }
        return buffer.array().copyOf(buffer.position())
    }
}
