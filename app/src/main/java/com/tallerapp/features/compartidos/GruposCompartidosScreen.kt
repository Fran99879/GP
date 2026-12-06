package com.tallerapp.features.compartidos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tallerapp.core.ui.components.CampoTexto
import com.tallerapp.core.ui.components.FilaLista
import com.tallerapp.core.ui.components.TextoFila
import com.tallerapp.core.ui.components.TextoMuted
import com.tallerapp.core.ui.components.TituloBarra
import com.tallerapp.core.ui.components.anchoContenido
import com.tallerapp.core.util.Dinero
import com.tallerapp.domain.validation.GrupoErrores

/** Lista de grupos de gastos compartidos (ROADMAP §11). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GruposCompartidosScreen(
    viewModel: GruposCompartidosViewModel,
    onOpenMenu: () -> Unit,
    onAbrirGrupo: (Long) -> Unit,
) {
    val grupos by viewModel.grupos.collectAsStateWithLifecycle()
    var creando by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { TituloBarra("Gastos compartidos") },
                navigationIcon = { TextButton(onClick = onOpenMenu) { Text("☰") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { creando = true }) { Text("+ Nuevo grupo") }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().anchoContenido().padding(horizontal = 16.dp),
        ) {
            val lista = grupos
            when {
                lista == null -> Unit
                lista.isEmpty() -> Column(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Dividí los gastos de un viaje, un asado o la casa.",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextoMuted(
                        "Creá un grupo, cargá quién pagó cada cosa y la app te dice quién le tiene que " +
                            "pagar a quién. Las personas del grupo no necesitan tener la app.",
                    )
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 16.dp, bottom = 88.dp),
                ) {
                    items(lista, key = { it.id }) { grupo ->
                        FilaLista(
                            titulo = grupo.nombre,
                            subtitulo = if (grupo.personas == 1) "1 persona" else "${grupo.personas} personas",
                            valor = Dinero.formatear(grupo.totalCentavos),
                            modifier = Modifier.clickable { onAbrirGrupo(grupo.id) },
                        )
                    }
                }
            }
        }
    }

    if (creando) {
        NuevoGrupoDialog(
            onCerrar = { creando = false },
            onCrear = { nombre, personas, onErrores ->
                viewModel.crear(nombre, personas, onErrores) { id ->
                    creando = false
                    onAbrirGrupo(id)
                }
            },
        )
    }
}

@Composable
private fun NuevoGrupoDialog(
    onCerrar: () -> Unit,
    onCrear: (String, List<String>, (GrupoErrores) -> Unit) -> Unit,
) {
    var nombre by remember { mutableStateOf("") }
    var persona by remember { mutableStateOf("") }
    val personas = remember { mutableStateListOf<String>() }
    var errores by remember { mutableStateOf(GrupoErrores()) }

    fun agregarPersona() {
        val texto = persona.trim()
        if (texto.isNotEmpty()) {
            personas += texto
            persona = ""
        }
    }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Nuevo grupo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CampoTexto(nombre, { nombre = it }, "Nombre (ej.: Viaje a Bariloche)", error = errores.nombre)
                Text("Personas", style = MaterialTheme.typography.titleSmall)
                personas.forEachIndexed { i, p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextoFila(p, modifier = Modifier.weight(1f))
                        TextButton(onClick = { personas.removeAt(i) }) { Text("✕") }
                    }
                }
                CampoTexto(persona, { persona = it }, "Nombre de la persona", error = errores.participantes)
                TextButton(onClick = ::agregarPersona, enabled = persona.isNotBlank()) { Text("+ Agregar persona") }
                TextoMuted("Incluite a vos si también ponés plata.")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                // Lo que quedó escrito sin tocar "Agregar" también cuenta.
                agregarPersona()
                onCrear(nombre, personas.toList()) { errores = it }
            }) { Text("Crear") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
    )
}
