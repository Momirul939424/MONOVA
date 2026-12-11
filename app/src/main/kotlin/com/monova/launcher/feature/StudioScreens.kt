package com.monova.launcher.feature

import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import com.monova.launcher.widgets.*
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monova.engine.*
import com.monova.launcher.core.MonovaViewModel
import com.monova.launcher.data.ThemeEntity
import com.monova.launcher.engine.BundledIcons
import com.monova.launcher.engine.color
import com.monova.launcher.engine.shapeFor
import com.monova.launcher.launcher.LauncherActivity
import kotlinx.coroutines.launch

@Composable private fun Title(t: String, sub: String? = null) = Column(Modifier.padding(bottom = 16.dp)) {
    Text(t, fontSize = 30.sp, fontWeight = FontWeight.Light, letterSpacing = 1.sp)
    if (sub != null) Text(sub, fontSize = 12.sp, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.secondary)
}

@Composable
fun ThemeCard(t: ThemePackage, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Column(modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick).background(MaterialTheme.colorScheme.surface).padding(10.dp)) {
        PreviewBox(t, Modifier.fillMaxWidth().height(140.dp))
        Spacer(Modifier.height(8.dp))
        Text(t.name, fontWeight = FontWeight.Medium); Text(t.collection, fontSize = 10.sp, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.secondary)
        if (selected) Text("● ACTIVE", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
    }
}

/** Live preview: mirrors how the launcher renders the theme (wallpaper, widget, icon shape, dock). */
@Composable
fun PreviewBox(t: ThemePackage, modifier: Modifier = Modifier) {
    val cols = t.wallpaper.colors.map { color(it) }.let { if (it.size == 1) listOf(it[0], it[0]) else it }
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(cols)).padding(10.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                if (t.widgets.any { it.type == "clock" }) Text("09:41", color = color(t.palette.text), fontSize = 26.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(t.grid.columns.coerceAtMost(5)) { Box(Modifier.size(22.dp).clip(shapeFor(t.iconShape)).background(color(t.palette.primary).copy(alpha = 0.85f))) }
                }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color(t.palette.surface).copy(alpha = if (t.dock.translucent) 0.6f else 1f)).padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                repeat(t.dock.slots) { Box(Modifier.size(18.dp).clip(shapeFor(t.iconShape)).background(color(t.palette.accent))) }
            }
        }
    }
}

// ---------------- HOME ----------------
@Composable
fun HomeTab(vm: MonovaViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by vm.activeTheme.collectAsState()
    var msg by remember { mutableStateOf<String?>(null) }
    fun pin(cls: Class<*>) {
        val m = AppWidgetManager.getInstance(ctx)
        if (m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(ComponentName(ctx, cls), null, null)
        else msg = "Your launcher can't pin widgets directly. Long-press the home screen > Widgets > MONOVA."
    }
    LazyColumn(Modifier.fillMaxSize().padding(20.dp).statusBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("MONOVA", fontSize = 44.sp, fontWeight = FontWeight.Thin, letterSpacing = 6.sp)
            Text("YOUR PHONE. YOUR AESTHETIC. YOUR IDENTITY.", fontSize = 10.sp, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(18.dp))
            theme?.let { ThemeCard(it, selected = true, Modifier.fillMaxWidth()) }
        }
        item {
            Text("1 · Wallpaper", fontWeight = FontWeight.Medium)
            Text("Sets this theme's wallpaper on your home and lock screen.", fontSize = 12.sp)
            Button({ scope.launch { msg = if (vm.setSystemWallpaper(null)) "Wallpaper set" else "Could not set wallpaper" } }, Modifier.fillMaxWidth()) { Text("Set matching wallpaper") }
        }
        item {
            Text("2 · Widgets", fontWeight = FontWeight.Medium)
            Text("Tap to add to your home screen. They use your active theme's colors and update when you change theme.", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ pin(EditorialWidget::class.java) }) { Text("Editorial") }
                OutlinedButton({ pin(MinimalWidget::class.java) }) { Text("Minimal") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ pin(StatusWidget::class.java) }) { Text("Status") }
                OutlinedButton({ pin(MusicWidget::class.java) }) { Text("Music") }
            }
        }
        item {
            Text("3 · Icon pack", fontWeight = FontWeight.Medium)
            Text("In Nova, Lawnchair, Niagara, ADW or Apex Launcher: Settings > Icon style / Icon pack > choose MONOVA Icons. Apps without a custom icon get a matching dark round background.", fontSize = 12.sp)
        }
        item { msg?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) } }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------------- EXPLORE ----------------
