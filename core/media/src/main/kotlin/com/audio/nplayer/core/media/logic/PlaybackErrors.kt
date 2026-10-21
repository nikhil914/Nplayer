package com.audio.nplayer.core.media.logic

import androidx.media3.common.PlaybackException
import com.audio.nplayer.core.model.PlaybackProblem

/** Maps ExoPlayer error codes onto what we tell the user (and whether the book is now missing). */
object PlaybackErrors {
    fun classify(errorCode: Int): PlaybackProblem = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        -> PlaybackProblem.FILE_MISSING
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> PlaybackProblem.NO_ACCESS
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
        -> PlaybackProblem.UNSUPPORTED
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
        -> PlaybackProblem.NETWORK
        else -> PlaybackProblem.OTHER
    }

    /** Missing files/access mark the book Missing in the library until a rescan finds them. */
    fun marksBookMissing(problem: PlaybackProblem): Boolean =
        problem == PlaybackProblem.FILE_MISSING || problem == PlaybackProblem.NO_ACCESS
}
