package com.tallerapp.domain.compartido

import com.tallerapp.domain.model.GastoCompartido
import com.tallerapp.domain.model.PagoCompartido
import com.tallerapp.domain.model.ParteGasto
import com.tallerapp.domain.model.Reparto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Portados de Dividir Gastos (TU-01 a TU-18). Ids: Ana 1, Beto 2, Caro 3. */
class CalculosTest {

    private val ana = 1L
    private val beto = 2L
    private val caro = 3L
    private val orden = listOf(ana, beto, caro)

    private fun partes(vararg pares: Pair<Long, Long>) =
        RepartoResultado.Valido(pares.map { (id, monto) -> ParteGasto(id, monto) })

    // Reparto en partes iguales.

    @Test
    fun `100 entre 3 le da el centavo extra al primero`() {
        assertEquals(partes(ana to 3334, beto to 3333, caro to 3333), RepartoCalculadora.iguales(10_000, orden, orden))
    }

    @Test
    fun `division exacta da partes iguales`() {
        assertEquals(partes(ana to 3000, beto to 3000, caro to 3000), RepartoCalculadora.iguales(9_000, orden, orden))
    }

    @Test
    fun `monto menor que la cantidad de personas no se puede dividir`() {
        assertEquals(RepartoResultado.Invalido(ErrorReparto.MONTO_MUY_CHICO), RepartoCalculadora.iguales(2, orden, orden))
        assertEquals(partes(ana to 1, beto to 1, caro to 1), RepartoCalculadora.iguales(3, orden, orden))
    }

    @Test
    fun `una sola persona se lleva todo`() {
        assertEquals(partes(beto to 5_000), RepartoCalculadora.iguales(5_000, listOf(beto), orden))
    }

    @Test
    fun `el resultado sigue el orden del grupo y no el de la seleccion`() {
        assertEquals(
            partes(ana to 3334, beto to 3333, caro to 3333),
            RepartoCalculadora.iguales(10_000, listOf(caro, ana, beto), orden),
        )
        assertEquals(partes(beto to 5001, caro to 5000), RepartoCalculadora.iguales(10_001, setOf(caro, beto), orden))
    }

    @Test
    fun `partes iguales rechaza seleccion vacia, desconocidos y monto no positivo`() {
        assertEquals(RepartoResultado.Invalido(ErrorReparto.SIN_PARTICIPANTES), RepartoCalculadora.iguales(100, emptyList(), orden))
        assertEquals(RepartoResultado.Invalido(ErrorReparto.PARTICIPANTE_INVALIDO), RepartoCalculadora.iguales(100, listOf(99L), orden))
        assertEquals(RepartoResultado.Invalido(ErrorReparto.MONTO_INVALIDO), RepartoCalculadora.iguales(0, orden, orden))
    }

    // Reparto por montos exactos.

    @Test
    fun `montos exactos que suman el total son validos`() {
        assertEquals(
            partes(ana to 6_000, beto to 4_000),
            RepartoCalculadora.exactos(10_000, mapOf(beto to 4_000L, ana to 6_000L), orden),
        )
    }

    @Test
    fun `montos exactos que no suman informan la diferencia`() {
        assertEquals(
            RepartoResultado.Invalido(ErrorReparto.NO_SUMA, 1_000),
            RepartoCalculadora.exactos(10_000, mapOf(ana to 6_000L, beto to 3_000L), orden),
        )
        assertEquals(
            RepartoResultado.Invalido(ErrorReparto.NO_SUMA, -500),
            RepartoCalculadora.exactos(10_000, mapOf(ana to 6_000L, beto to 4_500L), orden),
        )
    }

    @Test
    fun `quien tiene cero queda afuera y todos en cero es error`() {
        assertEquals(partes(ana to 10_000), RepartoCalculadora.exactos(10_000, mapOf(ana to 10_000L, beto to 0L), orden))
        assertEquals(RepartoResultado.Invalido(ErrorReparto.SIN_PARTICIPANTES), RepartoCalculadora.exactos(10_000, mapOf(ana to 0L), orden))
        assertEquals(RepartoResultado.Invalido(ErrorReparto.MONTO_INVALIDO), RepartoCalculadora.exactos(10_000, mapOf(ana to -1L), orden))
    }

    // Saldos.

    private fun gasto(pagador: Long, monto: Long, entre: List<Long>): GastoCompartido {
        val reparto = RepartoCalculadora.iguales(monto, entre, orden) as RepartoResultado.Valido
        return GastoCompartido(0, 1, pagador, "Gasto", monto, 0, Reparto.IGUAL, reparto.partes)
    }

