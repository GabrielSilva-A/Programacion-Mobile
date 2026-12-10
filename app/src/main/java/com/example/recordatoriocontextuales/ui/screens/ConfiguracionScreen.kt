package com.example.recordatoriocontextuales.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.recordatoriocontextuales.model.*
import com.example.recordatoriocontextuales.ui.viewmodel.ConfiguracionViewModel

@Composable
fun ConfiguracionRoute(viewModel: ConfiguracionViewModel, onCerrarSesion: (() -> Unit)? = null, onVolver: () -> Unit) {
    val preferencias by viewModel.preferencias.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val guardando by viewModel.guardando.collectAsStateWithLifecycle()
    val pendientes by viewModel.pendientes.collectAsStateWithLifecycle()
    val sincronizando by viewModel.sincronizando.collectAsStateWithLifecycle()
    val mensajeSync by viewModel.mensajeSync.collectAsStateWithLifecycle()
    ConfiguracionScreen(preferencias, viewModel::cambiarModoOscuro,
        viewModel::cambiarMostrarCompletados, viewModel::cambiarOrden, onVolver,
        error = error, guardando = guardando, pendientes = pendientes,
        sincronizando = sincronizando, mensajeSync = mensajeSync, onSincronizar = viewModel::sincronizarAhora, servicioRemoto = viewModel.servicioRemoto, servicioDisponible = viewModel.servicioDisponible, onCerrarSesion = onCerrarSesion)
}

@Composable
fun ConfiguracionScreen(
    preferencias: PreferenciasUsuario,
    onOscuro: (Boolean) -> Unit,
    onCompletados: (Boolean) -> Unit,
    onOrden: (OrdenRecordatorios) -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    guardando: Boolean = false,
    pendientes: Int = 0,
    sincronizando: Boolean = false,
    mensajeSync: String? = null,
    onSincronizar: (() -> Unit)? = null,
    servicioRemoto: String = "Servicio remoto simulado",
    servicioDisponible: Boolean = true,
    onCerrarSesion: (() -> Unit)? = null
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Configuración", style = MaterialTheme.typography.headlineMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Modo oscuro", Modifier.weight(1f))
            Switch(preferencias.modoOscuro, onOscuro, enabled = !guardando)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mostrar completados", Modifier.weight(1f))
            Switch(preferencias.mostrarCompletados, onCompletados, enabled = !guardando)
        }
        Text("Ordenar recordatorios por")
        OrdenRecordatorios.entries.forEach { orden ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(preferencias.orden == orden, { onOrden(orden) }, enabled = !guardando)
                Text(if (orden == OrdenRecordatorios.FECHA) "Fecha de vencimiento" else "Prioridad")
            }
        }
        if (guardando) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (onSincronizar != null) {
            HorizontalDivider()
            Text("Sincronización", style = MaterialTheme.typography.titleLarge)
            Text(servicioRemoto)
            Text("Operaciones pendientes: $pendientes")
            Button(onClick = onSincronizar, enabled = !sincronizando && servicioDisponible,
                modifier = Modifier.fillMaxWidth()) {
                Text(if (sincronizando) "Sincronizando..." else "Sincronizar ahora")
            }
            if (sincronizando) LinearProgressIndicator(Modifier.fillMaxWidth())
            mensajeSync?.let { Text(it) }
        }
        if (onCerrarSesion != null) {
            var confirmar by remember { mutableStateOf(false) }
            OutlinedButton(onClick = { confirmar = true }, modifier = Modifier.testTag("cerrar_sesion")) { Text("Cerrar sesión") }
            if (confirmar) AlertDialog(onDismissRequest = { confirmar = false }, title = { Text("¿Cerrar sesión?") }, text = { Text("Tus recordatorios permanecerán guardados.") }, confirmButton = { TextButton(onClick = { confirmar = false; onCerrarSesion() }, modifier = Modifier.testTag("confirmar_cierre")) { Text("Cerrar sesión") } }, dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } })
        }
        OutlinedButton(onClick = onVolver, enabled = !guardando) { Text("Volver al listado") }
    }
}
