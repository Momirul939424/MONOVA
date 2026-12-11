package com.monova.launcher

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.monova.engine.*
import com.monova.launcher.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DatabaseTest {
    private lateinit var db: MonovaDb

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), MonovaDb::class.java).allowMainThreadQueries().build()
    }
    @After fun tearDown() = db.close()

    @Test fun layoutPersistsAndOrders() = runBlocking<Unit> {
        db.items().insert(HomeItem(page = 1, col = 0, row = 0, pkg = "a.b", cls = "a.b.Main", label = "B"))
        db.items().insert(HomeItem(page = 0, col = 2, row = 1, pkg = "c.d", cls = "c.d.Main", label = "D"))
        val all = db.items().observeAll().first()
        assertEquals(listOf("c.d", "a.b"), all.map { it.pkg })
    }
    @Test fun moveUpdatesCell() = runBlocking<Unit> {
        val id = db.items().insert(HomeItem(pkg = "a.b", cls = "x", label = "A"))
        val it = db.items().all().first { it.id == id }
        db.items().update(it.copy(col = 3, row = 4))
        assertEquals(3 to 4, db.items().all().first().let { it.col to it.row })
    }
    @Test fun folderChildrenDeleted() = runBlocking<Unit> {
        val f = db.items().insert(HomeItem(kind = Kind.FOLDER))
        db.items().insert(HomeItem(container = Container.FOLDER, parentId = f, pkg = "a.b", cls = "x"))
        db.items().deleteChildren(f)
        assertEquals(1, db.items().count())
    }
    @Test fun deleteByPackageRemovesAllCopies() = runBlocking<Unit> {
        db.items().insert(HomeItem(pkg = "gone.app", cls = "x")); db.items().insert(HomeItem(container = Container.DOCK, pkg = "gone.app", cls = "x"))
        db.items().deleteByPackage("gone.app"); assertEquals(0, db.items().count())
    }
    @Test fun iconMappingRoundTripAndOverride() = runBlocking<Unit> {
        db.icons().upsert(IconMapping("a.b", "ic_globe")); db.icons().upsert(IconMapping("a.b", "ic_phone"))
        assertEquals("ic_phone", db.icons().all().single().res)
        db.icons().remove("a.b"); assertTrue(db.icons().all().isEmpty())
    }
    @Test fun customThemesDeletableBuiltinsNot() = runBlocking<Unit> {
        val json = """{"id":"mine-1","name":"Mine","collection":"MIDNIGHT","palette":{"background":"#000000","surface":"#111111","primary":"#222222","onPrimary":"#FFFFFF","text":"#EEEEEE","accent":"#333333"}}"""
        db.themes().upsert(ThemeEntity("mine-1", json, false)); db.themes().upsert(ThemeEntity("built", json, true))
        db.themes().deleteCustom("mine-1"); db.themes().deleteCustom("built")
        assertNull(db.themes().get("mine-1")); assertNotNull(db.themes().get("built"))
        assertEquals("Mine", db.themes().get("built")!!.parse()!!.name)
    }
    @Test fun themeApplicationUsesIconOverrides() {
        val t = ThemePackage(id = "t-123", name = "T", collection = "MIDNIGHT", palette = Palette("#000000", "#111111", "#222222", "#FFFFFF", "#EEEEEE", "#333333"), iconMappings = mapOf("a.b" to "ic_globe"))
        assertEquals("ic_phone", ThemeApplier.apply(t, mapOf("a.b" to "ic_phone")).iconMappings["a.b"])
    }
}
