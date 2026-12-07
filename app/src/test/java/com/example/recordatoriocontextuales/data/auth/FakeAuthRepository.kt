package com.example.recordatoriocontextuales.data.auth

import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuthRepository(inicial: UsuarioAutenticado? = null) : AuthRepository {
    private val usuario = MutableStateFlow(inicial)
    var llamadas = 0
        private set
    var fallo: Exception? = null
    var antesDeResponder: suspend () -> Unit = {}
    override fun observarUsuario() = usuario

    private suspend fun autenticar(email: String): UsuarioAutenticado {
        llamadas++
        antesDeResponder()
        fallo?.let { throw it }
        return UsuarioAutenticado("uid-prueba", email).also { usuario.value = it }
    }

    override suspend fun registrar(email: String, password: String) = autenticar(email)
    override suspend fun iniciarSesion(email: String, password: String) = autenticar(email)
    var cierres = 0
        private set
    var falloCierre: Exception? = null
    var confirmarCierre = true
    fun emitirUsuario(valor: UsuarioAutenticado?) { usuario.value = valor }
    override fun cerrarSesion() {
        cierres++
        falloCierre?.let { throw it }
        if (confirmarCierre) usuario.value = null
    }
    override suspend fun recuperarContrasena(email: String) {
        llamadas++
        antesDeResponder()
        fallo?.let { throw it }
    }
}
