package com.monova.launcher.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

data class AppEntry(val pkg: String, val cls: String, val label: String)

/** Enumerates and launches apps through LauncherApps (the supported launcher API; no QUERY_ALL_APPS needed). */
class AppRepository(private val ctx: Context) {
    private val la = ctx.getSystemService(LauncherApps::class.java)
    private val user: UserHandle = Process.myUserHandle()
    val apps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val cache = HashMap<String, ImageBitmap>()

    suspend fun refresh(): List<AppEntry> = withContext(Dispatchers.IO) {
        val list = la.getActivityList(null, user)
            .filter { it.componentName.packageName != ctx.packageName }
            .map { AppEntry(it.componentName.packageName, it.componentName.className, it.label.toString()) }
            .sortedBy { it.label.lowercase() }
        cache.clear(); apps.value = list; list
    }

    /** [mapping] is a drawable resource name from the theme/user icon mapping, if any. */
    fun icon(e: AppEntry, mapping: String?): ImageBitmap? = cache.getOrPut("${e.pkg}/${e.cls}/$mapping") {
        val mapped = mapping?.let { ctx.resources.getIdentifier(it, "drawable", ctx.packageName) }
            ?.takeIf { it != 0 }?.let { ContextCompat.getDrawable(ctx, it) }
        val d = mapped ?: la.getActivityList(e.pkg, user).firstOrNull { it.componentName.className == e.cls }?.getIcon(0)
        d?.toBitmap(128, 128)?.asImageBitmap() ?: return null
    }

    fun launch(pkg: String, cls: String, bounds: Rect? = null) =
        runCatching { la.startMainActivity(ComponentName(pkg, cls), user, bounds, null) }

    fun registerCallback(onChanged: () -> Unit, onRemoved: (String) -> Unit) {
        la.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String, u: UserHandle) { onRemoved(p); onChanged() }
            override fun onPackageAdded(p: String, u: UserHandle) = onChanged()
            override fun onPackageChanged(p: String, u: UserHandle) = onChanged()
            override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = onChanged()
            override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = onChanged()
        })
    }
}
