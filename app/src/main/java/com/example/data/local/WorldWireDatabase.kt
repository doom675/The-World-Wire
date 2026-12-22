package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val excerpt: String,
    val link: String,
    val imageUrl: String?,
    val sourceId: String,
    val sourceName: String,
    val alsoReportedBySerialized: String,
    val publishedAtMs: Long,
    val categoryName: String,
    val savedAtMs: Long
)

@Entity(tableName = "cached_articles")
data class CachedArticleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val excerpt: String,
    val link: String,
    val imageUrl: String?,
    val sourceId: String,
    val sourceName: String,
    val alsoReportedBySerialized: String,
    val publishedAtMs: Long,
    val categoryName: String,
    val categoriesSerialized: String,
    val isPakistan: Boolean
)

@Dao
interface WorldWireDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAtMs DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT id FROM bookmarks")
    fun observeBookmarkIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE id = :id)")
    suspend fun isBookmarked(id: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    @Query("SELECT * FROM cached_articles ORDER BY publishedAtMs DESC")
    fun observeCachedArticles(): Flow<List<CachedArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedArticles(articles: List<CachedArticleEntity>)

    @Query("DELETE FROM cached_articles WHERE id NOT IN (:keepIds)")
    suspend fun pruneCachedArticles(keepIds: List<String>)

    @Transaction
    suspend fun replaceCachedArticles(articles: List<CachedArticleEntity>) {
        if (articles.isEmpty()) return
        insertCachedArticles(articles)
        pruneCachedArticles(articles.map { it.id })
    }

    @Transaction
    suspend fun toggleBookmarkAtomic(entity: BookmarkEntity): Boolean {
        return if (isBookmarked(entity.id)) {
            deleteBookmark(entity.id)
            false
        } else {
            insertBookmark(entity)
            true
        }
    }
}

@Database(
    entities = [BookmarkEntity::class, CachedArticleEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WorldWireDatabase : RoomDatabase() {
    abstract fun dao(): WorldWireDao

    companion object {
        @Volatile
        private var INSTANCE: WorldWireDatabase? = null

        fun getInstance(context: Context): WorldWireDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorldWireDatabase::class.java,
                    "world_wire.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
