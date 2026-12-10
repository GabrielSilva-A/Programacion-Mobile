package com.example.recordatoriocontextuales

import androidx.compose.ui.test.*
import androidx.compose.ui.platform.LocalContext
import com.example.recordatoriocontextuales.ui.viewmodel.SesionUsuarioViewModel
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatoriocontextuales.data.auth.QaAuthRepository
import com.example.recordatoriocontextuales.navigation.AuthGate
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import com.example.recordatoriocontextuales.ui.viewmodel.AuthViewModel
import org.junit.Rule
import org.junit.Before
import org.junit.Test

class AuthNavigationTest {
    @get:Rule val compose = createComposeRule()
    @Before fun preparar() {
        val factory = viewModelFactory { initializer { AuthViewModel(QaAuthRepository()) } }
        compose.setContent {
            RecordatorioContextualesTheme {
                val vm: AuthViewModel = viewModel(factory = factory)
                val context = LocalContext.current.applicationContext
                val coordinador: SesionUsuarioViewModel = viewModel(factory = viewModelFactory { initializer { SesionUsuarioViewModel(context, vm) } })
                AuthGate(vm, coordinador)
            }
        }
    }
    @Test fun registroYRegresoLimpianFormulario() {
        compose.onNodeWithText("Registrarme").performScrollTo().performClick()
        compose.onNodeWithText("Confirmar contraseña").assertExists()
        compose.onNodeWithText("Correo electrónico").performTextInput("registro@example.com")
        compose.onNodeWithText("Volver a iniciar sesión").performScrollTo().performClick()
        compose.onNodeWithText("Iniciar sesión").assertExists()
        compose.onNodeWithText("registro@example.com").assertDoesNotExist()
    }
    @Test fun recuperacionYRegreso() {
        compose.onNodeWithText("¿Olvidaste tu contraseña?").performScrollTo().performClick()
        compose.onNodeWithText("Correo electrónico").performTextInput("a@example.com")
        compose.onNodeWithText("Enviar instrucciones").performScrollTo().performClick()
        compose.onNodeWithText("Si existe una cuenta asociada, recibirás instrucciones por correo.").assertExists()
        compose.onNodeWithText("Volver a iniciar sesión").performScrollTo().performClick()
        compose.onNodeWithText("Iniciar sesión").assertExists()
    }
}
