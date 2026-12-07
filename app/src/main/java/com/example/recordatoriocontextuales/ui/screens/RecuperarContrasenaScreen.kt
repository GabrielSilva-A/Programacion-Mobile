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
fun RecuperarContrasenaRoute(viewModel: AuthViewModel, onVolver: () -> Unit, modifier: Modifier = Modifier) {
    val estado by viewModel.formulario.collectAsStateWithLifecycle()
    val sesion by viewModel.sesion.collectAsStateWithLifecycle()
    BackHandler {
        if (!estado.procesando) {
            viewModel.limpiarFormulario()
            onVolver()
        }
    }
    RecuperarContrasenaScreen(estado, viewModel::cambiarEmail, viewModel::recuperarContrasena, { viewModel.limpiarFormulario(); onVolver() }, modifier,
        disponible = sesion == EstadoSesion.NoAutenticado)
}

@Composable
fun RecuperarContrasenaScreen(estado: AuthUiState, onEmail: (String) -> Unit, onEnviar: () -> Unit, onVolver: () -> Unit,
    modifier: Modifier = Modifier, disponible: Boolean = true) {
    val habilitado = disponible && !estado.procesando
    ContenedorAuth("Recuperar contraseña", "Ingresá el correo asociado a tu cuenta", modifier) {
        CampoCorreo(estado.email, onEmail, habilitado, siguiente = false)
        Text("Te enviaremos instrucciones para restablecer tu contraseña.")
        EstadoFormularioAuth(estado)
        Button(onClick = onEnviar, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
            Text(if (estado.procesando) "Procesando..." else "Enviar instrucciones")
        }
        TextButton(onClick = onVolver, enabled = habilitado) { Text("Volver a iniciar sesión") }
    }
}

@Preview(name = "Claro", showBackground = true)
@Composable
private fun RecuperarContrasenaClaroPreview() {
    RecordatorioContextualesTheme(darkTheme = false, dynamicColor = false) {
        Surface { RecuperarContrasenaScreen(AuthUiState(), {}, {}, {}) }
    }
}

@Preview(name = "Oscuro", showBackground = true)
@Composable
private fun RecuperarContrasenaOscuroPreview() {
    RecordatorioContextualesTheme(darkTheme = true, dynamicColor = false) {
        Surface { RecuperarContrasenaScreen(AuthUiState(), {}, {}, {}) }
    }
}
