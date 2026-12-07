package com.example.recordatoriocontextuales.ui.state

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val confirmarPassword: String = "",
    val procesando: Boolean = false,
    val error: String? = null,
    val mensaje: String? = null
)
