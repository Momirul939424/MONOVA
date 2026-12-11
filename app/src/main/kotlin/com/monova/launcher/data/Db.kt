package com.monova.launcher.data

import android.content.Context
import androidx.room.*
import com.monova.engine.ThemeCodec
import com.monova.engine.ParseResult
import com.monova.engine.ThemePackage
import kotlinx.coroutines.flow.Flow

object Container { const val HOME = "HOME"; const val DOCK = "DOCK"; const val FOLDER = "FOLDER" }
object Kind { const val APP = "APP"; const val FOLDER = "FOLDER"; const val WIDGET = "WIDGET" }

@Entity(tableName = "home_items")
data class HomeItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val container: String = Container.HOME,
    val page: Int = 0, val col: Int = 0, val row: Int = 0,
    val kind: String = Kind.APP,
    val pkg: String? = null, val cls: String? = null, val label: String? = null,
    val parentId: Long? = null,
    val widgetId: Int? = null,          // external AppWidgetHost id
    val builtinWidget: String? = null,  // clock|date|weather|battery|calendar|music
    val spanX: Int = 1, val spanY: Int = 1,
)

@Entity(tableName = "themes")
data class ThemeEntity(@PrimaryKey val id: String, val json: String, val builtin: Boolean, val updatedAt: Long = System.currentTimeMillis()) {
    fun parse(): ThemePackage? = (ThemeCodec.parse(json) as? ParseResult.Ok)?.theme
}

@Entity(tableName = "icon_mappings")
data class IconMapping(@PrimaryKey val pkg: String, val res: String)

@Dao interface HomeItemDao {
    @Query("SELECT * FROM home_items ORDER BY page, row, col") fun observeAll(): Flow<List<HomeItem>>
    @Query("SELECT * FROM home_items") suspend fun all(): List<HomeItem>
    @Query("SELECT COUNT(*) FROM home_items") suspend fun count(): Int
    @Insert suspend fun insert(item: HomeItem): Long
    @Update suspend fun update(item: HomeItem)
    @Delete suspend fun delete(item: HomeItem)
    @Query("DELETE FROM home_items WHERE pkg = :pkg") suspend fun deleteByPackage(pkg: String)
    @Query("DELETE FROM home_items WHERE kind = 'WIDGET' AND builtinWidget IS NOT NULL") suspend fun deleteBuiltinWidgets()
    @Query("DELETE FROM home_items WHERE parentId = :folderId") suspend fun deleteChildren(folderId: Long)
    @Query("DELETE FROM home_items") suspend fun clear()
}

@Dao interface ThemeDao {
    @Query("SELECT * FROM themes ORDER BY builtin DESC, id") fun observeAll(): Flow<List<ThemeEntity>>
    @Query("SELECT * FROM themes WHERE id = :id") suspend fun get(id: String): ThemeEntity?
    @Query("SELECT COUNT(*) FROM themes") suspend fun count(): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(t: ThemeEntity)
    @Query("DELETE FROM themes WHERE id = :id AND builtin = 0") suspend fun deleteCustom(id: String)
}

@Dao interface IconDao {
    @Query("SELECT * FROM icon_mappings") fun observeAll(): Flow<List<IconMapping>>
    @Query("SELECT * FROM icon_mappings") suspend fun all(): List<IconMapping>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(m: IconMapping)
    @Query("DELETE FROM icon_mappings WHERE pkg = :pkg") suspend fun remove(pkg: String)
}

@Database(entities = [HomeItem::class, ThemeEntity::class, IconMapping::class], version = 1, exportSchema = false)
abstract class MonovaDb : RoomDatabase() {
    abstract fun items(): HomeItemDao
    abstract fun themes(): ThemeDao
    abstract fun icons(): IconDao
    companion object {
        @Volatile private var inst: MonovaDb? = null
        fun get(ctx: Context): MonovaDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, MonovaDb::class.java, "monova.db").build().also { inst = it }
        }
    }
}
