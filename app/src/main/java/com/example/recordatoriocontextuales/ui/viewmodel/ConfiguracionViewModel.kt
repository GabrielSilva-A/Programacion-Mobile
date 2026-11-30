package com.example.recordatoriocontextuales.ui.viewmodel

import android.app.Application
import com.example.recordatoriocontextuales.data.remote.ResultadoRemoto
import com.example.recordatoriocontextuales.data.sync.RepositorioSincronizacion
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.recordatoriocontextuales.data.preferences.PreferenciasRepository
import com.example.recordatoriocontextuales.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ConfiguracionViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = PreferenciasRepository(application)
    private val sincronizacion = RepositorioSincronizacion.obtener(application)
    val pendientes = sincronizacion.pendientes.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    private val _sincronizando = MutableStateFlow(false)
    val sincronizando = _sincronizando.asStateFlow()
    private val _mensajeSync = MutableStateFlow<String?>(null)
    val mensajeSync = _mensajeSync.asStateFlow()

    fun sincronizarAhora() {
        if (_sincronizando.value) return
        _sincronizando.value = true
        _mensajeSync.value = null
        viewModelScope.launch {
            try {
                val resultado = sincronizacion.sincronizar()
                _mensajeSync.value = resultado.error?.let {
                    "Confirmadas: ${resultado.confirmadas}. Error: $it. Los cambios siguen guardados."
                } ?: when (val consulta = sincronizacion.consultarRemoto()) {
                    is ResultadoRemoto.Exito -> "Operaciones confirmadas: ${resultado.confirmadas}"
                    is ResultadoRemoto.ErrorHttp -> "Confirmadas: ${resultado.confirmadas}. Consulta HTTP ${consulta.codigo}. Datos locales conservados."
                    ResultadoRemoto.Timeout -> "Consulta: Timeout. Datos locales conservados."
                    ResultadoRemoto.ErrorConexion -> "Consulta: Sin conexion. Datos locales conservados."
                    ResultadoRemoto.DatosInvalidos -> "Consulta: Datos invalidos. Datos locales conservados."
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _mensajeSync.value = "No se pudo sincronizar. Los datos locales se conservan." }
            finally { _sincronizando.value = false }
        }
    }
    val preferencias = repo.preferencias.stateIn(viewModelScope, SharingStarted.Eagerly, PreferenciasUsuario())
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val _guardando = MutableStateFlow(false)
    val guardando = _guardando.asStateFlow()

    private fun guardar(accion: suspend () -> Unit) {
        if (_guardando.value) return
        _guardando.value = true
        _error.value = null
        viewModelScope.launch {
            try { accion() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _error.value = "No se pudo guardar la preferencia. Volvé a intentarlo." }
            finally { _guardando.value = false }
        }
    }
    fun cambiarModoOscuro(valor: Boolean) = guardar { repo.cambiarModoOscuro(valor) }
    fun cambiarMostrarCompletados(valor: Boolean) = guardar { repo.cambiarMostrarCompletados(valor) }
    fun cambiarOrden(valor: OrdenRecordatorios) = guardar { repo.cambiarOrden(valor) }
}
