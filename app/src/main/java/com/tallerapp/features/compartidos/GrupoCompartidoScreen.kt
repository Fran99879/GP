package com.tallerapp.features.compartidos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tallerapp.core.export.Compartir
import com.tallerapp.core.export.PdfExporter
import com.tallerapp.core.ui.components.BotonGhost
import com.tallerapp.core.ui.components.CampoMonto
import com.tallerapp.core.ui.components.CampoTexto
import com.tallerapp.core.ui.components.FechaPicker
import com.tallerapp.core.ui.components.FilaLista
import com.tallerapp.core.ui.components.SelectorOpciones
import com.tallerapp.core.ui.components.TextoFila
import com.tallerapp.core.ui.components.TextoMuted
import com.tallerapp.core.ui.components.TituloBarra
import com.tallerapp.core.ui.components.anchoContenido
import com.tallerapp.core.ui.components.conTopeDeEscala
import com.tallerapp.core.ui.theme.Deuda
import com.tallerapp.core.ui.theme.Ingreso
import com.tallerapp.core.util.Dinero
import com.tallerapp.core.util.Fechas
import com.tallerapp.domain.model.PagoCompartido
import com.tallerapp.domain.model.Participante
import com.tallerapp.domain.validation.PagoCompartidoErrores

/** Pago que se está cargando o editando en el diálogo. */
private data class PagoEnEdicion(
    val id: Long = 0,
    val deId: Long? = null,
    val aId: Long? = null,
    val montoCentavos: Long? = null,
    val fecha: Long = Fechas.hoyInicioMillis(),
    val nota: String = "",
)

