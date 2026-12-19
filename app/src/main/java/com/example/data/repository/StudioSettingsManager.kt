package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences

class StudioSettingsManager private constructor(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isAutoCloseBootEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CLOSE_BOOT, false) // Default: false (do not auto-close by default per user request)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_CLOSE_BOOT, value).apply()
        }

    var isAutoSaveEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SAVE, true) // Default: true (safe auto-save)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_SAVE, value).apply()
        }

    var editorFontSize: Float
        get() = prefs.getFloat(KEY_FONT_SIZE, 12f)
        set(value) {
            prefs.edit().putFloat(KEY_FONT_SIZE, value).apply()
        }

    var hasCompletedInitialSetup: Boolean
        get() = prefs.getBoolean(KEY_HAS_COMPLETED_INITIAL_SETUP, false)
        set(value) {
            prefs.edit().putBoolean(KEY_HAS_COMPLETED_INITIAL_SETUP, value).apply()
        }

    fun saveAll(autoSave: Boolean, autoCloseBoot: Boolean, fontSize: Float) {
        prefs.edit()
            .putBoolean(KEY_AUTO_SAVE, autoSave)
            .putBoolean(KEY_AUTO_CLOSE_BOOT, autoCloseBoot)
            .putFloat(KEY_FONT_SIZE, fontSize)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "kotlindroid_preferences"
        private const val KEY_AUTO_CLOSE_BOOT = "pref_auto_close_boot_animation"
        private const val KEY_AUTO_SAVE = "pref_auto_save_enabled"
        private const val KEY_FONT_SIZE = "pref_editor_font_size"
        private const val KEY_HAS_COMPLETED_INITIAL_SETUP = "pref_has_completed_initial_setup"

        @Volatile
        private var INSTANCE: StudioSettingsManager? = null

        fun getInstance(context: Context): StudioSettingsManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: StudioSettingsManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
