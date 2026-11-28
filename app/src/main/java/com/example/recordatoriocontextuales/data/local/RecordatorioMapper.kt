package com.example.recordatoriocontextuales.data.local

import com.example.recordatoriocontextuales.model.*
import java.time.LocalDateTime

fun Recordatorio.toEntity() = RecordatorioEntity(
    id, titulo, descripcion, categoria.etiqueta, prioridad.etiqueta,
    estado.etiqueta, fechaVencimiento?.toString(), ubicacion?.latitud,
    ubicacion?.longitud, ubicacion?.descripcion, aviso?.toString(), sincronizado
)

fun RecordatorioEntity.toDomain(): Recordatorio = Recordatorio(
    id = id,
    titulo = titulo,
    descripcion = descripcion,
    categoria = listOf(Categoria.Personal, Categoria.Trabajo, Categoria.Salud, Categoria.Estudios)
        .first { it.etiqueta == categoria },
    prioridad = listOf(Prioridad.Baja, Prioridad.Media, Prioridad.Alta)
        .first { it.etiqueta == prioridad },
    estado = listOf(EstadoRecordatorio.Pendiente, EstadoRecordatorio.EnCurso, EstadoRecordatorio.Completado)
        .first { it.etiqueta == estado },
    fechaVencimiento = fechaVencimiento?.let { LocalDateTime.parse(it) },
    ubicacion = if (latitud != null && longitud != null) Ubicacion(latitud, longitud, descripcionUbicacion) else null,
    aviso = aviso?.let { LocalDateTime.parse(it) },
    sincronizado = sincronizado
)
