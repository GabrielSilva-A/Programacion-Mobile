package com.example.recordatoriocontextuales.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.recordatoriocontextuales.data.ReminderData
import com.example.recordatoriocontextuales.model.Recordatorio
import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import com.example.recordatoriocontextuales.model.EstadoRecordatorio
import com.example.recordatoriocontextuales.ui.components.SelectorFormulario
import com.example.recordatoriocontextuales.ui.viewmodel.OperacionCrudUiState
import com.example.recordatoriocontextuales.ui.components.EstadoContenido
import com.example.recordatoriocontextuales.ui.state.DetalleUiState
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import com.example.recordatoriocontextuales.ui.viewmodel.RecordatoriosViewModel
import java.time.format.DateTimeFormatter

@Composable
fun DetalleRecordatorioRoute(
    id: Int,
    viewModel: RecordatoriosViewModel,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.detalle.collectAsStateWithLifecycle()
    val operacion by viewModel.operacion.collectAsStateWithLifecycle()
    var editando by remember(id) { mutableStateOf(false) }
    var eliminando by remember(id) { mutableStateOf(false) }
    var mensaje by remember(id) { mutableStateOf<String?>(null) }
    LaunchedEffect(operacion, id) {
        val resultado = operacion
        if (resultado is OperacionCrudUiState.Exito && resultado.id == id && resultado.eliminado) {
            eliminando = false
            viewModel.reiniciarOperacion()
            onVolver()
        } else if (editando && resultado is OperacionCrudUiState.Exito && resultado.id == id && !resultado.eliminado) {
            editando = false
            mensaje = "Recordatorio actualizado"
            viewModel.reiniciarOperacion()
        }
    }
    var consultaIniciada by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id, viewModel) {
        viewModel.cargarDetalle(id)
        consultaIniciada = true
    }
    val visible = if (!consultaIniciada ||
        (estado is DetalleUiState.Datos && (estado as DetalleUiState.Datos).recordatorio.id != id)
    ) DetalleUiState.Cargando else estado
    val datos = visible as? DetalleUiState.Datos
    if (editando && datos != null) {
        FormularioEdicion(datos.recordatorio, operacion, viewModel::actualizarRecordatorio,
            onCancelar = { editando = false; viewModel.reiniciarOperacion() }, modifier = modifier)
    } else {
        DetalleRecordatorioScreen(visible, { viewModel.cargarDetalle(id) }, onVolver, modifier,
            onEditar = { viewModel.reiniciarOperacion(); mensaje = null; editando = true },
            mensaje = mensaje,
            onEliminar = { viewModel.reiniciarOperacion(); eliminando = true },
            ocupado = operacion == OperacionCrudUiState.Procesando)
        if (eliminando) {
            val ocupado = operacion == OperacionCrudUiState.Procesando
            AlertDialog(
                onDismissRequest = { if (!ocupado) { eliminando = false; viewModel.reiniciarOperacion() } },
                title = { Text("Eliminar recordatorio") },
                text = {
                    Column {
                        Text("¿Querés eliminar este recordatorio? Esta acción no se puede deshacer.")
                        val resultado = operacion
                        if (resultado is OperacionCrudUiState.Error) {
                            Text(resultado.mensaje, color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.eliminarRecordatorio(id) }, enabled = !ocupado) {
                        Text(if (ocupado) "Eliminando..." else "Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { eliminando = false; viewModel.reiniciarOperacion() }, enabled = !ocupado) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@Composable
fun DetalleRecordatorioScreen(
    estado: DetalleUiState,
    onReintentar: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    onEditar: (() -> Unit)? = null,
    mensaje: String? = null,
    onEliminar: (() -> Unit)? = null,
    ocupado: Boolean = false
) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("Detalle del recordatorio", style = MaterialTheme.typography.headlineMedium)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (estado) {
                DetalleUiState.Inicial, DetalleUiState.Cargando ->
                    EstadoContenido("Cargando recordatorio...", cargando = true)
                DetalleUiState.NoEncontrado ->
                    EstadoContenido("Recordatorio no encontrado")
                is DetalleUiState.Error ->
                    EstadoContenido(estado.mensaje, esError = true, onReintentar = onReintentar)
                is DetalleUiState.Datos ->
                    ContenidoDetalle(estado.recordatorio, Modifier.fillMaxSize())
            }
        }
        mensaje?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (estado is DetalleUiState.Datos && onEditar != null) {
            Button(onClick = onEditar, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) { Text("Editar recordatorio") }
        }
        if (estado is DetalleUiState.Datos && onEliminar != null) {
            OutlinedButton(onClick = onEliminar, enabled = !ocupado, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Eliminar recordatorio")
            }
        }
        OutlinedButton(onClick = onVolver, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) {
            Text("Volver al listado")
        }
    }
}

@Composable
private fun ContenidoDetalle(recordatorio: Recordatorio, modifier: Modifier = Modifier) {
    val formato = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    Column(modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(recordatorio.categoria.etiqueta, color = MaterialTheme.colorScheme.primary)
                Text(recordatorio.titulo, style = MaterialTheme.typography.headlineSmall)
                Text("Prioridad: ${recordatorio.prioridad.etiqueta}")
                Text("Estado: ${recordatorio.estado.etiqueta}")
            }
        }
        CampoDetalle("Descripción", recordatorio.descripcion.ifBlank { "Sin descripción" })
        CampoDetalle("Identificador", recordatorio.id.toString())
        CampoDetalle("Fecha de vencimiento", recordatorio.fechaVencimiento?.format(formato) ?: "Sin fecha asignada")
        CampoDetalle("Ubicación", recordatorio.ubicacion?.let {
            listOfNotNull(it.descripcion?.takeIf { d -> d.isNotBlank() },
                "${it.latitud}, ${it.longitud}").joinToString("\n")
        } ?: "Sin ubicación asignada")
        CampoDetalle("Aviso", recordatorio.aviso?.format(formato) ?: "Sin aviso configurado")
        CampoDetalle("Sincronización", if (recordatorio.sincronizado) "Sincronizado" else "No sincronizado")
    }
}

@Composable
private fun CampoDetalle(etiqueta: String, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.titleSmall)
        Text(valor, style = MaterialTheme.typography.bodyLarge)
        HorizontalDivider()
    }
}

