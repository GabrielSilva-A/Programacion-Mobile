package com.example.recordatoriocontextuales.data.remote

import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

/** Servidor simulado en memoria. Conserva IDs del cliente para reintentos idempotentes. */
class RecordatoriosApiSimulada : RecordatoriosApi {
    private val registros = linkedMapOf<Int, RecordatorioDto>()
    private val lock = Any()

    private fun <T> error(codigo: Int, mensaje: String): Response<T> =
        Response.error(codigo, mensaje.toResponseBody())

    private fun valido(dto: RecordatorioDto): Boolean =
        dto.id > 0 && dto.titulo.isNotBlank() &&
            runCatching { dto.toDomain() }.isSuccess

    override suspend fun obtenerTodos(): Response<List<RecordatorioDto>> =
        synchronized(lock) { Response.success(registros.values.toList()) }

    override suspend fun obtenerPorId(id: Int): Response<RecordatorioDto> =
        synchronized(lock) {
            registros[id]?.let { Response.success(it) } ?: error(404, "No encontrado")
        }

    override suspend fun crear(recordatorio: RecordatorioDto): Response<RecordatorioDto> =
        synchronized(lock) {
            if (!valido(recordatorio)) return@synchronized error(400, "Datos invalidos")
            val anterior = registros[recordatorio.id]
            if (anterior != null) {
                if (anterior == recordatorio) Response.success(anterior)
                else error(409, "ID existente")
            } else {
                registros[recordatorio.id] = recordatorio
                Response.success(201, recordatorio)
            }
        }

    override suspend fun actualizar(id: Int, recordatorio: RecordatorioDto): Response<RecordatorioDto> =
        synchronized(lock) {
            if (id != recordatorio.id || !valido(recordatorio)) return@synchronized error(400, "Datos invalidos")
            if (!registros.containsKey(id)) return@synchronized error(404, "No encontrado")
            registros[id] = recordatorio
            Response.success(recordatorio)
        }

    override suspend fun eliminar(id: Int): Response<Unit> =
        synchronized(lock) {
            registros.remove(id)
            Response.success(204, Unit)
        }
}
