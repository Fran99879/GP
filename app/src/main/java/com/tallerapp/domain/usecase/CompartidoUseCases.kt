package com.tallerapp.domain.usecase

import com.tallerapp.domain.model.BorradorGasto
import com.tallerapp.domain.model.DetalleGrupoCompartido
import com.tallerapp.domain.model.GastoCompartido
import com.tallerapp.domain.model.PagoCompartido
import com.tallerapp.domain.model.ResumenGrupoCompartido
import com.tallerapp.domain.repository.CompartidoRepository
import com.tallerapp.domain.validation.CompartidoValidator
import com.tallerapp.domain.validation.GastoCompartidoErrores
import com.tallerapp.domain.validation.GrupoErrores
import com.tallerapp.domain.validation.PagoCompartidoErrores
import kotlinx.coroutines.flow.Flow

// Gastos compartidos (ROADMAP §11). Función gratuita: ningún caso de uso pide Pro.

/** Resultado de guardar algo con validación: el id guardado o los errores para la pantalla. */
sealed interface ResultadoCompartido<out E> {
    data class Exito(val id: Long) : ResultadoCompartido<Nothing>
    data class Invalido<E>(val errores: E) : ResultadoCompartido<E>
}

class ObservarGruposCompartidosUseCase(private val repository: CompartidoRepository) {
    operator fun invoke(): Flow<List<ResumenGrupoCompartido>> = repository.observarGrupos()
}

class ObservarGrupoCompartidoUseCase(private val repository: CompartidoRepository) {
    operator fun invoke(grupoId: Long): Flow<DetalleGrupoCompartido?> = repository.observarDetalle(grupoId)
}

class CrearGrupoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(nombre: String, participantes: List<String>): ResultadoCompartido<GrupoErrores> {
        val nombres = participantes.map { it.trim() }
        val errores = CompartidoValidator.nuevoGrupo(nombre, nombres)
        if (!errores.esValido) return ResultadoCompartido.Invalido(errores)
        return ResultadoCompartido.Exito(repository.crearGrupo(nombre.trim(), nombres))
    }
}

/** Devuelve el error para mostrar, o null si se renombró. */
class RenombrarGrupoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(id: Long, nombre: String): String? {
        CompartidoValidator.nombreGrupo(nombre)?.let { return it }
        repository.renombrarGrupo(id, nombre.trim())
        return null
    }
}

class EliminarGrupoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(id: Long) = repository.eliminarGrupo(id)
}

/**
 * Agrega o renombra un participante ([id] 0 agrega). Devuelve el error para mostrar, o null
 * si se guardó.
 */
class GuardarParticipanteUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(grupoId: Long, id: Long, nombre: String): String? {
        val otros = repository.participantes(grupoId).filter { it.id != id }.map { it.nombre }
        CompartidoValidator.nombreParticipante(nombre, otros)?.let { return it }
        if (id == 0L) repository.agregarParticipante(grupoId, nombre.trim()) else repository.renombrarParticipante(id, nombre.trim())
        return null
    }
}

/** Solo elimina a quien no aparece en ningún gasto ni pago: si no, los saldos dejarían de cerrar. */
class EliminarParticipanteUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(id: Long): String? {
        if (repository.usosDeParticipante(id) > 0) {
            return "No se puede eliminar: aparece en gastos o pagos del grupo. Editalos o borralos primero."
        }
        repository.eliminarParticipante(id)
        return null
    }
}

class ObtenerGastoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(id: Long): GastoCompartido? = repository.obtenerGasto(id)
}

class GuardarGastoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(borrador: BorradorGasto): ResultadoCompartido<GastoCompartidoErrores> {
        val orden = repository.participantes(borrador.grupoId).map { it.id }
        val (errores, partes) = CompartidoValidator.gasto(borrador, orden)
        if (!errores.esValido) return ResultadoCompartido.Invalido(errores)
        val gasto = GastoCompartido(
            id = borrador.id,
            grupoId = borrador.grupoId,
            pagadorId = borrador.pagadorId!!,
            concepto = borrador.concepto.trim(),
            montoCentavos = borrador.montoCentavos!!,
            fecha = borrador.fecha,
            reparto = borrador.reparto,
            partes = partes,
        )
        return ResultadoCompartido.Exito(repository.guardarGasto(gasto))
    }
}

class EliminarGastoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(id: Long) = repository.eliminarGasto(id)
}

class GuardarPagoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(
        id: Long,
        grupoId: Long,
        deId: Long?,
        aId: Long?,
        montoCentavos: Long?,
        fecha: Long,
        nota: String,
    ): ResultadoCompartido<PagoCompartidoErrores> {
        val orden = repository.participantes(grupoId).map { it.id }
        val errores = CompartidoValidator.pago(deId, aId, montoCentavos, nota, orden)
        if (!errores.esValido) return ResultadoCompartido.Invalido(errores)
        val pago = PagoCompartido(id, grupoId, deId!!, aId!!, montoCentavos!!, fecha, nota.trim())
        return ResultadoCompartido.Exito(repository.guardarPago(pago))
    }
}

class EliminarPagoCompartidoUseCase(private val repository: CompartidoRepository) {
    suspend operator fun invoke(id: Long) = repository.eliminarPago(id)
}
