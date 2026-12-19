package com.abdul3ziz.downloader.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

object Status {
    const val QUEUED = "QUEUED"
    const val RUNNING = "RUNNING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val CANCELED = "CANCELED"
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val platform: String,
    val thumbnail: String?,
    /** yt-dlp format selector, e.g. "bv*[height<=1080]+ba/b[height<=1080]" */
    val formatSelector: String,
    val audioOnly: Boolean,
    /** Container (mp4/mkv/webm) for video or codec (mp3/m4a/opus/wav/flac) for audio. */
    val container: String,
    val status: String = Status.QUEUED,
    val progress: Float = 0f,
    val speedText: String = "",
    val etaSeconds: Long = -1,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val errorKey: String? = null,
    /** Technical detail of the last failure (yt-dlp's ERROR line). Added in DB v2. */
    val errorDetail: String? = null,
    /** content:// Uri (API 29+) or absolute path of the final file. */
    @ColumnInfo(name = "output_uri") val outputUri: String? = null,
    val fileName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** Optional per-download options as JSON, e.g. {"s":"0:10","e":"0:30"} to cut a section. */
    val extra: String? = null
)

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun get(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status = :status ORDER BY createdAt ASC")
    suspend fun byStatus(status: String): List<DownloadEntity>

    @Query("SELECT COUNT(*) FROM downloads WHERE status = 'RUNNING'")
    suspend fun runningCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadEntity): Long

    @Query("UPDATE downloads SET status = :status, errorKey = :error, errorDetail = :detail WHERE id = :id")
    suspend fun setStatus(id: Long, status: String, error: String? = null, detail: String? = null)

    @Query(
        "UPDATE downloads SET progress = :p, speedText = :speed, etaSeconds = :eta, " +
            "downloadedBytes = :done, totalBytes = :total WHERE id = :id"
    )
    suspend fun setProgress(id: Long, p: Float, speed: String, eta: Long, done: Long, total: Long)

    @Query(
        "UPDATE downloads SET status = 'COMPLETED', progress = 100, output_uri = :uri, " +
            "fileName = :name, totalBytes = :size, downloadedBytes = :size, errorKey = NULL, errorDetail = NULL WHERE id = :id"
    )
    suspend fun complete(id: Long, uri: String, name: String, size: Long)

    /** After a crash or process death, anything RUNNING can't really be running. */
    @Query("UPDATE downloads SET status = 'PAUSED' WHERE status = 'RUNNING'")
    suspend fun markInterruptedAsPaused()

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED','FAILED','CANCELED')")
    suspend fun clearFinished()
}

@Database(entities = [DownloadEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloads(): DownloadDao

    companion object {
        /** Keeps the user's download history when upgrading from v1. */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN extra TEXT")
            }
        }
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN errorDetail TEXT")
            }
        }
    }
}
