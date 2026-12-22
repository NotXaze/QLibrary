package com.example.qlibrary.data.remote.api

import com.example.qlibrary.data.remote.model.OpenLibraryBookData
import com.example.qlibrary.data.remote.model.OpenLibrarySearchResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenLibraryApiService {
    @GET("search.json")
    suspend fun searchBooks(
        @Query("q") query: String,
        @Query("limit") limit: Int = 20
    ): OpenLibrarySearchResponse

    @GET("api/books")
    suspend fun getBookByBibkeys(
        @Query("bibkeys") bibkeys: String,
        @Query("format") format: String = "json",
        @Query("jscmd") jscmd: String = "data"
    ): Map<String, OpenLibraryBookData>
}
