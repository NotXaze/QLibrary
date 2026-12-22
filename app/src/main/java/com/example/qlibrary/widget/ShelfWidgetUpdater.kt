package com.example.qlibrary.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var updateJob: Job? = null

    fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        synchronized(this) {
            updateJob?.cancel()
            updateJob = scope.launch {
                delay(DEBOUNCE_MS)
                performUpdateAll(appContext)
            }
        }
    }

    fun updateWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        scope.launch {
            val manager = AppWidgetManager.getInstance(appContext)
            try {
                withTimeoutOrNull(UPDATE_TIMEOUT_MS) {
                    ShelfWidgetProvider.updateSingleWidget(appContext, manager, appWidgetId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update shelf widget $appWidgetId", e)
            }
        }
    }

    private suspend fun performUpdateAll(appContext: Context) {
        val manager = AppWidgetManager.getInstance(appContext)
        val shelfIds = manager.getAppWidgetIds(ComponentName(appContext, ShelfWidgetProvider::class.java))
        shelfIds.forEach { widgetId ->
            try {
                withTimeoutOrNull(UPDATE_TIMEOUT_MS) {
                    ShelfWidgetProvider.updateSingleWidget(appContext, manager, widgetId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update shelf widget $widgetId", e)
            }
        }
    }
}
