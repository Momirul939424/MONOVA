package com.monova.launcher.launcher

import android.annotation.SuppressLint
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import coil.compose.AsyncImage
import com.monova.engine.LauncherConfig
import com.monova.engine.Wallpaper
import com.monova.launcher.core.MonovaViewModel
import com.monova.launcher.data.Container
import com.monova.launcher.data.HomeItem
import com.monova.launcher.data.Kind
import com.monova.launcher.engine.color
import com.monova.launcher.engine.shapeFor
import kotlin.math.roundToInt

@Composable
fun LauncherScreen(vm: MonovaViewModel, host: WidgetHostController, onPickWidget: (AppWidgetProviderInfo) -> Unit, onOpenStudio: () -> Unit) {
    val cfg by vm.config.collectAsState()
    val theme by vm.activeTheme.collectAsState()
    val items by vm.items.collectAsState()
    val apps by vm.apps.collectAsState()
    val settings by vm.settings.collectAsState()
    val edit by vm.editMode.collectAsState()
    val ctx = LocalContext.current
    var drawer by remember { mutableStateOf(false) }
    var openFolder by remember { mutableStateOf<Long?>(null) }
    var widgetPicker by remember { mutableStateOf(false) }
    var weatherDialog by remember { mutableStateOf(false) }

    val c = cfg ?: return Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    val pager = rememberPagerState { c.pages }

    BackHandler(enabled = drawer || edit || openFolder != null) {
        when { openFolder != null -> openFolder = null; drawer -> drawer = false; else -> vm.editMode.value = false }
    }

    Box(Modifier.fillMaxSize()) {
        WallpaperLayer(theme?.wallpaper, settings.wallpaperUri)
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 8.dp)
                .pointerInput(edit, settings.swipeDown, settings.doubleTap) {
                    var total = 0f
                    detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
                        if (!edit) {
                            if (total < -120f) drawer = true
                            else if (total > 160f && settings.swipeDown == "notifications") expandNotifications(ctx)
                        }
                    }) { _, dy -> total += dy }
                }
                .pointerInput(settings.doubleTap) {
                    detectTapGestures(onDoubleTap = { if (settings.doubleTap == "drawer") drawer = true }, onLongPress = { vm.editMode.value = true })
                }
        ) {
            if (edit) EditBar(onDone = { vm.editMode.value = false }, onWidgets = { widgetPicker = true }, onStudio = onOpenStudio)
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), userScrollEnabled = true) { page ->
                HomePage(vm, c, items.filter { it.container == Container.HOME && it.page == page }, page, edit, host, settings.weatherText,
                    onWeather = { weatherDialog = true }, onFolder = { openFolder = it })
            }
            Row(Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.Center) {
                repeat(c.pages) { i -> Box(Modifier.padding(3.dp).size(if (i == pager.currentPage) 8.dp else 5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onBackground.copy(alpha = if (i == pager.currentPage) 0.9f else 0.35f))) }
            }
            Dock(vm, c, items.filter { it.container == Container.DOCK }, edit)
            TextButton(onClick = { drawer = true }, Modifier.align(Alignment.CenterHorizontally)) { Text("⌃  Apps", fontSize = 12.sp) }
        }
        AnimatedVisibility(drawer, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(), modifier = Modifier.zIndex(2f)) {
            Drawer(vm, c, apps, onClose = { drawer = false })
        }
        openFolder?.let { id -> items.firstOrNull { it.id == id }?.let { f -> FolderDialog(vm, c, f, items.filter { it.parentId == id }) { openFolder = null } } }
    }
    if (widgetPicker) WidgetPicker(host, vm, onExternal = { widgetPicker = false; vm.editMode.value = false; onPickWidget(it) }, onBuiltin = { vm.addBuiltinWidget(it); widgetPicker = false }) { widgetPicker = false }
    if (weatherDialog) {
        var t by remember { mutableStateOf(settings.weatherText.substringBefore("|")) }; var w by remember { mutableStateOf(settings.weatherText.substringAfter("|", "")) }
        AlertDialog(onDismissRequest = { weatherDialog = false }, title = { Text("Weather (manual)") }, text = {
            Column { OutlinedTextField(t, { t = it.take(6) }, label = { Text("Temperature") }, singleLine = true)
                OutlinedTextField(w, { w = it.take(20) }, label = { Text("Condition") }, singleLine = true) } },
            confirmButton = { TextButton({ vm.setWeather("$t|$w"); weatherDialog = false }) { Text("Save") } })
    }
}

