package com.example.recordatoriocontextuales.data.sync

import com.example.recordatoriocontextuales.data.remote.ResultadoRemoto
import kotlinx.coroutines.flow.Flow

interface SincronizacionRepository {
    val pendientes: Flow<Int>
    val estadoServicio: EstadoServicioRemoto
    val servicioDisponible: Boolean get() = estadoServicio == EstadoServicioRemoto.Disponible
    suspend fun sincronizar(): ResultadoSincronizacion
    suspend fun consultarRemoto(): ResultadoRemoto<Int>
}
