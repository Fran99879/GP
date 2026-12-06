package com.tallerapp.domain.repository

import com.tallerapp.domain.model.DetalleGrupoCompartido
import com.tallerapp.domain.model.GastoCompartido
import com.tallerapp.domain.model.PagoCompartido
import com.tallerapp.domain.model.Participante
import com.tallerapp.domain.model.ResumenGrupoCompartido
import kotlinx.coroutines.flow.Flow

interface CompartidoRepository {
    fun observarGrupos(): Flow<List<ResumenGrupoCompartido>>

    /** Emite null cuando el grupo no existe (por ejemplo, después de eliminarlo). */
    fun observarDetalle(grupoId: Long): Flow<DetalleGrupoCompartido?>

    suspend fun crearGrupo(nombre: String, participantes: List<String>): Long
    suspend fun renombrarGrupo(id: Long, nombre: String)
    suspend fun eliminarGrupo(id: Long)

    suspend fun participantes(grupoId: Long): List<Participante>
    suspend fun agregarParticipante(grupoId: Long, nombre: String): Long
    suspend fun renombrarParticipante(id: Long, nombre: String)
    suspend fun usosDeParticipante(id: Long): Int
    suspend fun eliminarParticipante(id: Long)

    suspend fun obtenerGasto(id: Long): GastoCompartido?
    suspend fun guardarGasto(gasto: GastoCompartido): Long
    suspend fun eliminarGasto(id: Long)

    suspend fun guardarPago(pago: PagoCompartido): Long
    suspend fun eliminarPago(id: Long)
}
