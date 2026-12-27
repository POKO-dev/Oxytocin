/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.util.coil

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.os.Build
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.size.Size
import coil.transform.Transformation
import chromahub.rhythm.app.shared.data.model.AppSettings

internal class OxytocinSdrArtworkInterceptor(private val settings: AppSettings) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        if (!settings.experimentalHdrEnabled.value || settings.hdrScope.value != "UI_ONLY") {
            return chain.proceed(chain.request)
        }
        val original = chain.request
        val request = original.newBuilder()
            .colorSpace(SdrArtwork.srgb)
            .allowHardware(false)
            .transformations(original.transformations + SdrArtwork)
        original.memoryCacheKey?.let { key ->
            request.memoryCacheKey(key.copy(key = "sdr:${key.key}"))
        }
        return chain.proceed(request.build())
    }
}

private object SdrArtwork : Transformation {
    val srgb: ColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
    override val cacheKey = "oxytocin.sdr-artwork.v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val hasGainmap = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && input.hasGainmap()
        if (!hasGainmap && input.colorSpace?.isSrgb != false && input.config != Bitmap.Config.RGBA_F16) {
            return input
        }
        val sdr = Bitmap.createBitmap(input.width, input.height, Bitmap.Config.ARGB_8888, input.hasAlpha(), srgb)
        sdr.density = input.density
        Canvas(sdr).drawBitmap(input, 0f, 0f, null)
        return sdr
    }
}
