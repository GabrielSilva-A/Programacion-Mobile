package com.example.recordatoriocontextuales.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface EstadoBaseUsuario {
    data object SinBase : EstadoBaseUsuario
    data class Abriendo(val uid: String) : EstadoBaseUsuario
    data class Disponible(val uid: String) : EstadoBaseUsuario
    data object Cerrando : EstadoBaseUsuario
    data object Error : EstadoBaseUsuario
}

class AdministradorBasesUsuario internal constructor(
    private val construir: (String) -> RecordatoriosDatabase,
    private val cerrarBase: (RecordatoriosDatabase) -> Unit
) {
    internal constructor(construir: (String) -> RecordatoriosDatabase) : this(construir, { it.close() })

    constructor(context: Context) : this(
        { uid -> RecordatoriosDatabase.construirParaUsuario(context.applicationContext, uid) }
    )

    // La identidad de este objeto distingue aperturas sucesivas del mismo UID.
    class Apertura internal constructor(val uid: String, val database: RecordatoriosDatabase)

    private val mutex = Mutex()
    private var activa: Apertura? = null
    private val _estado = MutableStateFlow<EstadoBaseUsuario>(EstadoBaseUsuario.SinBase)
    val estado = _estado.asStateFlow()

    suspend fun abrir(uid: String): Apertura = mutex.withLock {
        require(uid.isNotBlank())
        activa?.let {
            check(it.uid == uid && _estado.value == EstadoBaseUsuario.Disponible(uid)) {
                "Debe liberarse la apertura anterior"
            }
            return@withLock it
        }
        _estado.value = EstadoBaseUsuario.Abriendo(uid)
        // Mantener la transición consistente incluso si el solicitante se cancela.
        withContext(Dispatchers.IO + NonCancellable) {
            var db: RecordatoriosDatabase? = null
            try {
                val nueva = construir(uid)
                db = nueva
                nueva.openHelper.writableDatabase
                Apertura(uid, nueva).also {
                    activa = it
                    _estado.value = EstadoBaseUsuario.Disponible(uid)
                }
            } catch (e: Exception) {
                try {
                    db?.close()
                } catch (cierre: Exception) {
                    e.addSuppressed(cierre)
                    db?.let { activa = Apertura(uid, it) }
                }
                _estado.value = EstadoBaseUsuario.Error
                throw e
            }
        }
    }

    // El propietario debe detener y esperar sus operaciones antes de cerrar.
    suspend fun cerrar(apertura: Apertura): Boolean = mutex.withLock {
        if (activa !== apertura) return@withLock false
        cerrarActiva()
        true
    }

    // Recuperación explícita de una apertura fallida o cancelada.
    // Solo debe invocarla el coordinador de sesión, tras detener sus tareas.
    suspend fun liberar(): Unit = mutex.withLock { cerrarActiva() }

    private suspend fun cerrarActiva() {
        val anterior = activa
        if (anterior == null) {
            _estado.value = EstadoBaseUsuario.SinBase
            return
        }
        _estado.value = EstadoBaseUsuario.Cerrando
        withContext(Dispatchers.IO + NonCancellable) {
            try {
                cerrarBase(anterior.database)
                activa = null
                _estado.value = EstadoBaseUsuario.SinBase
            } catch (e: Exception) {
                _estado.value = EstadoBaseUsuario.Error
                throw e
            }
        }
    }
}
