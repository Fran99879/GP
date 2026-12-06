package com.tallerapp.features.compartidos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tallerapp.core.ui.components.CampoMonto
import com.tallerapp.core.ui.components.CampoTexto
import com.tallerapp.core.ui.components.FechaPicker
import com.tallerapp.core.ui.components.PrimaryButton
import com.tallerapp.core.ui.components.SelectorOpciones
import com.tallerapp.core.ui.components.TextoFila
import com.tallerapp.core.ui.components.TextoMuted
import com.tallerapp.core.ui.components.TituloBarra
import com.tallerapp.core.ui.components.anchoContenido
import com.tallerapp.core.util.Dinero
import com.tallerapp.domain.compartido.RepartoCalculadora
import com.tallerapp.domain.compartido.RepartoResultado
import com.tallerapp.domain.model.Reparto

/** Alta y edición de un gasto compartido (ROADMAP §11). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GastoCompartidoScreen(viewModel: GastoCompartidoViewModel, onBack: () -> Unit) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var confirmarEliminar by remember { mutableStateOf(false) }

    LaunchedEffect(ui.terminado) { if (ui.terminado) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { TituloBarra(if (ui.esEdicion) "Editar gasto" else "Nuevo gasto") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← Atrás") } },
            )
        },
    ) { padding ->
        if (ui.cargando) return@Scaffold
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .anchoContenido()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CampoTexto(ui.concepto, viewModel::onConcepto, "Concepto (ej.: Cena)", error = ui.errores.concepto)
            CampoMonto(ui.monto, viewModel::onMonto, "Monto", error = ui.errores.monto)
            FechaPicker(ui.fecha, viewModel::onFecha)
            SelectorOpciones(
                etiqueta = "Pagó",
                seleccionado = ui.participantes.find { it.id == ui.pagadorId },
                opciones = ui.participantes,
                textoOpcion = { it.nombre },
                onSeleccion = { viewModel.onPagador(it.id) },
                error = ui.errores.pagador,
            )

            Text("Cómo se divide", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = ui.reparto == Reparto.IGUAL,
                    onClick = { viewModel.onReparto(Reparto.IGUAL) },
                    label = { Text("Partes iguales") },
                )
                FilterChip(
                    selected = ui.reparto == Reparto.EXACTO,
                    onClick = { viewModel.onReparto(Reparto.EXACTO) },
                    label = { Text("Montos exactos") },
                )
            }

            when (ui.reparto) {
                Reparto.IGUAL -> RepartoIgual(ui, viewModel)
                Reparto.EXACTO -> RepartoExacto(ui, viewModel)
            }
            ui.errores.reparto?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            PrimaryButton("Guardar", viewModel::guardar, modifier = Modifier.padding(top = 8.dp))
            if (ui.esEdicion) {
                TextButton(onClick = { confirmarEliminar = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Eliminar gasto", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmarEliminar) {
        AlertDialog(
            onDismissRequest = { confirmarEliminar = false },
            title = { Text("Eliminar gasto") },
            text = { Text("¿Eliminar \"${ui.concepto}\"? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { confirmarEliminar = false; viewModel.eliminar() }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmarEliminar = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun RepartoIgual(ui: GastoFormUi, viewModel: GastoCompartidoViewModel) {
    // Vista previa de cada parte, con el mismo cálculo que se guarda.
    val partes = ui.montoCentavos
        ?.let { RepartoCalculadora.iguales(it, ui.seleccionados, ui.participantes.map { p -> p.id }) }
        .let { it as? RepartoResultado.Valido }
        ?.partes
        ?.associate { it.participanteId to it.montoCentavos }
        .orEmpty()
    val todos = ui.seleccionados.size == ui.participantes.size

    TextButton(onClick = { viewModel.onTodos(!todos) }) { Text(if (todos) "Ninguno" else "Todos") }
    ui.participantes.forEach { p ->
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = p.id in ui.seleccionados, onCheckedChange = { viewModel.onSeleccion(p.id, it) })
            TextoFila(p.nombre, modifier = Modifier.weight(1f))
            partes[p.id]?.let { Text(Dinero.formatear(it)) }
        }
    }
}

@Composable
private fun RepartoExacto(ui: GastoFormUi, viewModel: GastoCompartidoViewModel) {
    ui.participantes.forEach { p ->
        CampoMonto(ui.exactos[p.id] ?: "", { viewModel.onExacto(p.id, it) }, p.nombre)
    }
    val total = ui.montoCentavos ?: 0L
    val falta = total - ui.asignadoCentavos
    TextoMuted(
        "Asignado ${Dinero.formatear(ui.asignadoCentavos)} de ${Dinero.formatear(total)}" +
            when {
                falta > 0 -> " · Falta ${Dinero.formatear(falta)}"
                falta < 0 -> " · Sobran ${Dinero.formatear(-falta)}"
                else -> " ✓"
            },
    )
}
