package com.example.recordatoriocontextuales.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.recordatoriocontextuales.ui.components.*
import com.example.recordatoriocontextuales.ui.state.AuthUiState
import com.example.recordatoriocontextuales.ui.state.EstadoSesion
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import com.example.recordatoriocontextuales.ui.viewmodel.AuthViewModel

@Composable
fun LoginRoute(viewModel: AuthViewModel, onRegistro: () -> Unit, onRecuperar: () -> Unit, modifier: Modifier = Modifier) {
    val estado by viewModel.formulario.collectAsStateWithLifecycle()
    val sesion by viewModel.sesion.collectAsStateWithLifecycle()
    BackHandler(enabled = estado.procesando) {}
    LoginScreen(estado, viewModel::cambiarEmail, viewModel::cambiarPassword, viewModel::iniciarSesion, { viewModel.limpiarFormulario(); onRegistro() }, { viewModel.limpiarFormulario(); onRecuperar() }, modifier,
        disponible = sesion == EstadoSesion.NoAutenticado)
}

@Composable
fun LoginScreen(estado: AuthUiState, onEmail: (String) -> Unit, onPassword: (String) -> Unit, onEnviar: () -> Unit, onRegistro: () -> Unit, onRecuperar: () -> Unit,
    modifier: Modifier = Modifier, disponible: Boolean = true) {
    val habilitado = disponible && !estado.procesando
    ContenedorAuth("Recordatorios Contextuales", "Iniciá sesión para continuar", modifier) {
        CampoCorreo(estado.email, onEmail, habilitado)
        CampoPassword(estado.password, onPassword, habilitado)
        TextButton(onClick = onRecuperar, enabled = habilitado) { Text("¿Olvidaste tu contraseña?") }
        EstadoFormularioAuth(estado)
        Button(onClick = onEnviar, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
            Text(if (estado.procesando) "Procesando..." else "Iniciar sesión")
        }
        Text("¿Todavía no tenés cuenta?")
        TextButton(onClick = onRegistro, enabled = habilitado) { Text("Registrarme") }
    }
}

@Preview(name = "Claro", showBackground = true)
@Composable
private fun LoginClaroPreview() {
    RecordatorioContextualesTheme(darkTheme = false, dynamicColor = false) {
        Surface { LoginScreen(AuthUiState(), {}, {}, {}, {}, {}) }
    }
}

@Preview(name = "Oscuro", showBackground = true)
@Composable
private fun LoginOscuroPreview() {
    RecordatorioContextualesTheme(darkTheme = true, dynamicColor = false) {
        Surface { LoginScreen(AuthUiState(), {}, {}, {}, {}, {}) }
    }
}
