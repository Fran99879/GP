package com.tallerapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Base de datos local de la aplicación (persistencia local).
 * v2 agrega Ingresos y Egresos. v3 agregó datos del taller (ya retirado).
 * v4 retira la tabla de trabajos del taller y agrega Deudas ("quién te debe").
 * v13 retira el método de pago del ingreso: la cuenta ya respondía lo mismo.
 * v14 agrega el catálogo de productos y las facturas (comprobante interno).
 * v15 convierte los contactos en clientes y proveedores con ficha propia.
 * v16 agrega los gastos compartidos (grupos, participantes, gastos, partes y pagos).
 *
 * Las actualizaciones preservan los datos mediante migraciones reales
 * (ver Migraciones.kt). Solo se recurre a un borrado en caso de downgrade.
 */
@Database(
    entities = [IngresoEntity::class, EgresoEntity::class, DeudaEntity::class, CategoriaEntity::class, CuentaEntity::class, MetaEntity::class, RecurrenteEntity::class, ContactoEntity::class, NegocioEntity::class, AgendaEntity::class, ProductoEntity::class, FacturaEntity::class, FacturaItemEntity::class, CompartidoGrupoEntity::class, CompartidoParticipanteEntity::class, CompartidoGastoEntity::class, CompartidoParteEntity::class, CompartidoPagoEntity::class],
    version = 16,
    exportSchema = false,
)
abstract class TallerDatabase : RoomDatabase() {

    abstract fun ingresoDao(): IngresoDao
    abstract fun egresoDao(): EgresoDao
    abstract fun deudaDao(): DeudaDao
    abstract fun categoriaDao(): CategoriaDao
    abstract fun cuentaDao(): CuentaDao
    abstract fun metaDao(): MetaDao
    abstract fun recurrenteDao(): RecurrenteDao
    abstract fun contactoDao(): ContactoDao
    abstract fun negocioDao(): NegocioDao
    abstract fun agendaDao(): AgendaDao
    abstract fun productoDao(): ProductoDao
    abstract fun facturaDao(): FacturaDao
    abstract fun compartidoDao(): CompartidoDao

    companion object {
        /** Versión del esquema, para que la copia de seguridad sepa qué guardó. */
        const val VERSION_ESQUEMA = 16

        @Volatile
        private var instancia: TallerDatabase? = null

        fun obtener(context: Context): TallerDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    TallerDatabase::class.java,
                    "tallerapp.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { instancia = it }
            }

        /**
         * Cierra la base y suelta el singleton. Solo lo usa la restauración de una copia, que
         * pisa el archivo: con la base abierta, SQLite seguiría escribiendo sobre lo viejo.
         * Después de esto hay que reiniciar la app.
         */
        fun cerrar() {
            synchronized(this) {
                instancia?.close()
                instancia = null
            }
        }
    }
}
