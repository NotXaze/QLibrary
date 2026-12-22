package com.example.qlibrary.widget

import android.content.Context

enum class ReadStackPeriod {
    MONTH,
    YEAR,
    TO_READ
}

enum class ReadStackBackdrop(val label: String) {
    CARD("Carte"),
    TRANSPARENT("Transparent");

    companion object {
        fun fromName(name: String?): ReadStackBackdrop {
            if (name.isNullOrBlank()) return CARD
            return entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } ?: CARD
        }
    }
}

data class ReadStackWidgetConfig(
    val period: ReadStackPeriod = ReadStackPeriod.YEAR,
    val backdrop: ReadStackBackdrop = ReadStackBackdrop.CARD
)

object ReadStackWidgetPreferences {
    private const val PREFS_NAME = "read_stack_widget_prefs"
    private const val KEY_PREFIX = "widget_period_"
    private const val KEY_BACKDROP_PREFIX = "widget_backdrop_"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePeriod(context: Context, appWidgetId: Int, period: ReadStackPeriod) {
        prefs(context)
            .edit()
            .putString("$KEY_PREFIX$appWidgetId", period.name)
            .apply()
    }

    fun getPeriod(context: Context, appWidgetId: Int): ReadStackPeriod {
        val raw = prefs(context)
            .getString("$KEY_PREFIX$appWidgetId", null)
        return raw?.let { runCatching { ReadStackPeriod.valueOf(it) }.getOrNull() } ?: ReadStackPeriod.YEAR
    }

    fun saveConfig(context: Context, appWidgetId: Int, config: ReadStackWidgetConfig) {
        prefs(context)
            .edit()
            .putString("$KEY_PREFIX$appWidgetId", config.period.name)
            .putString("$KEY_BACKDROP_PREFIX$appWidgetId", config.backdrop.name)
            .apply()
    }

    fun getConfig(context: Context, appWidgetId: Int): ReadStackWidgetConfig {
        val p = prefs(context)
        val period = p.getString("$KEY_PREFIX$appWidgetId", null)
            ?.let { runCatching { ReadStackPeriod.valueOf(it) }.getOrNull() }
            ?: ReadStackPeriod.YEAR
        val backdrop = ReadStackBackdrop.fromName(p.getString("$KEY_BACKDROP_PREFIX$appWidgetId", null))
        return ReadStackWidgetConfig(
            period = period,
            backdrop = backdrop
        )
    }

    fun remove(context: Context, appWidgetId: Int) {
        prefs(context)
            .edit()
            .remove("$KEY_PREFIX$appWidgetId")
            .remove("$KEY_BACKDROP_PREFIX$appWidgetId")
            .apply()
    }
}
