package com.example.recordatoriocontextuales.ui.screens

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import com.example.recordatoriocontextuales.ui.state.AuthUiState
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class AuthScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loginRecibeCorreoYEnvia() {
        var envios = 0
        compose.setContent {
            var estado by remember { mutableStateOf(AuthUiState()) }
            RecordatorioContextualesTheme {
                LoginScreen(estado, { estado = estado.copy(email = it) }, {}, { envios++ }, {}, {})
            }
        }
        compose.onNodeWithText("Correo electrónico").performTextInput("a@example.com")
        compose.onNodeWithText("a@example.com").assertExists()
        compose.onNodeWithText("Iniciar sesión").performClick()
        compose.runOnIdle { assertEquals(1, envios) }
    }

    @Test fun passwordOcultaYVisible() {
        compose.setContent {
            RecordatorioContextualesTheme {
                LoginScreen(AuthUiState(password = "abc123"), {}, {}, {}, {}, {})
            }
        }
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password)).assertExists()
        compose.onNodeWithText("Mostrar").performClick()
        compose.onNodeWithText("Ocultar").assertExists()
        compose.onNodeWithText("abc123").assertExists()
    }

    @Test fun registroTieneConfirmacionYError() {
        compose.setContent {
            RecordatorioContextualesTheme(darkTheme = true) {
                RegistroScreen(AuthUiState(error = "Las contraseñas no coinciden."), {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Confirmar contraseña").assertExists()
        compose.onNodeWithText("Las contraseñas no coinciden.").assertExists()
    }

    @Test fun procesamientoBloqueaAcciones() {
        compose.setContent {
            RecordatorioContextualesTheme {
                LoginScreen(AuthUiState(procesando = true), {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Procesando...").assertIsNotEnabled()
        compose.onNodeWithText("Registrarme").assertIsNotEnabled()
        compose.onNodeWithText("¿Olvidaste tu contraseña?").assertIsNotEnabled()
        compose.onNodeWithText("Correo electrónico").assertIsNotEnabled()
    }

    @Test fun recuperacionMuestraMensaje() {
        compose.setContent {
            RecordatorioContextualesTheme {
                RecuperarContrasenaScreen(AuthUiState(mensaje = "Solicitud enviada"), {}, {}, {})
            }
        }
        compose.onNodeWithText("Solicitud enviada").assertExists()
        compose.onNodeWithText("Enviar instrucciones").assertIsEnabled()
    }

    @Test fun callbacksDeNavegacion() {
        var registro = 0
        var recuperar = 0
        compose.setContent {
            RecordatorioContextualesTheme {
                LoginScreen(AuthUiState(), {}, {}, {}, { registro++ }, { recuperar++ })
            }
        }
        compose.onNodeWithText("Registrarme").performClick()
        compose.onNodeWithText("¿Olvidaste tu contraseña?").performClick()
        compose.runOnIdle { assertEquals(1, registro); assertEquals(1, recuperar) }
    }
}
