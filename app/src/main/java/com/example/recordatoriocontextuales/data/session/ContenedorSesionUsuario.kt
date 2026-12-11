package com.example.recordatoriocontextuales.data.session

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatoriocontextuales.data.local.AdministradorBasesUsuario
import com.example.recordatoriocontextuales.data.local.RoomRecordatorioRepository
import com.example.recordatoriocontextuales.data.preferences.PreferenciasRepository
import com.example.recordatoriocontextuales.data.sync.RepositorioSincronizacion
import com.example.recordatoriocontextuales.ui.viewmodel.ConfiguracionViewModel
import com.example.recordatoriocontextuales.ui.viewmodel.RecordatoriosViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Una instancia por apertura, creada y consultada en Main.
 * El coordinador es el propietario exclusivo de la apertura y llama cerrar
 * desde fuera de los trabajos de sesión.
 */
internal class ContenedorSesionUsuario @MainThread constructor(
    private val administrador: AdministradorBasesUsuario,
    private val apertura: AdministradorBasesUsuario.Apertura,
    preferencias: PreferenciasRepository
) {
    val uid get() = apertura.uid
    private val control = ControlAccesoSesion()
    private val owner = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
    private val _estado = MutableStateFlow(EstadoContenedor.Activo)
    val estado = _estado.asStateFlow()
    private val mutexCierre = Mutex()
    private var storeLimpiado = false
    init { check(apertura.database.isOpen) { "Apertura cerrada" } }

    internal val recordatorios = RecordatorioRepositoryProtegido(
        RoomRecordatorioRepository(apertura.database), control
    )
    internal val sincronizacion = SincronizacionRepositoryProtegido(
        RepositorioSincronizacion.paraUsuario(apertura), control
    )
    init {
        if (sincronizacion.servicioDisponible) {
            control.crearScopeHijo().launch {
                while (isActive) {
                    try {
                        val resultado = sincronizacion.sincronizar()
                        if (resultado.error == null) sincronizacion.consultarRemoto()
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { android.util.Log.w("Sync", "Sincronizacion pendiente", e) }
                    delay(15_000)
                }
            }
        }
    }
    private val factory = viewModelFactory {
        initializer {
            val scope = control.crearScopeHijo()
            try { RecordatoriosViewModel(recordatorios, scope) }
            catch (e: Exception) { scope.cancel(); throw e }
        }
        initializer {
            val scope = control.crearScopeHijo()
            try {
                ConfiguracionViewModel(preferencias, sincronizacion,
                    if (sincronizacion.servicioDisponible) "Cloud Firestore" else "Servicio remoto aún no habilitado", scope)
            } catch (e: Exception) { scope.cancel(); throw e }
        }
    }

    @MainThread
    fun recordatoriosViewModel(): RecordatoriosViewModel {
        check(control.accesoPermitido) { "Sesión revocada" }
        return ViewModelProvider(owner, factory)[RecordatoriosViewModel::class.java]
    }

    @MainThread
    fun configuracionViewModel(): ConfiguracionViewModel {
        check(control.accesoPermitido) { "Sesión revocada" }
        return ViewModelProvider(owner, factory)[ConfiguracionViewModel::class.java]
    }

    // Main serializa la revocación con la obtención de ViewModels.
    // NonCancellable evita abandonar una limpieza iniciada.
    suspend fun cerrar() = withContext(Dispatchers.Main.immediate + NonCancellable) {
        mutexCierre.withLock {
            if (_estado.value == EstadoContenedor.Cerrado) return@withLock
            control.revocar()
            _estado.value = EstadoContenedor.Cerrando
            try {
                control.esperarOperaciones()
                if (!storeLimpiado) {
                    owner.viewModelStore.clear()
                    storeLimpiado = true
                }
                check(administrador.cerrar(apertura)) { "La apertura ya no pertenece al contenedor" }
                _estado.value = EstadoContenedor.Cerrado
            } catch (e: Exception) {
                _estado.value = EstadoContenedor.Error
                throw e
            }
        }
    }
}
