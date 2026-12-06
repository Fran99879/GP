package com.tallerapp.data.repository

import com.tallerapp.data.local.CompartidoDao
import com.tallerapp.data.local.CompartidoGastoEntity
import com.tallerapp.data.local.CompartidoGrupoEntity
import com.tallerapp.data.local.CompartidoPagoEntity
import com.tallerapp.data.local.CompartidoParteEntity
import com.tallerapp.data.local.CompartidoParticipanteEntity
import com.tallerapp.domain.model.DetalleGrupoCompartido
import com.tallerapp.domain.model.GastoCompartido
import com.tallerapp.domain.model.GrupoCompartido
import com.tallerapp.domain.model.PagoCompartido
import com.tallerapp.domain.model.ParteGasto
import com.tallerapp.domain.model.Participante
import com.tallerapp.domain.model.Reparto
import com.tallerapp.domain.model.ResumenGrupoCompartido
import com.tallerapp.domain.repository.CompartidoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class CompartidoRepositoryImpl(
    private val dao: CompartidoDao,
    private val ahora: () -> Long = System::currentTimeMillis,
) : CompartidoRepository {

    override fun observarGrupos(): Flow<List<ResumenGrupoCompartido>> =
        dao.observarResumenGrupos().map { filas ->
            filas.map { ResumenGrupoCompartido(it.id, it.nombre, it.personas, it.totalCentavos) }
        }

    override fun observarDetalle(grupoId: Long): Flow<DetalleGrupoCompartido?> =
        combine(
            dao.observarGrupo(grupoId),
            dao.observarParticipantes(grupoId),
            dao.observarGastos(grupoId),
            dao.observarPartes(grupoId),
            dao.observarPagos(grupoId),
        ) { grupo, participantes, gastos, partes, pagos ->
            if (grupo == null) return@combine null
            val partesPorGasto = partes.groupBy { it.gastoId }
            DetalleGrupoCompartido(
                grupo = GrupoCompartido(grupo.id, grupo.nombre),
                participantes = participantes.map { it.toDomain() },
                gastos = gastos.map { it.toDomain(partesPorGasto[it.id].orEmpty()) },
                pagos = pagos.map { it.toDomain() },
            )
        }

    override suspend fun crearGrupo(nombre: String, participantes: List<String>): Long =
        dao.crearGrupo(CompartidoGrupoEntity(nombre = nombre, createdAt = ahora()), participantes)

    override suspend fun renombrarGrupo(id: Long, nombre: String) = dao.renombrarGrupo(id, nombre)

    override suspend fun eliminarGrupo(id: Long) = dao.eliminarGrupo(id)

    override suspend fun participantes(grupoId: Long): List<Participante> =
        dao.participantes(grupoId).map { it.toDomain() }

    override suspend fun agregarParticipante(grupoId: Long, nombre: String): Long =
        dao.insertarParticipante(CompartidoParticipanteEntity(grupoId = grupoId, nombre = nombre, createdAt = ahora()))

    override suspend fun renombrarParticipante(id: Long, nombre: String) = dao.renombrarParticipante(id, nombre)

    override suspend fun usosDeParticipante(id: Long): Int = dao.usosDeParticipante(id)

    override suspend fun eliminarParticipante(id: Long) = dao.eliminarParticipante(id)

    override suspend fun obtenerGasto(id: Long): GastoCompartido? =
        dao.obtenerGasto(id)?.toDomain(dao.partesDeGasto(id))

    override suspend fun guardarGasto(gasto: GastoCompartido): Long {
        // Al editar se conserva la fecha de alta original.
        val creado = if (gasto.id == 0L) ahora() else dao.obtenerGasto(gasto.id)?.createdAt ?: ahora()
        val entidad = CompartidoGastoEntity(
            id = gasto.id,
            grupoId = gasto.grupoId,
            pagadorId = gasto.pagadorId,
            concepto = gasto.concepto,
            montoCentavos = gasto.montoCentavos,
            fecha = gasto.fecha,
            reparto = gasto.reparto.name,
            createdAt = creado,
        )
        val partes = gasto.partes.map {
            CompartidoParteEntity(gastoId = gasto.id, participanteId = it.participanteId, montoCentavos = it.montoCentavos)
        }
        return dao.guardarGasto(entidad, partes)
    }

    override suspend fun eliminarGasto(id: Long) = dao.eliminarGasto(id)

    override suspend fun guardarPago(pago: PagoCompartido): Long {
        // Al editar se conserva la fecha de alta original.
        val creado = if (pago.id == 0L) ahora() else dao.obtenerPago(pago.id)?.createdAt ?: ahora()
        val entidad = CompartidoPagoEntity(
            id = pago.id,
            grupoId = pago.grupoId,
            deId = pago.deId,
            aId = pago.aId,
            montoCentavos = pago.montoCentavos,
            fecha = pago.fecha,
            nota = pago.nota,
            createdAt = creado,
        )
        return if (pago.id == 0L) {
            dao.insertarPago(entidad)
        } else {
            dao.actualizarPago(entidad)
            pago.id
        }
    }

    override suspend fun eliminarPago(id: Long) = dao.eliminarPago(id)
}

private fun CompartidoParticipanteEntity.toDomain() = Participante(id, grupoId, nombre)

private fun CompartidoGastoEntity.toDomain(partes: List<CompartidoParteEntity>) = GastoCompartido(
    id = id,
    grupoId = grupoId,
    pagadorId = pagadorId,
    concepto = concepto,
    montoCentavos = montoCentavos,
    fecha = fecha,
    reparto = runCatching { Reparto.valueOf(reparto) }.getOrDefault(Reparto.EXACTO),
    partes = partes.map { ParteGasto(it.participanteId, it.montoCentavos) },
    creado = createdAt,
)

private fun CompartidoPagoEntity.toDomain() = PagoCompartido(id, grupoId, deId, aId, montoCentavos, fecha, nota, createdAt)
