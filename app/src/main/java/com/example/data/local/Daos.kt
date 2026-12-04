package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserAccountDao {
    @Query("SELECT * FROM user_accounts WHERE email = :email LIMIT 1")
    suspend fun getByEmail(email: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE email = :email LIMIT 1")
    fun observeByEmail(email: String): Flow<UserAccountEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: UserAccountEntity)

    @Update
    suspend fun update(account: UserAccountEntity)
}

@Dao
interface DemoAccountDao {
    @Query("SELECT * FROM demo_accounts WHERE userEmail = :email LIMIT 1")
    fun observeAccount(email: String): Flow<DemoAccountEntity?>

    @Query("SELECT * FROM demo_accounts WHERE userEmail = :email LIMIT 1")
    suspend fun getAccount(email: String): DemoAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: DemoAccountEntity)
}

@Dao
interface TradeDao {
    @Query("SELECT * FROM trades WHERE userEmail = :email ORDER BY openedAtMs DESC")
    fun observeAllTrades(email: String): Flow<List<TradeEntity>>

    @Query("SELECT * FROM trades WHERE userEmail = :email AND status = 'OPEN' ORDER BY openedAtMs DESC")
    suspend fun getOpenTrades(email: String): List<TradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(trade: TradeEntity): Long

    @Update
    suspend fun update(trade: TradeEntity)

    @Update
    suspend fun updateAll(trades: List<TradeEntity>)

    @Query("DELETE FROM trades WHERE userEmail = :email")
    suspend fun deleteAllForUser(email: String)
}

@Dao
interface RiskSettingsDao {
    @Query("SELECT * FROM risk_settings WHERE userEmail = :email LIMIT 1")
    fun observe(email: String): Flow<RiskSettingsEntity?>

    @Query("SELECT * FROM risk_settings WHERE userEmail = :email LIMIT 1")
    suspend fun get(email: String): RiskSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: RiskSettingsEntity)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE userEmail = :email LIMIT 1")
    fun observe(email: String): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE userEmail = :email LIMIT 1")
    suspend fun get(email: String): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AppSettingsEntity)
}
