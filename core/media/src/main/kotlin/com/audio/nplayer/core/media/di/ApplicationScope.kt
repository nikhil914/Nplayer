package com.audio.nplayer.core.media.di

import javax.inject.Qualifier

/** Process-lifetime scope: work that must outlive the service (final position saves). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
