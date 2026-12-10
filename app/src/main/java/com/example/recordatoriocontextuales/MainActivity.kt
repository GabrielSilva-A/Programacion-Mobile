package com.example.recordatoriocontextuales

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatoriocontextuales.data.auth.proveerAuthRepository
import com.example.recordatoriocontextuales.data.preferences.PreferenciasRepository
import com.example.recordatoriocontextuales.model.PreferenciasUsuario
import com.example.recordatoriocontextuales.navigation.AuthGate
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import com.example.recordatoriocontextuales.ui.viewmodel.AuthViewModel
import com.example.recordatoriocontextuales.ui.viewmodel.SesionUsuarioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferenciasRepo = PreferenciasRepository(applicationContext)
        val factory = viewModelFactory {
            initializer { AuthViewModel(proveerAuthRepository()) }
        }
        setContent {
            val preferencias by preferenciasRepo.preferencias.collectAsStateWithLifecycle(PreferenciasUsuario())
            val auth: AuthViewModel = viewModel(factory = factory)
            val coordinador: SesionUsuarioViewModel = viewModel(factory = viewModelFactory {
                initializer { SesionUsuarioViewModel(applicationContext, auth) }
            })
            RecordatorioContextualesTheme(darkTheme = preferencias.modoOscuro) {
                Scaffold(Modifier.fillMaxSize()) { padding ->
                    AuthGate(auth, coordinador, Modifier.padding(padding))
                }
            }
        }
    }
}
