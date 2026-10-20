package com.audio.nplayer

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import androidx.work.Configuration
import androidx.work.WorkManager
import dagger.hilt.android.testing.HiltTestApplication

/** Instrumented tests run against HiltTestApplication so modules can be replaced per test. */
class HiltTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, name: String?, context: Context?): Application =
        super.newApplication(cl, HiltTestApplication::class.java.name, context)

    override fun callApplicationOnCreate(app: Application) {
        super.callApplicationOnCreate(app)
        // Production initialises WorkManager via ChapterApplication (Configuration.Provider);
        // HiltTestApplication doesn't, so do it here (default factory is enough for tests).
        runCatching { WorkManager.initialize(app, Configuration.Builder().build()) }
    }
}
