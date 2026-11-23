package com.monodeudas.app.data.repository

import androidx.room.withTransaction
import com.monodeudas.app.data.DebtData
import com.monodeudas.app.data.dao.DebtDao
import com.monodeudas.app.data.dao.InstallmentDao
import com.monodeudas.app.data.dao.PaymentDao
import com.monodeudas.app.data.db.AppDatabase
import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.entity.InstallmentEntity
import com.monodeudas.app.data.entity.PaymentEntity
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.PlannedInstallment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Pago recién registrado: [id] sirve para deshacerlo y [settled] avisa que con él la deuda quedó saldada. */
data class AddedPayment(val id: Long, val settled: Boolean)

@Singleton
class DebtRepository @Inject constructor(
    private val db: AppDatabase,
    private val debts: DebtDao,
    private val installments: InstallmentDao,
    private val payments: PaymentDao,
) {
    fun observeAll(): Flow<List<DebtData>> =
        combine(debts.observeAll(), installments.observeAll(), payments.observeAll()) { ds, ins, pays ->
            val insByDebt = ins.groupBy { it.debtId }
            val paysByDebt = pays.groupBy { it.debtId }
            ds.map { DebtData(it, insByDebt[it.id].orEmpty(), paysByDebt[it.id].orEmpty()) }
        }

    /** null si la deuda no existe (por ejemplo, recién eliminada). */
    fun observe(id: Long): Flow<DebtData?> =
        combine(debts.observeById(id), installments.observeForDebt(id), payments.observeForDebt(id)) { d, ins, pays ->
            d?.let { DebtData(it, ins, pays) }
        }

    suspend fun getAll(): List<DebtData> {
        val ins = installments.getAll().groupBy { it.debtId }
        val pays = payments.getAll().groupBy { it.debtId }
        return debts.getAll().map { DebtData(it, ins[it.id].orEmpty(), pays[it.id].orEmpty()) }
    }

    suspend fun get(id: Long): DebtData? = debts.getById(id)?.let {
        DebtData(it, installments.getForDebt(id), payments.getForDebt(id))
    }

    /**
     * Guarda la deuda. En una deuda con cuotas, [schedule] es el cronograma completo: las cuotas ya pagadas
     * se conservan tal cual y solo se rehacen las impagas. Devuelve el id.
     */
    suspend fun save(debt: DebtEntity, schedule: List<PlannedInstallment> = emptyList()): Long = db.withTransaction {
        val id = if (debt.id == 0L) debts.insert(debt) else debt.id.also { debts.update(debt) }
        if (debt.mode == DebtMode.INSTALLMENTS) {
            val paidNumbers = installments.getForDebt(id).filter { it.paidCents != null }.map { it.number }.toSet()
            installments.deleteUnpaidForDebt(id)
            installments.insertAll(
                schedule.filter { it.number !in paidNumbers }
                    .map { InstallmentEntity(debtId = id, number = it.number, dueDate = it.dueDate.toEpochDay(), amountCents = it.amountCents) },
            )
        }
        syncStatus(id, reactivate = false)
        id
    }

    /** Paga una cuota. Devuelve true si con este pago la deuda quedó saldada. */
    suspend fun payInstallment(installmentId: Long, date: LocalDate, amountCents: Long, note: String = ""): Boolean = db.withTransaction {
        val installment = installments.getById(installmentId) ?: return@withTransaction false
        if (installment.paidCents != null) return@withTransaction false
        installments.update(installment.copy(paidDate = date.toEpochDay(), paidCents = amountCents))
        payments.insert(PaymentEntity(debtId = installment.debtId, installmentId = installmentId, date = date.toEpochDay(), amountCents = amountCents, note = note))
        syncStatus(installment.debtId, reactivate = false)
    }

    suspend fun undoInstallmentPayment(installmentId: Long) = db.withTransaction {
        val installment = installments.getById(installmentId) ?: return@withTransaction
        payments.deleteForInstallment(installmentId)
        installments.update(installment.copy(paidDate = null, paidCents = null))
        syncStatus(installment.debtId, reactivate = true)
    }

    /** Pago suelto a una deuda de saldo libre. */
    suspend fun addPayment(debtId: Long, date: LocalDate, amountCents: Long, note: String = ""): AddedPayment = db.withTransaction {
        val id = payments.insert(PaymentEntity(debtId = debtId, date = date.toEpochDay(), amountCents = amountCents, note = note))
        AddedPayment(id, syncStatus(debtId, reactivate = false))
    }

    /** Borra un pago; si era de una cuota, la cuota vuelve a quedar impaga. */
    suspend fun deletePayment(paymentId: Long) = db.withTransaction {
        val payment = payments.getById(paymentId) ?: return@withTransaction
        val installmentId = payment.installmentId
        if (installmentId != null) {
            undoInstallmentPayment(installmentId)
        } else {
            payments.delete(paymentId)
            syncStatus(payment.debtId, reactivate = true)
        }
    }

    suspend fun setStatus(debtId: Long, status: DebtStatus) {
        val debt = debts.getById(debtId) ?: return
        if (debt.status != status) debts.update(debt.copy(status = status, statusChangedAt = System.currentTimeMillis()))
    }

    /** Elimina la deuda con todo su historial y devuelve lo borrado para poder deshacer. */
    suspend fun delete(id: Long): DebtData? = db.withTransaction {
        val data = get(id) ?: return@withTransaction null
        debts.delete(id)
        data
    }

    /** Vuelve a insertar una deuda eliminada, con los mismos ids (deshacer). */
    suspend fun restore(data: DebtData) = db.withTransaction {
        debts.insertAll(listOf(data.debt))
        installments.insertAll(data.installments)
        payments.insertAll(data.payments)
    }

    /**
     * Pone la deuda en el estado que le corresponde según lo pagado: saldada si no queda nada. Una deuda
     * saldada vuelve a activa solo si [reactivate] (al borrar un pago); una archivada no se toca.
     * Devuelve true si la deuda acaba de quedar saldada.
     */
    private suspend fun syncStatus(debtId: Long, reactivate: Boolean): Boolean {
        val debt = debts.getById(debtId) ?: return false
        if (debt.status == DebtStatus.ARCHIVED) return false
        val settled = DebtData(debt, installments.getForDebt(debtId), payments.getForDebt(debtId)).progress(LocalDate.now()).isSettled
        val target = when {
            settled -> DebtStatus.PAID_OFF
            reactivate && debt.status == DebtStatus.PAID_OFF -> DebtStatus.ACTIVE
            else -> debt.status
        }
        if (target == debt.status) return false
        debts.update(debt.copy(status = target, statusChangedAt = System.currentTimeMillis()))
        return target == DebtStatus.PAID_OFF
    }
}
