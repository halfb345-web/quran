package com.jalil.quran.data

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
import kotlinx.coroutines.flow.Flow

object DownloadStatus {
    const val NOT_DOWNLOADED = 0
    const val QUEUED = 1
    const val DOWNLOADING = 2
    const val DOWNLOADED = 3
    const val FAILED = 4
}

@Entity(tableName = "surahs")
data class SurahEntity(
    @PrimaryKey val number: Int,
    val name: String,
    val status: Int = DownloadStatus.NOT_DOWNLOADED,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long = 0,
    val durationMs: Long = 0,
    val localPath: String? = null,
)

val SurahEntity.isDownloaded: Boolean get() = status == DownloadStatus.DOWNLOADED
val SurahEntity.progress: Float
    get() = if (totalBytes > 0) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f

@Dao
interface SurahDao {
    @Query("SELECT * FROM surahs ORDER BY number")
    fun observeAll(): Flow<List<SurahEntity>>

    @Query("SELECT * FROM surahs ORDER BY number")
    suspend fun getAll(): List<SurahEntity>

    @Query("SELECT * FROM surahs WHERE number = :number")
    suspend fun get(number: Int): SurahEntity?

    @Query("SELECT COUNT(*) FROM surahs")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<SurahEntity>)

    @Query("UPDATE surahs SET status = :status WHERE number = :number")
    suspend fun setStatus(number: Int, status: Int)

    @Query("UPDATE surahs SET status = :status, bytesDownloaded = :done, totalBytes = :total WHERE number = :number")
    suspend fun setProgress(number: Int, status: Int, done: Long, total: Long)

    @Query(
        "UPDATE surahs SET status = 3, localPath = :path, durationMs = :durationMs, " +
            "bytesDownloaded = :size, totalBytes = :size WHERE number = :number"
    )
    suspend fun markDownloaded(number: Int, path: String, durationMs: Long, size: Long)

    @Query(
        "UPDATE surahs SET status = 0, localPath = NULL, durationMs = 0, " +
            "bytesDownloaded = 0, totalBytes = 0 WHERE number = :number"
    )
    suspend fun markNotDownloaded(number: Int)
}

@Database(entities = [SurahEntity::class], version = 1, exportSchema = false)
abstract class QuranDatabase : RoomDatabase() {
    abstract fun surahDao(): SurahDao

    companion object {
        fun build(context: Context): QuranDatabase =
            Room.databaseBuilder(context, QuranDatabase::class.java, "quran.db").build()
    }
}
