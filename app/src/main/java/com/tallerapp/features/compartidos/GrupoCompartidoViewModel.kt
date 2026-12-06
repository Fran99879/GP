package com.tallerapp.features.compartidos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tallerapp.domain.compartido.SaldoParticipante
import com.tallerapp.domain.compartido.SaldosCalculadora
import com.tallerapp.domain.compartido.SimplificadorDeudas
import com.tallerapp.domain.model.DetalleGrupoCompartido
import com.tallerapp.domain.model.GastoCompartido
import com.tallerapp.domain.model.PagoCompartido
import com.tallerapp.domain.model.Participante
import com.tallerapp.domain.usecase.EliminarGrupoCompartidoUseCase
import com.tallerapp.domain.usecase.EliminarPagoCompartidoUseCase
import com.tallerapp.domain.usecase.EliminarParticipanteUseCase
import com.tallerapp.domain.usecase.GuardarPagoCompartidoUseCase
import com.tallerapp.domain.usecase.GuardarParticipanteUseCase
import com.tallerapp.domain.usecase.ObservarGrupoCompartidoUseCase
import com.tallerapp.domain.usecase.RenombrarGrupoCompartidoUseCase
import com.tallerapp.domain.usecase.ResultadoCompartido
import com.tallerapp.domain.validation.PagoCompartidoErrores
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Una fila de la pestaña Movimientos: un gasto o un pago, con los nombres ya resueltos. */
sealed interface MovimientoCompartido {
    val fecha: Long
    val creado: Long
    val clave: String

    data class Gasto(val gasto: GastoCompartido, val pagador: String, val entre: Int) : MovimientoCompartido {
        override val fecha get() = gasto.fecha
        override val creado get() = gasto.creado
        override val clave get() = "g${gasto.id}"
    }

    data class Pago(val pago: PagoCompartido, val de: String, val a: String) : MovimientoCompartido {
        override val fecha get() = pago.fecha
        override val creado get() = pago.creado
        override val clave get() = "p${pago.id}"
    }
}

data class SaldoVista(val participante: Participante, val saldo: SaldoParticipante)

data class TransferenciaVista(val de: Participante, val a: Participante, val montoCentavos: Long)

data class GrupoCompartidoUi(
    val detalle: DetalleGrupoCompartido,
    val totalCentavos: Long,
    val movimientos: List<MovimientoCompartido>,
    val saldos: List<SaldoVista>,
    val transferencias: List<TransferenciaVista>,
)

/** Estado de la pantalla: cargando, el grupo, o que ya no existe (se eliminó). */
sealed interface EstadoGrupo {
    data object Cargando : EstadoGrupo
    data object NoExiste : EstadoGrupo
    data class Listo(val ui: GrupoCompartidoUi) : EstadoGrupo
}

class GrupoCompartidoViewModel(
    private val grupoId: Long,
    observarGrupo: ObservarGrupoCompartidoUseCase,
    private val renombrarGrupo: RenombrarGrupoCompartidoUseCase,
    private val eliminarGrupo: EliminarGrupoCompartidoUseCase,
    private val guardarParticipante: GuardarParticipanteUseCase,
    private val eliminarParticipante: EliminarParticipanteUseCase,
    private val guardarPagoCompartido: GuardarPagoCompartidoUseCase,
    private val eliminarPagoCompartido: EliminarPagoCompartidoUseCase,
) : ViewModel() {

    val estado: StateFlow<EstadoGrupo> = observarGrupo(grupoId)
        .map { detalle -> if (detalle == null) EstadoGrupo.NoExiste else EstadoGrupo.Listo(armar(detalle)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoGrupo.Cargando)

    /** Devuelve el error para mostrar, o null si se renombró. */
    fun renombrar(nombre: String, onResultado: (String?) -> Unit) {
        viewModelScope.launch { onResultado(renombrarGrupo(grupoId, nombre)) }
    }

    fun eliminar() {
        viewModelScope.launch { eliminarGrupo(grupoId) }
    }

    /** [id] 0 agrega una persona nueva. */
    fun guardarPersona(id: Long, nombre: String, onResultado: (String?) -> Unit) {
        viewModelScope.launch { onResultado(guardarParticipante(grupoId, id, nombre)) }
    }

    fun eliminarPersona(id: Long, onResultado: (String?) -> Unit) {
        viewModelScope.launch { onResultado(eliminarParticipante(id)) }
    }

    fun guardarPago(
        id: Long,
        deId: Long?,
        aId: Long?,
        montoCentavos: Long?,
        fecha: Long,
        nota: String,
        onErrores: (PagoCompartidoErrores) -> Unit,
        onGuardado: () -> Unit,
    ) {
        viewModelScope.launch {
            when (val r = guardarPagoCompartido(id, grupoId, deId, aId, montoCentavos, fecha, nota)) {
                is ResultadoCompartido.Exito -> onGuardado()
                is ResultadoCompartido.Invalido -> onErrores(r.errores)
            }
        }
    }

    fun eliminarPago(id: Long) {
        viewModelScope.launch { eliminarPagoCompartido(id) }
    }

    private fun armar(detalle: DetalleGrupoCompartido): GrupoCompartidoUi {
        val personas = detalle.participantes.associateBy { it.id }
        fun nombre(id: Long) = personas[id]?.nombre ?: "?"
        val orden = detalle.participantes.map { it.id }

        val movimientos = (
            detalle.gastos.map { MovimientoCompartido.Gasto(it, nombre(it.pagadorId), it.partes.size) } +
                detalle.pagos.map { MovimientoCompartido.Pago(it, nombre(it.deId), nombre(it.aId)) }
            ).sortedWith(compareByDescending<MovimientoCompartido> { it.fecha }.thenByDescending { it.creado })

        val saldos = SaldosCalculadora.calcular(orden, detalle.gastos, detalle.pagos)
        val transferencias = SimplificadorDeudas.simplificar(saldos.associate { it.participanteId to it.saldo }, orden)

        return GrupoCompartidoUi(
            detalle = detalle,
            totalCentavos = detalle.gastos.sumOf { it.montoCentavos },
            movimientos = movimientos,
            saldos = saldos.mapNotNull { s -> personas[s.participanteId]?.let { SaldoVista(it, s) } },
            transferencias = transferencias.mapNotNull { t ->
                val de = personas[t.deId] ?: return@mapNotNull null
                val a = personas[t.aId] ?: return@mapNotNull null
                TransferenciaVista(de, a, t.montoCentavos)
            },
        )
    }
}
