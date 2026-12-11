package com.monova.launcher.launcher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.monova.launcher.core.MonovaTheme
import com.monova.launcher.core.MonovaViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.monova.launcher.feature.MainActivity

class LauncherActivity : ComponentActivity() {
    private val vm: MonovaViewModel by viewModels()
    private lateinit var host: WidgetHostController
    private var pending: AppWidgetProviderInfo? = null
    private var pendingId = -1

    private val bindLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) afterBind() else cancelPending()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        host = WidgetHostController(this)
        setContent {
            val theme by vm.activeTheme.collectAsState()
            MonovaTheme(theme?.palette ?: com.monova.launcher.core.DefaultPalette, theme?.font ?: "sans") {
                LauncherScreen(vm, host, ::startWidgetFlow) { startActivity(Intent(this, MainActivity::class.java)) }
            }
        }
    }
    override fun onStart() { super.onStart(); host.start() }
    override fun onStop() { host.stop(); super.onStop() }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (intent.action == Intent.ACTION_MAIN) vm.editMode.value = false }

    private fun startWidgetFlow(p: AppWidgetProviderInfo) {
        pending = p; pendingId = host.allocate()
        if (host.tryBind(pendingId, p)) afterBind()
        else bindLauncher.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, p.provider)
        })
    }
    private fun afterBind() {
        val p = pending ?: return
        if (p.configure != null) runCatching { host.configure(this, pendingId, REQ_CONFIGURE) }.onFailure { finishWidget() }
        else finishWidget()
    }
    private fun finishWidget() {
        val p = pending ?: return
        val d = resources.displayMetrics.density
        val cell = 76 // dp, approximate cell edge used to derive spans
        vm.addExternalWidget(pendingId, Math.ceil(p.minWidth / (cell * 1.0)).toInt(), Math.ceil(p.minHeight / (cell * 1.0)).toInt())
        pending = null; pendingId = -1
    }
    private fun cancelPending() { if (pendingId != -1) host.release(pendingId); pending = null; pendingId = -1 }

    @Deprecated("Required by AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CONFIGURE) { if (resultCode == Activity.RESULT_OK) finishWidget() else cancelPending() }
    }
    companion object { const val REQ_CONFIGURE = 4711 }
}
