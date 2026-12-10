package com.example.recordatoriocontextuales.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recordatoriocontextuales.data.local.AdministradorBasesUsuario
import com.example.recordatoriocontextuales.data.preferences.PreferenciasRepository
import com.example.recordatoriocontextuales.data.session.ContenedorSesionUsuario
import com.example.recordatoriocontextuales.ui.state.EstadoSesion
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal sealed interface EstadoRecursosSesion {
    data object SinSesion : EstadoRecursosSesion
    data object Preparando : EstadoRecursosSesion
    data object Error : EstadoRecursosSesion
    data class Disponible(val contenedor: ContenedorSesionUsuario, val generacion: Long) : EstadoRecursosSesion
}

internal class SesionUsuarioViewModel(context: Context, private val auth: AuthViewModel) : ViewModel() {
    private val administrador = AdministradorBasesUsuario(context.applicationContext)
    private val preferencias = PreferenciasRepository(context.applicationContext)
    private val mutex = Mutex()
    private companion object {
        val bloqueoProceso = Mutex()
        var propietario: SesionUsuarioViewModel? = null
    }
    private var activo: ContenedorSesionUsuario? = null
    private var cerrando = false
    private var destruido = false
    private val _recursos = MutableStateFlow<EstadoRecursosSesion>(EstadoRecursosSesion.Preparando)
    val recursos = _recursos.asStateFlow()
    init {
        viewModelScope.launch {
            combine(auth.sesion, auth.generacion) { _, _ -> Unit }.collect { reconciliar() }
        }
    }
    private suspend fun liberar() = bloqueoProceso.withLock { liberarInterno() }
    private suspend fun liberarInterno() {
        activo?.cerrar()
        activo = null
        administrador.liberar()
        if (propietario === this) propietario = null
    }
    private suspend fun reconciliar() = mutex.withLock {
        if (cerrando || destruido) return@withLock
        val generacion = auth.generacion.value
        val uid = (auth.sesion.value as? EstadoSesion.Autenticado)?.usuario?.uid
        if (uid != null && activo?.uid == uid && (_recursos.value as? EstadoRecursosSesion.Disponible)?.generacion == generacion) return@withLock
        _recursos.value = EstadoRecursosSesion.Preparando
        try {
            liberar()
            if (uid == null) {
                _recursos.value = EstadoRecursosSesion.SinSesion
            } else {
                bloqueoProceso.withLock {
                propietario?.takeIf { it !== this }?.let { anterior ->
                    anterior.destruido = true
                    anterior._recursos.value = EstadoRecursosSesion.Preparando
                    anterior.liberarInterno()
                }
                propietario = this
                if (destruido || cerrando || auth.generacion.value != generacion) {
                    liberarInterno()
                    return@withLock
                }
                val apertura = administrador.abrir(uid)
                val contenedor = ContenedorSesionUsuario(administrador, apertura, preferencias)
                activo = contenedor
                if (!destruido && !cerrando && auth.generacion.value == generacion && (auth.sesion.value as? EstadoSesion.Autenticado)?.usuario?.uid == uid) {
                    _recursos.value = EstadoRecursosSesion.Disponible(contenedor, generacion)
                } else { liberarInterno(); _recursos.value = EstadoRecursosSesion.Preparando }
                }
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            try { liberar() } catch (cierre: Exception) { e.addSuppressed(cierre) }
            _recursos.value = EstadoRecursosSesion.Error
        }
    }
    fun reintentar() { viewModelScope.launch { reconciliar() } }
    fun cerrarSesion() {
        if (cerrando || auth.formulario.value.procesando) return
        val generacionCierre = auth.generacion.value
        cerrando = true
        _recursos.value = EstadoRecursosSesion.Preparando
        viewModelScope.launch {
            try {
                mutex.withLock { liberar() }
                if (auth.generacion.value == generacionCierre) {
                    auth.cerrarSesion()
                    auth.formulario.first { !it.procesando }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _recursos.value = EstadoRecursosSesion.Error
                cerrando = false
                return@launch
            }
            cerrando = false
            reconciliar()
        }
    }
    override fun onCleared() {
        destruido = true
        _recursos.value = EstadoRecursosSesion.Preparando
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try { mutex.withLock { liberar() } }
            catch (e: Exception) { android.util.Log.e("SesionUsuario", "Error al liberar recursos", e) }
        }
    }
}
