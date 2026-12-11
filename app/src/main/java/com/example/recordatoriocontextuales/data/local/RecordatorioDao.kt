package com.example.recordatoriocontextuales.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordatorioDao {
    @Query("SELECT * FROM recordatorios ORDER BY id")
    fun observarTodos(): Flow<List<RecordatorioEntity>>

    @Query("SELECT * FROM recordatorios WHERE estado = :estado ORDER BY id")
    fun observarPorEstado(estado: String): Flow<List<RecordatorioEntity>>

    @Query("SELECT * FROM recordatorios WHERE id = :id")
    suspend fun obtenerPorId(id: Int): RecordatorioEntity?

    @Query("UPDATE recordatorios SET sincronizado = 1 WHERE id = :id AND NOT EXISTS (SELECT 1 FROM operaciones_pendientes WHERE recordatorioId = :id)")
    suspend fun confirmarSiSinPendientes(id: Int): Int

    @Query("SELECT * FROM recordatorios WHERE uuid = :uuid")
    suspend fun obtenerPorUuid(uuid: String): RecordatorioEntity?

    @Insert
    suspend fun insertar(recordatorio: RecordatorioEntity): Long

    @Update
    suspend fun actualizar(recordatorio: RecordatorioEntity): Int

    @Query("DELETE FROM recordatorios WHERE id = :id")
    suspend fun eliminar(id: Int): Int
}
