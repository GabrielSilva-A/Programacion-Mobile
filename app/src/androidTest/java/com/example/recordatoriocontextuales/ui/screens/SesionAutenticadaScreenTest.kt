package com.example.recordatoriocontextuales.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import com.example.recordatoriocontextuales.ui.state.AuthUiState
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class SesionAutenticadaScreenTest {
    @get:Rule val compose = createComposeRule()
    private fun mostrar(estado: AuthUiState = AuthUiState(), accion: () -> Unit = {}) {
        compose.setContent {
            RecordatorioContextualesTheme {
                SesionAutenticadaScreen(UsuarioAutenticado("a", "a@example.com"), estado, accion)
            }
        }
    }
    @Test fun botonYDialogo() {
        mostrar()
        compose.onNodeWithTag("cerrar_sesion").assertIsEnabled().performScrollTo().performClick()
        compose.onNodeWithText("¿Cerrar sesión?").assertExists()
    }
    @Test fun cancelarNoCierra() {
        var llamadas = 0
        mostrar { llamadas++ }
        compose.onNodeWithTag("cerrar_sesion").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("¿Cerrar sesión?").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, llamadas) }
    }
    @Test fun confirmarInvocaUnaVez() {
        var llamadas = 0
        mostrar { llamadas++ }
        compose.onNodeWithTag("cerrar_sesion").performScrollTo().performClick()
        compose.onNodeWithTag("confirmar_cierre").performClick()
        compose.onNodeWithText("¿Cerrar sesión?").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, llamadas) }
    }
    @Test fun procesamientoBloqueaBoton() {
        mostrar(AuthUiState(procesando = true))
        compose.onNodeWithTag("cerrar_sesion").assertIsNotEnabled()
        compose.onNodeWithText("Procesando solicitud...").assertExists()
    }
    @Test fun muestraError() {
        mostrar(AuthUiState(error = "No se pudo cerrar la sesión."))
        compose.onNodeWithText("No se pudo cerrar la sesión.").assertExists()
    }
}
