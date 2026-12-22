package com.example.qlibrary.data.remote

import com.example.qlibrary.BuildConfig
import com.example.qlibrary.data.remote.api.BnfApiService
import com.example.qlibrary.data.remote.api.GitHubApiService
import com.example.qlibrary.data.remote.api.GoogleBooksApiService
import com.example.qlibrary.data.remote.api.OpenLibraryApiService
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkClient {
    private const val GOOGLE_BOOKS_BASE_URL = "https://www.googleapis.com/books/v1/"
    private const val OPEN_LIBRARY_BASE_URL = "https://openlibrary.org/"
    private const val BNF_BASE_URL = "https://catalogue.bnf.fr/api/"
    private const val GITHUB_API_BASE_URL = "https://api.github.com/"

    private val userAgent: String = "QLibrary/${BuildConfig.VERSION_NAME} (Android)"
    internal const val CONNECT_TIMEOUT_SECONDS = 10L
    internal const val READ_TIMEOUT_SECONDS = 10L
    internal const val WRITE_TIMEOUT_SECONDS = 10L
    internal const val CALL_TIMEOUT_SECONDS = 15L
    internal const val DOWNLOAD_READ_TIMEOUT_SECONDS = 60L

    private val userAgentInterceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header("User-Agent", userAgent)
            .build()
        chain.proceed(request)
    }

    // Disabled by default so production builds never leak query URLs/headers to Logcat.
    internal val loggingInterceptor: HttpLoggingInterceptor = HttpLoggingInterceptor().apply {
        redactHeader("Authorization")
        redactHeader("Cookie")
        level = HttpLoggingInterceptor.Level.NONE
    }

    internal val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(userAgentInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val googleBooksApi: GoogleBooksApiService by lazy {
        Retrofit.Builder()
            .baseUrl(GOOGLE_BOOKS_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GoogleBooksApiService::class.java)
    }

    val openLibraryApi: OpenLibraryApiService by lazy {
        Retrofit.Builder()
            .baseUrl(OPEN_LIBRARY_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenLibraryApiService::class.java)
    }

    internal val downloadOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .readTimeout(DOWNLOAD_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val bnfApi: BnfApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BNF_BASE_URL)
            .client(okHttpClient)
            .build()
            .create(BnfApiService::class.java)
    }

    val gitHubApi: GitHubApiService by lazy {
        Retrofit.Builder()
            .baseUrl(GITHUB_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubApiService::class.java)
    }
}
