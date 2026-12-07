package com.example.recordatoriocontextuales.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.recordatoriocontextuales.ui.components.EstadoContenido
import com.example.recordatoriocontextuales.ui.screens.SesionAutenticadaRoute
import com.example.recordatoriocontextuales.ui.state.EstadoSesion
import com.example.recordatoriocontextuales.ui.viewmodel.AuthViewModel

@Composable
fun AuthGate(viewModel: AuthViewModel, modifier: Modifier = Modifier) {
    val sesion by viewModel.sesion.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (val estado = sesion) {
            EstadoSesion.Inicializando -> EstadoContenido("Comprobando sesión...", cargando = true)
            EstadoSesion.NoAutenticado -> AuthNavigation(viewModel)
            is EstadoSesion.Autenticado -> key(estado.usuario.uid) {
                SesionAutenticadaRoute(estado.usuario, viewModel)
            }
            EstadoSesion.Error -> EstadoContenido("No se pudo comprobar la sesión.",
                esError = true, onReintentar = viewModel::reintentarObservacion)
        }
    }
}
