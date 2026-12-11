package com.monova.launcher.launcher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context

/** Real AppWidgetHost wrapper. Binding / configuration follow the Android flow (user consent when required). */
class WidgetHostController(private val ctx: Context) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(ctx)
    val host = AppWidgetHost(ctx, HOST_ID)

    fun providers(): List<AppWidgetProviderInfo> =
        manager.installedProviders.sortedBy { it.loadLabel(ctx.packageManager).lowercase() }

    fun allocate(): Int = host.allocateAppWidgetId()
    fun release(id: Int) = host.deleteAppWidgetId(id)
    fun tryBind(id: Int, p: AppWidgetProviderInfo): Boolean = manager.bindAppWidgetIdIfAllowed(id, p.provider)
    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)
    fun configure(activity: Activity, id: Int, requestCode: Int) = host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, null)
    fun createView(id: Int): AppWidgetHostView? = info(id)?.let { host.createView(ctx, id, it).also { v -> v.setAppWidget(id, it) } }
    fun start() = runCatching { host.startListening() }
    fun stop() = runCatching { host.stopListening() }

    companion object { const val HOST_ID = 1024 }
}
