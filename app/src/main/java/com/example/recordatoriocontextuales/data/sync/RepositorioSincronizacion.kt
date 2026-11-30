package com.example.recordatoriocontextuales.data.sync

import android.content.Context
import com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase
import com.example.recordatoriocontextuales.data.remote.ConfiguracionRemota
import kotlinx.coroutines.flow.map

/** Servicio remoto seleccionado mediante configuración de compilación. */
class RepositorioSincronizacion private constructor(database: RecordatoriosDatabase, context: Context) {
    private val motor = SincronizadorRecordatorios(database, ConfiguracionRemota.crearApi(context))
    val pendientes = database.operacionPendienteDao().observarTodas().map { it.size }
    suspend fun sincronizar() = motor.sincronizar()
    suspend fun consultarRemoto() = motor.consultarRemoto()

    companion object {
        @Volatile private var instancia: RepositorioSincronizacion? = null
        fun obtener(context: Context): RepositorioSincronizacion =
            instancia ?: synchronized(this) {
                instancia ?: RepositorioSincronizacion(RecordatoriosDatabase.obtener(context), context.applicationContext)
                    .also { instancia = it }
            }
    }
}
