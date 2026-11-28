package com.example.recordatoriocontextuales.data.remote

import com.example.recordatoriocontextuales.model.*
import java.time.LocalDateTime

fun Recordatorio.toDto() = RecordatorioDto(
    id, titulo, descripcion, categoria.etiqueta, prioridad.etiqueta,
    estado.etiqueta, fechaVencimiento?.toString(), ubicacion?.latitud,
    ubicacion?.longitud, ubicacion?.descripcion, aviso?.toString()
)

fun RecordatorioDto.toDomain(): Recordatorio {
    require((latitud == null) == (longitud == null)) { "Coordenadas incompletas" }
    return Recordatorio(
        id = id,
        titulo = titulo,
        descripcion = descripcion,
        categoria = listOf(Categoria.Personal, Categoria.Trabajo, Categoria.Salud, Categoria.Estudios)
            .first { it.etiqueta == categoria },
        prioridad = listOf(Prioridad.Baja, Prioridad.Media, Prioridad.Alta)
            .first { it.etiqueta == prioridad },
        estado = listOf(EstadoRecordatorio.Pendiente, EstadoRecordatorio.EnCurso, EstadoRecordatorio.Completado)
            .first { it.etiqueta == estado },
        fechaVencimiento = fechaVencimiento?.let(LocalDateTime::parse),
        ubicacion = if (latitud != null && longitud != null) Ubicacion(latitud, longitud, descripcionUbicacion) else null,
        aviso = aviso?.let(LocalDateTime::parse),
        sincronizado = true
    )
}
