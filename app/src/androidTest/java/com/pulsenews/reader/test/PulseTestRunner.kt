package com.pulsenews.reader.test

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.pulsenews.reader.PulseApp

/** Keeps device UI tests deterministic by preventing background startup refreshes. */
class PulseTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application {
        PulseApp.skipGraphStart = true
        return super.newApplication(cl, className, context)
    }
}
