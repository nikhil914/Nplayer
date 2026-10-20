package com.audio.nplayer.core.datastore.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.audio.nplayer.core.datastore.PreferencesSettingsRepository
import com.audio.nplayer.core.datastore.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DataStoreModule {
    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        ProcessDataStore.get(context)
}

/**
 * DataStore allows only one instance per file per process. Hilt makes one per component, and
 * instrumented tests create a component per test while PlaybackService keeps the first one —
 * so the instance is held process-wide here, not per component.
 */
private object ProcessDataStore {
    @Volatile private var instance: DataStore<Preferences>? = null

    fun get(context: Context): DataStore<Preferences> = instance ?: synchronized(this) {
        instance ?: PreferenceDataStoreFactory.create(
            // DataStore does its own IO on this scope — never on the main thread.
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { context.applicationContext.preferencesDataStoreFile("chapter_settings") },
        ).also { instance = it }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SettingsBindingModule {
    @Binds
    abstract fun bindSettingsRepository(impl: PreferencesSettingsRepository): SettingsRepository
}
