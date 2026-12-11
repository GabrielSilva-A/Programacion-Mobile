package com.example.recordatoriocontextuales.data.local

import androidx.room.withTransaction
import com.google.gson.Gson
import com.example.recordatoriocontextuales.data.remote.toDto
import com.example.recordatoriocontextuales.data.RecordatorioRepository
import com.example.recordatoriocontextuales.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class RoomRecordatorioRepository(private val database: RecordatoriosDatabase) : RecordatorioRepository {
    private val dao = database.recordatorioDao()
    private val pendientes = database.operacionPendienteDao()
    private val gson = Gson()
    override fun observarErroresSincronizacion() = pendientes.observarTodas().map { operaciones ->
        operaciones.mapNotNull { op -> op.ultimoError?.let { op.recordatorioId to it } }.toMap()
    }
    override fun observarTodos() = dao.observarTodos().map { registros -> registros.map { it.toDomain() } }

    override fun observarPorEstado(estado: EstadoRecordatorio) =
        dao.observarPorEstado(estado.etiqueta).map { registros -> registros.map { it.toDomain() } }

    override suspend fun obtenerTodos(): List<Recordatorio> = observarTodos().first()

    override suspend fun obtenerPorId(id: Int): Recordatorio? = dao.obtenerPorId(id)?.toDomain()

    override suspend fun crear(titulo: String, descripcion: String, categoria: Categoria, prioridad: Prioridad): Recordatorio {
        val limpio = titulo.trim()
        require(limpio.length >= 4) { "El título debe tener al menos 4 caracteres" }
        require(descripcion.length <= 200) { "La descripción no puede superar los 200 caracteres" }
        val entidad = RecordatorioEntity(titulo = limpio, descripcion = descripcion,
            categoria = categoria.etiqueta, prioridad = prioridad.etiqueta,
            estado = EstadoRecordatorio.Pendiente.etiqueta)
        return database.withTransaction {
            val id = dao.insertar(entidad)
            check(id in 1L..Int.MAX_VALUE.toLong()) { "Identificador fuera de rango" }
            val creado = entidad.copy(id = id.toInt()).toDomain()
            pendientes.insertar(OperacionPendienteEntity(recordatorioId = creado.id,
                uuid = entidad.uuid, tipo = TipoOperacion.CREAR.name, contenido = gson.toJson(creado.toDto())))
            creado
        }
    }

    override suspend fun actualizar(recordatorio: Recordatorio): Boolean {
        val titulo = recordatorio.titulo.trim()
        require(titulo.length >= 4) { "El título debe tener al menos 4 caracteres" }
        require(recordatorio.descripcion.length <= 200) { "La descripción no puede superar los 200 caracteres" }
        val actualizado = recordatorio.copy(titulo = titulo, sincronizado = false)
        return database.withTransaction {
            val anterior = dao.obtenerPorId(actualizado.id) ?: return@withTransaction false
            if (dao.actualizar(actualizado.toEntity().copy(uuid = anterior.uuid)) != 1) return@withTransaction false
            pendientes.insertar(OperacionPendienteEntity(recordatorioId = actualizado.id,
                uuid = anterior.uuid, tipo = TipoOperacion.ACTUALIZAR.name, contenido = gson.toJson(actualizado.toDto())))
            true
        }
    }

    override suspend fun eliminar(id: Int): Boolean = database.withTransaction {
        val anterior = dao.obtenerPorId(id) ?: return@withTransaction false
        if (dao.eliminar(id) != 1) return@withTransaction false
        pendientes.insertar(OperacionPendienteEntity(recordatorioId = id, uuid = anterior.uuid, tipo = TipoOperacion.ELIMINAR.name))
        true
    }
}
