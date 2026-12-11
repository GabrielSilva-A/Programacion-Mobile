package com.example.recordatoriocontextuales.data.sync

import com.example.recordatoriocontextuales.data.local.AdministradorBasesUsuario
import com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase
import com.example.recordatoriocontextuales.data.remote.ResultadoRemoto
import kotlinx.coroutines.flow.map

sealed interface EstadoServicioRemoto {
    data object NoDisponible : EstadoServicioRemoto
    data object Disponible : EstadoServicioRemoto
}

/** La cola siempre pertenece a la base recibida; el motor remoto es opcional. */
class RepositorioSincronizacion internal constructor(
    database: RecordatoriosDatabase,
    private val motor: SincronizadorRecordatorios?,
    private val firestore: MotorFirestore? = null
) : SincronizacionRepository {
    override val pendientes = database.operacionPendienteDao().observarTodas().map { it.size }
    override val estadoServicio: EstadoServicioRemoto =
        if (motor == null && firestore == null) EstadoServicioRemoto.NoDisponible else EstadoServicioRemoto.Disponible

    override suspend fun sincronizar(): ResultadoSincronizacion =
        firestore?.sincronizar() ?: motor?.sincronizar() ?: ResultadoSincronizacion(
            confirmadas = 0,
            error = "Servicio remoto aún no habilitado",
            reintentable = false
        )

    override suspend fun consultarRemoto(): ResultadoRemoto<Int> =
        firestore?.consultarRemoto() ?: motor?.consultarRemoto() ?: ResultadoRemoto.NoDisponible

    companion object {
        fun paraUsuario(apertura: AdministradorBasesUsuario.Apertura): RepositorioSincronizacion {
            check(apertura.database.isOpen) { "La apertura debe estar activa" }
            // No construir Retrofit ni el servidor simulado para cuentas autenticadas.
            return RepositorioSincronizacion(apertura.database, null, crearMotorFirestore(apertura))
        }

    }
}
