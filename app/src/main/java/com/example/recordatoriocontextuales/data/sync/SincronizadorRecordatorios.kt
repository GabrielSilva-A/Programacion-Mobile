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
    private val api: RecordatoriosApi,
    private val recuperarRegistroFaltante: Boolean = api is RecordatoriosApiSimulada
) {
    private val gson = Gson()
    private val pendientes = database.operacionPendienteDao()

    suspend fun sincronizar(): ResultadoSincronizacion = mutex.withLock {
        var confirmadas = 0
        var primerError: String? = null
        val bloqueados = mutableSetOf<Int>()
        for (op in pendientes.obtenerTodas()) {
            if (op.recordatorioId in bloqueados) continue
            val recuperar404 = recuperarRegistroFaltante &&
                op.tipo == TipoOperacion.ACTUALIZAR.name &&
                op.ultimoError == "PERMANENTE: HTTP 404"
            if (op.ultimoError?.startsWith("PERMANENTE:") == true && !recuperar404) {
                bloqueados.add(op.recordatorioId)
                if (primerError == null) primerError = op.ultimoError
                continue
            }
            val resultado = try {
                when (op.tipo) {
                    TipoOperacion.CREAR.name -> ejecutarRemoto { api.crear(dto(op)) }
                    TipoOperacion.ACTUALIZAR.name -> actualizar(op)
                    TipoOperacion.ELIMINAR.name -> ejecutarRemoto { api.eliminar(op.recordatorioId) }
                    else -> throw IllegalArgumentException("Tipo desconocido")
                }
            } catch (e: JsonParseException) {
                val error = fallo(op, confirmadas, "JSON invalido", false)
                bloqueados.add(op.recordatorioId)
                if (primerError == null) primerError = error.error
                continue
            } catch (e: IllegalArgumentException) {
                val error = fallo(op, confirmadas, "Operacion invalida", false)
                bloqueados.add(op.recordatorioId)
                if (primerError == null) primerError = error.error
                continue
            }
            when (resultado) {
                is ResultadoRemoto.Exito -> {
                    val entidad = try {
                        if (op.tipo == TipoOperacion.ELIMINAR.name) null
                        else {
                            val remoto = resultado.datos as? RecordatorioDto
                                ?: throw IllegalArgumentException("Respuesta sin recordatorio")
                            require(remoto.id == op.recordatorioId)
                            require(remoto.titulo.isNotBlank())
                            remoto.toDomain().toEntity()
                        }
                    } catch (e: RuntimeException) {
                        val error = fallo(op, confirmadas, "Respuesta remota invalida", false)
                        bloqueados.add(op.recordatorioId)
                        if (primerError == null) primerError = error.error
                        continue
                    }
                    database.withTransaction {
                        pendientes.eliminar(op.id)
                        if (entidad != null && !pendientes.existenPara(op.recordatorioId)) {
                            // No recrear un registro eliminado localmente.
                            database.recordatorioDao().obtenerPorId(entidad.id)?.let { local ->
                                database.recordatorioDao().actualizar(entidad.copy(uuid = local.uuid))
                            }
                        }
                        database.recordatorioDao().confirmarSiSinPendientes(op.recordatorioId)
                    }
                    confirmadas++
                }
                is ResultadoRemoto.ErrorHttp -> {
                    val error = fallo(op, confirmadas, "HTTP ${resultado.codigo}", resultado.reintentable)
                    if (resultado.reintentable) return@withLock error
                    bloqueados.add(op.recordatorioId)
                    if (primerError == null) primerError = error.error
                }
                ResultadoRemoto.DatosInvalidos -> {
                    val error = fallo(op, confirmadas, "Respuesta remota invalida", false)
                    bloqueados.add(op.recordatorioId)
                    if (primerError == null) primerError = error.error
                }
                ResultadoRemoto.NoDisponible -> return@withLock ResultadoSincronizacion(confirmadas, "Servicio remoto aún no habilitado")
                ResultadoRemoto.Timeout -> return@withLock fallo(op, confirmadas, "Timeout", true)
                ResultadoRemoto.ErrorConexion -> return@withLock fallo(op, confirmadas, "Sin conexion", true)
            }
        }
        ResultadoSincronizacion(confirmadas, primerError)
    }

    /** Fusiona datos remotos sin borrar ausentes ni pisar operaciones locales. */
    suspend fun consultarRemoto(): ResultadoRemoto<Int> = mutex.withLock {
        consultarRemotoInterno()
    }

    private suspend fun consultarRemotoInterno(): ResultadoRemoto<Int> {
        when (val respuesta = ejecutarRemoto { api.obtenerTodos() }) {
            is ResultadoRemoto.Exito -> {
                val entidades = try {
                    val datos = requireNotNull(respuesta.datos)
                    require(datos.map { it.id }.distinct().size == datos.size)
                    datos.map {
                        require(it.id > 0 && it.titulo.isNotBlank())
                        it.toDomain().toEntity()
                    }
                } catch (e: RuntimeException) {
                    return ResultadoRemoto.DatosInvalidos
                }
                val incorporados: Int = database.withTransaction {
                    val dao = database.recordatorioDao()
                    var cantidad = 0
                    for (entidad in entidades) {
                        if (pendientes.existenPara(entidad.id)) continue
                        val local = dao.obtenerPorId(entidad.id)
                        if (local != null && !local.sincronizado) continue
                        if (local == null) dao.insertar(entidad) else dao.actualizar(entidad.copy(uuid = local.uuid))
                        cantidad++
                    }
                    cantidad
                }
                return ResultadoRemoto.Exito<Int>(incorporados, respuesta.codigo)
            }
            is ResultadoRemoto.ErrorHttp -> return ResultadoRemoto.ErrorHttp(respuesta.codigo)
            ResultadoRemoto.NoDisponible -> return ResultadoRemoto.NoDisponible
            ResultadoRemoto.Timeout -> return ResultadoRemoto.Timeout
            ResultadoRemoto.ErrorConexion -> return ResultadoRemoto.ErrorConexion
            ResultadoRemoto.DatosInvalidos -> return ResultadoRemoto.DatosInvalidos
        }
    }

    private suspend fun actualizar(op: OperacionPendienteEntity): ResultadoRemoto<RecordatorioDto> {
        val datos = dto(op)
        val resultado = ejecutarRemoto { api.actualizar(op.recordatorioId, datos) }
        return if (recuperarRegistroFaltante && resultado is ResultadoRemoto.ErrorHttp && resultado.codigo == 404) {
            ejecutarRemoto { api.crear(datos) }
        } else resultado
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
