package cz.opicebot.akvarko.data.db

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "aquariums")
data class Aquarium(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val volumeL: Int,
    val waterType: String = "TROPICAL",   // TROPICAL | COLD
    val targetTemp: Double? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "stock",
    foreignKeys = [ForeignKey(entity = Aquarium::class, parentColumns = ["id"], childColumns = ["aquariumId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("aquariumId")],
)
data class StockEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val aquariumId: Long,
    val speciesId: String,
    val count: Int,
    val addedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "ADULT") val stage: String = "ADULT",   // ADULT | JUV
)

@Entity(
    tableName = "feed_times",
    foreignKeys = [ForeignKey(entity = Aquarium::class, parentColumns = ["id"], childColumns = ["aquariumId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("aquariumId")],
)
data class FeedTime(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val aquariumId: Long,
    val minuteOfDay: Int,          // 11:00 = 660
    val daysMask: Int = ALL_DAYS,  // bit 0 = pondělí … bit 6 = neděle
    val enabled: Boolean = true,
    @ColumnInfo(defaultValue = "0") val everyDays: Int = 0,   // 0 = dny v týdnu, 2–14 = každých N dní
    @ColumnInfo(defaultValue = "0") val anchorDay: Long = 0,  // LocalDate.toEpochDay() nejbližšího dne krmení v cyklu (dřív se nepřipomíná)
) {
    companion object {
        const val ALL_DAYS = 0b1111111

        /** Přibližná maska dnů pro intervalový čas (kvůli starším verzím při sdílení). */
        fun approxMask(everyDays: Int): Int = when {
            everyDays == 2 -> 0b1010101 // po, st, pá, ne
            everyDays == 3 -> 0b0001001 // po, čt
            everyDays == 4 -> 0b0010001 // po, pá
            else -> 0b0000001           // po
        }
    }
}

@Entity(
    tableName = "feed_log",
    foreignKeys = [ForeignKey(entity = Aquarium::class, parentColumns = ["id"], childColumns = ["aquariumId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("aquariumId")],
)
data class FeedLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val aquariumId: Long,
    val at: Long = System.currentTimeMillis(),
    val action: String,   // FED | SNOOZED | DISMISSED | SKIPPED
)

@Dao
interface AquariumDao {
    @Query("SELECT * FROM aquariums ORDER BY createdAt")
    fun observeAll(): Flow<List<Aquarium>>

    @Query("SELECT * FROM aquariums WHERE id = :id")
    fun observe(id: Long): Flow<Aquarium?>

    @Query("SELECT * FROM aquariums WHERE id = :id")
    suspend fun get(id: Long): Aquarium?

    @Insert
    suspend fun insert(a: Aquarium): Long

    @Update
    suspend fun update(a: Aquarium)

    @Delete
    suspend fun delete(a: Aquarium)

    // --- osádka
    @Query("SELECT * FROM stock WHERE aquariumId = :aquariumId ORDER BY addedAt")
    fun observeStock(aquariumId: Long): Flow<List<StockEntry>>

    @Query("SELECT * FROM stock")
    fun observeAllStock(): Flow<List<StockEntry>>

    @Query("SELECT * FROM stock WHERE aquariumId = :aquariumId")
    suspend fun stock(aquariumId: Long): List<StockEntry>

    /** Řádky osádky s daným druhem ve všech akváriích (vlastní druh → zveřejněný). */
    @Query("SELECT * FROM stock WHERE speciesId = :speciesId")
    suspend fun stockOfSpecies(speciesId: String): List<StockEntry>

    @Query("UPDATE stock SET speciesId = :to WHERE speciesId = :from")
    suspend fun replaceSpecies(from: String, to: String)

    @Insert
    suspend fun insertStock(s: StockEntry): Long

    @Update
    suspend fun updateStock(s: StockEntry)

    @Delete
    suspend fun deleteStock(s: StockEntry)

    // --- krmení
    @Query("SELECT * FROM feed_times WHERE aquariumId = :aquariumId ORDER BY minuteOfDay")
    fun observeFeedTimes(aquariumId: Long): Flow<List<FeedTime>>

    @Query("SELECT * FROM feed_times")
    fun observeAllFeedTimes(): Flow<List<FeedTime>>

    @Query("SELECT * FROM feed_times WHERE aquariumId = :aquariumId")
    suspend fun feedTimes(aquariumId: Long): List<FeedTime>

    @Query("SELECT * FROM feed_times")
    suspend fun allFeedTimes(): List<FeedTime>

    @Query("SELECT * FROM feed_times WHERE id = :id")
    suspend fun feedTime(id: Long): FeedTime?

    @Insert
    suspend fun insertFeedTime(f: FeedTime): Long

    @Update
    suspend fun updateFeedTime(f: FeedTime)

    @Delete
    suspend fun deleteFeedTime(f: FeedTime)

    @Query("DELETE FROM feed_times WHERE aquariumId = :aquariumId")
    suspend fun deleteFeedTimes(aquariumId: Long)

    // --- historie krmení
    @Query("SELECT * FROM feed_log WHERE aquariumId = :aquariumId ORDER BY at DESC LIMIT :limit")
    fun observeLog(aquariumId: Long, limit: Int = 30): Flow<List<FeedLog>>

    @Query("SELECT * FROM feed_log WHERE action = 'FED' ORDER BY at DESC")
    fun observeFedLog(): Flow<List<FeedLog>>

    @Query("SELECT * FROM feed_log WHERE aquariumId = :aquariumId AND action = 'FED' ORDER BY at DESC LIMIT 1")
    suspend fun lastFed(aquariumId: Long): FeedLog?

    @Insert
    suspend fun insertLog(l: FeedLog): Long
}

@Database(entities = [Aquarium::class, StockEntry::class, FeedTime::class, FeedLog::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AquariumDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "akvarko.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE feed_times ADD COLUMN everyDays INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE feed_times ADD COLUMN anchorDay INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stock ADD COLUMN stage TEXT NOT NULL DEFAULT 'ADULT'")
            }
        }
    }
}
