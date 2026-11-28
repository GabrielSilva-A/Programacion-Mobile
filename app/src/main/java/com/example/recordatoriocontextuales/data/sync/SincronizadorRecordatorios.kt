package com.example.recordatoriocontextuales.data.sync

import androidx.room.withTransaction
import com.example.recordatoriocontextuales.data.local.*
import com.example.recordatoriocontextuales.data.remote.*
import com.google.gson.Gson
import com.google.gson.JsonParseException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ResultadoSincronizacion(
    val confirmadas: Int,
    val error: String? = null,
    val reintentable: Boolean = false
)

/** Procesa una instantánea FIFO. No mantiene transacciones abiertas durante HTTP. */
class SincronizadorRecordatorios(
    private val database: RecordatoriosDatabase,
    private val api: RecordatoriosApi
) {
    private val gson = Gson()
    private val pendientes = database.operacionPendienteDao()

    suspend fun sincronizar(): ResultadoSincronizacion = mutex.withLock {
        var confirmadas = 0
        for (op in pendientes.obtenerTodas()) {
            if (op.ultimoError?.startsWith("PERMANENTE:") == true) {
                return@withLock ResultadoSincronizacion(confirmadas, op.ultimoError)
            }
            val resultado = try {
                when (op.tipo) {
                    TipoOperacion.CREAR.name -> ejecutarRemoto { api.crear(dto(op)) }
                    TipoOperacion.ACTUALIZAR.name -> ejecutarRemoto { api.actualizar(op.recordatorioId, dto(op)) }
                    TipoOperacion.ELIMINAR.name -> ejecutarRemoto { api.eliminar(op.recordatorioId) }
                    else -> throw IllegalArgumentException("Tipo desconocido")
                }
            } catch (e: JsonParseException) {
                return@withLock fallo(op, confirmadas, "JSON invalido", false)
            } catch (e: IllegalArgumentException) {
                return@withLock fallo(op, confirmadas, "Operacion invalida", false)
            }
            when (resultado) {
                is ResultadoRemoto.Exito -> {
                    database.withTransaction {
                        pendientes.eliminar(op.id)
                        database.recordatorioDao().confirmarSiSinPendientes(op.recordatorioId)
                    }
                    confirmadas++
                }
                is ResultadoRemoto.ErrorHttp -> return@withLock fallo(op, confirmadas, "HTTP ${resultado.codigo}", resultado.reintentable)
                ResultadoRemoto.Timeout -> return@withLock fallo(op, confirmadas, "Timeout", true)
                ResultadoRemoto.ErrorConexion -> return@withLock fallo(op, confirmadas, "Sin conexion", true)
            }
        }
        ResultadoSincronizacion(confirmadas)
    }

    private fun dto(op: OperacionPendienteEntity): RecordatorioDto {
        val dto = gson.fromJson(requireNotNull(op.contenido), RecordatorioDto::class.java)
        require(dto != null && dto.id == op.recordatorioId)
        return dto
    }

    private suspend fun fallo(op: OperacionPendienteEntity, confirmadas: Int, error: String, reintentable: Boolean): ResultadoSincronizacion {
        val mensaje = if (reintentable) error else "PERMANENTE: $error"
        pendientes.registrarFallo(op.id, mensaje)
        return ResultadoSincronizacion(confirmadas, mensaje, reintentable)
    }

    companion object {
        private val mutex = Mutex()
    }
}
