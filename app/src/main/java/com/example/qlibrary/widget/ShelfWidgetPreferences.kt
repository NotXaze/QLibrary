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
    val showHeader: Boolean = true,
    val advancedMode: Boolean = false,
    val bookends: List<WidgetBookendPlacement> = emptyList(),
    val customBookOrder: List<Long> = emptyList(),
    val frontFacingBookIds: Set<Long> = emptySet()
) {
    /** Bookends effectively applied at render time (empty outside advanced mode). */
    val effectiveBookends: List<WidgetBookendPlacement>
        get() = if (advancedMode) bookends else emptyList()

    /** Custom virtual-shelf book order effectively applied at render time (empty outside advanced mode). */
    val effectiveCustomBookOrder: List<Long>
        get() = if (advancedMode) customBookOrder else emptyList()

    /** Books displayed front-facing (cover) instead of by spine (empty outside advanced mode). */
    val effectiveFrontFacingBookIds: Set<Long>
        get() = if (advancedMode) frontFacingBookIds else emptySet()
}

object ShelfWidgetPreferences {
    private const val PREFS_NAME = "qlibrary_widget_prefs"
    private const val KEY_PREFIX_SHELF = "widget_shelf_id_"
    private const val KEY_PREFIX_WOOD = "widget_wood_finish_"
    private const val KEY_PREFIX_BACKDROP = "widget_backdrop_"
    private const val KEY_PREFIX_HEADER = "widget_show_header_"
    private const val KEY_PREFIX_ADVANCED = "widget_advanced_mode_"
    private const val KEY_PREFIX_BOOKENDS = "widget_bookends_"
    private const val KEY_PREFIX_BOOK_ORDER = "widget_book_order_"
    private const val KEY_PREFIX_FRONT_FACING = "widget_front_facing_"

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
            .putBoolean(KEY_PREFIX_ADVANCED + appWidgetId, config.advancedMode)
            .putString(
                KEY_PREFIX_BOOKENDS + appWidgetId,
                WidgetBookendCodec.encodePlacements(config.bookends)
            )
            .putString(
                KEY_PREFIX_BOOK_ORDER + appWidgetId,
                WidgetBookendCodec.encodeBookOrder(config.customBookOrder)
            )
            .putString(
                KEY_PREFIX_FRONT_FACING + appWidgetId,
                WidgetBookendCodec.encodeBookOrder(config.frontFacingBookIds.toList())
            )
            .apply()
    }

    fun getConfig(context: Context, appWidgetId: Int): ShelfWidgetConfig {
        val p = prefs(context)
        val bookends = WidgetBookendCodec.decodePlacements(p.getString(KEY_PREFIX_BOOKENDS + appWidgetId, null))
        val customBookOrder = WidgetBookendCodec.decodeBookOrder(p.getString(KEY_PREFIX_BOOK_ORDER + appWidgetId, null))
        val frontFacingBookIds = WidgetBookendCodec.decodeBookOrder(
            p.getString(KEY_PREFIX_FRONT_FACING + appWidgetId, null)
        ).toSet()
        val advancedKey = KEY_PREFIX_ADVANCED + appWidgetId
        val advancedMode = if (p.contains(advancedKey)) {
            p.getBoolean(advancedKey, false)
        } else {
            bookends.isNotEmpty() || customBookOrder.isNotEmpty() || frontFacingBookIds.isNotEmpty()
        }
        return ShelfWidgetConfig(
            shelfId = p.getLong(KEY_PREFIX_SHELF + appWidgetId, NO_SHELF),
            woodFinish = ShelfWoodFinish.fromName(p.getString(KEY_PREFIX_WOOD + appWidgetId, null)),
            backdrop = ShelfWidgetBackdrop.fromName(p.getString(KEY_PREFIX_BACKDROP + appWidgetId, null)),
            showHeader = p.getBoolean(KEY_PREFIX_HEADER + appWidgetId, true),
            advancedMode = advancedMode,
            bookends = bookends,
            customBookOrder = customBookOrder,
            frontFacingBookIds = frontFacingBookIds
        )
    }

    fun remove(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove(KEY_PREFIX_SHELF + appWidgetId)
            .remove(KEY_PREFIX_WOOD + appWidgetId)
            .remove(KEY_PREFIX_BACKDROP + appWidgetId)
            .remove(KEY_PREFIX_HEADER + appWidgetId)
            .remove(KEY_PREFIX_ADVANCED + appWidgetId)
            .remove(KEY_PREFIX_BOOKENDS + appWidgetId)
            .remove(KEY_PREFIX_BOOK_ORDER + appWidgetId)
            .remove(KEY_PREFIX_FRONT_FACING + appWidgetId)
            .apply()
    }
}
