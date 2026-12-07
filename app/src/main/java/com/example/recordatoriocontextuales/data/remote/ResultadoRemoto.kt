package com.example.recordatoriocontextuales.data.remote

import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import java.io.IOException
import java.net.SocketTimeoutException
import retrofit2.Response

sealed interface ResultadoRemoto<out T> {
    data class Exito<T>(val datos: T?, val codigo: Int) : ResultadoRemoto<T>
    data class ErrorHttp(val codigo: Int) : ResultadoRemoto<Nothing> {
        val reintentable: Boolean get() = codigo == 408 || codigo == 429 || codigo in 500..599
    }
    data object NoDisponible : ResultadoRemoto<Nothing>
    data object DatosInvalidos : ResultadoRemoto<Nothing>
    data object Timeout : ResultadoRemoto<Nothing>
    data object ErrorConexion : ResultadoRemoto<Nothing>
}

suspend fun <T> ejecutarRemoto(operacion: suspend () -> Response<T>): ResultadoRemoto<T> =
    try {
        val respuesta = operacion()
        if (respuesta.isSuccessful) ResultadoRemoto.Exito(respuesta.body(), respuesta.code())
        else {
            respuesta.errorBody()?.close()
            ResultadoRemoto.ErrorHttp(respuesta.code())
        }
    } catch (e: SocketTimeoutException) {
        ResultadoRemoto.Timeout
    } catch (e: JsonParseException) {
        ResultadoRemoto.DatosInvalidos
    } catch (e: MalformedJsonException) {
        ResultadoRemoto.DatosInvalidos
    } catch (e: IOException) {
        ResultadoRemoto.ErrorConexion
    }
