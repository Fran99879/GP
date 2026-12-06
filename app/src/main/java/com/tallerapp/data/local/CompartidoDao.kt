package com.tallerapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CompartidoDao {

    // Grupos.

    @Query(
        """
        SELECT g.id, g.nombre,
            (SELECT COUNT(*) FROM compartido_participante p WHERE p.grupoId = g.id) AS personas,
            (SELECT COALESCE(SUM(e.montoCentavos), 0) FROM compartido_gasto e WHERE e.grupoId = g.id) AS totalCentavos
        FROM compartido_grupo g
        ORDER BY g.createdAt DESC, g.id DESC
        """,
    )
    fun observarResumenGrupos(): Flow<List<CompartidoGrupoResumenFila>>

    @Query("SELECT * FROM compartido_grupo WHERE id = :id")
    fun observarGrupo(id: Long): Flow<CompartidoGrupoEntity?>

    @Insert
    suspend fun insertarGrupo(grupo: CompartidoGrupoEntity): Long

    @Query("UPDATE compartido_grupo SET nombre = :nombre WHERE id = :id")
    suspend fun renombrarGrupo(id: Long, nombre: String)

    @Transaction
    suspend fun crearGrupo(grupo: CompartidoGrupoEntity, nombres: List<String>): Long {
        val id = insertarGrupo(grupo)
        nombres.forEach { insertarParticipante(CompartidoParticipanteEntity(grupoId = id, nombre = it, createdAt = grupo.createdAt)) }
        return id
    }

    @Query("DELETE FROM compartido_parte WHERE gastoId IN (SELECT id FROM compartido_gasto WHERE grupoId = :grupoId)")
    suspend fun borrarPartesDelGrupo(grupoId: Long)

    @Query("DELETE FROM compartido_gasto WHERE grupoId = :grupoId")
    suspend fun borrarGastosDelGrupo(grupoId: Long)

    @Query("DELETE FROM compartido_pago WHERE grupoId = :grupoId")
    suspend fun borrarPagosDelGrupo(grupoId: Long)

    @Query("DELETE FROM compartido_participante WHERE grupoId = :grupoId")
    suspend fun borrarParticipantesDelGrupo(grupoId: Long)

    @Query("DELETE FROM compartido_grupo WHERE id = :id")
    suspend fun borrarGrupo(id: Long)

    /** Borra el grupo con todo lo suyo, en las cinco tablas. */
    @Transaction
    suspend fun eliminarGrupo(id: Long) {
        borrarPartesDelGrupo(id)
        borrarGastosDelGrupo(id)
        borrarPagosDelGrupo(id)
        borrarParticipantesDelGrupo(id)
        borrarGrupo(id)
    }

    // Participantes.

    @Query("SELECT * FROM compartido_participante WHERE grupoId = :grupoId ORDER BY id")
    fun observarParticipantes(grupoId: Long): Flow<List<CompartidoParticipanteEntity>>

    @Query("SELECT * FROM compartido_participante WHERE grupoId = :grupoId ORDER BY id")
    suspend fun participantes(grupoId: Long): List<CompartidoParticipanteEntity>

    @Insert
    suspend fun insertarParticipante(participante: CompartidoParticipanteEntity): Long

    @Query("UPDATE compartido_participante SET nombre = :nombre WHERE id = :id")
    suspend fun renombrarParticipante(id: Long, nombre: String)

    /** En cuántos gastos, partes y pagos aparece el participante. */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM compartido_gasto WHERE pagadorId = :id)
            + (SELECT COUNT(*) FROM compartido_parte WHERE participanteId = :id)
            + (SELECT COUNT(*) FROM compartido_pago WHERE deId = :id OR aId = :id)
        """,
    )
    suspend fun usosDeParticipante(id: Long): Int

    @Query("DELETE FROM compartido_participante WHERE id = :id")
    suspend fun eliminarParticipante(id: Long)

    // Gastos y sus partes.

    @Query("SELECT * FROM compartido_gasto WHERE grupoId = :grupoId ORDER BY fecha DESC, id DESC")
    fun observarGastos(grupoId: Long): Flow<List<CompartidoGastoEntity>>

    @Query(
        """
        SELECT pt.* FROM compartido_parte pt
        INNER JOIN compartido_gasto g ON g.id = pt.gastoId
        WHERE g.grupoId = :grupoId
        ORDER BY pt.id
        """,
    )
    fun observarPartes(grupoId: Long): Flow<List<CompartidoParteEntity>>

    @Query("SELECT * FROM compartido_gasto WHERE id = :id")
    suspend fun obtenerGasto(id: Long): CompartidoGastoEntity?

    @Query("SELECT * FROM compartido_parte WHERE gastoId = :gastoId ORDER BY id")
    suspend fun partesDeGasto(gastoId: Long): List<CompartidoParteEntity>

    @Insert
    suspend fun insertarGasto(gasto: CompartidoGastoEntity): Long

    @Update
    suspend fun actualizarGasto(gasto: CompartidoGastoEntity)

    @Insert
    suspend fun insertarPartes(partes: List<CompartidoParteEntity>)

    @Query("DELETE FROM compartido_parte WHERE gastoId = :gastoId")
    suspend fun borrarPartes(gastoId: Long)

    @Query("DELETE FROM compartido_gasto WHERE id = :id")
    suspend fun borrarGasto(id: Long)

    /** Crea o reemplaza el gasto junto con sus partes, todo o nada. */
    @Transaction
    suspend fun guardarGasto(gasto: CompartidoGastoEntity, partes: List<CompartidoParteEntity>): Long {
        val id = if (gasto.id == 0L) {
            insertarGasto(gasto)
        } else {
            actualizarGasto(gasto)
            borrarPartes(gasto.id)
            gasto.id
        }
        insertarPartes(partes.map { it.copy(id = 0, gastoId = id) })
        return id
    }

    @Transaction
    suspend fun eliminarGasto(id: Long) {
        borrarPartes(id)
        borrarGasto(id)
    }

    // Pagos.

    @Query("SELECT * FROM compartido_pago WHERE grupoId = :grupoId ORDER BY fecha DESC, id DESC")
    fun observarPagos(grupoId: Long): Flow<List<CompartidoPagoEntity>>

    @Query("SELECT * FROM compartido_pago WHERE id = :id")
    suspend fun obtenerPago(id: Long): CompartidoPagoEntity?

    @Insert
    suspend fun insertarPago(pago: CompartidoPagoEntity): Long

    @Update
    suspend fun actualizarPago(pago: CompartidoPagoEntity)

    @Query("DELETE FROM compartido_pago WHERE id = :id")
    suspend fun eliminarPago(id: Long)
}
