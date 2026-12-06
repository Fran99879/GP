package com.tallerapp.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Gastos compartidos (ROADMAP §11). Los grupos son globales: no llevan negocioId.
// Los nombres de los índices deben coincidir con MIGRATION_15_16: Room los valida al abrir
// la base y un nombre distinto aborta el arranque.

/** Un grupo de gastos compartidos: un viaje, un asado, la casa. */
@Entity(tableName = "compartido_grupo")
data class CompartidoGrupoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val createdAt: Long,
)

/** Una persona del grupo. El orden del grupo es el de alta (`id`). */
@Entity(
    tableName = "compartido_participante",
    indices = [Index(value = ["grupoId"], name = "ix_compartido_participante_grupo")],
)
data class CompartidoParticipanteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val grupoId: Long,
    val nombre: String,
    val createdAt: Long,
)

/** Un gasto del grupo. Cuánto le toca a cada uno está en [CompartidoParteEntity]. */
@Entity(
    tableName = "compartido_gasto",
    indices = [Index(value = ["grupoId"], name = "ix_compartido_gasto_grupo")],
)
data class CompartidoGastoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val grupoId: Long,
    val pagadorId: Long,
    val concepto: String,
    val montoCentavos: Long,
    val fecha: Long,
    /** "IGUAL" | "EXACTO". Ver `Reparto`. */
    val reparto: String,
    val createdAt: Long,
)

/** La parte de un gasto que le toca a un participante. Las partes suman el monto del gasto. */
@Entity(
    tableName = "compartido_parte",
    indices = [Index(value = ["gastoId"], name = "ix_compartido_parte_gasto")],
)
data class CompartidoParteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gastoId: Long,
    val participanteId: Long,
    val montoCentavos: Long,
)

/** Un pago entre dos participantes para saldar deudas del grupo. */
@Entity(
    tableName = "compartido_pago",
    indices = [Index(value = ["grupoId"], name = "ix_compartido_pago_grupo")],
)
data class CompartidoPagoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val grupoId: Long,
    val deId: Long,
    val aId: Long,
    val montoCentavos: Long,
    val fecha: Long,
    val nota: String,
    val createdAt: Long,
)

/** Fila de la lista de grupos: el grupo con su cantidad de personas y el total gastado. */
data class CompartidoGrupoResumenFila(
    val id: Long,
    val nombre: String,
    val personas: Int,
    val totalCentavos: Long,
)
