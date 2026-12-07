package com.example.recordatoriocontextuales.ui.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import com.example.recordatoriocontextuales.ui.components.ContenedorAuth

@Composable
fun SesionAutenticadaScreen(usuario: UsuarioAutenticado, modifier: Modifier = Modifier) {
    ContenedorAuth("Sesión iniciada", "Área privada protegida", modifier) {
        Text(usuario.email ?: "Usuario autenticado")
        Text("Los recordatorios estarán disponibles cuando se complete el aislamiento de datos.")
    }
}