@Preview(showBackground = true)
@Composable
private fun DetalleDatosPreview() {
    RecordatorioContextualesTheme {
        DetalleRecordatorioScreen(DetalleUiState.Datos(ReminderData.recordatorios.first()), {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun DetalleCargaPreview() {
    RecordatorioContextualesTheme { DetalleRecordatorioScreen(DetalleUiState.Cargando, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun DetalleErrorPreview() {
    RecordatorioContextualesTheme { DetalleRecordatorioScreen(DetalleUiState.Error("No se pudo cargar el recordatorio"), {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun DetalleAusentePreview() {
    RecordatorioContextualesTheme { DetalleRecordatorioScreen(DetalleUiState.NoEncontrado, {}, {}) }
}

@Composable
private fun FormularioEdicion(
    original: Recordatorio,
    operacion: OperacionCrudUiState,
    onGuardar: (Recordatorio) -> Unit,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var titulo by remember(original.id) { mutableStateOf(original.titulo) }
    var descripcion by remember(original.id) { mutableStateOf(original.descripcion) }
    var categoria by remember(original.id) { mutableStateOf(original.categoria) }
    var prioridad by remember(original.id) { mutableStateOf(original.prioridad) }
    var estado by remember(original.id) { mutableStateOf(original.estado) }
    val ocupado = operacion == OperacionCrudUiState.Procesando
    val tituloValido = titulo.trim().length >= 4
    val descripcionValida = descripcion.length <= 200
    Column(modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Editar recordatorio", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(titulo, { titulo = it }, label = { Text("Título") },
            enabled = !ocupado, isError = !tituloValido, modifier = Modifier.fillMaxWidth(),
            supportingText = { if (!tituloValido) Text("Mínimo 4 caracteres") })
        OutlinedTextField(descripcion, { descripcion = it }, label = { Text("Descripción") },
            enabled = !ocupado, isError = !descripcionValida, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text("${descripcion.length}/200") })
        SelectorFormulario("Categoría", listOf(Categoria.Personal, Categoria.Trabajo, Categoria.Salud, Categoria.Estudios),
            categoria, { it.etiqueta }, { categoria = it }, null, !ocupado)
        SelectorFormulario("Prioridad", listOf(Prioridad.Baja, Prioridad.Media, Prioridad.Alta),
            prioridad, { it.etiqueta }, { prioridad = it }, null, !ocupado)
        SelectorFormulario("Estado", listOf(EstadoRecordatorio.Pendiente, EstadoRecordatorio.EnCurso, EstadoRecordatorio.Completado),
            estado, { it.etiqueta }, { estado = it }, null, !ocupado)
        if (operacion is OperacionCrudUiState.Error) {
            Text(operacion.mensaje, color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = { onGuardar(original.copy(titulo = titulo.trim(), descripcion = descripcion,
            categoria = categoria, prioridad = prioridad, estado = estado)) },
            enabled = !ocupado && tituloValido && descripcionValida, modifier = Modifier.fillMaxWidth()) {
            Text(if (ocupado) "Guardando..." else "Guardar cambios")
        }
        OutlinedButton(onClick = onCancelar, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) {
            Text("Cancelar")
        }
    }
}
