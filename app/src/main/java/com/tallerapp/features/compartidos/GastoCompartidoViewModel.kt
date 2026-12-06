package com.tallerapp.features.compartidos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tallerapp.core.util.Dinero
import com.tallerapp.core.util.Fechas
import com.tallerapp.domain.model.BorradorGasto
import com.tallerapp.domain.model.Participante
import com.tallerapp.domain.model.Reparto
import com.tallerapp.domain.usecase.EliminarGastoCompartidoUseCase
import com.tallerapp.domain.usecase.GuardarGastoCompartidoUseCase
import com.tallerapp.domain.usecase.ObservarGrupoCompartidoUseCase
import com.tallerapp.domain.usecase.ObtenerGastoCompartidoUseCase
import com.tallerapp.domain.usecase.ResultadoCompartido
import com.tallerapp.domain.validation.GastoCompartidoErrores
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GastoFormUi(
    val cargando: Boolean = true,
    val esEdicion: Boolean = false,
    val participantes: List<Participante> = emptyList(),
    val concepto: String = "",
    /** Texto crudo del campo de monto, como lo espera [Dinero.parsearACentavos]. */
    val monto: String = "",
    val fecha: Long = Fechas.hoyInicioMillis(),
    val pagadorId: Long? = null,
    val reparto: Reparto = Reparto.IGUAL,
    val seleccionados: Set<Long> = emptySet(),
    /** Monto por persona en el reparto exacto, como texto crudo. */
    val exactos: Map<Long, String> = emptyMap(),
    val errores: GastoCompartidoErrores = GastoCompartidoErrores(),
    /** true cuando se guardó o eliminó: la pantalla vuelve atrás. */
    val terminado: Boolean = false,
) {
    val montoCentavos: Long? get() = Dinero.parsearACentavos(monto)

    /** Suma de los montos exactos cargados; los campos vacíos o inválidos cuentan 0. */
    val asignadoCentavos: Long get() = exactos.values.sumOf { Dinero.parsearACentavos(it) ?: 0L }
}

class GastoCompartidoViewModel(
    private val grupoId: Long,
    private val gastoId: Long?,
    private val observarGrupo: ObservarGrupoCompartidoUseCase,
    private val obtenerGasto: ObtenerGastoCompartidoUseCase,
    private val guardarGasto: GuardarGastoCompartidoUseCase,
    private val eliminarGasto: EliminarGastoCompartidoUseCase,
) : ViewModel() {

    private val _ui = MutableStateFlow(GastoFormUi())
    val ui: StateFlow<GastoFormUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val participantes = observarGrupo(grupoId).first()?.participantes.orEmpty()
            val gasto = gastoId?.let { obtenerGasto(it) }
            _ui.value = if (gasto == null) {
                // Nuevo: pagó el primero y se divide entre todos, que es el caso más común.
                GastoFormUi(
                    cargando = false,
                    participantes = participantes,
                    pagadorId = participantes.firstOrNull()?.id,
                    seleccionados = participantes.map { it.id }.toSet(),
                )
            } else {
                GastoFormUi(
                    cargando = false,
                    esEdicion = true,
                    participantes = participantes,
                    concepto = gasto.concepto,
                    monto = Dinero.centavosAEntrada(gasto.montoCentavos),
                    fecha = gasto.fecha,
                    pagadorId = gasto.pagadorId,
                    reparto = gasto.reparto,
                    seleccionados = gasto.partes.map { it.participanteId }.toSet(),
                    exactos = if (gasto.reparto == Reparto.EXACTO) {
                        gasto.partes.associate { it.participanteId to Dinero.centavosAEntrada(it.montoCentavos) }
                    } else {
                        emptyMap()
                    },
                )
            }
        }
    }

    fun onConcepto(v: String) = _ui.update { it.copy(concepto = v, errores = it.errores.copy(concepto = null)) }
    fun onMonto(v: String) = _ui.update { it.copy(monto = v, errores = it.errores.copy(monto = null, reparto = null)) }
    fun onFecha(v: Long) = _ui.update { it.copy(fecha = v) }
    fun onPagador(id: Long) = _ui.update { it.copy(pagadorId = id, errores = it.errores.copy(pagador = null)) }
    fun onReparto(r: Reparto) = _ui.update { it.copy(reparto = r, errores = it.errores.copy(reparto = null)) }

    fun onSeleccion(id: Long, elegido: Boolean) = _ui.update {
        it.copy(
            seleccionados = if (elegido) it.seleccionados + id else it.seleccionados - id,
            errores = it.errores.copy(reparto = null),
        )
    }

    fun onTodos(elegidos: Boolean) = _ui.update {
        it.copy(
            seleccionados = if (elegidos) it.participantes.map { p -> p.id }.toSet() else emptySet(),
            errores = it.errores.copy(reparto = null),
        )
    }

    fun onExacto(id: Long, v: String) = _ui.update {
        it.copy(exactos = it.exactos + (id to v), errores = it.errores.copy(reparto = null))
    }

    fun guardar() {
        val s = _ui.value
        val borrador = BorradorGasto(
            id = gastoId ?: 0,
            grupoId = grupoId,
            pagadorId = s.pagadorId,
            concepto = s.concepto,
            montoCentavos = s.montoCentavos,
            fecha = s.fecha,
            reparto = s.reparto,
            seleccionados = s.seleccionados,
            montosExactos = s.exactos.mapValues { (_, v) -> if (v.isBlank()) 0L else Dinero.parsearACentavos(v) ?: -1L },
        )
        viewModelScope.launch {
            when (val r = guardarGasto(borrador)) {
                is ResultadoCompartido.Exito -> _ui.update { it.copy(terminado = true) }
                is ResultadoCompartido.Invalido -> _ui.update { it.copy(errores = r.errores) }
            }
        }
    }

    fun eliminar() {
        val id = gastoId ?: return
        viewModelScope.launch {
            eliminarGasto(id)
            _ui.update { it.copy(terminado = true) }
        }
    }
}
