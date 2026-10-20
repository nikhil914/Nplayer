package com.audio.nplayer.core.media.service

import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Runs [block] in [this] scope and exposes it as a Guava future for Media3 callbacks. */
internal fun <T> CoroutineScope.future(block: suspend CoroutineScope.() -> T): ListenableFuture<T> {
    val result = SettableFuture.create<T>()
    val job = launch {
        try {
            result.set(block())
        } catch (e: CancellationException) {
            result.cancel(false)
            throw e
        } catch (e: Throwable) {
            android.util.Log.w("PlaybackSession", "Session request failed", e)
            result.setException(e)
        }
    }
    result.addListener({ if (result.isCancelled) job.cancel() }, Runnable::run)
    return result
}

/** Minimal ListenableFuture → suspend bridge. */
internal suspend fun <T> ListenableFuture<T>.await(): T {
    if (isDone) return unwrapResult()
    return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        addListener({
            try {
                cont.resumeWith(Result.success(unwrapResult()))
            } catch (e: Throwable) {
                cont.resumeWith(Result.failure(e))
            }
        }, Runnable::run)
        cont.invokeOnCancellation { cancel(false) }
    }
}

private fun <T> ListenableFuture<T>.unwrapResult(): T = try {
    get()
} catch (e: java.util.concurrent.ExecutionException) {
    throw e.cause ?: e
}
