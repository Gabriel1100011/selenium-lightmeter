package com.selenium.lightmeter.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "film_rolls")
data class FilmRollEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val filmStock: String,
    val boxIso: Int,
    val ratedIso: Int,
    val formatKey: String,
    val maxFrames: Int,
    val cameraBody: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val isArchived: Boolean = false
)

@Entity(
    tableName = "logged_frames",
    foreignKeys = [
        ForeignKey(
            entity = FilmRollEntity::class,
            parentColumns = ["id"],
            childColumns = ["rollId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["rollId"])]
)
data class LoggedFrameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rollId: Long,
    val frameNumber: Int,
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val ev100: Double,
    val meteringMode: String,
    val iso: Int,
    val apertureLabel: String,
    val shutterLabel: String,
    val exposureCompEv: Double = 0.0,
    val reciprocitySeconds: Double? = null,
    val focalLengthMm: Int? = null,
    val notes: String = "",
    val referencePhotoPath: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Entity(tableName = "manual_flashes")
data class ManualFlashEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val guideNumberIso100Meters: Double,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class FilmRollWithCount(
    @Embedded val roll: FilmRollEntity,
    val frameCount: Int
)

@Dao
interface FilmNotebookDao {

    @Query(
        """
        SELECT r.*, COUNT(f.id) AS frameCount
        FROM film_rolls r
        LEFT JOIN logged_frames f ON r.id = f.rollId
        GROUP BY r.id
        ORDER BY r.isArchived ASC, r.createdAtEpochMs DESC
        """
    )
    fun observeRollsWithCounts(): Flow<List<FilmRollWithCount>>

    @Query("SELECT * FROM film_rolls WHERE id = :rollId LIMIT 1")
    suspend fun getRollById(rollId: Long): FilmRollEntity?

    @Query("SELECT * FROM logged_frames WHERE rollId = :rollId ORDER BY frameNumber DESC, timestampEpochMs DESC")
    fun observeFramesForRoll(rollId: Long): Flow<List<LoggedFrameEntity>>

    @Query("SELECT * FROM logged_frames WHERE rollId = :rollId ORDER BY frameNumber ASC, timestampEpochMs ASC")
    suspend fun getFramesForRollAsc(rollId: Long): List<LoggedFrameEntity>

    @Query("SELECT COALESCE(MAX(frameNumber), 0) FROM logged_frames WHERE rollId = :rollId")
    suspend fun getMaxFrameNumber(rollId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoll(roll: FilmRollEntity): Long

    @Update
    suspend fun updateRoll(roll: FilmRollEntity)

    @Delete
    suspend fun deleteRoll(roll: FilmRollEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFrame(frame: LoggedFrameEntity): Long

    @Update
    suspend fun updateFrame(frame: LoggedFrameEntity)

    @Delete
    suspend fun deleteFrame(frame: LoggedFrameEntity)

    @Query("SELECT * FROM manual_flashes ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeFlashes(): Flow<List<ManualFlashEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlash(flash: ManualFlashEntity): Long

    @Update
    suspend fun updateFlash(flash: ManualFlashEntity)

    @Delete
    suspend fun deleteFlash(flash: ManualFlashEntity)
}

@Database(
    entities = [FilmRollEntity::class, LoggedFrameEntity::class, ManualFlashEntity::class],
    version = 2,
    exportSchema = false
)
abstract class SeleniumDatabase : RoomDatabase() {
    abstract fun filmNotebookDao(): FilmNotebookDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_flashes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `guideNumberIso100Meters` REAL NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): SeleniumDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SeleniumDatabase::class.java,
                "selenium_notebook.db"
            ).addMigrations(MIGRATION_1_2).build()
    }
}
