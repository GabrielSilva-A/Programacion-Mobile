package com.example.recordatoriocontextuales.data.auth

import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observarUsuario(): Flow<UsuarioAutenticado?>
    suspend fun registrar(email: String, password: String): UsuarioAutenticado
    suspend fun iniciarSesion(email: String, password: String): UsuarioAutenticado
    fun cerrarSesion()
    suspend fun recuperarContrasena(email: String)
}
