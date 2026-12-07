package com.example.recordatoriocontextuales.data.auth

import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

fun proveerAuthRepository(): AuthRepository = QaAuthRepository()

// Solo QA: identidad ficticia, sin red ni almacenamiento de contraseñas.
class QaAuthRepository(inicial: UsuarioAutenticado? = null) : AuthRepository {
    private val usuario = MutableStateFlow(inicial)
    override fun observarUsuario() = usuario.asStateFlow()
    private fun autenticar(email: String): UsuarioAutenticado =
        UsuarioAutenticado("qa:" + email.trim().lowercase(), email.trim()).also { usuario.value = it }
    override suspend fun registrar(email: String, password: String) = autenticar(email)
    override suspend fun iniciarSesion(email: String, password: String) = autenticar(email)
    override fun cerrarSesion() { usuario.value = null }
    override suspend fun recuperarContrasena(email: String) = Unit
}
