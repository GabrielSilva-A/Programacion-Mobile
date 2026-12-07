package com.example.recordatoriocontextuales.data.session

import com.example.recordatoriocontextuales.data.sync.SincronizacionRepository
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

internal class SincronizacionRepositoryProtegido(
    private val delegado: SincronizacionRepository,
    private val control: ControlAccesoSesion
) : SincronizacionRepository {
    override val pendientes = control.proteger(flow { emitAll(delegado.pendientes) })
    override val estadoServicio
        get() = delegado.estadoServicio
    override suspend fun sincronizar() = control.ejecutar { delegado.sincronizar() }
    override suspend fun consultarRemoto() = control.ejecutar { delegado.consultarRemoto() }
}
