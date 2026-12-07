package com.example.recordatoriocontextuales.data.session

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow

/**
 * Una instancia por apertura. No posee ni cierra Room.
 * El coordinador debe revocar y esperar desde fuera de los trabajos registrados.
 */
internal class ControlAccesoSesion(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {
    private val lock = Any()
    private val raiz = SupervisorJob()
    private var revocada = false
    private var activas = 0
    private var drenaje = CompletableDeferred(Unit)

    val accesoPermitido: Boolean get() = synchronized(lock) { !revocada }

    fun crearScopeHijo(): CoroutineScope = synchronized(lock) {
        check(!revocada) { "Sesión revocada" }
        CoroutineScope(SupervisorJob(raiz) + dispatcher)
    }

    // Registrar antes de ejecutar y liberar incluso ante excepción o cancelación.
    suspend fun <T> ejecutar(accion: suspend () -> T): T {
        currentCoroutineContext().ensureActive()
        synchronized(lock) {
            check(!revocada) { "Sesión revocada" }
            if (activas == 0) drenaje = CompletableDeferred()
            activas++
        }
        try {
            currentCoroutineContext().ensureActive()
            return accion()
        } finally {
            synchronized(lock) {
                activas--
                if (activas == 0) drenaje.complete(Unit)
            }
        }
    }

    // El permiso se comprueba al recolectar, no al construir el Flow.
    fun <T> proteger(fuente: Flow<T>): Flow<T> = flow {
        ejecutar { fuente.collect { emit(it) } }
    }

    fun revocar() {
        synchronized(lock) { revocada = true }
        raiz.cancel()
    }

    // Las operaciones externas registradas no se cancelan automáticamente:
    // su propietario debe detenerlas; aquí se espera su finalización.
    suspend fun esperarOperaciones() {
        check(!accesoPermitido) { "Debe revocar antes de esperar" }
        raiz.join()
        val pendiente = synchronized(lock) { drenaje }
        pendiente.await()
    }

    suspend fun revocarYEsperar() {
        revocar()
        esperarOperaciones()
    }
}
