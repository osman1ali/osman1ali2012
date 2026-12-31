package com.osman.privacyshade

import android.content.Context

object ShadePrefs {
    private const val PREFS_NAME = "privacy_shade_prefs"
    private const val KEY_ENABLED = "is_enabled"
    private const val KEY_WIDTH_PERCENT = "side_width_percent"
    private const val KEY_OPACITY_PERCENT = "opacity_percent"
    private const val KEY_SOFT_EDGE = "soft_edge"

    const val DEFAULT_WIDTH_PERCENT = 22
    const val MIN_WIDTH_PERCENT = 10
    const val MAX_WIDTH_PERCENT = 100

    const val DEFAULT_OPACITY_PERCENT = 72
    const val MIN_OPACITY_PERCENT = 20
    const val MAX_OPACITY_PERCENT = 90

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun getSideWidthPercent(context: Context): Int =
        prefs(context).getInt(KEY_WIDTH_PERCENT, DEFAULT_WIDTH_PERCENT)
            .coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT)

    fun setSideWidthPercent(context: Context, percent: Int) {
        prefs(context).edit()
            .putInt(KEY_WIDTH_PERCENT, percent.coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT))
            .apply()
    }

    fun getOpacityPercent(context: Context): Int =
        prefs(context).getInt(KEY_OPACITY_PERCENT, DEFAULT_OPACITY_PERCENT)
            .coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT)

    fun setOpacityPercent(context: Context, percent: Int) {
        prefs(context).edit()
            .putInt(KEY_OPACITY_PERCENT, percent.coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT))
            .apply()
    }

    fun isSoftEdge(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SOFT_EDGE, true)

    fun setSoftEdge(context: Context, soft: Boolean) {
        prefs(context).edit().putBoolean(KEY_SOFT_EDGE, soft).apply()
    }
}