@Composable
fun ExploreTab(vm: MonovaViewModel, openEditor: () -> Unit) {
    val themes by vm.themes.collectAsState(); val active by vm.settings.collectAsState()
    var preview by remember { mutableStateOf<ThemePackage?>(null) }
    val parsed = remember(themes) { themes.mapNotNull { it.parse() } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp).statusBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(16.dp)); Title("Explore", "${parsed.size} PRESETS · ${ThemeConstants.collections.size} COLLECTIONS") }
        ThemeConstants.collections.forEach { coll ->
            item { Text(coll, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium) }
            item { LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(parsed.filter { it.collection == coll }) { t -> ThemeCard(t, t.id == active.activeTheme, Modifier.width(200.dp)) { preview = t } } } }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    preview?.let { t -> AlertDialog({ preview = null }, title = { Text(t.name) }, text = { Column { PreviewBox(t, Modifier.fillMaxWidth().height(220.dp)); Spacer(Modifier.height(8.dp))
            FilledTonalButton({ vm.applyTheme(t.id, withWallpaper = true); preview = null }, Modifier.fillMaxWidth()) { Text("Apply full look (+ wallpaper)") } } },
        confirmButton = { Button({ vm.applyTheme(t.id); preview = null }) { Text("Apply theme") } },
        dismissButton = { TextButton({ EditorSeed.base = t; preview = null; openEditor() }) { Text("Customize") } }) }
}

object EditorSeed { var base: ThemePackage? = null }