    private fun pago(de: Long, a: Long, monto: Long) = PagoCompartido(0, 1, de, a, monto, 0)

    private fun saldos(gastos: List<GastoCompartido>, pagos: List<PagoCompartido> = emptyList()) =
        SaldosCalculadora.calcular(orden, gastos, pagos).associate { it.participanteId to it.saldo }

    @Test
    fun `el que pago entra en la division`() {
        assertEquals(mapOf(ana to 20_000L, beto to -10_000L, caro to -10_000L), saldos(listOf(gasto(ana, 30_000, orden))))
    }

    @Test
    fun `el que pago no entra en la division`() {
        assertEquals(
            mapOf(ana to 30_000L, beto to -15_000L, caro to -15_000L),
            saldos(listOf(gasto(ana, 30_000, listOf(beto, caro)))),
        )
    }

    @Test
    fun `un pago achica la deuda`() {
        assertEquals(
            mapOf(ana to 10_000L, beto to 0L, caro to -10_000L),
            saldos(listOf(gasto(ana, 30_000, orden)), listOf(pago(beto, ana, 10_000))),
        )
    }

    @Test
    fun `guarda lo que puso y lo que le tocaba a cada uno`() {
        val saldoAna = SaldosCalculadora.calcular(orden, listOf(gasto(ana, 10_000, orden)), emptyList()).first()
        assertEquals(10_000L, saldoAna.puso)
        assertEquals(3_334L, saldoAna.leTocaba)
    }

    @Test
    fun `los saldos siempre suman cero`() {
        val random = Random(42)
        val gastos = List(150) {
            val entre = orden.filter { random.nextBoolean() }.ifEmpty { listOf(caro) }
            gasto(orden.random(random), random.nextLong(entre.size.toLong(), 1_000_000), entre)
        }
        val pagos = List(50) {
            val (de, a) = orden.shuffled(random).take(2)
            pago(de, a, random.nextLong(1, 100_000))
        }
        assertEquals(0L, SaldosCalculadora.calcular(orden, gastos, pagos).sumOf { it.saldo })
    }

    // Deudas simplificadas.

    private fun simplificar(vararg pares: Pair<Long, Long>, ordenGrupo: List<Long> = orden) =
        SimplificadorDeudas.simplificar(pares.toMap(), ordenGrupo)

    @Test
    fun `sin transferencias cuando todos estan a mano`() {
        assertTrue(simplificar(ana to 0, beto to 0).isEmpty())
    }

    @Test
    fun `varios deudores le pagan al unico acreedor`() {
        val dani = 4L
        assertEquals(
            listOf(Transferencia(caro, ana, 300), Transferencia(beto, ana, 200), Transferencia(dani, ana, 100)),
            simplificar(ana to 600, beto to -200, caro to -300, dani to -100, ordenGrupo = listOf(ana, beto, caro, dani)),
        )
    }

    @Test
    fun `una cadena de deudas queda en una transferencia directa`() {
        assertEquals(listOf(Transferencia(ana, caro, 10)), simplificar(ana to -10, beto to 0, caro to 10))
    }

    @Test
    fun `los mismos saldos en otro orden dan las mismas transferencias`() {
        val primero = SimplificadorDeudas.simplificar(linkedMapOf(ana to 100L, beto to -50L, caro to -50L), orden)
        val segundo = SimplificadorDeudas.simplificar(linkedMapOf(caro to -50L, beto to -50L, ana to 100L), orden)
        assertEquals(primero, segundo)
        assertEquals(listOf(Transferencia(beto, ana, 50), Transferencia(caro, ana, 50)), primero)
    }

    @Test
    fun `aplicar las transferencias salda cualquier grupo con n menos 1 como mucho`() {
        val random = Random(7)
        repeat(200) {
            val personas = List(random.nextInt(2, 9)) { it.toLong() + 1 }
            val valores = personas.dropLast(1).map { random.nextLong(-50_000, 50_000) }
            val saldos = (personas.zip(valores) + (personas.last() to -valores.sum())).toMap()

            val transferencias = SimplificadorDeudas.simplificar(saldos, personas)

            val saldado = saldos.toMutableMap()
            transferencias.forEach { t ->
                assertTrue(t.montoCentavos > 0)
                saldado[t.deId] = saldado.getValue(t.deId) + t.montoCentavos
                saldado[t.aId] = saldado.getValue(t.aId) - t.montoCentavos
            }
            assertTrue(saldado.values.all { it == 0L })
            assertTrue(transferencias.size <= personas.size - 1)
        }
    }
}
