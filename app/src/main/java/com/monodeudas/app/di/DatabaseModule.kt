package com.monodeudas.app.di

import android.content.Context
import androidx.room.Room
import com.monodeudas.app.data.dao.DebtDao
import com.monodeudas.app.data.dao.ExchangeRateDao
import com.monodeudas.app.data.dao.InstallmentDao
import com.monodeudas.app.data.dao.PaymentDao
import com.monodeudas.app.data.db.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    // Sin fallbackToDestructiveMigration: acá está el historial de pagos que el usuario no debe perder.
    // Cuando el esquema cambie hay que escribir la Migration a mano.
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides fun debtDao(db: AppDatabase): DebtDao = db.debtDao()
    @Provides fun installmentDao(db: AppDatabase): InstallmentDao = db.installmentDao()
    @Provides fun paymentDao(db: AppDatabase): PaymentDao = db.paymentDao()
    @Provides fun exchangeRateDao(db: AppDatabase): ExchangeRateDao = db.exchangeRateDao()
}
