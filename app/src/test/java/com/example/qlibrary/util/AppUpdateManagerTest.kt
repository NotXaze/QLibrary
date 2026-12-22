package com.example.qlibrary.util

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.qlibrary.data.preferences.UserPreferencesRepository
import com.example.qlibrary.data.remote.api.GitHubApiService
import com.example.qlibrary.data.remote.model.GitHubReleaseAsset
import com.example.qlibrary.data.remote.model.GitHubReleaseResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AppUpdateManagerTest {

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val flow = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = flow
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(flow.value)
            flow.value = updated
            return updated
        }
    }

    private class FakeGitHubApiService(
        private val handler: suspend (String, String) -> GitHubReleaseResponse
    ) : GitHubApiService {
        var callCount: Int = 0
            private set

        override suspend fun getLatestRelease(owner: String, repo: String): GitHubReleaseResponse {
            callCount++
            return handler(owner, repo)
        }
    }

    @Test
    fun `detects available update and extracts apk asset`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        val api = FakeGitHubApiService { owner, repo ->
            assertEquals("NotXaze", owner)
            assertEquals("QLibrary", repo)
            GitHubReleaseResponse(
                tagName = "v1.2.0",
                body = "- Nouveautés\n- Correctifs",
                htmlUrl = "https://github.com/NotXaze/QLibrary/releases/tag/v1.2.0",
                assets = listOf(
                    GitHubReleaseAsset(
                        name = "checksums.txt",
                        browserDownloadUrl = "https://example.com/checksums.txt",
                        size = 128
                    ),
                    GitHubReleaseAsset(
                        name = "QLibrary-v1.2.0.apk",
                        browserDownloadUrl = "https://example.com/QLibrary-v1.2.0.apk",
                        size = 12_345_678
                    )
                )
            )
        }

        val manager = AppUpdateManager(
            context = null,
            gitHubApi = api,
            downloadClient = OkHttpClient(),
            preferencesRepository = prefs,
            githubRepo = "NotXaze/QLibrary",
            currentVersion = "1.0",
            clockMillis = { 10_000L },
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )

        manager.performUpdateCheck(manual = true)

        val state = manager.state.value
        assertTrue(state is AppUpdateState.Available)
        val available = state as AppUpdateState.Available
        assertEquals("1.2.0", available.release.versionName)
        assertEquals("QLibrary-v1.2.0.apk", available.release.apkFileName)
        assertEquals("https://example.com/QLibrary-v1.2.0.apk", available.release.apkDownloadUrl)
    }

    @Test
    fun `throttles silent checks to once per 24 hours`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        var now = 1_000_000L
        val api = FakeGitHubApiService { _, _ ->
            GitHubReleaseResponse(tagName = "v1.0.0", assets = emptyList())
        }

        val manager = AppUpdateManager(
            context = null,
            gitHubApi = api,
            downloadClient = OkHttpClient(),
            preferencesRepository = prefs,
            githubRepo = "NotXaze/QLibrary",
            currentVersion = "1.0",
            clockMillis = { now },
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )

        manager.performUpdateCheck(manual = false)
        assertEquals(1, api.callCount)

        // 1 hour later -> still throttled for silent check
        now += 60L * 60L * 1000L
        manager.performUpdateCheck(manual = false)
        assertEquals(1, api.callCount)

        // Manual check ignores throttle
        manager.performUpdateCheck(manual = true)
        assertEquals(2, api.callCount)

        // 25 hours later -> silent check runs again
        now += 25L * 60L * 60L * 1000L
        manager.performUpdateCheck(manual = false)
        assertEquals(3, api.callCount)
    }

    @Test
    fun `handles network error silently on auto check and reports message on manual check`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        val api = FakeGitHubApiService { _, _ ->
            throw IOException("Network down")
        }

        val manager = AppUpdateManager(
            context = null,
            gitHubApi = api,
            downloadClient = OkHttpClient(),
            preferencesRepository = prefs,
            githubRepo = "NotXaze/QLibrary",
            currentVersion = "1.0",
            clockMillis = { 10_000L },
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )

        manager.performUpdateCheck(manual = false)
        assertEquals(AppUpdateState.Idle, manager.state.value)

        manager.performUpdateCheck(manual = true)
        val state = manager.state.value
        assertTrue(state is AppUpdateState.Error)
        assertTrue((state as AppUpdateState.Error).isManual)
    }
}
