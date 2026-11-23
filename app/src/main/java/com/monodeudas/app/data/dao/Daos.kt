package com.monodeudas.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.ExchangeRateEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    fun observeById(id: Long): Flow<DebtEntity?>

    @Query("SELECT * FROM debts ORDER BY id")
    suspend fun getAll(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getById(id: Long): DebtEntity?

    @Insert
    suspend fun insert(debt: DebtEntity): Long

    @Update
    suspend fun update(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM debts")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(debts: List<DebtEntity>)
}

@Dao
interface InstallmentDao {
    @Query("SELECT * FROM installments ORDER BY debtId, number")
    fun observeAll(): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments WHERE debtId = :debtId ORDER BY number")
    fun observeForDebt(debtId: Long): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments ORDER BY debtId, number")
    suspend fun getAll(): List<InstallmentEntity>

    @Query("SELECT * FROM installments WHERE debtId = :debtId ORDER BY number")
    suspend fun getForDebt(debtId: Long): List<InstallmentEntity>

    @Query("SELECT * FROM installments WHERE id = :id")
    suspend fun getById(id: Long): InstallmentEntity?

    @Insert
    suspend fun insertAll(installments: List<InstallmentEntity>)

    @Update
    suspend fun update(installment: InstallmentEntity)

    /** Al editar una deuda solo se rehace lo que todavía no se pagó. */
    @Query("DELETE FROM installments WHERE debtId = :debtId AND paidCents IS NULL")
    suspend fun deleteUnpaidForDebt(debtId: Long)

    @Query("DELETE FROM installments")
    suspend fun deleteAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE debtId = :debtId ORDER BY date DESC, id DESC")
    fun observeForDebt(debtId: Long): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY id")
    suspend fun getAll(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE debtId = :debtId ORDER BY id")
    suspend fun getForDebt(debtId: Long): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun getById(id: Long): PaymentEntity?

    @Insert
    suspend fun insert(payment: PaymentEntity): Long

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM payments WHERE installmentId = :installmentId")
    suspend fun deleteForInstallment(installmentId: Long)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(payments: List<PaymentEntity>)
}

@Dao
interface ExchangeRateDao {
    @Query("SELECT * FROM exchange_rates ORDER BY currency")
    fun observeAll(): Flow<List<ExchangeRateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rate: ExchangeRateEntity)

    @Query("DELETE FROM exchange_rates WHERE currency = :currency")
    suspend fun delete(currency: String)

    @Query("SELECT * FROM exchange_rates ORDER BY currency")
    suspend fun getAll(): List<ExchangeRateEntity>

    @Query("DELETE FROM exchange_rates")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(rates: List<ExchangeRateEntity>)
}
