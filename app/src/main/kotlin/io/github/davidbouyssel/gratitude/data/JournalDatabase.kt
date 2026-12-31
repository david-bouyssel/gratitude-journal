package io.github.davidbouyssel.gratitude.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import io.github.davidbouyssel.gratitude.domain.LabelKind
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity(tableName = "label")
data class LabelEntity(
    @PrimaryKey val id: String,
    val kind: LabelKind,
    @ColumnInfo(name = "custom_name") val customName: String?,
    val hidden: Boolean,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

@Entity(
    tableName = "gratitude",
    foreignKeys = [
        ForeignKey(LabelEntity::class, parentColumns = ["id"], childColumns = ["recipient_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(LabelEntity::class, parentColumns = ["id"], childColumns = ["category_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index("date", "position", unique = true),
        Index("recipient_id"),
        Index("category_id"),
    ],
)
data class GratitudeEntity(
    @PrimaryKey val id: String,
    val date: LocalDate,
    val position: Int,
    @ColumnInfo(name = "recipient_id") val recipientId: String,
    val text: String,
    @ColumnInfo(name = "category_id") val categoryId: String?,
)

data class DayCount(val date: LocalDate, val count: Int)

class Converters {
    @TypeConverter
    fun toEpochDay(date: LocalDate): Long = date.toEpochDay()

    @TypeConverter
    fun toDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM gratitude WHERE date = :date ORDER BY position")
    fun observeDay(date: LocalDate): Flow<List<GratitudeEntity>>

    @Query("SELECT date, COUNT(*) AS count FROM gratitude WHERE date BETWEEN :from AND :to GROUP BY date")
    fun observeCounts(from: LocalDate, to: LocalDate): Flow<List<DayCount>>

    @Query("SELECT * FROM gratitude ORDER BY date, position")
    fun observeAll(): Flow<List<GratitudeEntity>>

    @Query("SELECT * FROM gratitude ORDER BY date, position")
    suspend fun allGratitudes(): List<GratitudeEntity>

    @Query("SELECT COUNT(*) FROM gratitude WHERE date = :date")
    suspend fun countOn(date: LocalDate): Int

    @Insert
    suspend fun insertGratitudes(gratitudes: List<GratitudeEntity>)

    @Query("DELETE FROM gratitude WHERE date = :date")
    suspend fun deleteDay(date: LocalDate)

    @Query("DELETE FROM gratitude")
    suspend fun deleteAllGratitudes()

    @Query("SELECT * FROM label ORDER BY kind, custom_name IS NOT NULL, sort_order, custom_name COLLATE NOCASE")
    fun observeLabels(): Flow<List<LabelEntity>>

    @Query("SELECT * FROM label ORDER BY kind, custom_name IS NOT NULL, sort_order, custom_name COLLATE NOCASE")
    suspend fun allLabels(): List<LabelEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLabels(labels: List<LabelEntity>)

    @Query("UPDATE label SET hidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    /** Built-in labels keep their translated name: only custom ones can be renamed. */
    @Query("UPDATE label SET custom_name = :name WHERE id = :id AND custom_name IS NOT NULL")
    suspend fun rename(id: String, name: String)

    /** Deletes a custom label only while no gratitude uses it. Returns the number of rows deleted. */
    @Query(
        """DELETE FROM label WHERE id = :id AND custom_name IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM gratitude WHERE recipient_id = :id OR category_id = :id)""",
    )
    suspend fun deleteUnusedCustom(id: String): Int

    @Query("DELETE FROM label")
    suspend fun deleteAllLabels()

    @Query("SELECT recipient_id FROM gratitude UNION SELECT category_id FROM gratitude WHERE category_id IS NOT NULL")
    fun observeUsedLabelIds(): Flow<List<String>>
}

@Database(entities = [GratitudeEntity::class, LabelEntity::class], version = 1)
@TypeConverters(Converters::class)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun dao(): JournalDao
}
