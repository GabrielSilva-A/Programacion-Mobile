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
    private val operaciones = mutableSetOf<Job>()

    val accesoPermitido: Boolean get() = synchronized(lock) { !revocada }

    fun crearScopeHijo(): CoroutineScope = synchronized(lock) {
        check(!revocada) { "Sesión revocada" }
        CoroutineScope(SupervisorJob(raiz) + dispatcher)
    }

    // coroutineScope conserva el contexto y la relación con el llamador.
    // Registrar el Job del ámbito, no el Job del llamador.
    suspend fun <T> ejecutar(accion: suspend () -> T): T = coroutineScope {
        val operacion = coroutineContext.job
        operacion.ensureActive()
        synchronized(lock) {
            check(!revocada) { "Sesión revocada" }
            operaciones.add(operacion)
        }
        // Retirar solo al completar el Job, incluidos sus hijos.
        operacion.invokeOnCompletion {
            synchronized(lock) { operaciones.remove(operacion) }
        }
        operacion.ensureActive()
        accion()
    }

    // coroutineScope no cambia el dispatcher y permite la emisión secuencial.
    // El permiso se comprueba al recolectar, no al construir el Flow.
    fun <T> proteger(fuente: Flow<T>): Flow<T> = flow {
        ejecutar { fuente.collect { emit(it) } }
    }

    fun revocar() {
        val registradas = synchronized(lock) {
            revocada = true
            operaciones.toList()
        }
        // Cancelar fuera del bloqueo: los callbacks pueden ejecutarse inmediatamente.
        raiz.cancel()
        registradas.forEach { it.cancel(CancellationException("Sesión revocada")) }
    }

    suspend fun esperarOperaciones() {
        val registradas = synchronized(lock) {
            check(revocada) { "Debe revocar antes de esperar" }
            operaciones.toList()
        }
        raiz.join()
        registradas.joinAll()
    }

    suspend fun revocarYEsperar() {
        revocar()
        esperarOperaciones()
    }
}