@SuppressLint("WrongConstant", "PrivateApi")
private fun expandNotifications(ctx: Context) {
    runCatching {
        val sb = ctx.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
    }
}

@Composable
private fun WallpaperLayer(w: Wallpaper?, userUri: String?) {
    Box(Modifier.fillMaxSize().background(
        if (w == null) Brush.linearGradient(listOf(Color.Black, Color(0xFF111111)))
        else if (w.colors.size == 1) Brush.linearGradient(listOf(color(w.colors[0]), color(w.colors[0])))
        else Brush.linearGradient(w.colors.map { color(it) }))) {
        if (userUri != null) AsyncImage(userUri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun EditBar(onDone: () -> Unit, onWidgets: () -> Unit, onStudio: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onWidgets) { Text("+ Widget") }
        TextButton(onStudio) { Text("Studio") }
        Button(onDone) { Text("Done") }
    }
}

@Composable
private fun HomePage(vm: MonovaViewModel, c: LauncherConfig, pageItems: List<HomeItem>, page: Int, edit: Boolean, host: WidgetHostController,
                     weather: String, onWeather: () -> Unit, onFolder: (Long) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cellW = maxWidth / c.columns; val cellH = maxHeight / c.rows
        val dens = LocalDensity.current
        pageItems.forEach { item ->
            key(item.id) {
                var drag by remember { mutableStateOf(Offset.Zero) }
                var dragging by remember { mutableStateOf(false) }
                val base = IntOffset(with(dens) { (cellW * item.col).roundToPx() }, with(dens) { (cellH * item.row).roundToPx() })
                Box(Modifier.offset { base + IntOffset(drag.x.roundToInt(), drag.y.roundToInt()) }
                    .size(cellW * item.spanX, cellH * item.spanY).zIndex(if (dragging) 5f else 0f)
                    .pointerInput(item.id, c.columns, c.rows) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { vm.editMode.value = true; dragging = true },
                            onDrag = { ch, d -> ch.consume(); drag += d },
                            onDragEnd = {
                                val cw = with(dens) { cellW.toPx() }; val chh = with(dens) { cellH.toPx() }
                                val nc = ((item.col * cw + drag.x + cw / 2) / cw).toInt().coerceIn(0, c.columns - 1)
                                val nr = ((item.row * chh + drag.y + chh / 2) / chh).toInt().coerceIn(0, c.rows - 1)
                                drag = Offset.Zero; dragging = false; vm.drop(item, page, nc, nr)
                            },
                            onDragCancel = { drag = Offset.Zero; dragging = false })
                    }) {
                    when (item.kind) {
                        Kind.APP -> AppIcon(vm, c, item, edit)
                        Kind.FOLDER -> FolderIcon(item, edit) { onFolder(item.id) }
                        Kind.WIDGET -> if (item.builtinWidget != null) BuiltinWidget(item.builtinWidget, weather, onWeather, Modifier.fillMaxSize())
                        else ExternalWidget(host, item)
                    }
                    if (edit) Box(Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable {
                        if (item.widgetId != null) host.release(item.widgetId); vm.remove(item) }, contentAlignment = Alignment.Center) {
                        Text("×", color = MaterialTheme.colorScheme.onPrimary, fontSize = 14.sp) }
                }
            }
        }
    }
}

@Composable
private fun ExternalWidget(host: WidgetHostController, item: HomeItem) {
    val id = item.widgetId ?: return
    AndroidView(factory = { host.createView(id) ?: android.view.View(it) }, modifier = Modifier.fillMaxSize().padding(2.dp))
}

