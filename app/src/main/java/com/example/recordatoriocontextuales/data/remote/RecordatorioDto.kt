package com.example.recordatoriocontextuales.data.remote

data class RecordatorioDto(
    val id: Int,
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val prioridad: String,
    val estado: String,
    val fechaVencimiento: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val descripcionUbicacion: String? = null,
    val aviso: String? = null
)
