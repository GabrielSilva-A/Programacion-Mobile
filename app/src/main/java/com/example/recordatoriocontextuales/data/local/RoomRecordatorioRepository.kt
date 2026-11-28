package com.example.recordatoriocontextuales.data.local

import com.example.recordatoriocontextuales.data.RecordatorioRepository
import com.example.recordatoriocontextuales.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class RoomRecordatorioRepository(private val dao: RecordatorioDao) : RecordatorioRepository {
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
        val id = dao.insertar(entidad)
        check(id in 1L..Int.MAX_VALUE.toLong()) { "Identificador fuera de rango" }
        return entidad.copy(id = id.toInt()).toDomain()
    }

    override suspend fun actualizar(recordatorio: Recordatorio): Boolean {
        val titulo = recordatorio.titulo.trim()
        require(titulo.length >= 4) { "El título debe tener al menos 4 caracteres" }
        require(recordatorio.descripcion.length <= 200) { "La descripción no puede superar los 200 caracteres" }
        return dao.actualizar(recordatorio.copy(titulo = titulo, sincronizado = false).toEntity()) == 1
    }

    override suspend fun eliminar(id: Int): Boolean = dao.eliminar(id) == 1
}
