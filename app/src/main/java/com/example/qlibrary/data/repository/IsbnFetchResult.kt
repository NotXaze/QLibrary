package com.example.qlibrary.data.repository

import com.example.qlibrary.data.local.entity.Book

sealed class IsbnFetchResult {
    data class Success(val book: Book, val source: String = "Remote") : IsbnFetchResult()
    data class AlreadyExists(val existingBook: Book) : IsbnFetchResult()
    data class NotFound(val message: String = "Book not found for ISBN") : IsbnFetchResult()
    data class Error(val message: String, val throwable: Throwable? = null) : IsbnFetchResult()
}
