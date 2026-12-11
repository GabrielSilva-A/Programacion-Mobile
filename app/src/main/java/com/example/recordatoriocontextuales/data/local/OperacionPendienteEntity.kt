package com.example.recordatoriocontextuales.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Cola persistente; contenido JSON del DTO para crear o actualizar. */
@Entity(tableName = "operaciones_pendientes")
data class OperacionPendienteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordatorioId: Int,
    val tipo: String,
    val contenido: String? = null,
    val intentos: Int = 0,
    val ultimoError: String? = null,
    @ColumnInfo(defaultValue = "''") val uuid: String = ""
)

enum class TipoOperacion { CREAR, ACTUALIZAR, ELIMINAR }
