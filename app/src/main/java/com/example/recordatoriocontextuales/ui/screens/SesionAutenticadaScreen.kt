package com.example.recordatoriocontextuales.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import com.example.recordatoriocontextuales.ui.components.ContenedorAuth
import com.example.recordatoriocontextuales.ui.components.EstadoFormularioAuth
import com.example.recordatoriocontextuales.ui.state.AuthUiState
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import com.example.recordatoriocontextuales.ui.viewmodel.AuthViewModel

@Composable
fun SesionAutenticadaRoute(usuario: UsuarioAutenticado, viewModel: AuthViewModel, modifier: Modifier = Modifier) {
    val estado by viewModel.formulario.collectAsStateWithLifecycle()
    SesionAutenticadaScreen(usuario, estado, viewModel::cerrarSesion, modifier)
}

@Composable
fun SesionAutenticadaScreen(usuario: UsuarioAutenticado, estado: AuthUiState,
                           onCerrarSesion: () -> Unit, modifier: Modifier = Modifier) {
    var confirmar by rememberSaveable(usuario.uid) { mutableStateOf(false) }
    BackHandler(enabled = estado.procesando) {}
    ContenedorAuth("Sesión iniciada", "Área privada protegida", modifier) {
        Text(usuario.email ?: "Usuario autenticado")
        Text("Los recordatorios estarán disponibles cuando se complete el aislamiento de datos.")
        EstadoFormularioAuth(estado)
        OutlinedButton(onClick = { confirmar = true }, enabled = !estado.procesando,
            modifier = Modifier.fillMaxWidth().testTag("cerrar_sesion")) {
            Text(if (estado.procesando) "Cerrando sesión..." else "Cerrar sesión")
        }
    }
    if (confirmar && !estado.procesando) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("¿Cerrar sesión?") },
            text = { Text("Deberás volver a ingresar tus credenciales. Tus recordatorios no se eliminarán.") },
            confirmButton = {
                TextButton(onClick = {
                    if (confirmar) {
                        confirmar = false
                        onCerrarSesion()
                    }
                }, modifier = Modifier.testTag("confirmar_cierre")) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } }
        )
    }
}

@Preview(name = "Claro", showBackground = true)
@Composable
private fun SesionClaroPreview() {
    RecordatorioContextualesTheme(darkTheme = false, dynamicColor = false) {
        Surface { SesionAutenticadaScreen(UsuarioAutenticado("preview", "usuario@example.com"), AuthUiState(), {}) }
    }
}

@Preview(name = "Oscuro", showBackground = true)
@Composable
private fun SesionOscuroPreview() {
    RecordatorioContextualesTheme(darkTheme = true, dynamicColor = false) {
        Surface { SesionAutenticadaScreen(UsuarioAutenticado("preview", "usuario@example.com"), AuthUiState(), {}) }
    }
}
