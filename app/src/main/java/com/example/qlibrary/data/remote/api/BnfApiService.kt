package com.example.qlibrary.data.remote.api

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query

interface BnfApiService {
    @GET("SRU")
    suspend fun searchByIsbn(
        @Query("version") version: String = "1.2",
        @Query("operation") operation: String = "searchRetrieve",
        @Query("query") query: String,
        @Query("recordSchema") recordSchema: String = "dublincore",
        @Query("maximumRecords") maximumRecords: Int = 1
    ): ResponseBody
}
