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

object ReadStackWidgetUpdater {
    private const val TAG = "ReadStackWidgetUpdater"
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
                    ReadStackWidgetProvider.updateSingleWidget(appContext, manager, appWidgetId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update read stack widget $appWidgetId", e)
            }
        }
    }

    private suspend fun performUpdateAll(appContext: Context) {
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(ComponentName(appContext, ReadStackWidgetProvider::class.java))
        ids.forEach { widgetId ->
            try {
                withTimeoutOrNull(UPDATE_TIMEOUT_MS) {
                    ReadStackWidgetProvider.updateSingleWidget(appContext, manager, widgetId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update read stack widget $widgetId", e)
            }
        }
    }
}
