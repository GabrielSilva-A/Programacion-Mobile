package com.example.recordatoriocontextuales.data.remote

import java.net.SocketTimeoutException
import java.net.UnknownHostException
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

enum class EscenarioRemoto { NORMAL, ERROR_400, ERROR_500, TIMEOUT, SIN_CONEXION }

/** Decorador de pruebas: no modifica el servidor cuando se simula un fallo. */
class ApiConFallosSimulados(private val api: RecordatoriosApi) : RecordatoriosApi {
    @Volatile var escenario = EscenarioRemoto.NORMAL

    private suspend fun <T> ejecutar(operacion: suspend () -> Response<T>): Response<T> =
        when (escenario) {
            EscenarioRemoto.NORMAL -> operacion()
            EscenarioRemoto.ERROR_400 -> Response.error(400, "Datos invalidos".toResponseBody())
            EscenarioRemoto.ERROR_500 -> Response.error(500, "Error del servidor".toResponseBody())
            EscenarioRemoto.TIMEOUT -> throw SocketTimeoutException("Timeout simulado")
            EscenarioRemoto.SIN_CONEXION -> throw UnknownHostException("Conexion no disponible")
        }

    override suspend fun obtenerTodos() = ejecutar { api.obtenerTodos() }
    override suspend fun obtenerPorId(id: Int) = ejecutar { api.obtenerPorId(id) }
    override suspend fun crear(recordatorio: RecordatorioDto) = ejecutar { api.crear(recordatorio) }
    override suspend fun actualizar(id: Int, recordatorio: RecordatorioDto) =
        ejecutar { api.actualizar(id, recordatorio) }
    override suspend fun eliminar(id: Int) = ejecutar { api.eliminar(id) }
}