// ---------------- EDITOR ----------------
@Composable
fun EditorTab(vm: MonovaViewModel) {
    val scope = rememberCoroutineScope()
    val themes by vm.themes.collectAsState()
    val activeT by vm.activeTheme.collectAsState()
    var draft by remember { mutableStateOf(EditorSeed.base ?: activeT) }
    var advanced by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val d = draft ?: return Box(Modifier.fillMaxSize()) { Text("Loading…", Modifier.align(Alignment.Center)) }
    val pickWall = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) vm.setWallpaper(u) }

    fun upd(t: ThemePackage) { draft = t }
    fun hexField(label: String, v: String, set: (String) -> Unit) = @Composable {
        OutlinedTextField(v, { set(it.take(9)) }, label = { Text(label) }, singleLine = true, isError = !Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$").matches(v),
            modifier = Modifier.fillMaxWidth(), leadingIcon = { Box(Modifier.size(16.dp).clip(CircleShape).background(runCatching { color(v) }.getOrDefault(androidx.compose.ui.graphics.Color.Gray))) })
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp).statusBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Spacer(Modifier.height(16.dp)); Title("Editor", "LIVE PREVIEW"); PreviewBox(d, Modifier.fillMaxWidth().height(200.dp)) }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Text("Quick"); Switch(advanced, { advanced = it }, Modifier.padding(horizontal = 8.dp)); Text("Advanced") } }
        item {
            OutlinedTextField(d.name, { upd(d.copy(name = it.take(40))) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item { Text("Start from preset", fontSize = 12.sp); LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(themes.mapNotNull { it.parse() }) { t -> AssistChip({ upd(t.copy(id = d.id, name = d.name, author = "You")) }, { Text(t.name) }) } } }
        item { Text("Icon shape", fontSize = 12.sp); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeConstants.iconShapes.forEach { s -> FilterChip(d.iconShape == s, { upd(d.copy(iconShape = s)) }, { Text(s) }) } } }
        item { Text("Font", fontSize = 12.sp); LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ThemeConstants.fonts.toList()) { f -> FilterChip(d.font == f, { upd(d.copy(font = f)) }, { Text(f) }) } } }
        item { OutlinedButton({ pickWall.launch(arrayOf("image/*")) }) { Text("Choose wallpaper image") }
            TextButton({ vm.setWallpaper(null) }) { Text("Use theme gradient") } }
        if (advanced) {
            item { hexField("Background", d.palette.background) { upd(d.copy(palette = d.palette.copy(background = it))) }() }
            item { hexField("Surface", d.palette.surface) { upd(d.copy(palette = d.palette.copy(surface = it))) }() }
            item { hexField("Primary", d.palette.primary) { upd(d.copy(palette = d.palette.copy(primary = it))) }() }
            item { hexField("On primary", d.palette.onPrimary) { upd(d.copy(palette = d.palette.copy(onPrimary = it))) }() }
            item { hexField("Text", d.palette.text) { upd(d.copy(palette = d.palette.copy(text = it))) }() }
            item { hexField("Accent", d.palette.accent) { upd(d.copy(palette = d.palette.copy(accent = it))) }() }
            item { hexField("Wallpaper color 1", d.wallpaper.colors.first()) { upd(d.copy(wallpaper = d.wallpaper.copy(colors = listOf(it) + d.wallpaper.colors.drop(1)))) }() }
            item { Text("Grid: ${d.grid.columns} × ${d.grid.rows}, ${d.grid.pages} pages"); Slider(d.grid.columns.toFloat(), { upd(d.copy(grid = d.grid.copy(columns = it.toInt()))) }, valueRange = 3f..6f, steps = 2)
                Slider(d.grid.rows.toFloat(), { upd(d.copy(grid = d.grid.copy(rows = it.toInt()))) }, valueRange = 4f..8f, steps = 3)
                Slider(d.grid.pages.toFloat(), { upd(d.copy(grid = d.grid.copy(pages = it.toInt()))) }, valueRange = 1f..8f, steps = 6) }
            item { Text("Dock slots: ${d.dock.slots}"); Slider(d.dock.slots.toFloat(), { upd(d.copy(dock = d.dock.copy(slots = it.toInt()))) }, valueRange = 3f..6f, steps = 2)
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Translucent dock"); Switch(d.dock.translucent, { upd(d.copy(dock = d.dock.copy(translucent = it))) }, Modifier.padding(start = 8.dp)) } }
            item { Text("Widgets (page 1) — tap to toggle, ▲▼ moves row", fontSize = 12.sp) }
            items(ThemeConstants.widgetTypes.toList()) { type ->
                val w = d.widgets.firstOrNull { it.type == type }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(w != null, { upd(d.copy(widgets = if (w != null) d.widgets - w else d.widgets + WidgetSpec(type, 0, 0, (d.widgets.maxOfOrNull { it.row + it.spanY } ?: 0).coerceAtMost(d.grid.rows - 1),
                        d.grid.columns.coerceAtMost(4), if (type == "calendar") 3.coerceAtMost(d.grid.rows) else 1))) }, { Text(type) })
                    if (w != null) { TextButton({ if (w.row > 0) upd(d.copy(widgets = d.widgets - w + w.copy(row = w.row - 1))) }) { Text("▲") }
                        TextButton({ if (w.row + w.spanY < d.grid.rows) upd(d.copy(widgets = d.widgets - w + w.copy(row = w.row + 1))) }) { Text("▼") }
                        Text("row ${w.row}", fontSize = 12.sp) }
                }
            }
            item { Text("Icon mapping (applies to your own override list)", fontSize = 12.sp); IconMapper(vm) }
        }
        item {
            msg?.let { Text(it, color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ scope.launch {
                    val toSave = if (d.id in themes.filter { it.builtin }.map { it.id } || d.id.isBlank()) d.copy(id = "custom-" + System.currentTimeMillis().toString(36), author = "You", collection = d.collection) else d
                    val e = vm.saveTheme(toSave); msg = if (e.isEmpty()) "Saved to My Themes" else e.joinToString("\n"); if (e.isEmpty()) draft = toSave } }) { Text("Save") }
                FilledTonalButton({ scope.launch {
                    val toSave = if (d.id in themes.filter { it.builtin }.map { it.id }) d.copy(id = "custom-" + System.currentTimeMillis().toString(36), author = "You") else d
                    val e = vm.saveTheme(toSave); if (e.isEmpty()) { draft = toSave; vm.applyTheme(toSave.id); msg = "Applied" } else msg = e.joinToString("\n") } }) { Text("Save & Apply") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun IconMapper(vm: MonovaViewModel) {
    val apps by vm.apps.collectAsState(); val maps by vm.iconMaps.collectAsState()
    var sel by remember { mutableStateOf<String?>(null) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(apps.take(40)) { a -> FilterChip(sel == a.pkg, { sel = a.pkg }, { Text(a.label, maxLines = 1) }) } }
    sel?.let { pkg ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BundledIcons.forEach { r -> FilterChip(maps[pkg] == r, { vm.setIconMapping(pkg, r) }, { Text(r.removePrefix("ic_")) }) }
            TextButton({ vm.setIconMapping(pkg, null) }) { Text("Reset") }
        }
    }
}

// ---------------- MY THEMES ----------------
@Composable
fun MyThemesTab(vm: MonovaViewModel) {
    val themes by vm.themes.collectAsState(); val s by vm.settings.collectAsState()
    val scope = rememberCoroutineScope(); var msg by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf<String?>(null) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) scope.launch { val e = vm.importTheme(u); msg = if (e.isEmpty()) "Imported" else "Rejected: " + e.joinToString("; ") } }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> val id = exporting; if (u != null && id != null) scope.launch { msg = if (vm.exportTheme(id, u)) "Exported" else "Export failed" } }
    val custom = themes.filter { !it.builtin }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp).statusBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Spacer(Modifier.height(16.dp)); Title("My Themes", "SAVED · IMPORTED · EXPORTED")
            OutlinedButton({ importer.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Import theme (.json)") }
            msg?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary) } }
        if (custom.isEmpty()) item { Text("No custom themes yet. Build one in the Editor, or import a JSON file.", fontSize = 13.sp) }
        items(custom, key = { it.id }) { e -> e.parse()?.let { t ->
            ThemeCard(t, t.id == s.activeTheme, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ vm.applyTheme(t.id) }) { Text("Apply") }
                OutlinedButton({ exporting = t.id; exporter.launch("${t.id}.json") }) { Text("Export") }
                TextButton({ vm.deleteTheme(t.id) }) { Text("Delete") }
            } } }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------------- PROFILE ----------------