@Composable
private fun AppIcon(vm: MonovaViewModel, c: LauncherConfig, item: HomeItem, edit: Boolean, showLabel: Boolean = true) {
    val entry = remember(item.pkg, item.cls) { com.monova.launcher.launcher.AppEntry(item.pkg ?: "", item.cls ?: "", item.label ?: "") }
    val maps by vm.iconMaps.collectAsState()
    val bmp = remember(entry, maps[entry.pkg], c.themeId) { vm.icon(entry) }
    Column(Modifier.fillMaxSize().padding(4.dp).clickable(enabled = !edit) { vm.appRepo.launch(entry.pkg, entry.cls) },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(54.dp).clip(shapeFor(c.iconShape)).background(Color.White.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
            bmp?.let { Image(it, entry.label, Modifier.fillMaxSize().padding(4.dp)) }
        }
        if (showLabel) Text(entry.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun FolderIcon(item: HomeItem, edit: Boolean, onOpen: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(4.dp).clickable(enabled = !edit, onClick = onOpen), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(54.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) { Text("▦", fontSize = 22.sp) }
        Text(item.label ?: "Folder", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun Dock(vm: MonovaViewModel, c: LauncherConfig, dock: List<HomeItem>, edit: Boolean) {
    Surface(Modifier.fillMaxWidth().height(84.dp).padding(bottom = 4.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (c.dockTranslucent) 0.45f else 1f)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(c.dockSlots) { slot ->
                val di = dock.firstOrNull { d -> d.col == slot }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (di != null) {
                        AppIcon(vm, c, di, edit, showLabel = false)
                        if (edit) Box(Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable { vm.remove(di) }, contentAlignment = Alignment.Center) { Text("×", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimary) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Drawer(vm: MonovaViewModel, c: LauncherConfig, apps: List<AppEntry>, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val ctx = LocalContext.current
    val filtered = remember(apps, q) { if (q.isBlank()) apps else apps.filter { it.label.contains(q.trim(), ignoreCase = true) } }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f)).systemBarsPadding().padding(12.dp)) {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search apps") }, singleLine = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            trailingIcon = { TextButton(onClose) { Text("✕") } })
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(GridCells.Fixed(c.columns), Modifier.weight(1f)) {
            items(filtered, key = { it.pkg + "/" + it.cls }) { a ->
                Column(Modifier.padding(4.dp).combinedClickable(onClick = { vm.appRepo.launch(a.pkg, a.cls); onClose() }, onLongClick = { menuFor = a }),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    val bmp = remember(a, c.themeId) { vm.icon(a) }
                    Box(Modifier.size(54.dp).clip(shapeFor(c.iconShape)), contentAlignment = Alignment.Center) { bmp?.let { Image(it, a.label, Modifier.fillMaxSize().padding(3.dp)) } }
                    Text(a.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    DropdownMenu(menuFor == a, { menuFor = null }) {
                        DropdownMenuItem({ Text("Add to home") }, { vm.addToHome(a); menuFor = null; onClose() })
                        DropdownMenuItem({ Text("Add to dock") }, { vm.addToDock(a); menuFor = null; onClose() })
                        DropdownMenuItem({ Text("App info") }, { ctx.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); menuFor = null })
                        DropdownMenuItem({ Text("Uninstall") }, { ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); menuFor = null })
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderDialog(vm: MonovaViewModel, c: LauncherConfig, folder: HomeItem, children: List<HomeItem>, onClose: () -> Unit) {
    var name by remember(folder.id) { mutableStateOf(folder.label ?: "Folder") }
    AlertDialog(onDismissRequest = { vm.renameFolder(folder, name); onClose() },
        title = { OutlinedTextField(name, { name = it }, singleLine = true) },
        text = {
            LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 320.dp)) {
                items(children, key = { it.id }) { ch ->
                    Box { AppIcon(vm, c, ch, false)
                        Text("↗", Modifier.align(Alignment.TopEnd).clickable { vm.takeOutOfFolder(ch) }.padding(4.dp), fontSize = 12.sp) }
                }
            }
        },
        confirmButton = { TextButton({ vm.renameFolder(folder, name); onClose() }) { Text("Done") } },
        dismissButton = { if (children.isEmpty()) TextButton({ vm.remove(folder); onClose() }) { Text("Delete") } })
}

@Composable
private fun WidgetPicker(host: WidgetHostController, vm: MonovaViewModel, onExternal: (AppWidgetProviderInfo) -> Unit, onBuiltin: (String) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val providers = remember { host.providers() }
    AlertDialog(onDismissRequest = onClose, confirmButton = { TextButton(onClose) { Text("Close") } }, title = { Text("Add widget") }, text = {
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            item { Text("MONOVA", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary) }
            items(listOf("clock", "date", "weather", "battery", "calendar", "music")) { t ->
                Text(t.replaceFirstChar { it.uppercase() }, Modifier.fillMaxWidth().clickable { onBuiltin(t) }.padding(vertical = 10.dp))
            }
            item { Spacer(Modifier.height(8.dp)); Text("Installed apps", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary) }
            items(providers) { p ->
                Text(p.loadLabel(ctx.packageManager) + "  ·  " + runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p.provider.packageName, 0)) }.getOrDefault(p.provider.packageName),
                    Modifier.fillMaxWidth().clickable { onExternal(p) }.padding(vertical = 10.dp), fontSize = 14.sp)
            }
        }
    })
}
