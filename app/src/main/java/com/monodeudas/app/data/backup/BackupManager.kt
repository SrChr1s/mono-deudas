package com.monodeudas.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.monodeudas.app.data.db.AppDatabase
import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.ExchangeRateEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import com.monodeudas.app.data.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupFile(
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long,
    /** Las cotizaciones están expresadas en esta moneda, así que viaja con ellas. */
    val mainCurrency: String? = null,
    val debts: List<DebtEntity>,
    val installments: List<InstallmentEntity>,
    val payments: List<PaymentEntity>,
    val exchangeRates: List<ExchangeRateEntity>,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

class InvalidBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun exportJson(uri: Uri) = withContext(Dispatchers.IO) {
        val main = settings.settings.first().mainCurrency
        val backup = db.withTransaction {
            BackupFile(
                exportedAt = System.currentTimeMillis(),
                mainCurrency = main,
                debts = db.debtDao().getAll(),
                installments = db.installmentDao().getAll(),
                payments = db.paymentDao().getAll(),
                exchangeRates = db.exchangeRateDao().getAll(),
            )
        }
        write(uri, json.encodeToString(BackupFile.serializer(), backup))
    }

    suspend fun exportCsv(uri: Uri) = withContext(Dispatchers.IO) {
        val rows = db.withTransaction {
            val debts = db.debtDao().getAll().associateBy { it.id }
            val installments = db.installmentDao().getAll().associateBy { it.id }
            db.paymentDao().getAll().sortedBy { it.date }.map { p ->
                val debt = debts[p.debtId]
                CsvPayment(
                    date = LocalDate.ofEpochDay(p.date),
                    debt = debt?.name.orEmpty(),
                    creditor = debt?.creditor.orEmpty(),
                    installment = p.installmentId?.let { installments[it]?.number },
                    amountCents = p.amountCents,
                    currency = debt?.currency.orEmpty(),
                )
            }
        }
        write(uri, BackupCsv.toCsv(rows))
    }

    /** Reemplaza todos los datos. Si algo falla, la transacción se revierte y no se pierde nada. */
    suspend fun importJson(uri: Uri) = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            ?: throw InvalidBackupException("No se pudo leer el archivo")
        val backup = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            throw InvalidBackupException("El archivo no es un backup válido de Mono Deudas", e)
        }
        if (backup.version != BackupFile.CURRENT_VERSION) {
            throw InvalidBackupException("Versión de backup no soportada: ${backup.version}")
        }
        try {
            db.withTransaction {
                // Orden seguro respecto de las claves foráneas: primero los hijos al borrar, los padres al insertar.
                db.paymentDao().deleteAll()
                db.installmentDao().deleteAll()
                db.debtDao().deleteAll()
                db.exchangeRateDao().deleteAll()
                db.debtDao().insertAll(backup.debts)
                db.installmentDao().insertAll(backup.installments)
                db.paymentDao().insertAll(backup.payments)
                db.exchangeRateDao().insertAll(backup.exchangeRates)
            }
        } catch (e: Exception) {
            throw InvalidBackupException("El backup tiene datos inconsistentes", e)
        }
        backup.mainCurrency?.let { settings.setMainCurrency(it) }
    }

    private fun write(uri: Uri, content: String) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw InvalidBackupException("No se pudo escribir el archivo")
        out.use { it.write(content.encodeToByteArray()) }
    }
}
