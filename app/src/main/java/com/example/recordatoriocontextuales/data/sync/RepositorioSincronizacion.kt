package com.example.recordatoriocontextuales.data.sync

import android.content.Context
import com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase
import com.example.recordatoriocontextuales.data.remote.RecordatoriosApiSimulada
import kotlinx.coroutines.flow.map

/** Servicio simulado compartido durante la vida del proceso. */
class RepositorioSincronizacion private constructor(database: RecordatoriosDatabase) {
    private val motor = SincronizadorRecordatorios(database, RecordatoriosApiSimulada())
    val pendientes = database.operacionPendienteDao().observarTodas().map { it.size }
    suspend fun sincronizar() = motor.sincronizar()

    companion object {
        @Volatile private var instancia: RepositorioSincronizacion? = null
        fun obtener(context: Context): RepositorioSincronizacion =
            instancia ?: synchronized(this) {
                instancia ?: RepositorioSincronizacion(RecordatoriosDatabase.obtener(context))
                    .also { instancia = it }
            }
    }
}
