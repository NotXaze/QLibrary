package com.example.qlibrary.data.remote.api

import com.example.qlibrary.data.remote.model.GoogleBooksResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface GoogleBooksApiService {
    @GET("volumes")
    suspend fun searchVolumes(
        @Query("q") query: String,
        @Query("maxResults") maxResults: Int = 20
    ): GoogleBooksResponse

    @GET("volumes")
    suspend fun getVolumeByIsbn(
        @Query("q") query: String
    ): GoogleBooksResponse
}
