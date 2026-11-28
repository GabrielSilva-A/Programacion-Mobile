package com.example.recordatoriocontextuales.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordatorios")
data class RecordatorioEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val prioridad: String,
    val estado: String,
    val fechaVencimiento: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val descripcionUbicacion: String? = null,
    val aviso: String? = null,
    val sincronizado: Boolean = false
)
