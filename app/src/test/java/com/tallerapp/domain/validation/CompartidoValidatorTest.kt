package com.tallerapp.domain.validation

import com.tallerapp.domain.model.BorradorGasto
import com.tallerapp.domain.model.ParteGasto
import com.tallerapp.domain.model.Reparto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompartidoValidatorTest {

    private val orden = listOf(1L, 2L, 3L)

    @Test
    fun `grupo valido con nombre y personas`() {
        assertTrue(CompartidoValidator.nuevoGrupo("Viaje", listOf("Ana", "Beto")).esValido)
    }

    @Test
    fun `grupo sin nombre, sin personas o con nombre largo es invalido`() {
        val errores = CompartidoValidator.nuevoGrupo(" ", emptyList())
        assertNotNull(errores.nombre)
        assertNotNull(errores.participantes)
        assertNotNull(CompartidoValidator.nombreGrupo("x".repeat(51)))
        assertNull(CompartidoValidator.nombreGrupo("x".repeat(50)))
    }

    @Test
    fun `nombre repetido sin distinguir mayusculas ni espacios`() {
        assertNotNull(CompartidoValidator.nuevoGrupo("Viaje", listOf("Ana", " ana ")).participantes)
        assertNotNull(CompartidoValidator.nombreParticipante("BETO", listOf("Ana", "beto")))
        assertNull(CompartidoValidator.nombreParticipante("Caro", listOf("Ana", "beto")))
    }

    private fun borrador(
        monto: Long? = 10_000,
        pagador: Long? = 1,
        concepto: String = "Cena",
        reparto: Reparto = Reparto.IGUAL,
        seleccionados: Set<Long> = orden.toSet(),
        exactos: Map<Long, Long> = emptyMap(),
    ) = BorradorGasto(
        grupoId = 1,
        pagadorId = pagador,
        concepto = concepto,
        montoCentavos = monto,
        fecha = 0,
        reparto = reparto,
        seleccionados = seleccionados,
        montosExactos = exactos,
    )

    @Test
    fun `gasto valido devuelve sus partes`() {
        val (errores, partes) = CompartidoValidator.gasto(borrador(), orden)
        assertTrue(errores.esValido)
        assertEquals(listOf(ParteGasto(1, 3334), ParteGasto(2, 3333), ParteGasto(3, 3333)), partes)
    }

    @Test
    fun `gasto sin concepto, sin pagador ni monto marca cada campo`() {
        val (errores, partes) = CompartidoValidator.gasto(borrador(monto = null, pagador = null, concepto = ""), orden)
        assertFalse(errores.esValido)
        assertNotNull(errores.concepto)
        assertNotNull(errores.pagador)
        assertNotNull(errores.monto)
        // Sin monto no se revisa el reparto: sería repetir el mismo error.
        assertNull(errores.reparto)
        assertTrue(partes.isEmpty())
    }

    @Test
    fun `montos exactos que no suman dicen cuanto falta o sobra`() {
        val falta = CompartidoValidator.gasto(borrador(reparto = Reparto.EXACTO, exactos = mapOf(1L to 6_000L)), orden).first
        assertTrue(falta.reparto!!.startsWith("Falta asignar"))
        val sobra = CompartidoValidator.gasto(
            borrador(reparto = Reparto.EXACTO, exactos = mapOf(1L to 6_000L, 2L to 5_000L)),
            orden,
        ).first
        assertTrue(sobra.reparto!!.startsWith("Sobran"))
    }

    @Test
    fun `pago entre la misma persona o sin monto es invalido`() {
        assertTrue(CompartidoValidator.pago(1, 2, 500, "", orden).esValido)
        assertNotNull(CompartidoValidator.pago(1, 1, 500, "", orden).a)
        assertNotNull(CompartidoValidator.pago(1, 2, 0, "", orden).monto)
        assertNotNull(CompartidoValidator.pago(null, 2, 500, "", orden).de)
        assertNotNull(CompartidoValidator.pago(1, 2, 500, "x".repeat(201), orden).nota)
    }
}
