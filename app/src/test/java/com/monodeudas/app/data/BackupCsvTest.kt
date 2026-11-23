package com.monodeudas.app.data

import com.monodeudas.app.data.backup.BackupCsv
import com.monodeudas.app.data.backup.CsvPayment
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BackupCsvTest {
    private val date = LocalDate.of(2026, 11, 5)

    @Test fun `centavos a decimal con punto y dos cifras`() {
        assertEquals("15.99", BackupCsv.centsToDecimal(1599))
        assertEquals("0.05", BackupCsv.centsToDecimal(5))
        assertEquals("25000.00", BackupCsv.centsToDecimal(2_500_000))
        assertEquals("-1.50", BackupCsv.centsToDecimal(-150))
    }

    @Test fun `el csv tiene encabezado y una fila por pago`() {
        val csv = BackupCsv.toCsv(listOf(CsvPayment(date, "Crédito auto", "Banco Nación", 3, 15_999_00, "ARS")))
        assertEquals("fecha,deuda,acreedor,cuota,monto,moneda\n2026-11-05,Crédito auto,Banco Nación,3,15999.00,ARS\n", csv)
    }

    @Test fun `sin pagos solo queda el encabezado`() {
        assertEquals("fecha,deuda,acreedor,cuota,monto,moneda\n", BackupCsv.toCsv(emptyList()))
    }

    @Test fun `un pago suelto deja la cuota vacia y un acreedor vacio tambien`() {
        val csv = BackupCsv.toCsv(listOf(CsvPayment(date, "Amigo", "", null, 100, "ARS")))
        assertEquals("2026-11-05,Amigo,,,1.00,ARS", csv.lines()[1])
    }

    @Test fun `escapa comas, comillas y saltos de linea`() {
        assertEquals("\"Uno, dos\"", BackupCsv.csvField("Uno, dos"))
        assertEquals("\"Dice \"\"hola\"\"\"", BackupCsv.csvField("Dice \"hola\""))
        assertEquals("\"a\nb\"", BackupCsv.csvField("a\nb"))
        assertEquals("simple", BackupCsv.csvField("simple"))
    }

    @Test fun `neutraliza los nombres que una planilla leeria como formula`() {
        assertEquals(BackupCsv.csvField("'=HYPERLINK(\"x\")"), BackupCsv.textField("=HYPERLINK(\"x\")"))
        assertEquals("'+1", BackupCsv.textField("+1"))
        assertEquals("'-1", BackupCsv.textField("-1"))
        assertEquals("'@cmd", BackupCsv.textField("@cmd"))
        assertEquals("Banco", BackupCsv.textField("Banco"))
        assertEquals("", BackupCsv.textField(""))
    }
}
