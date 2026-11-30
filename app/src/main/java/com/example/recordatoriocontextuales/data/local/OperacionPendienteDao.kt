package com.example.recordatoriocontextuales.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface OperacionPendienteDao {
    @Insert
    suspend fun insertar(operacion: OperacionPendienteEntity): Long

    @Query("SELECT * FROM operaciones_pendientes ORDER BY id")
    suspend fun obtenerTodas(): List<OperacionPendienteEntity>

    @Query("SELECT * FROM operaciones_pendientes ORDER BY id")
    fun observarTodas(): Flow<List<OperacionPendienteEntity>>

    @Query("UPDATE operaciones_pendientes SET intentos = intentos + 1, ultimoError = :error WHERE id = :id")
    suspend fun registrarFallo(id: Long, error: String)

    @Query("SELECT EXISTS(SELECT 1 FROM operaciones_pendientes WHERE recordatorioId = :id)")
    suspend fun existenPara(id: Int): Boolean

    @Query("DELETE FROM operaciones_pendientes WHERE id = :id")
    suspend fun eliminar(id: Long): Int
}
