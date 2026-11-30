package com.example.recordatoriocontextuales.data.remote

import com.google.gson.Gson
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

/** Servidor simulado en memoria. Conserva IDs del cliente para reintentos idempotentes. */
class RecordatoriosApiSimulada(private val archivo: File? = null) : RecordatoriosApi {
    private val gson = Gson()
    private val registros = linkedMapOf<Int, RecordatorioDto>()
    private var cargado = false

    private fun cargar() {
        if (cargado) return
        if (archivo != null) {
            val datos = try { AtomicFile(archivo).readFully() } catch (_: FileNotFoundException) { null }
            if (datos != null) {
                val lista = gson.fromJson(String(datos, Charsets.UTF_8), Array<RecordatorioDto>::class.java)
                lista.forEach { registros[it.id] = it }
            }
        }
        cargado = true
    }

    private fun guardar(nuevos: Map<Int, RecordatorioDto>) {
        if (archivo != null) {
            val atomico = AtomicFile(archivo)
            val salida = atomico.startWrite()
            try {
                salida.write(gson.toJson(nuevos.values.toList()).toByteArray(Charsets.UTF_8))
                atomico.finishWrite(salida)
            } catch (e: Exception) {
                atomico.failWrite(salida)
                throw e
            }
        }
        registros.clear()
        registros.putAll(nuevos)
    }

    private suspend fun <T> acceder(accion: () -> T): T = withContext(Dispatchers.IO) {
        synchronized(lock) { cargar(); accion() }
    }
    private val lock = Any()

    private fun <T> error(codigo: Int, mensaje: String): Response<T> =
        Response.error(codigo, mensaje.toResponseBody())

    private fun valido(dto: RecordatorioDto): Boolean =
        dto.id > 0 && dto.titulo.isNotBlank() &&
            runCatching { dto.toDomain() }.isSuccess

    override suspend fun obtenerTodos(): Response<List<RecordatorioDto>> =
        acceder { Response.success(registros.values.toList()) }

    override suspend fun obtenerPorId(id: Int): Response<RecordatorioDto> =
        acceder {
            registros[id]?.let { Response.success(it) } ?: error(404, "No encontrado")
        }

    override suspend fun crear(recordatorio: RecordatorioDto): Response<RecordatorioDto> =
        acceder {
            if (!valido(recordatorio)) return@acceder error(400, "Datos invalidos")
            val anterior = registros[recordatorio.id]
            if (anterior != null) {
                if (anterior == recordatorio) Response.success(anterior)
                else error(409, "ID existente")
            } else {
                guardar(LinkedHashMap(registros).apply { put(recordatorio.id, recordatorio) })
                Response.success(201, recordatorio)
            }
        }

    override suspend fun actualizar(id: Int, recordatorio: RecordatorioDto): Response<RecordatorioDto> =
        acceder {
            if (id != recordatorio.id || !valido(recordatorio)) return@acceder error(400, "Datos invalidos")
            if (!registros.containsKey(id)) return@acceder error(404, "No encontrado")
            guardar(LinkedHashMap(registros).apply { put(id, recordatorio) })
            Response.success(recordatorio)
        }

    override suspend fun eliminar(id: Int): Response<Unit> =
        acceder {
            guardar(LinkedHashMap(registros).apply { remove(id) })
            Response.success(204, Unit)
        }
}
