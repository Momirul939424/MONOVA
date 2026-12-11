package com.monova.launcher.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.monova.engine.Palette
import com.monova.engine.ThemeApplier
import com.monova.launcher.R
import com.monova.launcher.core.DefaultPalette
import com.monova.launcher.core.Settings
import com.monova.launcher.core.SettingsRepo
import com.monova.launcher.data.MonovaDb
import com.monova.launcher.feature.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

fun hex(h: String): Int = ThemeApplier.parseColor(h).toInt()

object WidgetData {
    suspend fun load(ctx: Context): Pair<Palette, Settings> {
        val st = SettingsRepo(ctx).flow.first()
        val pal = MonovaDb.get(ctx).themes().get(st.activeTheme)?.parse()?.palette ?: DefaultPalette
        return pal to st
    }
    fun battery(ctx: Context): Int =
        (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    fun weatherLine(st: Settings): String {
        val (t, c) = st.weatherText.split("|").let { it[0] to it.getOrElse(1) { "" } }
        return if (c.isBlank()) t else "$c · $t"
    }
    val providers = listOf(EditorialWidget::class.java, MinimalWidget::class.java, StatusWidget::class.java, MusicWidget::class.java)

    /** Re-render every placed MONOVA widget (called after a theme is applied). */
    fun refreshAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        providers.forEach { cls ->
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isNotEmpty()) ctx.sendBroadcast(Intent(ctx, cls).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
    fun openStudio(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
}

abstract class ThemedWidget(private val layout: Int) : AppWidgetProvider() {
    abstract fun bind(ctx: Context, v: RemoteViews, p: Palette, st: Settings)

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val (pal, st) = WidgetData.load(ctx)
                ids.forEach { id ->
                    val v = RemoteViews(ctx.packageName, layout)
                    bind(ctx, v, pal, st); mgr.updateAppWidget(id, v)
                }
            } finally { pending.finish() }
        }
    }
}

class EditorialWidget : ThemedWidget(R.layout.widget_editorial) {
    override fun bind(ctx: Context, v: RemoteViews, p: Palette, st: Settings) {
        v.setTextColor(R.id.w_day, hex(p.text)); v.setTextColor(R.id.w_date, hex(p.accent))
        v.setTextColor(R.id.w_time, hex(p.text)); v.setTextColor(R.id.w_info, ColorUtils.setAlphaComponent(hex(p.text), 190))
        v.setInt(R.id.w_rule, "setBackgroundColor", hex(p.primary))
        v.setTextViewText(R.id.w_info, "${WidgetData.weatherLine(st)}  ·  battery ${WidgetData.battery(ctx)}%")
        v.setOnClickPendingIntent(R.id.w_root, WidgetData.openStudio(ctx))
    }
}
class MinimalWidget : ThemedWidget(R.layout.widget_minimal) {
    override fun bind(ctx: Context, v: RemoteViews, p: Palette, st: Settings) {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        v.setTextViewText(R.id.w_greet, when { h < 5 -> "good night"; h < 12 -> "good morning"; h < 18 -> "good afternoon"; else -> "good evening" })
        listOf(R.id.w_greet, R.id.w_date, R.id.w_time, R.id.w_info).forEach { v.setTextColor(it, hex(p.text)) }
        v.setInt(R.id.w_rule, "setBackgroundColor", hex(p.accent))
        v.setTextViewText(R.id.w_info, st.weatherText.substringBefore("|"))
        v.setOnClickPendingIntent(R.id.w_root, WidgetData.openStudio(ctx))
    }
}
class StatusWidget : ThemedWidget(R.layout.widget_status) {
    override fun bind(ctx: Context, v: RemoteViews, p: Palette, st: Settings) {
        val pct = WidgetData.battery(ctx)
        listOf(R.id.w_weather, R.id.w_label, R.id.w_pct).forEach { v.setTextColor(it, hex(p.text)) }
        v.setTextViewText(R.id.w_weather, WidgetData.weatherLine(st)); v.setTextViewText(R.id.w_pct, "$pct%")
        v.setProgressBar(R.id.w_bar, 100, pct, false)
        if (Build.VERSION.SDK_INT >= 31) v.setColorStateList(R.id.w_bar, "setProgressTintList", ColorStateList.valueOf(hex(p.primary)))
        v.setOnClickPendingIntent(R.id.w_root, WidgetData.openStudio(ctx))
    }
}
class MusicWidget : ThemedWidget(R.layout.widget_music) {
    override fun bind(ctx: Context, v: RemoteViews, p: Palette, st: Settings) {
        listOf(R.id.w_prev to KeyEvent.KEYCODE_MEDIA_PREVIOUS, R.id.w_play to KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, R.id.w_next to KeyEvent.KEYCODE_MEDIA_NEXT).forEach { (id, key) ->
            v.setTextColor(id, hex(p.text))
            v.setOnClickPendingIntent(id, PendingIntent.getBroadcast(ctx, key, Intent(ctx, MediaKeyReceiver::class.java).putExtra("key", key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
    }
}

/** Sends a standard media key to the active player. No notification-listener permission needed. */
class MediaKeyReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val key = i.getIntExtra("key", 0).takeIf { it != 0 } ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)); am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }
}
