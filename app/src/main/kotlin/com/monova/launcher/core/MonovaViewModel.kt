package com.monova.launcher.core

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.monova.engine.*
import com.monova.launcher.data.*
import com.monova.launcher.launcher.AppEntry
import com.monova.launcher.launcher.AppRepository
import com.monova.launcher.engine.WallpaperRenderer
import com.monova.launcher.widgets.WidgetData
import android.app.WallpaperManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MonovaViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app
    val db = MonovaDb.get(ctx)
    val settingsRepo = SettingsRepo(ctx)
    val appRepo = AppRepository(ctx)

    val settings = settingsRepo.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val themes = db.themes().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val items = db.items().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val iconMaps = db.icons().observeAll().map { l -> l.associate { it.pkg to it.res } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val apps = appRepo.apps

    val activeTheme: StateFlow<ThemePackage?> = combine(themes, settings) { t, s -> t.firstOrNull { it.id == s.activeTheme }?.parse() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Theme + user overrides (grid, icon mappings) resolved into one launcher configuration. */
    val config: StateFlow<LauncherConfig?> = combine(activeTheme, iconMaps, settings) { t, m, s ->
        t?.let { ThemeApplier.apply(it, m).let { c ->
            c.copy(columns = s.cols.takeIf { v -> v > 0 } ?: c.columns, rows = s.rows.takeIf { v -> v > 0 } ?: c.rows,
                dockSlots = s.dockSlots.takeIf { v -> v > 0 } ?: c.dockSlots) } }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val editMode = MutableStateFlow(false)

    init {
        viewModelScope.launch { seed() }
        appRepo.registerCallback(
            onChanged = { viewModelScope.launch { appRepo.refresh() } },
            onRemoved = { p -> viewModelScope.launch { db.items().deleteByPackage(p) } })
    }

    // ---------- seeding ----------
    private suspend fun seed() = withContext(Dispatchers.IO) {
        if (db.themes().count() == 0) {
            val names = ctx.assets.open("themes/index.json").bufferedReader().readText()
                .trim().removePrefix("[").removeSuffix("]").split(",").map { it.trim().trim('"') }.filter { it.isNotEmpty() }
            names.forEach { n ->
                val text = ctx.assets.open("themes/$n.json").bufferedReader().readText()
                val r = ThemeCodec.parse(text)
                if (r is ParseResult.Ok) db.themes().upsert(ThemeEntity(r.theme.id, text, true))
            }
        }
        val list = appRepo.refresh()
        if (db.items().count() == 0) seedLayout(list)
    }

    private suspend fun seedLayout(list: List<AppEntry>) {
        val t = activeTheme.value ?: themes.value.firstOrNull { it.id == settings.value.activeTheme }?.parse() ?: return
        t.widgets.forEach { insertBuiltinWidget(it, t.grid.columns) }
        val pm = ctx.packageManager
        val dockIntents = listOf(Intent(Intent.ACTION_DIAL), Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://")), Intent("android.media.action.IMAGE_CAPTURE"))
        val dockPkgs = dockIntents.mapNotNull { pm.resolveActivity(it, 0)?.activityInfo?.packageName }.distinct()
        val dockApps = dockPkgs.mapNotNull { p -> list.firstOrNull { it.pkg == p } }.take(t.dock.slots)
        dockApps.forEachIndexed { i, a -> db.items().insert(HomeItem(container = Container.DOCK, col = i, pkg = a.pkg, cls = a.cls, label = a.label)) }
        list.filterNot { a -> dockApps.any { it.pkg == a.pkg } }.take(16).forEach { placeApp(it) }
    }

    private suspend fun insertBuiltinWidget(w: WidgetSpec, cols: Int) {
        db.items().insert(HomeItem(kind = Kind.WIDGET, builtinWidget = w.type, page = w.page, col = w.col, row = w.row,
            spanX = w.spanX.coerceAtMost(cols), spanY = w.spanY))
    }

    private suspend fun occupied(): Set<Cell> = db.items().all().filter { it.container == Container.HOME }
        .flatMap { GridLogic.footprint(Cell(it.page, it.col, it.row), it.spanX, it.spanY) }.toSet()

    private suspend fun placeApp(a: AppEntry): Boolean {
        val c = config.value ?: activeTheme.value?.let { ThemeApplier.apply(it) } ?: return false
        val cell = GridLogic.findFreeCell(occupied(), c.columns, c.rows, c.pages) ?: return false
        db.items().insert(HomeItem(page = cell.page, col = cell.col, row = cell.row, pkg = a.pkg, cls = a.cls, label = a.label))
        return true
    }

    // ---------- launcher actions ----------
    fun addToHome(a: AppEntry) = viewModelScope.launch { placeApp(a) }
    fun addToDock(a: AppEntry) = viewModelScope.launch {
        val slots = config.value?.dockSlots ?: 4
        val used = db.items().all().filter { it.container == Container.DOCK }.map { it.col }.toSet()
        val free = (0 until slots).firstOrNull { it !in used } ?: return@launch
        db.items().insert(HomeItem(container = Container.DOCK, col = free, pkg = a.pkg, cls = a.cls, label = a.label))
    }
    fun remove(item: HomeItem) = viewModelScope.launch {
        if (item.kind == Kind.FOLDER) db.items().deleteChildren(item.id)
        db.items().delete(item)
    }

    /** Drop rules: empty cell -> move; app on app -> new folder; app on folder -> into folder. */
    fun drop(item: HomeItem, page: Int, col: Int, row: Int) = viewModelScope.launch {
        val all = db.items().all().filter { it.container == Container.HOME && it.id != item.id }
        val target = all.firstOrNull { o -> GridLogic.footprint(Cell(o.page, o.col, o.row), o.spanX, o.spanY).contains(Cell(page, col, row)) }
        when {
            target == null -> {
                val occ = all.flatMap { GridLogic.footprint(Cell(it.page, it.col, it.row), it.spanX, it.spanY) }.toSet()
                val c = config.value
                if (c != null && GridLogic.fits(Cell(page, col, row), item.spanX, item.spanY, c.columns, c.rows, occ))
                    db.items().update(item.copy(page = page, col = col, row = row))
            }
            item.kind == Kind.APP && target.kind == Kind.FOLDER ->
                db.items().update(item.copy(container = Container.FOLDER, parentId = target.id))
            item.kind == Kind.APP && target.kind == Kind.APP -> {
                val fid = db.items().insert(HomeItem(kind = Kind.FOLDER, page = target.page, col = target.col, row = target.row, label = "Folder"))
                db.items().update(target.copy(container = Container.FOLDER, parentId = fid))
                db.items().update(item.copy(container = Container.FOLDER, parentId = fid))
            }
        }
    }
    fun renameFolder(f: HomeItem, name: String) = viewModelScope.launch { db.items().update(f.copy(label = name.take(24))) }
    fun takeOutOfFolder(item: HomeItem) = viewModelScope.launch {
        val c = config.value ?: return@launch
        val cell = GridLogic.findFreeCell(occupied(), c.columns, c.rows, c.pages) ?: return@launch
        db.items().update(item.copy(container = Container.HOME, parentId = null, page = cell.page, col = cell.col, row = cell.row))
    }
    fun addExternalWidget(widgetId: Int, spanX: Int, spanY: Int) = viewModelScope.launch {
        val c = config.value ?: return@launch
        val sx = spanX.coerceIn(1, c.columns); val sy = spanY.coerceIn(1, c.rows)
        val occ = occupied()
        for (p in 0 until c.pages) for (r in 0..c.rows - sy) for (col in 0..c.columns - sx) {
            if (GridLogic.fits(Cell(p, col, r), sx, sy, c.columns, c.rows, occ)) {
                db.items().insert(HomeItem(kind = Kind.WIDGET, widgetId = widgetId, page = p, col = col, row = r, spanX = sx, spanY = sy)); return@launch
            }
        }
    }
    fun addBuiltinWidget(type: String) = viewModelScope.launch {
        val c = config.value ?: return@launch
        val sx = if (type == "calendar") c.columns.coerceAtMost(4) else c.columns.coerceAtMost(4); val sy = if (type == "calendar") 3 else 1
        val occ = occupied()
        for (p in 0 until c.pages) for (r in 0..c.rows - sy) for (col in 0..c.columns - sx) {
            if (GridLogic.fits(Cell(p, col, r), sx, sy, c.columns, c.rows, occ)) {
                db.items().insert(HomeItem(kind = Kind.WIDGET, builtinWidget = type, page = p, col = col, row = r, spanX = sx, spanY = sy)); return@launch
            }
        }
    }

    // ---------- themes ----------
    /** Applies a theme: launcher config, placed MONOVA widgets, and optionally the system wallpaper ("full look"). */
    fun applyTheme(id: String, withWallpaper: Boolean = false) = viewModelScope.launch(Dispatchers.IO) {
        val t = db.themes().get(id)?.parse() ?: return@launch
        settingsRepo.setTheme(id)
        db.items().deleteBuiltinWidgets()
        t.widgets.forEach { insertBuiltinWidget(it, t.grid.columns) }
        reflow(t.grid.columns, t.grid.rows, t.grid.pages)
        if (withWallpaper) setSystemWallpaper(id)
        WidgetData.refreshAll(ctx)
    }

    /** Renders the theme wallpaper at screen size and sets it on home + lock screen. */
    suspend fun setSystemWallpaper(id: String?): Boolean = withContext(Dispatchers.IO) {
        val t = (if (id == null) activeTheme.value else db.themes().get(id)?.parse()) ?: return@withContext false
        val dm = ctx.resources.displayMetrics; val wm = WallpaperManager.getInstance(ctx)
        val bmp = WallpaperRenderer.render(t, maxOf(dm.widthPixels, wm.desiredMinimumWidth), maxOf(dm.heightPixels, wm.desiredMinimumHeight))
        val ok = runCatching { wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK) }.isSuccess
        bmp.recycle(); ok
    }

    /** Re-place home apps that no longer fit the active grid. */
    suspend fun reflow(cols: Int, rows: Int, pages: Int) {
        val all = db.items().all()
        val home = all.filter { it.container == Container.HOME }
        val keep = home.filter { it.col + it.spanX <= cols && it.row + it.spanY <= rows && it.page < pages }
        val occ = keep.flatMap { GridLogic.footprint(Cell(it.page, it.col, it.row), it.spanX, it.spanY) }.toMutableSet()
        home.filterNot { it in keep }.forEach { it2 ->
            val cell = GridLogic.findFreeCell(occ, cols, rows, pages)
            if (cell == null) db.items().delete(it2)
            else { occ += cell; db.items().update(it2.copy(page = cell.page, col = cell.col, row = cell.row, spanX = 1.coerceAtLeast(it2.spanX.coerceAtMost(cols - cell.col)))) }
        }
    }
    fun applyGrid(cols: Int, rows: Int, dock: Int) = viewModelScope.launch(Dispatchers.IO) {
        settingsRepo.setGrid(cols, rows, dock); reflow(cols, rows, activeTheme.value?.grid?.pages ?: 2)
    }

    /** Validates then stores. Returns error list (empty = saved). */
    suspend fun saveTheme(t: ThemePackage): List<String> {
        val errs = ThemeValidator.validate(t)
        if (errs.isNotEmpty()) return errs
        if (db.themes().get(t.id)?.builtin == true) return listOf("Built-in theme ids are reserved; choose a new id")
        db.themes().upsert(ThemeEntity(t.id, ThemeCodec.export(t), false)); return emptyList()
    }
    suspend fun importTheme(uri: Uri): List<String> = withContext(Dispatchers.IO) {
        val text = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().take(ThemeConstants.MAX_JSON_BYTES + 1).toByteArray().decodeToString() } }.getOrNull()
            ?: return@withContext listOf("Could not read file")
        when (val r = ThemeCodec.parse(text)) {
            is ParseResult.Fail -> r.errors
            is ParseResult.Ok -> if (db.themes().get(r.theme.id)?.builtin == true) listOf("Id clashes with a built-in theme")
                else { db.themes().upsert(ThemeEntity(r.theme.id, ThemeCodec.export(r.theme), false)); emptyList() }
        }
    }
    suspend fun exportTheme(id: String, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val e = db.themes().get(id) ?: return@withContext false
        runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(e.json.toByteArray()) } }.isSuccess
    }
    fun deleteTheme(id: String) = viewModelScope.launch { db.themes().deleteCustom(id) }
    fun setIconMapping(pkg: String, res: String?) = viewModelScope.launch {
        if (res == null) db.icons().remove(pkg) else db.icons().upsert(IconMapping(pkg, res))
    }
    fun setWallpaper(uri: Uri?) = viewModelScope.launch {
        if (uri != null) runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        settingsRepo.setWallpaper(uri?.toString())
    }
    fun setWeather(v: String) = viewModelScope.launch { settingsRepo.setWeather(v) }
    fun resetLayout() = viewModelScope.launch(Dispatchers.IO) { db.items().clear(); seedLayout(appRepo.refresh()) }
    fun icon(e: AppEntry) = appRepo.icon(e, iconMaps.value[e.pkg] ?: config.value?.iconMappings?.get(e.pkg))
}
