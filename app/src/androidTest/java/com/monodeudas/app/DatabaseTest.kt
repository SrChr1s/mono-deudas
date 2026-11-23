package com.monodeudas.app

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.monodeudas.app.data.db.AppDatabase
import com.monodeudas.app.data.entity.DebtEntity
import com.monodeudas.app.data.repository.DebtRepository
import com.monodeudas.app.domain.Cycle
import com.monodeudas.app.domain.CycleUnit
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.buildSchedule
import com.monodeudas.app.domain.installmentAmounts
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class DatabaseTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: DebtRepository

    private val today = LocalDate.of(2026, 11, 23)
    private val monthly = Cycle(CycleUnit.MONTH)

    @Before fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repo = DebtRepository(db, db.debtDao(), db.installmentDao(), db.paymentDao())
    }

    @After fun tearDown() = db.close()

    private fun installmentsDebt(count: Int = 3, cuota: Long = 1000) = DebtEntity(
        name = "Crédito", currency = "ARS", mode = DebtMode.INSTALLMENTS,
        principalCents = cuota * count, startDate = today.toEpochDay(),
        installmentCount = count, installmentCents = cuota, firstDueDate = today.toEpochDay(),
    )

    private fun scheduleFor(count: Int = 3, cuota: Long = 1000) =
        buildSchedule(today, monthly, installmentAmounts(cuota * count, count, cuota, null, monthly))

    private fun freeDebt(principal: Long = 10_000) =
        DebtEntity(name = "Amigo", currency = "ARS", mode = DebtMode.FREE, principalCents = principal, startDate = today.toEpochDay())

    @Test fun `guardar una deuda con cuotas crea el cronograma`() = runBlocking {
        val id = repo.save(installmentsDebt(), scheduleFor())
        val data = repo.get(id)!!
        assertEquals(listOf(1, 2, 3), data.installments.map { it.number })
        assertEquals(today.plusMonths(1).toEpochDay(), data.installments[1].dueDate)
        assertEquals(DebtStatus.ACTIVE, data.debt.status)
    }

    @Test fun `pagar una cuota registra el pago y no se puede pagar dos veces`() = runBlocking {
        val id = repo.save(installmentsDebt(), scheduleFor())
        val first = repo.get(id)!!.installments.first()
        repo.payInstallment(first.id, today, 1000)
        repo.payInstallment(first.id, today, 1000)
        val data = repo.get(id)!!
        assertEquals(1, data.payments.size)
        assertEquals(1000L, data.installments.first().paidCents)
        assertEquals(2000L, data.progress(today).remainingCents)
    }

    @Test fun `pagar la ultima cuota salda la deuda y deshacer la reactiva`() = runBlocking {
        val id = repo.save(installmentsDebt(count = 2), scheduleFor(count = 2))
        val (a, b) = repo.get(id)!!.installments
        assertFalse(repo.payInstallment(a.id, today, 1000))
        assertTrue(repo.payInstallment(b.id, today, 1000))
        assertEquals(DebtStatus.PAID_OFF, repo.get(id)!!.debt.status)

        repo.undoInstallmentPayment(b.id)
        val after = repo.get(id)!!
        assertEquals(DebtStatus.ACTIVE, after.debt.status)
        assertNull(after.installments.last().paidCents)
        assertEquals(1, after.payments.size)
    }

    @Test fun `editar la deuda conserva las cuotas pagadas y rehace las impagas`() = runBlocking {
        val id = repo.save(installmentsDebt(), scheduleFor())
        repo.payInstallment(repo.get(id)!!.installments.first().id, today, 1000)

        val edited = repo.get(id)!!.debt.copy(installmentCount = 4, installmentCents = 1500)
        repo.save(edited, scheduleFor(count = 4, cuota = 1500))

        val data = repo.get(id)!!
        assertEquals(listOf(1, 2, 3, 4), data.installments.map { it.number })
        assertEquals(listOf(1000L, 1500L, 1500L, 1500L), data.installments.map { it.amountCents })
        assertEquals(1000L, data.installments.first().paidCents)
        assertEquals(1, data.payments.size)
    }

    @Test fun `un pago suelto reduce el saldo y llegar a cero salda la deuda`() = runBlocking {
        val id = repo.save(freeDebt(10_000))
        val partial = repo.addPayment(id, today, 4_000)
        assertFalse(partial.settled)
        assertEquals(6_000L, repo.get(id)!!.progress(today).remainingCents)

        val last = repo.addPayment(id, today, 6_000)
        assertTrue(last.settled)
        assertEquals(DebtStatus.PAID_OFF, repo.get(id)!!.debt.status)

        repo.deletePayment(last.id)
        assertEquals(DebtStatus.ACTIVE, repo.get(id)!!.debt.status)
    }

    @Test fun `borrar el pago de una cuota la deja impaga`() = runBlocking {
        val id = repo.save(installmentsDebt(), scheduleFor())
        val first = repo.get(id)!!.installments.first()
        repo.payInstallment(first.id, today, 1000)
        repo.deletePayment(repo.get(id)!!.payments.single().id)
        val data = repo.get(id)!!
        assertTrue(data.payments.isEmpty())
        assertNull(data.installments.first().paidCents)
    }

    @Test fun `un archivada no vuelve a activa sola`() = runBlocking {
        val id = repo.save(freeDebt())
        repo.setStatus(id, DebtStatus.ARCHIVED)
        repo.addPayment(id, today, 1_000)
        assertEquals(DebtStatus.ARCHIVED, repo.get(id)!!.debt.status)
    }

    @Test fun `eliminar y restaurar devuelve todo con los mismos ids`() = runBlocking {
        val id = repo.save(installmentsDebt(), scheduleFor())
        repo.payInstallment(repo.get(id)!!.installments.first().id, today, 1000)
        val before = repo.get(id)!!

        val removed = repo.delete(id)
        assertNotNull(removed)
        assertNull(repo.get(id))
        assertTrue(repo.observeAll().first().isEmpty())

        repo.restore(removed!!)
        assertEquals(before, repo.get(id))
    }

    @Test fun `eliminar una deuda borra en cascada cuotas y pagos`() = runBlocking {
        val id = repo.save(installmentsDebt(), scheduleFor())
        repo.payInstallment(repo.get(id)!!.installments.first().id, today, 1000)
        repo.delete(id)
        assertTrue(db.installmentDao().getAll().isEmpty())
        assertTrue(db.paymentDao().getAll().isEmpty())
    }

    @Test fun `observe emite null si la deuda no existe`() = runBlocking {
        assertNull(repo.observe(999).first())
    }
}
