package com.clipstrip.app.data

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

/** Text is the primary key, so re-copying the same text REPLACEs the row (moves it to the top). */
@Entity(tableName = "clips")
data class ClipEntity(@PrimaryKey val text: String, val createdAt: Long)

@Dao
interface ClipDao {
    @Query("SELECT * FROM clips ORDER BY createdAt DESC LIMIT :n")
    suspend fun latest(n: Int): List<ClipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: ClipEntity)

    /** FIFO eviction: keep only the newest [n] rows. */
    @Query("DELETE FROM clips WHERE text NOT IN (SELECT text FROM clips ORDER BY createdAt DESC LIMIT :n)")
    suspend fun trim(n: Int)

    @Query("DELETE FROM clips WHERE text = :t")
    suspend fun delete(t: String)

    @Query("DELETE FROM clips")
    suspend fun clear()
}

@Database(entities = [ClipEntity::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): ClipDao

    companion object {
        fun create(ctx: Context): AppDb =
            Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "clips.db").build()
    }
}
