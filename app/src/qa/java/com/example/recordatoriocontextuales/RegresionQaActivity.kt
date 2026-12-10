package com.example.recordatoriocontextuales

import android.os.Bundle
import com.example.recordatoriocontextuales.data.local.obtener
import com.example.recordatoriocontextuales.data.sync.obtener
import com.example.recordatoriocontextuales.data.preferences.PreferenciasRepository
import com.example.recordatoriocontextuales.data.sync.RepositorioSincronizacion
import com.example.recordatoriocontextuales.data.remote.ConfiguracionRemota
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase
import com.example.recordatoriocontextuales.data.local.RoomRecordatorioRepository
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.recordatoriocontextuales.ui.viewmodel.ConfiguracionViewModel
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.recordatoriocontextuales.navigation.AppNavigation
import com.example.recordatoriocontextuales.ui.viewmodel.RecordatoriosViewModel
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme

class RegresionQaActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val factory = viewModelFactory {
            initializer {
                RecordatoriosViewModel(RoomRecordatorioRepository(
                    RecordatoriosDatabase.obtener(applicationContext)
                ))
            }
            initializer {
                ConfiguracionViewModel(
                    PreferenciasRepository(applicationContext),
                    RepositorioSincronizacion.obtener(applicationContext),
                    if (ConfiguracionRemota.usaHttp) "Servicio remoto HTTP (Retrofit)" else "Servicio remoto simulado",
                    CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
                )
            }
        }
        setContent {
            val configuracion: ConfiguracionViewModel = viewModel(factory = factory)
            val preferencias by configuracion.preferencias.collectAsStateWithLifecycle()
            RecordatorioContextualesTheme(darkTheme = preferencias.modoOscuro) {
                val recordatoriosViewModel: RecordatoriosViewModel = viewModel(factory = factory)
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    AppNavigation(
                        viewModel = recordatoriosViewModel,
                        configuracion = configuracion,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
