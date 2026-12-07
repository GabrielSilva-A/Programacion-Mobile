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
fun RegistroRoute(viewModel: AuthViewModel, onVolver: () -> Unit, modifier: Modifier = Modifier) {
    val estado by viewModel.formulario.collectAsStateWithLifecycle()
    val sesion by viewModel.sesion.collectAsStateWithLifecycle()
    BackHandler {
        if (!estado.procesando) {
            viewModel.limpiarFormulario()
            onVolver()
        }
    }
    RegistroScreen(estado, viewModel::cambiarEmail, viewModel::cambiarPassword, viewModel::cambiarConfirmarPassword, viewModel::registrar, { viewModel.limpiarFormulario(); onVolver() }, modifier,
        disponible = sesion == EstadoSesion.NoAutenticado)
}

@Composable
fun RegistroScreen(estado: AuthUiState, onEmail: (String) -> Unit, onPassword: (String) -> Unit, onConfirmar: (String) -> Unit, onEnviar: () -> Unit, onVolver: () -> Unit,
    modifier: Modifier = Modifier, disponible: Boolean = true) {
    val habilitado = disponible && !estado.procesando
    ContenedorAuth("Recordatorios Contextuales", "Creá tu cuenta", modifier) {
        CampoCorreo(estado.email, onEmail, habilitado)
        CampoPassword(estado.password, onPassword, habilitado, siguiente = true)
        Text("Mínimo 6 caracteres")
        CampoPassword(estado.confirmarPassword, onConfirmar, habilitado, etiqueta = "Confirmar contraseña")
        EstadoFormularioAuth(estado)
        Button(onClick = onEnviar, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
            Text(if (estado.procesando) "Procesando..." else "Crear cuenta")
        }
        Text("¿Ya tenés una cuenta?")
        TextButton(onClick = onVolver, enabled = habilitado) { Text("Volver a iniciar sesión") }
    }
}

@Preview(name = "Claro", showBackground = true)
@Composable
private fun RegistroClaroPreview() {
    RecordatorioContextualesTheme(darkTheme = false, dynamicColor = false) {
        Surface { RegistroScreen(AuthUiState(), {}, {}, {}, {}, {}) }
    }
}

@Preview(name = "Oscuro", showBackground = true)
@Composable
private fun RegistroOscuroPreview() {
    RecordatorioContextualesTheme(darkTheme = true, dynamicColor = false) {
        Surface { RegistroScreen(AuthUiState(), {}, {}, {}, {}, {}) }
    }
}
