package com.monodeudas.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.monodeudas.app.domain.Cycle
import com.monodeudas.app.domain.CycleUnit
import com.monodeudas.app.domain.DebtMode
import com.monodeudas.app.domain.DebtStatus
import com.monodeudas.app.domain.DebtType
import com.monodeudas.app.domain.InstallmentState
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Los montos son centavos; las fechas, LocalDate.toEpochDay(); los enums se guardan por nombre. */
@Serializable
@Entity(tableName = "debts", indices = [Index("status")])
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** A quién se le debe (banco, persona, comercio). Puede estar vacío. */
    val creditor: String = "",
    val type: DebtType = DebtType.OTHER,
    /** Código ISO 4217 de la moneda de la deuda. */
    val currency: String,
    val mode: DebtMode = DebtMode.INSTALLMENTS,
    /** Capital original (lo que se pidió o se debía al empezar). */
    val principalCents: Long,
    val startDate: Long,

    // --- Solo en deudas con cuotas ---
    val installmentCount: Int? = null,
    /** Valor nominal de la cuota, tal como se cargó o calculó; el cronograma real está en `installments`. */
    val installmentCents: Long? = null,
    val firstDueDate: Long? = null,
    val cycleUnit: CycleUnit = CycleUnit.MONTH,
    val cycleEvery: Int = 1,
    /** Tasa nominal anual en puntos básicos (3600 = 36 %); null si se cargó la cuota a mano. */
    val annualRateBp: Int? = null,

    // --- Solo en deudas de saldo libre ---
    /** Fecha objetivo opcional: sirve para recordar. */
    val nextDueDate: Long? = null,

    /** Días de anticipación del aviso propio; null usa el valor general de Ajustes. */
    val remindDaysBefore: Int? = null,
    val note: String = "",
    val status: DebtStatus = DebtStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val statusChangedAt: Long = System.currentTimeMillis(),
) {
    val cycle: Cycle get() = Cycle(cycleUnit, cycleEvery)
}

@Serializable
@Entity(
    tableName = "installments",
    foreignKeys = [
        ForeignKey(DebtEntity::class, parentColumns = ["id"], childColumns = ["debtId"], onDelete = ForeignKey.CASCADE),
    ],
    // Única por (deuda, número): regenerar el cronograma nunca duplica una cuota.
    indices = [Index("debtId", "number", unique = true), Index("dueDate")],
)
data class InstallmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    /** Empieza en 1. */
    val number: Int,
    val dueDate: Long,
    val amountCents: Long,
    /** Null mientras está impaga. */
    val paidDate: Long? = null,
    val paidCents: Long? = null,
) {
    fun toState() = InstallmentState(id, number, LocalDate.ofEpochDay(dueDate), amountCents, paidCents)
}

/**
 * Todo pago hecho, sea de una cuota o a una deuda de saldo libre: es el historial y la base de las
 * estadísticas. Guarda su propio monto para que editar la deuda no reescriba lo ya pagado.
 */
@Serializable
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(DebtEntity::class, parentColumns = ["id"], childColumns = ["debtId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(InstallmentEntity::class, parentColumns = ["id"], childColumns = ["installmentId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("debtId"), Index("installmentId"), Index("date")],
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val installmentId: Long? = null,
    val date: Long,
    val amountCents: Long,
    val note: String = "",
)

/** Tipo de cambio manual: cuántas millonésimas de moneda principal vale una unidad de [currency]. */
@Serializable
@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey val currency: String,
    val microsPerUnit: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)
