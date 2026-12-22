package com.example.qlibrary.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object ShelfWidgetUpdater {
    private const val TAG = "ShelfWidgetUpdater"
    private const val DEBOUNCE_MS = 250L
    private const val UPDATE_TIMEOUT_MS = 10_000L

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Unhandled ShelfWidgetUpdater exception", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    private var allWidgetsJob: Job? = null
    private var isPerformingAll = false
    private var rerunAllRequested = false
    private val pendingSingleWidgetIds = HashSet<Int>()

    fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        synchronized(this) {
            if (isPerformingAll) {
                // Let the active batch finish cleanly, then run one trailing pass
                // so later widgets are never starved by rapid Room emissions.
                rerunAllRequested = true
                return
            }
            allWidgetsJob?.cancel()
            allWidgetsJob = scope.launch {
                runAllWidgetsLoop(appContext)
            }
        }
    }

    fun updateWidget(context: Context, appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val appContext = context.applicationContext
        val shouldLaunch = synchronized(this) {
            pendingSingleWidgetIds.add(appWidgetId)
        }
        if (!shouldLaunch) return

        scope.launch {
            try {
                val manager = try {
                    AppWidgetManager.getInstance(appContext)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to obtain AppWidgetManager for widget $appWidgetId", e)
                    return@launch
                }
                // Consume the pending mark right before starting so a concurrent request
                // made mid-render triggers one clean follow-up with the freshest state.
                synchronized(this@ShelfWidgetUpdater) {
                    pendingSingleWidgetIds.remove(appWidgetId)
                }
                runSingleWidgetWithTimeout(appContext, manager, appWidgetId)
            } finally {
                val rerunNeeded = synchronized(this@ShelfWidgetUpdater) {
                    pendingSingleWidgetIds.contains(appWidgetId)
                }
                if (rerunNeeded) {
                    updateWidget(appContext, appWidgetId)
                }
            }
        }
    }

    private suspend fun runAllWidgetsLoop(appContext: Context) {
        while (true) {
            delay(DEBOUNCE_MS)
            synchronized(this) {
                isPerformingAll = true
                rerunAllRequested = false
            }
            try {
                performUpdateAll(appContext)
            } finally {
                val shouldRerun = synchronized(this) {
                    isPerformingAll = false
                    val again = rerunAllRequested
                    rerunAllRequested = false
                    again
                }
                if (!shouldRerun) break
            }
        }
    }

    private suspend fun performUpdateAll(appContext: Context) {
        val manager = try {
            AppWidgetManager.getInstance(appContext)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to obtain AppWidgetManager", e)
            return
        }
        val shelfIds = try {
            manager.getAppWidgetIds(ComponentName(appContext, ShelfWidgetProvider::class.java))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query shelf widget IDs", e)
            return
        }
        shelfIds.forEach { widgetId ->
            runSingleWidgetWithTimeout(appContext, manager, widgetId)
        }
    }

    private suspend fun runSingleWidgetWithTimeout(
        appContext: Context,
        manager: AppWidgetManager,
        appWidgetId: Int
    ) {
        try {
            val completed = withTimeoutOrNull(UPDATE_TIMEOUT_MS) {
                ShelfWidgetProvider.updateSingleWidget(appContext, manager, appWidgetId)
                true
            }
            if (completed == null) {
                Log.w(TAG, "Timed out updating shelf widget $appWidgetId after ${UPDATE_TIMEOUT_MS}ms")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update shelf widget $appWidgetId", e)
        }
    }
}
