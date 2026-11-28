package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import com.example.recordatoriocontextuales.model.Recordatorio

import com.example.recordatoriocontextuales.model.EstadoRecordatorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface RecordatorioRepository {
    fun observarErroresSincronizacion(): Flow<Map<Int, String>> = kotlinx.coroutines.flow.flowOf(emptyMap())
    fun observarPorEstado(estado: EstadoRecordatorio): Flow<List<Recordatorio>> =
        observarTodos().map { lista -> lista.filter { it.estado == estado } }
    suspend fun actualizar(recordatorio: Recordatorio): Boolean
    suspend fun eliminar(id: Int): Boolean
    fun observarTodos(): kotlinx.coroutines.flow.Flow<List<Recordatorio>> =
        kotlinx.coroutines.flow.flow { emit(obtenerTodos()) }
    suspend fun obtenerTodos(): List<Recordatorio>
    suspend fun obtenerPorId(id: Int): Recordatorio?
    suspend fun crear(
        titulo: String,
        descripcion: String,
        categoria: Categoria,
        prioridad: Prioridad
    ): Recordatorio
}
