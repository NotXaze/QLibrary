package com.example.qlibrary.widget

import android.content.Context

enum class ShelfWoodFinish(
    val label: String,
    val previewHex: String
) {
    MATERIAL_YOU("Dynamique", "#8B4A2B"),
    OAK("Chêne", "#B88B5E"),
    WALNUT("Noyer", "#5E3F2C"),
    BIRCH("Bouleau", "#DEC39E"),
    SLATE("Ardoise", "#4A525D");

    companion object {
        fun fromName(name: String?): ShelfWoodFinish {
            if (name.isNullOrBlank()) return OAK
            return entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } ?: OAK
        }
    }
}

enum class ShelfWidgetBackdrop(val label: String) {
    BOOKCASE("Bibliothèque"),
    TRANSPARENT("Transparent");

    companion object {
        fun fromName(name: String?): ShelfWidgetBackdrop {
            if (name.isNullOrBlank()) return BOOKCASE
            return entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } ?: BOOKCASE
        }
    }
}

data class ShelfWidgetConfig(
    val shelfId: Long = ShelfWidgetPreferences.NO_SHELF,
    val woodFinish: ShelfWoodFinish = ShelfWoodFinish.OAK,
    val backdrop: ShelfWidgetBackdrop = ShelfWidgetBackdrop.BOOKCASE,
    val showHeader: Boolean = true
)

object ShelfWidgetPreferences {
    private const val PREFS_NAME = "qlibrary_widget_prefs"
    private const val KEY_PREFIX_SHELF = "widget_shelf_id_"
    private const val KEY_PREFIX_WOOD = "widget_wood_finish_"
    private const val KEY_PREFIX_BACKDROP = "widget_backdrop_"
    private const val KEY_PREFIX_HEADER = "widget_show_header_"

    const val NO_SHELF = -1L
    const val TO_READ_SHELF_ID = -2L
    const val TO_READ_SHELF_NAME = "Pile à lire"
    const val TO_READ_SHELF_COLOR_HEX = "#F57C00"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveShelfId(context: Context, appWidgetId: Int, shelfId: Long) {
        prefs(context).edit().putLong(KEY_PREFIX_SHELF + appWidgetId, shelfId).apply()
    }

    fun getShelfId(context: Context, appWidgetId: Int): Long {
        return prefs(context).getLong(KEY_PREFIX_SHELF + appWidgetId, NO_SHELF)
    }

    fun saveConfig(context: Context, appWidgetId: Int, config: ShelfWidgetConfig) {
        prefs(context).edit()
            .putLong(KEY_PREFIX_SHELF + appWidgetId, config.shelfId)
            .putString(KEY_PREFIX_WOOD + appWidgetId, config.woodFinish.name)
            .putString(KEY_PREFIX_BACKDROP + appWidgetId, config.backdrop.name)
            .putBoolean(KEY_PREFIX_HEADER + appWidgetId, config.showHeader)
            .apply()
    }

    fun getConfig(context: Context, appWidgetId: Int): ShelfWidgetConfig {
        val p = prefs(context)
        return ShelfWidgetConfig(
            shelfId = p.getLong(KEY_PREFIX_SHELF + appWidgetId, NO_SHELF),
            woodFinish = ShelfWoodFinish.fromName(p.getString(KEY_PREFIX_WOOD + appWidgetId, null)),
            backdrop = ShelfWidgetBackdrop.fromName(p.getString(KEY_PREFIX_BACKDROP + appWidgetId, null)),
            showHeader = p.getBoolean(KEY_PREFIX_HEADER + appWidgetId, true)
        )
    }

    fun remove(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove(KEY_PREFIX_SHELF + appWidgetId)
            .remove(KEY_PREFIX_WOOD + appWidgetId)
            .remove(KEY_PREFIX_BACKDROP + appWidgetId)
            .remove(KEY_PREFIX_HEADER + appWidgetId)
            .apply()
    }
}
