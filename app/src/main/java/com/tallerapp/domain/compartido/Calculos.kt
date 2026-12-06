package com.tallerapp.domain.compartido

import com.tallerapp.domain.model.GastoCompartido
import com.tallerapp.domain.model.PagoCompartido
import com.tallerapp.domain.model.ParteGasto

// Cálculos de gastos compartidos, portados de la app Dividir Gastos con sus tests.
// Funciones puras sobre centavos; los participantes se identifican por id.

/** Por qué no se puede repartir un gasto. */
enum class ErrorReparto {
    MONTO_INVALIDO,
    SIN_PARTICIPANTES,
    PARTICIPANTE_INVALIDO,

    /** Hay menos centavos que personas: alguien quedaría con 0. */
    MONTO_MUY_CHICO,

    /** Los montos exactos no suman el total. */
    NO_SUMA,
}

sealed interface RepartoResultado {
    data class Valido(val partes: List<ParteGasto>) : RepartoResultado

    /** [diferencia] es total menos asignado: positiva falta, negativa sobra. */
    data class Invalido(val error: ErrorReparto, val diferencia: Long = 0) : RepartoResultado
}

/** Reparte un gasto en partes. Toda parte válida suma exactamente el total. */
object RepartoCalculadora {

    /**
     * Partes iguales. Los centavos que sobran van uno a uno a los primeros participantes en
     * el [orden] del grupo, sin importar el orden de [seleccionados]:
     * $100 entre 3 = 33,34 + 33,33 + 33,33.
     */
    fun iguales(totalCentavos: Long, seleccionados: Collection<Long>, orden: List<Long>): RepartoResultado {
        if (totalCentavos <= 0) return RepartoResultado.Invalido(ErrorReparto.MONTO_INVALIDO)
        val elegidos = seleccionados.toSet()
        if (elegidos.isEmpty()) return RepartoResultado.Invalido(ErrorReparto.SIN_PARTICIPANTES)
        if (!orden.containsAll(elegidos)) return RepartoResultado.Invalido(ErrorReparto.PARTICIPANTE_INVALIDO)

        val ordenados = orden.filter { it in elegidos }
        val cantidad = ordenados.size.toLong()
        if (totalCentavos < cantidad) return RepartoResultado.Invalido(ErrorReparto.MONTO_MUY_CHICO)

        val base = totalCentavos / cantidad
        val resto = totalCentavos % cantidad
        return RepartoResultado.Valido(
            ordenados.mapIndexed { i, id -> ParteGasto(id, base + if (i < resto) 1 else 0) },
        )
    }

    /**
     * Montos exactos. Quien tiene 0 queda afuera. Los montos tienen que sumar el total.
     * Las partes salen en el [orden] del grupo.
     */
    fun exactos(totalCentavos: Long, montos: Map<Long, Long>, orden: List<Long>): RepartoResultado {
        if (totalCentavos <= 0) return RepartoResultado.Invalido(ErrorReparto.MONTO_INVALIDO)
        if (montos.values.any { it < 0 }) return RepartoResultado.Invalido(ErrorReparto.MONTO_INVALIDO)
        if (!orden.containsAll(montos.keys)) return RepartoResultado.Invalido(ErrorReparto.PARTICIPANTE_INVALIDO)

        val partes = orden.mapNotNull { id -> montos[id]?.takeIf { it > 0 }?.let { ParteGasto(id, it) } }
        if (partes.isEmpty()) return RepartoResultado.Invalido(ErrorReparto.SIN_PARTICIPANTES)

        val diferencia = totalCentavos - partes.sumOf { it.montoCentavos }
        if (diferencia != 0L) return RepartoResultado.Invalido(ErrorReparto.NO_SUMA, diferencia)
        return RepartoResultado.Valido(partes)
    }
}

/**
 * Posición de un participante en el grupo.
 * saldo = puso − le tocaba + pagó − recibió. Positivo: le deben. Negativo: debe.
 */
data class SaldoParticipante(
    val participanteId: Long,
    val puso: Long = 0,
    val leTocaba: Long = 0,
    val pago: Long = 0,
    val recibio: Long = 0,
) {
    val saldo: Long get() = puso - leTocaba + pago - recibio
}

/** Calcula los saldos del grupo. Siempre suman 0. */
object SaldosCalculadora {

    /**
     * Devuelve una entrada por participante, en el [orden] del grupo. Si un gasto o un pago
     * nombra a alguien que no está en [orden], se agrega al final, así el total sigue en 0.
     */
    fun calcular(
        orden: List<Long>,
        gastos: List<GastoCompartido>,
        pagos: List<PagoCompartido>,
    ): List<SaldoParticipante> {
        val posiciones = LinkedHashMap<Long, SaldoParticipante>()
        orden.forEach { posiciones[it] = SaldoParticipante(it) }

        fun actualizar(id: Long, cambio: (SaldoParticipante) -> SaldoParticipante) {
            posiciones[id] = cambio(posiciones[id] ?: SaldoParticipante(id))
        }

        gastos.forEach { gasto ->
            actualizar(gasto.pagadorId) { it.copy(puso = it.puso + gasto.montoCentavos) }
            gasto.partes.forEach { parte ->
                actualizar(parte.participanteId) { it.copy(leTocaba = it.leTocaba + parte.montoCentavos) }
            }
        }
        pagos.forEach { pago ->
            actualizar(pago.deId) { it.copy(pago = it.pago + pago.montoCentavos) }
            actualizar(pago.aId) { it.copy(recibio = it.recibio + pago.montoCentavos) }
        }
        return posiciones.values.toList()
    }
}

/** Transferencia sugerida: [deId] le paga [montoCentavos] a [aId]. */
data class Transferencia(val deId: Long, val aId: Long, val montoCentavos: Long)

/**
 * Convierte saldos en pocas transferencias que dejan a todos en 0.
 *
 * Algoritmo goloso: el mayor deudor le paga al mayor acreedor el menor de los dos montos,
 * hasta que todos quedan en 0. Da como mucho n−1 transferencias. Los empates se resuelven
 * por el orden del grupo, así los mismos saldos dan siempre las mismas transferencias. No
 * siempre encuentra el mínimo absoluto (es un problema NP-difícil).
 */
object SimplificadorDeudas {

    fun simplificar(saldos: Map<Long, Long>, orden: List<Long>): List<Transferencia> {
        val rango = orden.withIndex().associate { (i, id) -> id to i }
        fun rangoDe(id: Long) = rango[id] ?: Int.MAX_VALUE

        val pendientes = saldos.filterValues { it != 0L }.toMutableMap()
        val transferencias = mutableListOf<Transferencia>()

        while (true) {
            val deudor = pendientes.filterValues { it < 0 }.keys
                .minWithOrNull(compareBy<Long>({ pendientes.getValue(it) }, { rangoDe(it) }, { it })) ?: break
            val acreedor = pendientes.filterValues { it > 0 }.keys
                .minWithOrNull(compareBy<Long>({ -pendientes.getValue(it) }, { rangoDe(it) }, { it })) ?: break

            val monto = minOf(-pendientes.getValue(deudor), pendientes.getValue(acreedor))
            transferencias += Transferencia(deudor, acreedor, monto)
            saldar(pendientes, deudor, monto)
            saldar(pendientes, acreedor, -monto)
        }
        return transferencias
    }

    private fun saldar(pendientes: MutableMap<Long, Long>, id: Long, cambio: Long) {
        val nuevo = pendientes.getValue(id) + cambio
        if (nuevo == 0L) pendientes.remove(id) else pendientes[id] = nuevo
    }
}
