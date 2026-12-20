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

    var hasAcceptedPrivacyPolicy: Boolean
        get() = prefs.getBoolean(KEY_PRIVACY_POLICY_ACCEPTED, false) &&
            prefs.getInt(KEY_PRIVACY_POLICY_VERSION, 0) >= CURRENT_PRIVACY_POLICY_VERSION
        set(value) {
            if (value) {
                prefs.edit()
                    .putBoolean(KEY_PRIVACY_POLICY_ACCEPTED, true)
                    .putInt(KEY_PRIVACY_POLICY_VERSION, CURRENT_PRIVACY_POLICY_VERSION)
                    .putLong(KEY_PRIVACY_POLICY_ACCEPTED_AT, System.currentTimeMillis())
                    .apply()
            } else {
                prefs.edit()
                    .putBoolean(KEY_PRIVACY_POLICY_ACCEPTED, false)
                    .remove(KEY_PRIVACY_POLICY_VERSION)
                    .remove(KEY_PRIVACY_POLICY_ACCEPTED_AT)
                    .apply()
            }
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
        private const val KEY_PRIVACY_POLICY_ACCEPTED = "pref_privacy_policy_accepted"
        private const val KEY_PRIVACY_POLICY_VERSION = "pref_privacy_policy_version"
        private const val KEY_PRIVACY_POLICY_ACCEPTED_AT = "pref_privacy_policy_accepted_at"
        const val CURRENT_PRIVACY_POLICY_VERSION = 1

        @Volatile
        private var INSTANCE: StudioSettingsManager? = null

        fun getInstance(context: Context): StudioSettingsManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: StudioSettingsManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
