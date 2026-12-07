package com.example.recordatoriocontextuales.data.sync

import android.content.Context
import com.example.recordatoriocontextuales.data.local.AdministradorBasesUsuario
import com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase
import com.example.recordatoriocontextuales.data.remote.ConfiguracionRemota
import com.example.recordatoriocontextuales.data.remote.ResultadoRemoto
import kotlinx.coroutines.flow.map

sealed interface EstadoServicioRemoto {
    data object NoDisponible : EstadoServicioRemoto
    data object Disponible : EstadoServicioRemoto
}

/** La cola siempre pertenece a la base recibida; el motor remoto es opcional. */
class RepositorioSincronizacion private constructor(
    database: RecordatoriosDatabase,
    private val motor: SincronizadorRecordatorios?
) {
    val pendientes = database.operacionPendienteDao().observarTodas().map { it.size }
    val estadoServicio: EstadoServicioRemoto =
        if (motor == null) EstadoServicioRemoto.NoDisponible else EstadoServicioRemoto.Disponible
    val servicioDisponible: Boolean get() = estadoServicio == EstadoServicioRemoto.Disponible

    suspend fun sincronizar(): ResultadoSincronizacion =
        motor?.sincronizar() ?: ResultadoSincronizacion(
            confirmadas = 0,
            error = "Servicio remoto aún no habilitado",
            reintentable = false
        )

    suspend fun consultarRemoto(): ResultadoRemoto<Int> =
        motor?.consultarRemoto() ?: ResultadoRemoto.NoDisponible

    companion object {
        fun paraUsuario(apertura: AdministradorBasesUsuario.Apertura): RepositorioSincronizacion {
            check(apertura.database.isOpen) { "La apertura debe estar activa" }
            // No construir Retrofit ni el servidor simulado para cuentas autenticadas.
            return RepositorioSincronizacion(apertura.database, null)
        }

        // Compatibilidad histórica temporal; no utilizar desde sesiones autenticadas.
        @Volatile private var instancia: RepositorioSincronizacion? = null
        fun obtener(context: Context): RepositorioSincronizacion =
            instancia ?: synchronized(this) {
                instancia ?: RecordatoriosDatabase.obtener(context).let { database ->
                    RepositorioSincronizacion(
                        database,
                        SincronizadorRecordatorios(database, ConfiguracionRemota.crearApi(context.applicationContext))
                    )
                }.also { instancia = it }
            }
    }
}
