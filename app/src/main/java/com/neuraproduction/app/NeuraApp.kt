package com.neuraproduction.app

import android.app.Application
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.ui.NeuraFonts

/**
 * The application object exists for one reason: the crash handler has to be installed
 * before any activity runs, or a crash during startup leaves nothing behind.
 */
class NeuraApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        NeuraFonts.install(this)
    }
}
