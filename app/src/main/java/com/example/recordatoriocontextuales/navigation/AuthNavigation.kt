package com.example.recordatoriocontextuales.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.*
import com.example.recordatoriocontextuales.ui.screens.*
import com.example.recordatoriocontextuales.ui.viewmodel.AuthViewModel

@Composable
fun AuthNavigation(viewModel: AuthViewModel, modifier: Modifier = Modifier) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.LOGIN, modifier = modifier) {
        composable(Routes.LOGIN) {
            LoginRoute(viewModel,
                onRegistro = {
                    if (nav.currentDestination?.route == Routes.LOGIN)
                        nav.navigate(Routes.REGISTRO) { launchSingleTop = true }
                },
                onRecuperar = {
                    if (nav.currentDestination?.route == Routes.LOGIN)
                        nav.navigate(Routes.RECUPERAR_PASSWORD) { launchSingleTop = true }
                })
        }
        composable(Routes.REGISTRO) {
            RegistroRoute(viewModel, onVolver = {
                if (nav.currentDestination?.route == Routes.REGISTRO) nav.popBackStack()
            })
        }
        composable(Routes.RECUPERAR_PASSWORD) {
            RecuperarContrasenaRoute(viewModel, onVolver = {
                if (nav.currentDestination?.route == Routes.RECUPERAR_PASSWORD) nav.popBackStack()
            })
        }
    }
}