/** Un grupo de gastos compartidos: movimientos y saldos (ROADMAP §11). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrupoCompartidoScreen(
    viewModel: GrupoCompartidoViewModel,
    onBack: () -> Unit,
    onNuevoGasto: () -> Unit,
    onEditarGasto: (Long) -> Unit,
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pestania by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var pago by remember { mutableStateOf<PagoEnEdicion?>(null) }
    var personas by remember { mutableStateOf(false) }
    var renombrando by remember { mutableStateOf(false) }
    var eliminando by remember { mutableStateOf(false) }

    // Si el grupo deja de existir (se eliminó), no hay nada que mostrar.
    LaunchedEffect(estado) { if (estado is EstadoGrupo.NoExiste) onBack() }

    val ui = (estado as? EstadoGrupo.Listo)?.ui

    Scaffold(
        topBar = {
            TopAppBar(
                title = { TituloBarra(ui?.detalle?.grupo?.nombre ?: "Grupo") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← Atrás") } },
                actions = {
                    if (ui != null) {
                        TextButton(onClick = { menu = true }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Personas") }, onClick = { menu = false; personas = true })
                            DropdownMenuItem(text = { Text("Cambiar nombre") }, onClick = { menu = false; renombrando = true })
                            DropdownMenuItem(
                                text = { Text("Compartir resumen (PDF)") },
                                onClick = {
                                    menu = false
                                    val uri = PdfExporter.generar(context, CompartidoContenido.construir(ui))
                                    Compartir.archivo(context, uri, "application/pdf")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar grupo", color = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; eliminando = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (ui == null) return@Scaffold
        Column(modifier = Modifier.padding(padding).fillMaxSize().anchoContenido()) {
            PrimaryTabRow(selectedTabIndex = pestania) {
                listOf("Movimientos", "Saldos").forEachIndexed { i, etiqueta ->
                    Tab(
                        selected = pestania == i,
                        onClick = { pestania = i },
                        text = {
                            // Alto fijo, como la barra inferior: con letra grande, palabra entera y chica.
                            Text(
                                etiqueta,
                                fontSize = conTopeDeEscala(MaterialTheme.typography.titleSmall.fontSize),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
            when (pestania) {
                0 -> Movimientos(
                    ui = ui,
                    onNuevoGasto = onNuevoGasto,
                    onNuevoPago = { pago = PagoEnEdicion() },
                    onEditarGasto = onEditarGasto,
                    onEditarPago = { p -> pago = PagoEnEdicion(p.id, p.deId, p.aId, p.montoCentavos, p.fecha, p.nota) },
                )
                else -> Saldos(
                    ui = ui,
                    onRegistrarPago = { t -> pago = PagoEnEdicion(deId = t.de.id, aId = t.a.id, montoCentavos = t.montoCentavos) },
                )
            }
        }
    }

    if (ui == null) return
    val participantes = ui.detalle.participantes

    pago?.let { inicial ->
        PagoDialog(
            inicial = inicial,
            participantes = participantes,
            onCerrar = { pago = null },
            onGuardar = { p, onErrores ->
                viewModel.guardarPago(p.id, p.deId, p.aId, p.montoCentavos, p.fecha, p.nota, onErrores) { pago = null }
            },
            onEliminar = if (inicial.id != 0L) { { viewModel.eliminarPago(inicial.id); pago = null } } else null,
        )
    }

    if (personas) {
        PersonasDialog(
            participantes = participantes,
            onCerrar = { personas = false },
            onGuardar = viewModel::guardarPersona,
            onEliminar = viewModel::eliminarPersona,
        )
    }

    if (renombrando) {
        TextoDialog(
            titulo = "Nombre del grupo",
            etiqueta = "Nombre",
            inicial = ui.detalle.grupo.nombre,
            onCerrar = { renombrando = false },
            onGuardar = { nombre, onError -> viewModel.renombrar(nombre) { e -> if (e == null) renombrando = false else onError(e) } },
        )
    }

    if (eliminando) {
        AlertDialog(
            onDismissRequest = { eliminando = false },
            title = { Text("Eliminar grupo") },
            text = {
                Text("¿Eliminar \"${ui.detalle.grupo.nombre}\" con todos sus gastos y pagos? Esta acción no se puede deshacer.")
            },
            confirmButton = {
                TextButton(onClick = { eliminando = false; viewModel.eliminar() }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { eliminando = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Movimientos(
    ui: GrupoCompartidoUi,
    onNuevoGasto: () -> Unit,
    onNuevoPago: () -> Unit,
    onEditarGasto: (Long) -> Unit,
    onEditarPago: (PagoCompartido) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BotonGhost("＋  Gasto", onNuevoGasto, modifier = Modifier.weight(1f))
                BotonGhost("＋  Pago", onNuevoPago, modifier = Modifier.weight(1f), enabled = ui.detalle.participantes.size > 1)
            }
        }
        item {
            TextoMuted(
                "Total gastado: ${Dinero.formatear(ui.totalCentavos)} · " +
                    if (ui.detalle.participantes.size == 1) "1 persona" else "${ui.detalle.participantes.size} personas",
            )
        }
        if (ui.movimientos.isEmpty()) {
            item { TextoMuted("Todavía no hay gastos. Cargá el primero con \"＋ Gasto\".") }
        }
        items(ui.movimientos, key = { it.clave }) { m ->
            when (m) {
                is MovimientoCompartido.Gasto -> FilaLista(
                    titulo = m.gasto.concepto,
                    subtitulo = "${Fechas.formatear(m.fecha)} · Pagó ${m.pagador} · " +
                        if (m.entre == 1) "para 1 persona" else "entre ${m.entre}",
                    valor = Dinero.formatear(m.gasto.montoCentavos),
                    modifier = Modifier.clickable { onEditarGasto(m.gasto.id) },
                )
                is MovimientoCompartido.Pago -> FilaLista(
                    titulo = "${m.de} le pagó a ${m.a}",
                    subtitulo = Fechas.formatear(m.fecha) + if (m.pago.nota.isNotBlank()) " · ${m.pago.nota}" else "",
                    valor = Dinero.formatear(m.pago.montoCentavos),
                    valorColor = Ingreso,
                    modifier = Modifier.clickable { onEditarPago(m.pago) },
                )
            }
        }
    }
}

@Composable
private fun Saldos(ui: GrupoCompartidoUi, onRegistrarPago: (TransferenciaVista) -> Unit) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item { Text("Para quedar a mano", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        if (ui.transferencias.isEmpty()) {
            item { TextoMuted(if (ui.movimientos.isEmpty()) "Todavía no hay gastos." else "Están todos a mano. 🎉") }
        }
        items(ui.transferencias, key = { "t${it.de.id}-${it.a.id}" }) { t ->
            FilaLista(
                titulo = "${t.de.nombre} le paga a ${t.a.nombre}",
                valor = Dinero.formatear(t.montoCentavos),
                acciones = { TextButton(onClick = { onRegistrarPago(t) }) { Text("Registrar pago") } },
            )
        }
        item {
            Text(
                "Saldo de cada uno",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        items(ui.saldos, key = { "s${it.participante.id}" }) { (persona, s) ->
            // Sin columna de valor: con letra grande, el detalle se cortaba ("Le tocaba $ 6…").
            FilaLista(
                titulo = persona.nombre,
                extra = {
                    TextoFila(
                        CompartidoContenido.textoSaldo(s.saldo).replaceFirstChar { it.uppercase() },
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            s.saldo > 0 -> Ingreso
                            s.saldo < 0 -> Deuda
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    TextoFila(
                        "Puso ${Dinero.formatear(s.puso)} · Le tocaba ${Dinero.formatear(s.leTocaba)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                    )
                },
            )
        }
    }
}

@Composable
private fun PagoDialog(
    inicial: PagoEnEdicion,
    participantes: List<Participante>,
    onCerrar: () -> Unit,
    onGuardar: (PagoEnEdicion, (PagoCompartidoErrores) -> Unit) -> Unit,
    onEliminar: (() -> Unit)?,
) {
    var de by remember { mutableStateOf(participantes.find { it.id == inicial.deId }) }
    var a by remember { mutableStateOf(participantes.find { it.id == inicial.aId }) }
    var monto by remember { mutableStateOf(inicial.montoCentavos?.let(Dinero::centavosAEntrada) ?: "") }
    var fecha by remember { mutableStateOf(inicial.fecha) }
    var nota by remember { mutableStateOf(inicial.nota) }
    var errores by remember { mutableStateOf(PagoCompartidoErrores()) }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (inicial.id == 0L) "Registrar pago" else "Editar pago") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectorOpciones("Paga", de, participantes, { it.nombre }, { de = it }, error = errores.de)
                SelectorOpciones("Recibe", a, participantes, { it.nombre }, { a = it }, error = errores.a)
                CampoMonto(monto, { monto = it }, "Monto", error = errores.monto)
                FechaPicker(fecha, { fecha = it })
                CampoTexto(nota, { nota = it }, "Nota (opcional)", error = errores.nota)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onGuardar(
                    PagoEnEdicion(inicial.id, de?.id, a?.id, Dinero.parsearACentavos(monto), fecha, nota),
                ) { errores = it }
            }) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (onEliminar != null) {
                    TextButton(onClick = onEliminar) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        },
    )
}

/** Alta, cambio de nombre y baja de las personas del grupo. */
@Composable
private fun PersonasDialog(
    participantes: List<Participante>,
    onCerrar: () -> Unit,
    onGuardar: (Long, String, (String?) -> Unit) -> Unit,
    onEliminar: (Long, (String?) -> Unit) -> Unit,
) {
    var nueva by remember { mutableStateOf("") }
    var errorNueva by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var renombrando by remember { mutableStateOf<Participante?>(null) }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Personas") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                participantes.forEach { p ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextoFila(p.nombre, modifier = Modifier.weight(1f))
                        TextButton(onClick = { renombrando = p }) { Text("Editar") }
                        TextButton(onClick = { onEliminar(p.id) { aviso = it } }) { Text("✕") }
                    }
                }
                aviso?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                CampoTexto(nueva, { nueva = it; errorNueva = null }, "Agregar persona", error = errorNueva)
                TextButton(
                    enabled = nueva.isNotBlank(),
                    onClick = {
                        onGuardar(0L, nueva) { e -> if (e == null) nueva = "" else errorNueva = e }
                    },
                ) { Text("+ Agregar") }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Listo") } },
    )

    renombrando?.let { p ->
        TextoDialog(
            titulo = "Cambiar nombre",
            etiqueta = "Nombre",
            inicial = p.nombre,
            onCerrar = { renombrando = null },
            onGuardar = { nombre, onError -> onGuardar(p.id, nombre) { e -> if (e == null) renombrando = null else onError(e) } },
        )
    }
}

/** Diálogo de un solo campo de texto, con el error que devuelva [onGuardar]. */
@Composable
private fun TextoDialog(
    titulo: String,
    etiqueta: String,
    inicial: String,
    onCerrar: () -> Unit,
    onGuardar: (String, (String) -> Unit) -> Unit,
) {
    var texto by remember { mutableStateOf(inicial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        text = { CampoTexto(texto, { texto = it; error = null }, etiqueta, error = error) },
        confirmButton = { TextButton(onClick = { onGuardar(texto) { error = it } }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
    )
}
