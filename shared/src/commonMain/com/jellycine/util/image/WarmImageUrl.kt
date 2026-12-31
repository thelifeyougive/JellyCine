package com.jellycine.util.image

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.jellycine.util.platformBitmapConfig

@Composable
fun WarmImageUrl(
    imageUrl: String?,
    allowRgb565: Boolean = true,
    // Must match the display request's size/precision or the warmed
    // bitmap lands under a different memory-cache key and the
    // display request decodes again anyway.
    width: Int? = null,
    height: Int? = null,
    precision: Precision? = null
) {
    val context = LocalPlatformContext.current

    LaunchedEffect(context, imageUrl, allowRgb565, width, height, precision) {
        if (imageUrl.isNullOrBlank()) return@LaunchedEffect

        SingletonImageLoader.get(context).enqueue(
            ImageRequest.Builder(context)
                .data(imageUrl)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .platformBitmapConfig(allowRgb565)
                .apply {
                    if (width != null && height != null) size(width, height)
                    if (precision != null) precision(precision)
                }
                .crossfade(false)
                .build()
        )
    }
}
