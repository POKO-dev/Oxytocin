/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.util.coil

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.fetch.SourceResult
import coil.request.ImageRequest
import coil.request.Options
import coil.size.Dimension
import coil.size.Precision
import coil.size.Scale
import coil.size.Size
import java.io.IOException
import kotlinx.coroutines.runInterruptible
import kotlin.math.roundToInt

/** Reload large covers when the display scope changes and keep the decoded variants separate. */
@Composable
internal fun rememberOxytocinCoverRequest(
    artwork: Uri,
    originalSize: Boolean = false,
    crossfadeMillis: Int = 0,
): ImageRequest {
    val context = LocalContext.current
    val hdr = LocalOxytocinHdrConfig.current
    val preserveGainmap = hdr.contentHdrActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    val forceSdr = hdr.uiHdrActive && !hdr.contentHdrActive
    return remember(context, artwork, originalSize, crossfadeMillis, preserveGainmap, forceSdr) {
        val builder = ImageRequest.Builder(context)
            .data(artwork)
            .precision(Precision.INEXACT)
            .crossfade(if (forceSdr) 0 else crossfadeMillis)
        val artworkKey = StreamingArtworkKeyer.keyFromUrlString(artwork.toString()) ?: artwork.toString()
        val sizing = if (originalSize) "original" else "fit"
        val range = when {
            forceSdr -> "sdr"
            preserveGainmap -> "gainmap"
            else -> "default"
        }
        builder.memoryCacheKey("cover:$range:$sizing:$artworkKey")
        if (originalSize) builder.size(Size.ORIGINAL)
        if (preserveGainmap) builder.decoderFactory(GainmapCoverDecoderFactory)
        builder.build()
    }
}

internal object GainmapCoverDecoderFactory : Decoder.Factory {
    override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader): Decoder? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        // Embedded cover art may not have a MIME type. Inspect the header without consuming it.
        val header = result.source.source().peek()
        val isJpeg = header.request(2) &&
            (header.buffer[0L].toInt() and 0xff) == 0xff &&
            (header.buffer[1L].toInt() and 0xff) == 0xd8
        val isPng = header.request(4) &&
            (header.buffer[0L].toInt() and 0xff) == 0x89 &&
            (header.buffer[1L].toInt() and 0xff) == 0x50 &&
            (header.buffer[2L].toInt() and 0xff) == 0x4e &&
            (header.buffer[3L].toInt() and 0xff) == 0x47
        val isIsoBmff = header.request(12) &&
            header.buffer[4L] == 'f'.code.toByte() &&
            header.buffer[5L] == 't'.code.toByte() &&
            header.buffer[6L] == 'y'.code.toByte() &&
            header.buffer[7L] == 'p'.code.toByte()
        val brand = if (isIsoBmff) {
            buildString(4) {
                for (i in 8..11) append(header.buffer[i.toLong()].toInt().toChar())
            }.lowercase()
        } else ""
        val isHeifOrAvif = result.mimeType == "image/heic" ||
            result.mimeType == "image/heif" ||
            result.mimeType == "image/avif" ||
            brand in setOf("heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs", "mif1", "msf1", "avif", "avis")
        if (!isJpeg && !isPng && !isHeifOrAvif) return null
        return Decoder { decodeOriginal(result, options) }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun decodeOriginal(result: SourceResult, options: Options): DecodeResult? = runInterruptible {
        // ImageDecoder applies orientation and preserves UltraHDR/ISO gainmaps & HDR PNG metadata directly.
        try {
            var sampled = false
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(result.source.file().toFile())) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val widthRatio = (options.size.width as? Dimension.Pixels)?.let { it.px.toFloat() / width }
                val heightRatio = (options.size.height as? Dimension.Pixels)?.let { it.px.toFloat() / height }
                val scale = when {
                    widthRatio == null -> heightRatio ?: 1f
                    heightRatio == null -> widthRatio
                    options.scale == Scale.FILL -> maxOf(widthRatio, heightRatio)
                    else -> minOf(widthRatio, heightRatio)
                }.coerceAtMost(1f)
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1),
                    )
                    sampled = true
                }
                decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_DEFAULT
                if (options.config != Bitmap.Config.HARDWARE) {
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }
            DecodeResult(BitmapDrawable(options.context.resources, bitmap), isSampled = sampled)
        } catch (_: IOException) {
            // Coil's standard decoder can still handle unsupported or partial inputs.
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
