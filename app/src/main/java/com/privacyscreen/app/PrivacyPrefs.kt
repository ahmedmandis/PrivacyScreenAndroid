package com.privacyscreen.app

import android.content.Context
import android.content.SharedPreferences

enum class PrivacyMode(val labelAr: String) {
    DIM_FILTER("تعتيم + فلتر خصوصية"),
    SPOTLIGHT("الكشاف / نافذة القراءة"),
    PANIC_BLACK("تعتيم فوري كامل")
}

object PrivacyPrefs {
    private const val PREFS_NAME = "privacy_screen_prefs"
    private const val KEY_MODE = "mode"
    private const val KEY_OPACITY = "opacity"
    private const val KEY_MESH = "mesh_enabled"
    private const val KEY_SPOTLIGHT_Y = "spotlight_y_percent"
    private const val KEY_SPOTLIGHT_HEIGHT = "spotlight_height_percent"
    private const val KEY_FLOATING_BTN = "floating_button"
    private const val KEY_HIDDEN = "overlay_hidden"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getMode(context: Context): PrivacyMode {
        val raw = prefs(context).getString(KEY_MODE, PrivacyMode.DIM_FILTER.name)
        return runCatching { PrivacyMode.valueOf(raw ?: "") }.getOrDefault(PrivacyMode.DIM_FILTER)
    }

    fun setMode(context: Context, mode: PrivacyMode) {
        prefs(context).edit().putString(KEY_MODE, mode.name).apply()
    }

    fun getOpacity(context: Context): Int =
        prefs(context).getInt(KEY_OPACITY, 55).coerceIn(10, 95)

    fun setOpacity(context: Context, opacity: Int) {
        prefs(context).edit().putInt(KEY_OPACITY, opacity.coerceIn(10, 95)).apply()
    }

    fun isMeshEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MESH, true)

    fun setMeshEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MESH, enabled).apply()
    }

    fun getSpotlightY(context: Context): Int =
        prefs(context).getInt(KEY_SPOTLIGHT_Y, 50).coerceIn(10, 90)

    fun setSpotlightY(context: Context, percent: Int) {
        prefs(context).edit().putInt(KEY_SPOTLIGHT_Y, percent.coerceIn(10, 90)).apply()
    }

    fun getSpotlightHeight(context: Context): Int =
        prefs(context).getInt(KEY_SPOTLIGHT_HEIGHT, 24).coerceIn(10, 60)

    fun setSpotlightHeight(context: Context, percent: Int) {
        prefs(context).edit().putInt(KEY_SPOTLIGHT_HEIGHT, percent.coerceIn(10, 60)).apply()
    }

    fun isFloatingButtonEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FLOATING_BTN, true)

    fun setFloatingButtonEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FLOATING_BTN, enabled).apply()
    }

    fun isOverlayHidden(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HIDDEN, false)

    fun setOverlayHidden(context: Context, hidden: Boolean) {
        prefs(context).edit().putBoolean(KEY_HIDDEN, hidden).apply()
    }
}
