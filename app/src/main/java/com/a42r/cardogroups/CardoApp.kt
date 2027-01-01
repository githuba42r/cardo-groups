package com.a42r.cardogroups

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class CardoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        applyTheme(CardoDevices.themeMode(this))
    }

    companion object {
        /** 0 follows the system, 1 light, 2 dark. */
        fun applyTheme(mode: Int) = AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                1 -> AppCompatDelegate.MODE_NIGHT_NO
                2 -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            },
        )
    }
}
