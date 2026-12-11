package com.example.recordatoriocontextuales.data.remote

/** No transmite el ID autoincremental de Room a otros dispositivos. */
internal object FirestoreRecordatorioMapper {
    fun aMapa(dto: RecordatorioDto): Map<String, Any?> = mapOf(
        "titulo" to dto.titulo, "descripcion" to dto.descripcion,
        "categoria" to dto.categoria, "prioridad" to dto.prioridad,
        "estado" to dto.estado, "fechaVencimiento" to dto.fechaVencimiento,
        "latitud" to dto.latitud, "longitud" to dto.longitud,
        "descripcionUbicacion" to dto.descripcionUbicacion, "aviso" to dto.aviso
    )

    fun desdeMapa(datos: Map<String, Any?>): RecordatorioDto {
        fun texto(clave: String): String? = datos[clave]?.let { require(it is String); it }
        fun numero(clave: String): Double? = datos[clave]?.let { require(it is Number); it.toDouble() }
        return RecordatorioDto(
            id = 1, // Identificador provisional; Room asigna el ID local al importar.
            titulo = requireNotNull(texto("titulo")),
            descripcion = requireNotNull(texto("descripcion")),
            categoria = requireNotNull(texto("categoria")),
            prioridad = requireNotNull(texto("prioridad")),
            estado = requireNotNull(texto("estado")),
            fechaVencimiento = texto("fechaVencimiento"),
            latitud = numero("latitud"), longitud = numero("longitud"),
            descripcionUbicacion = texto("descripcionUbicacion"), aviso = texto("aviso")
        ).also { it.toDomain() }
    }
}