@Composable
fun ProfileTab(vm: MonovaViewModel) {
    val s by vm.settings.collectAsState(); val cfg by vm.config.collectAsState(); val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize().padding(20.dp).statusBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Title("Profile", "LOCAL ONLY · NO ACCOUNT"); Text("All data stays on this device. MONOVA requests no internet, contacts, location or accessibility permissions.", fontSize = 13.sp) }
        cfg?.let { c ->
            item { Text("Grid ${c.columns}×${c.rows} · Dock ${c.dockSlots}", fontWeight = FontWeight.Medium)
                Slider(c.columns.toFloat(), { vm.applyGrid(it.toInt(), c.rows, c.dockSlots) }, valueRange = 3f..6f, steps = 2)
                Slider(c.rows.toFloat(), { vm.applyGrid(c.columns, it.toInt(), c.dockSlots) }, valueRange = 4f..8f, steps = 3)
                Slider(c.dockSlots.toFloat(), { vm.applyGrid(c.columns, c.rows, it.toInt()) }, valueRange = 3f..6f, steps = 2) }
        }
        item { Text("Gestures", fontWeight = FontWeight.Medium); Text("Swipe up opens the app drawer. Swipe down:", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(s.swipeDown == "notifications", { scope.launch { vm.settingsRepo.setSwipeDown("notifications") } }, { Text("Notifications") })
                FilterChip(s.swipeDown == "none", { scope.launch { vm.settingsRepo.setSwipeDown("none") } }, { Text("Nothing") }) }
            Text("Double tap:", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(s.doubleTap == "drawer", { scope.launch { vm.settingsRepo.setDoubleTap("drawer") } }, { Text("Open drawer") })
                FilterChip(s.doubleTap == "none", { scope.launch { vm.settingsRepo.setDoubleTap("none") } }, { Text("Nothing") }) } }
        item { Text("Launcher mode (optional)", fontWeight = FontWeight.Medium)
            Text("MONOVA can also replace your launcher. Most people keep their own launcher and use MONOVA for wallpaper, widgets and icons.", fontSize = 12.sp)
            val ctx = LocalContext.current
            val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ ctx.startActivity(Intent(ctx, LauncherActivity::class.java)) }) { Text("Open") }
                OutlinedButton({
                    val rm = ctx.getSystemService(RoleManager::class.java)
                    if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    else ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                }) { Text("Set as default") } } }
        item { OutlinedButton({ vm.resetLayout() }) { Text("Reset launcher layout") } }
        item { Text("Known limits: weather is entered manually (no network); music widget sends media keys; the system wallpaper itself is not changed — MONOVA draws its own background; no lock-screen control.", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary) }
    }
}
