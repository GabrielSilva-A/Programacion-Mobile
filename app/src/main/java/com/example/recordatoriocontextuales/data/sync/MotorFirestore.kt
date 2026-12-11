package com.example.recordatoriocontextuales.data.sync

import androidx.room.withTransaction
import com.example.recordatoriocontextuales.data.local.*
import com.example.recordatoriocontextuales.data.remote.*
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class MotorFirestore(
    private val db: RecordatoriosDatabase,
    private val remoto: FirestoreRecordatoriosRepository
) {
    private val mutex = Mutex()
    private val dao = db.recordatorioDao()
    private val cola = db.operacionPendienteDao()
    private val gson = Gson()

    suspend fun sincronizar(): ResultadoSincronizacion = mutex.withLock {
        var confirmadas = 0
        // Incorporar registros locales anteriores que no tengan una operacion pendiente.
        db.withTransaction {
            for (local in dao.observarTodos().first()) {
                if (!local.sincronizado && !cola.existenPara(local.id)) {
                    cola.insertar(OperacionPendienteEntity(recordatorioId = local.id,
                        uuid = local.uuid, tipo = TipoOperacion.CREAR.name,
                        contenido = gson.toJson(local.toDomain().toDto())))
                }
            }
        }
        for (op in cola.obtenerTodas()) {
            try {
                withTimeout(12_000) {
                    when (op.tipo) {
                        TipoOperacion.CREAR.name, TipoOperacion.ACTUALIZAR.name -> {
                            val dto = requireNotNull(gson.fromJson(op.contenido, RecordatorioDto::class.java))
                            require(dto.id == op.recordatorioId)
                            remoto.guardar(op.uuid, dto)
                        }
                        TipoOperacion.ELIMINAR.name -> remoto.eliminar(op.uuid)
                        else -> error("Operacion desconocida")
                    }
                }
                db.withTransaction {
                    cola.eliminar(op.id)
                    dao.confirmarSiSinPendientes(op.recordatorioId)
                }
                confirmadas++
            } catch (e: TimeoutCancellationException) {
                cola.registrarFallo(op.id, "Timeout")
                return@withLock ResultadoSincronizacion(confirmadas, "Timeout", true)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val mensaje = (e as? FirebaseFirestoreException)?.code?.name ?: "Operacion invalida"
                cola.registrarFallo(op.id, mensaje)
                return@withLock ResultadoSincronizacion(confirmadas, mensaje, true)
            }
        }
        ResultadoSincronizacion(confirmadas)
    }

    suspend fun consultarRemoto(): ResultadoRemoto<Int> = mutex.withLock {
        try {
            val datos = withTimeout(12_000) { remoto.obtenerTodos() }
            val entidades = datos.map { (uuid, dto) -> dto.toDomain().toEntity().copy(uuid = uuid) }
            val cantidad = db.withTransaction {
                val pendientes = cola.obtenerTodas().map { it.uuid }.toSet()
                val remotos = entidades.map { it.uuid }.toSet()
                var n = 0
                for (entidad in entidades) {
                    if (entidad.uuid in pendientes) continue
                    val local = dao.obtenerPorUuid(entidad.uuid)
                    if (local == null) dao.insertar(entidad.copy(id = 0))
                    else if (local.sincronizado) dao.actualizar(entidad.copy(id = local.id))
                    n++
                }
                for (local in dao.observarTodos().first()) {
                    if (local.sincronizado && local.uuid !in remotos && local.uuid !in pendientes)
                        dao.eliminar(local.id)
                }
                n
            }
            ResultadoRemoto.Exito(cantidad, 200)
        } catch (e: TimeoutCancellationException) { ResultadoRemoto.Timeout }
        catch (e: CancellationException) { throw e }
        catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> ResultadoRemoto.ErrorHttp(403)
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> ResultadoRemoto.ErrorHttp(401)
                else -> ResultadoRemoto.ErrorConexion
            }
        } catch (e: Exception) { ResultadoRemoto.DatosInvalidos }
    }
}
