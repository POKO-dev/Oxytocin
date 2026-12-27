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

private object GainmapCoverDecoderFactory : Decoder.Factory {
    override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader): Decoder? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        // Embedded cover art may not have a MIME type. Inspect the header without consuming it.
        val header = result.source.source().peek()
        if (!header.request(2)) return null
        val isJpeg = (header.readByte().toInt() and 0xff) == 0xff &&
            (header.readByte().toInt() and 0xff) == 0xd8
        val isHeif = result.mimeType == "image/heic" || result.mimeType == "image/heif"
        if (!isJpeg && !isHeif) return null
        return Decoder { decodeOriginal(result, options) }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun decodeOriginal(result: SourceResult, options: Options): DecodeResult? = runInterruptible {
        // ImageDecoder applies orientation during decode. A separate Canvas copy can drop the gain map.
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
