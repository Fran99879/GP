package com.tallerapp.features.compartidos

import com.tallerapp.core.util.Dinero
import com.tallerapp.core.export.ReporteExportable
import com.tallerapp.core.export.SeccionReporte

/** Resumen de un grupo de gastos compartidos para compartir en PDF (ROADMAP §11). */
object CompartidoContenido {

    fun construir(ui: GrupoCompartidoUi): ReporteExportable {
        val resumen = SeccionReporte(
            titulo = "Resumen",
            filas = listOf(
                "Total gastado" to Dinero.formatear(ui.totalCentavos),
                "Personas" to ui.saldos.size.toString(),
            ),
        )
        val saldos = SeccionReporte(
            titulo = "Saldos",
            filas = ui.saldos.map { (persona, s) ->
                persona.nombre to textoSaldo(s.saldo)
            },
        )
        val aMano = SeccionReporte(
            titulo = "Para quedar a mano",
            filas = if (ui.transferencias.isEmpty()) {
                listOf("Están todos a mano" to "")
            } else {
                ui.transferencias.map { "${it.de.nombre} le paga a ${it.a.nombre}" to Dinero.formatear(it.montoCentavos) }
            },
        )
        val porPersona = SeccionReporte(
            titulo = "Cuánto puso y cuánto le tocaba",
            filas = ui.saldos.map { (persona, s) ->
                persona.nombre to "${Dinero.formatear(s.puso)} / ${Dinero.formatear(s.leTocaba)}"
            },
        )
        return ReporteExportable(
            titulo = "Gastos compartidos: ${ui.detalle.grupo.nombre}",
            secciones = listOf(resumen, aMano, saldos, porPersona),
        )
    }

    fun textoSaldo(saldo: Long): String = when {
        saldo > 0 -> "le deben ${Dinero.formatear(saldo)}"
        saldo < 0 -> "debe ${Dinero.formatear(-saldo)}"
        else -> "a mano"
    }
}
