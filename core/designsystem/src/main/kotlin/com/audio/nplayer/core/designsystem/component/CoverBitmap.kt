package com.audio.nplayer.core.designsystem.component

import android.content.Context
import android.graphics.Bitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap

/** The cover as a software bitmap of about [sizePx], for drawing outside Compose; null if it can't be read. */
suspend fun loadCoverBitmap(context: Context, coverUri: String, sizePx: Int): Bitmap? {
    val request = ImageRequest.Builder(context).data(coverUri).size(sizePx).allowHardware(false).build()
    return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
}
