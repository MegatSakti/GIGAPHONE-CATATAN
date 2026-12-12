package com.megatsakti.gigaphonebridge

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Dao
interface PendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(mutation: PendingMutation): Long

    @Query("SELECT * FROM pending_mutations ORDER BY transactionAt")
    suspend fun getPending(): List<PendingMutation>

    @Query("DELETE FROM pending_mutations WHERE mutationId = :mutationId")
    suspend fun delete(mutationId: String)
}

@Database(entities = [PendingMutation::class], version = 1, exportSchema = false)
abstract class BridgeDatabase : RoomDatabase() {
    abstract fun pendingMutationDao(): PendingMutationDao

    companion object {
        @Volatile
        private var instance: BridgeDatabase? = null

        fun get(context: Context): BridgeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BridgeDatabase::class.java,
                    "gigaphone-bridge.db"
                ).build().also { instance = it }
            }
    }
}
