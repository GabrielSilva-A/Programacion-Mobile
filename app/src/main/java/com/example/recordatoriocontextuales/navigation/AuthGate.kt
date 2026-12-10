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

@Composable
internal fun AuthGate(viewModel: AuthViewModel, coordinador: com.example.recordatoriocontextuales.ui.viewmodel.SesionUsuarioViewModel, modifier: Modifier = Modifier) {
    val sesion by viewModel.sesion.collectAsStateWithLifecycle()
    val recursos by coordinador.recursos.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val disponible = recursos as? com.example.recordatoriocontextuales.ui.viewmodel.EstadoRecursosSesion.Disponible
        val usuario = (sesion as? EstadoSesion.Autenticado)?.usuario
        when {
            recursos == com.example.recordatoriocontextuales.ui.viewmodel.EstadoRecursosSesion.Error ->
                EstadoContenido("No se pudieron preparar los datos locales.", esError = true, onReintentar = coordinador::reintentar)
            sesion == EstadoSesion.Error -> EstadoContenido("No se pudo comprobar la sesión.", esError = true, onReintentar = viewModel::reintentarObservacion)
            usuario != null && disponible?.contenedor?.uid == usuario.uid -> key(disponible.contenedor) {
                AppNavigation(disponible.contenedor.recordatoriosViewModel(),
                    configuracion = disponible.contenedor.configuracionViewModel(),
                    onCerrarSesion = coordinador::cerrarSesion)
            }
            sesion == EstadoSesion.NoAutenticado && recursos == com.example.recordatoriocontextuales.ui.viewmodel.EstadoRecursosSesion.SinSesion -> AuthNavigation(viewModel)
            else -> EstadoContenido("Preparando sesión...", cargando = true)
        }
    }
}
