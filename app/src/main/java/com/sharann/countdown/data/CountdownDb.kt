package com.sharann.countdown.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.sharann.countdown.domain.Accent
import com.sharann.countdown.domain.Countdown
import com.sharann.countdown.domain.DisplayUnits
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val title: String,
    val targetAt: Long,
    val createdAt: Long,
    val accent: Accent,
    @Embedded(prefix = "show_") val units: DisplayUnitsColumns,
    val pinned: Boolean,
) {
    fun toModel() = Countdown(
        id, title, targetAt, createdAt, accent,
        DisplayUnits(units.days, units.hours, units.minutes, units.seconds), pinned,
    )
}

data class DisplayUnitsColumns(val days: Boolean, val hours: Boolean, val minutes: Boolean, val seconds: Boolean)

fun Countdown.toEntity() = CountdownEntity(
    id, title, targetAt, createdAt, accent,
    DisplayUnitsColumns(units.days, units.hours, units.minutes, units.seconds), pinned,
)

@Dao
interface CountdownDao {
    @Query("SELECT * FROM countdowns ORDER BY pinned DESC, targetAt ASC")
    fun observeAll(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdowns WHERE id = :id")
    fun observe(id: Long): Flow<CountdownEntity?>

    @Query("SELECT * FROM countdowns WHERE id = :id")
    suspend fun get(id: Long): CountdownEntity?

    /** Returns the new row id on insert and -1 on update. */
    @Upsert suspend fun upsert(entity: CountdownEntity): Long

    @Query("DELETE FROM countdowns WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [CountdownEntity::class], version = 1, exportSchema = false)
abstract class CountdownDb : RoomDatabase() {
    abstract fun dao(): CountdownDao

    companion object {
        fun create(context: Context): CountdownDb =
            Room.databaseBuilder(context, CountdownDb::class.java, "countdown.db").build()
    }
}
