package com.tallerapp.domain.model

// Gastos compartidos (ROADMAP §11). Importes en centavos (AD-7), en la moneda de la app.

/** Un grupo de gastos compartidos. Es global: no pertenece a ningún negocio. */
data class GrupoCompartido(val id: Long, val nombre: String)

/** Fila de la lista de grupos. [totalCentavos] suma los gastos, no los pagos. */
data class ResumenGrupoCompartido(
    val id: Long,
    val nombre: String,
    val personas: Int,
    val totalCentavos: Long,
)

/** Una persona del grupo. El orden del grupo es el de alta (`id`). */
data class Participante(val id: Long, val grupoId: Long, val nombre: String)

/** Cómo se divide un gasto. */
enum class Reparto { IGUAL, EXACTO }

/** La parte de un gasto que le toca a un participante. */
data class ParteGasto(val participanteId: Long, val montoCentavos: Long)

data class GastoCompartido(
    val id: Long,
    val grupoId: Long,
    val pagadorId: Long,
    val concepto: String,
    val montoCentavos: Long,
    val fecha: Long,
    val reparto: Reparto,
    val partes: List<ParteGasto>,
    /** Momento de alta. Ordena los movimientos del mismo día: el último cargado, arriba. */
    val creado: Long = 0,
)

/**
 * Lo que el usuario cargó en la pantalla del gasto. [seleccionados] vale para el reparto
 * en partes iguales; [montosExactos] para el de montos exactos.
 */
data class BorradorGasto(
    val id: Long = 0,
    val grupoId: Long,
    val pagadorId: Long?,
    val concepto: String,
    val montoCentavos: Long?,
    val fecha: Long,
    val reparto: Reparto,
    val seleccionados: Set<Long> = emptySet(),
    val montosExactos: Map<Long, Long> = emptyMap(),
)

/** Un pago entre dos participantes. Mueve saldos igual que un gasto, en sentido contrario. */
data class PagoCompartido(
    val id: Long = 0,
    val grupoId: Long,
    val deId: Long,
    val aId: Long,
    val montoCentavos: Long,
    val fecha: Long,
    val nota: String = "",
    /** Momento de alta. Ordena los movimientos del mismo día: el último cargado, arriba. */
    val creado: Long = 0,
)

/** Todo lo de un grupo, para la pantalla del grupo. */
data class DetalleGrupoCompartido(
    val grupo: GrupoCompartido,
    val participantes: List<Participante>,
    val gastos: List<GastoCompartido>,
    val pagos: List<PagoCompartido>,
)
