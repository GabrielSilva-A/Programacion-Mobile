package com.example.recordatoriocontextuales.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recordatoriocontextuales.data.auth.AuthRepository
import com.example.recordatoriocontextuales.ui.state.AuthUiState
import com.example.recordatoriocontextuales.ui.state.EstadoSesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch

class AuthViewModel(private val repositorio: AuthRepository) : ViewModel() {
    private val _generacion = MutableStateFlow(0L)
    internal val generacion = _generacion.asStateFlow()
    private val _sesion = MutableStateFlow<EstadoSesion>(EstadoSesion.Inicializando)
    val sesion = _sesion.asStateFlow()
    private val _formulario = MutableStateFlow(AuthUiState())
    val formulario = _formulario.asStateFlow()

    private var observacion: Job? = null

    init { observarSesion() }

    fun reintentarObservacion() {
        if (_sesion.value != EstadoSesion.Error || _formulario.value.procesando) return
        observarSesion()
    }

    private fun observarSesion() {
        observacion?.cancel()
        _generacion.value++
        _sesion.value = EstadoSesion.Inicializando
        observacion = viewModelScope.launch {
            try {
                repositorio.observarUsuario().collect { usuario ->
                    if (usuario == null && _sesion.value is EstadoSesion.Autenticado) {
                        _formulario.value = AuthUiState(procesando = _formulario.value.procesando)
                    }
                    val anterior = (_sesion.value as? EstadoSesion.Autenticado)?.usuario?.uid
                    if (anterior != usuario?.uid) _generacion.value++
                    _sesion.value = usuario?.let { EstadoSesion.Autenticado(it) }
                        ?: EstadoSesion.NoAutenticado
                    if (usuario != null) {
                        _formulario.value = _formulario.value.copy(password = "", confirmarPassword = "")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _formulario.value = _formulario.value.copy(password = "", confirmarPassword = "")
                _generacion.value++
                _sesion.value = EstadoSesion.Error
            }
        }
    }

    private fun editar(cambio: (AuthUiState) -> AuthUiState) {
        if (!_formulario.value.procesando) {
            _formulario.value = cambio(_formulario.value).copy(error = null, mensaje = null)
        }
    }

    fun cambiarEmail(valor: String) = editar { it.copy(email = valor) }
    fun cambiarPassword(valor: String) = editar { it.copy(password = valor) }
    fun cambiarConfirmarPassword(valor: String) = editar { it.copy(confirmarPassword = valor) }
    fun limpiarFormulario() = editar { AuthUiState() }

    private fun emailValido(email: String) = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim())

    private fun errorValidacion(mensaje: String) {
        _formulario.value = _formulario.value.copy(error = mensaje, mensaje = null)
    }

    fun registrar() = autenticar(true)
    fun iniciarSesion() = autenticar(false)

    private fun autenticar(registro: Boolean) {
        val datos = _formulario.value
        if (datos.procesando || _sesion.value != EstadoSesion.NoAutenticado) return
        if (!emailValido(datos.email)) return errorValidacion("Ingresá un correo válido.")
        if (registro && datos.password.length < 6) return errorValidacion("La contraseña debe tener al menos 6 caracteres.")
        if (!registro && datos.password.isEmpty()) return errorValidacion("Ingresá tu contraseña.")
        if (registro && datos.password != datos.confirmarPassword) return errorValidacion("Las contraseñas no coinciden.")
        ejecutar("No se pudo completar la autenticación. Revisá los datos y la conexión.") {
            if (registro) repositorio.registrar(datos.email.trim(), datos.password)
            else repositorio.iniciarSesion(datos.email.trim(), datos.password)
            null
        }
    }

    fun recuperarContrasena() {
        val datos = _formulario.value
        if (datos.procesando || _sesion.value != EstadoSesion.NoAutenticado) return
        if (!emailValido(datos.email)) return errorValidacion("Ingresá un correo válido.")
        ejecutar("No se pudo procesar la solicitud. Volvé a intentarlo.") {
            repositorio.recuperarContrasena(datos.email.trim())
            "Si existe una cuenta asociada, recibirás instrucciones por correo."
        }
    }

    fun cerrarSesion() {
        if (_formulario.value.procesando || _sesion.value !is EstadoSesion.Autenticado) return
        ejecutar("No se pudo cerrar la sesión.") {
            repositorio.cerrarSesion()
            val confirmado = withTimeoutOrNull(5000L) {
                sesion.first { it == EstadoSesion.NoAutenticado || it == EstadoSesion.Error }
            }
            if (confirmado != EstadoSesion.NoAutenticado) {
                // Volver a consultar la fuente de identidad, sin asumir un cierre exitoso.
                observarSesion()
                val comprobado = withTimeoutOrNull(5000L) {
                    sesion.first { it != EstadoSesion.Inicializando }
                }
                if (comprobado == null) {
                    observacion?.cancel()
                    _sesion.value = EstadoSesion.Error
                }
                check(comprobado == EstadoSesion.NoAutenticado)
            }
            null
        }
    }

    private fun ejecutar(error: String, accion: suspend () -> String?) {
        _formulario.value = _formulario.value.copy(procesando = true, error = null, mensaje = null)
        viewModelScope.launch {
            try {
                val mensaje = accion()
                _formulario.value = AuthUiState(mensaje = mensaje)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _formulario.value = _formulario.value.copy(error = error, password = "", confirmarPassword = "")
            } finally {
                _formulario.value = _formulario.value.copy(procesando = false)
            }
        }
    }
}
