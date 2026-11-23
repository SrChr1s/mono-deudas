package com.monodeudas.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.monodeudas.app.data.dao.DebtDao
import com.monodeudas.app.data.dao.ExchangeRateDao
import com.monodeudas.app.data.dao.InstallmentDao
import com.monodeudas.app.data.dao.PaymentDao
import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.ExchangeRateEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity

@Database(
    entities = [DebtEntity::class, InstallmentEntity::class, PaymentEntity::class, ExchangeRateEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun debtDao(): DebtDao
    abstract fun installmentDao(): InstallmentDao
    abstract fun paymentDao(): PaymentDao
    abstract fun exchangeRateDao(): ExchangeRateDao

    companion object {
        const val NAME = "mono_deudas.db"
    }
}
