package com.example.recordatoriocontextuales

import androidx.compose.ui.test.*
import androidx.compose.ui.platform.LocalContext
import com.example.recordatoriocontextuales.ui.viewmodel.SesionUsuarioViewModel
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatoriocontextuales.data.auth.AuthRepository
import com.example.recordatoriocontextuales.data.auth.QaAuthRepository
import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import com.example.recordatoriocontextuales.navigation.AuthGate
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import com.example.recordatoriocontextuales.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test

class AuthGateTest {
    @get:Rule val compose = createComposeRule()
    private fun mostrar(repo: AuthRepository) {
        val factory = viewModelFactory { initializer { AuthViewModel(repo) } }
        compose.setContent {
            RecordatorioContextualesTheme {
                val vm: AuthViewModel = viewModel(factory = factory)
                val context = LocalContext.current.applicationContext
                val coordinador: SesionUsuarioViewModel = viewModel(factory = viewModelFactory { initializer { SesionUsuarioViewModel(context, vm) } })
                AuthGate(vm, coordinador)
            }
        }
    }
    @Test fun sinSesionMuestraLogin() {
        mostrar(QaAuthRepository())
        compose.onNodeWithText("Iniciar sesión").assertExists()
        compose.onNodeWithText("Mis recordatorios").assertDoesNotExist()
    }
    private fun esperarListado() {
        compose.waitUntil(10000) { compose.onAllNodesWithText("Configuración").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun recuperaSesionAbriendoRoom() {
        mostrar(QaAuthRepository(UsuarioAutenticado("qa", "a@example.com")))
        esperarListado()
        compose.onNodeWithText("Configuración").assertExists()
    }
    @Test fun loginCambiaContenido() {
        mostrar(QaAuthRepository())
        compose.onNodeWithText("Correo electrónico").performTextInput("a@example.com")
        compose.onNodeWithText("Contraseña").performTextInput("123456")
        compose.onNodeWithText("Iniciar sesión").performScrollTo().performClick()
        esperarListado()
        compose.onNodeWithText("Iniciar sesión").assertDoesNotExist()
    }
    @Test fun errorBloqueaAccesoYPermiteReintento() {
        val delegado = QaAuthRepository()
        var intentos = 0
        mostrar(object : AuthRepository by delegado {
            override fun observarUsuario() = flow<UsuarioAutenticado?> {
                if (++intentos == 1) error("fallo simulado")
                emit(null)
                kotlinx.coroutines.awaitCancellation()
            }
        })
        compose.onNodeWithText("No se pudo comprobar la sesión.").assertExists()
        compose.onNodeWithText("Mis recordatorios").assertDoesNotExist()
        compose.onNodeWithText("Reintentar").performClick()
        compose.onNodeWithText("Iniciar sesión").assertExists()
    }
    @Test fun cierreRegresaAlLoginYOtraIdentidad() {
        mostrar(QaAuthRepository(UsuarioAutenticado("a", "a@example.com")))
        esperarListado()
        compose.onNodeWithText("Configuración").performClick()
        compose.onNodeWithTag("cerrar_sesion").performScrollTo().performClick()
        compose.onNodeWithTag("confirmar_cierre").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Iniciar sesión").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Configuración").assertDoesNotExist()
        compose.onNodeWithText("a@example.com").assertDoesNotExist()
        compose.onNodeWithText("Correo electrónico").performTextInput("b@example.com")
        compose.onNodeWithText("Contraseña").performTextInput("123456")
        compose.onNodeWithText("Iniciar sesión").performScrollTo().performClick()
        esperarListado()
        compose.onNodeWithText("a@example.com").assertDoesNotExist()
        compose.onNodeWithText("¿Cerrar sesión?").assertDoesNotExist()
    }
}
