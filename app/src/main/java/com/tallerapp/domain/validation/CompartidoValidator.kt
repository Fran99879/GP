package com.tallerapp.domain.validation

import com.tallerapp.core.util.Dinero
import com.tallerapp.domain.compartido.ErrorReparto
import com.tallerapp.domain.compartido.RepartoCalculadora
import com.tallerapp.domain.compartido.RepartoResultado
import com.tallerapp.domain.model.BorradorGasto
import com.tallerapp.domain.model.ParteGasto
import com.tallerapp.domain.model.Reparto
import java.util.Locale

/** Errores al crear un grupo. */
data class GrupoErrores(val nombre: String? = null, val participantes: String? = null) {
    val esValido: Boolean get() = nombre == null && participantes == null
}

/** Errores de un gasto compartido. [reparto] explica por qué no se puede dividir. */
data class GastoCompartidoErrores(
    val concepto: String? = null,
    val monto: String? = null,
    val pagador: String? = null,
    val reparto: String? = null,
) {
    val esValido: Boolean get() = listOf(concepto, monto, pagador, reparto).all { it == null }
}

/** Errores de un pago entre participantes. */
data class PagoCompartidoErrores(
    val de: String? = null,
    val a: String? = null,
    val monto: String? = null,
    val nota: String? = null,
) {
    val esValido: Boolean get() = listOf(de, a, monto, nota).all { it == null }
}

/** Reglas de gastos compartidos (ROADMAP §11). Los textos se recortan antes de validar. */
object CompartidoValidator {

    const val NOMBRE_GRUPO_MAX = 50
    const val NOMBRE_PARTICIPANTE_MAX = 40
    const val CONCEPTO_MAX = 80
    const val NOTA_MAX = 200

    fun nombreGrupo(nombre: String): String? = textoObligatorio(nombre, NOMBRE_GRUPO_MAX, "Ingresá el nombre del grupo")

    /** El nombre no se puede repetir dentro del grupo, sin distinguir mayúsculas ni espacios. */
    fun nombreParticipante(nombre: String, otros: Collection<String>): String? {
        textoObligatorio(nombre, NOMBRE_PARTICIPANTE_MAX, "Ingresá el nombre")?.let { return it }
        val clave = clave(nombre)
        return if (otros.any { clave(it) == clave }) "Ya hay alguien con ese nombre en el grupo" else null
    }

    fun nuevoGrupo(nombre: String, participantes: List<String>): GrupoErrores {
        val errorParticipantes = if (participantes.isEmpty()) {
            "Agregá al menos una persona"
        } else {
            participantes.withIndex().firstNotNullOfOrNull { (i, p) -> nombreParticipante(p, participantes.take(i)) }
        }
        return GrupoErrores(nombre = nombreGrupo(nombre), participantes = errorParticipantes)
    }

    /**
     * Valida el gasto y, si todo está bien, devuelve sus partes. [orden] son los ids de los
     * participantes del grupo en su orden.
     */
    fun gasto(borrador: BorradorGasto, orden: List<Long>): Pair<GastoCompartidoErrores, List<ParteGasto>> {
        val monto = borrador.montoCentavos
        val errorMonto = if (monto == null || monto <= 0) "Ingresá un monto válido" else null
        var partes = emptyList<ParteGasto>()
        // Sin monto válido, revisar el reparto solo repetiría ese error.
        val errorReparto = if (errorMonto != null) {
            null
        } else {
            val resultado = when (borrador.reparto) {
                Reparto.IGUAL -> RepartoCalculadora.iguales(monto!!, borrador.seleccionados, orden)
                Reparto.EXACTO -> RepartoCalculadora.exactos(monto!!, borrador.montosExactos, orden)
            }
            when (resultado) {
                is RepartoResultado.Valido -> { partes = resultado.partes; null }
                is RepartoResultado.Invalido -> mensajeReparto(resultado)
            }
        }
        val errores = GastoCompartidoErrores(
            concepto = textoObligatorio(borrador.concepto, CONCEPTO_MAX, "Ingresá el concepto"),
            monto = errorMonto,
            pagador = if (borrador.pagadorId == null || borrador.pagadorId !in orden) "Elegí quién pagó" else null,
            reparto = errorReparto,
        )
        return errores to partes
    }

    fun pago(deId: Long?, aId: Long?, montoCentavos: Long?, nota: String, orden: List<Long>): PagoCompartidoErrores =
        PagoCompartidoErrores(
            de = if (deId == null || deId !in orden) "Elegí quién paga" else null,
            a = when {
                aId == null || aId !in orden -> "Elegí quién recibe"
                aId == deId -> "Tiene que ser otra persona"
                else -> null
            },
            monto = if (montoCentavos == null || montoCentavos <= 0) "Ingresá un monto válido" else null,
            nota = if (nota.trim().length > NOTA_MAX) "Máximo $NOTA_MAX caracteres" else null,
        )

    fun mensajeReparto(invalido: RepartoResultado.Invalido): String = when (invalido.error) {
        ErrorReparto.MONTO_INVALIDO -> "Revisá los montos"
        ErrorReparto.SIN_PARTICIPANTES -> "Elegí entre quiénes se divide"
        ErrorReparto.PARTICIPANTE_INVALIDO -> "Hay una persona que ya no está en el grupo"
        ErrorReparto.MONTO_MUY_CHICO -> "El monto es muy chico para dividirlo entre tantas personas"
        ErrorReparto.NO_SUMA ->
            if (invalido.diferencia > 0) {
                "Falta asignar ${Dinero.formatear(invalido.diferencia)}"
            } else {
                "Sobran ${Dinero.formatear(-invalido.diferencia)}"
            }
    }

    fun clave(nombre: String): String = nombre.trim().lowercase(Locale.ROOT)

    private fun textoObligatorio(valor: String, maximo: Int, siVacio: String): String? {
        val texto = valor.trim()
        return when {
            texto.isEmpty() -> siVacio
            texto.length > maximo -> "Máximo $maximo caracteres"
            else -> null
        }
    }
}
