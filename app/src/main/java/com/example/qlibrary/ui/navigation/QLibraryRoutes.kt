package com.example.qlibrary.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface QLibraryRoute : NavKey {
    @Serializable
    data object Library : QLibraryRoute

    @Serializable
    data object Shelves : QLibraryRoute

    @Serializable
    data object Settings : QLibraryRoute

    @Serializable
    data class Search(val sessionId: Long = 0L) : QLibraryRoute

    @Serializable
    data class Scanner(val sessionId: Long = 0L) : QLibraryRoute

    @Serializable
    data class BookDetail(val bookId: Long) : QLibraryRoute

    @Serializable
    data class BookEdit(
        val bookId: Long? = null,
        val useDraft: Boolean = false,
        val sessionId: Long = 0L
    ) : QLibraryRoute
}
