package com.example.recordatoriocontextuales.data.session

import com.example.recordatoriocontextuales.data.RecordatorioRepository
import com.example.recordatoriocontextuales.model.*
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

internal class RecordatorioRepositoryProtegido(
    private val delegado: RecordatorioRepository,
    private val control: ControlAccesoSesion
) : RecordatorioRepository {
    override fun observarTodos() = control.proteger(flow { emitAll(delegado.observarTodos()) })
    override fun observarPorEstado(estado: EstadoRecordatorio) =
        control.proteger(flow { emitAll(delegado.observarPorEstado(estado)) })
    override fun observarErroresSincronizacion() =
        control.proteger(flow { emitAll(delegado.observarErroresSincronizacion()) })
    override suspend fun obtenerTodos() = control.ejecutar { delegado.obtenerTodos() }
    override suspend fun obtenerPorId(id: Int) = control.ejecutar { delegado.obtenerPorId(id) }
    override suspend fun crear(titulo: String, descripcion: String, categoria: Categoria, prioridad: Prioridad) =
        control.ejecutar { delegado.crear(titulo, descripcion, categoria, prioridad) }
    override suspend fun actualizar(recordatorio: Recordatorio) =
        control.ejecutar { delegado.actualizar(recordatorio) }
    override suspend fun eliminar(id: Int) = control.ejecutar { delegado.eliminar(id) }
}
