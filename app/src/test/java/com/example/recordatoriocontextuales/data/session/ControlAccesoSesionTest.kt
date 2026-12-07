package com.example.recordatoriocontextuales.data.session

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ControlAccesoSesionTest {
    @Test fun scopesHijosIndependientes() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val a = control.crearScopeHijo()
        val b = control.crearScopeHijo()
        a.cancel()
        assertFalse(a.isActive)
        assertTrue(b.isActive)
        control.revocarYEsperar()
        assertFalse(b.isActive)
    }

    @Test fun revocacionRechazaNuevasOperacionesYScopes() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        control.revocarYEsperar()
        assertFalse(control.accesoPermitido)
        try {
            control.ejecutar { fail("No debe ejecutar") }
            fail("Debe rechazar")
        } catch (_: IllegalStateException) {}
        try {
            control.crearScopeHijo()
            fail("Debe rechazar")
        } catch (_: IllegalStateException) {}
        control.revocarYEsperar()
    }

    @Test fun esperaLimpiezaDeHijosAntesDeFinalizar() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val liberar = CompletableDeferred<Unit>()
        val hijo = control.crearScopeHijo().launch {
            control.ejecutar {
                try {
                    inicio.complete(Unit)
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) { liberar.await() }
                }
            }
        }
        inicio.await()
        val cierre = launch { control.revocarYEsperar() }
        runCurrent()
        assertFalse(control.accesoPermitido)
        assertFalse(cierre.isCompleted)
        assertFalse(hijo.isCompleted)
        liberar.complete(Unit)
        cierre.join()
        assertTrue(hijo.isCompleted)
    }

    @Test fun cancelaYEsperaOperacionExternaRegistrada() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val liberar = CompletableDeferred<Unit>()
        val fin = CompletableDeferred<Unit>()
        val operacion = launch {
            control.ejecutar {
                try {
                    inicio.complete(Unit)
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        liberar.await()
                        fin.complete(Unit)
                    }
                }
            }
        }
        inicio.await()
        val cierre = launch { control.revocarYEsperar() }
        runCurrent()
        assertFalse(cierre.isCompleted)
        assertFalse(fin.isCompleted)
        liberar.complete(Unit)
        cierre.join()
        operacion.join()
        assertTrue(fin.isCompleted)
        assertTrue(operacion.isCancelled)
    }

    @Test fun excepcionNoDejaOperacionRegistrada() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        try {
            control.ejecutar { error("fallo") }
        } catch (_: IllegalStateException) {}
        control.revocarYEsperar()
    }

    @Test fun flowCompruebaPermisoAlRecolectar() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val flujo = control.proteger(flowOf(1))
        assertEquals(1, flujo.first())
        control.revocarYEsperar()
        try {
            flujo.first()
            fail("Debe rechazar")
        } catch (_: IllegalStateException) {}
    }

    @Test fun cancelaObservadorActivo() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val fin = CompletableDeferred<Unit>()
        val flujo = control.proteger(flow<Int> {
            try {
                inicio.complete(Unit)
                awaitCancellation()
            } finally { fin.complete(Unit) }
        })
        val observador = control.crearScopeHijo().launch { flujo.collect() }
        inicio.await()
        control.revocarYEsperar()
        assertTrue(fin.isCompleted)
        assertTrue(observador.isCompleted)
    }

    @Test fun sesionesNoCompartenRevocacion() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val a = ControlAccesoSesion(dispatcher)
        val b = ControlAccesoSesion(dispatcher)
        a.revocarYEsperar()
        assertEquals(7, b.ejecutar { 7 })
        b.revocarYEsperar()
    }

    @Test fun cancelaFlowExternoSinCancelarTareasAjenas() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val fin = CompletableDeferred<Unit>()
        val ajena = launch { awaitCancellation() }
        val observador = launch {
            try {
                control.proteger(flow {
                    emit(1)
                    awaitCancellation()
                }).collect { inicio.complete(Unit) }
            } finally { fin.complete(Unit) }
        }
        inicio.await()
        control.revocarYEsperar()
        observador.join()
        assertTrue(fin.isCompleted)
        assertTrue(ajena.isActive)
        ajena.cancelAndJoin()
    }

    @Test fun llamadorPuedeContinuarSiCapturaCancelacionDeOperacion() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val continua = CompletableDeferred<Boolean>()
        val llamador = launch {
            try {
                control.ejecutar {
                    inicio.complete(Unit)
                    awaitCancellation()
                }
            } catch (_: CancellationException) {
                continua.complete(currentCoroutineContext().isActive)
            }
        }
        inicio.await()
        control.revocarYEsperar()
        llamador.join()
        assertTrue(continua.await())
    }

    @Test fun cancelacionDelLlamadorFinalizaOperacion() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val fin = CompletableDeferred<Unit>()
        val llamador = launch {
            control.ejecutar {
                try {
                    inicio.complete(Unit)
                    awaitCancellation()
                } finally { fin.complete(Unit) }
            }
        }
        inicio.await()
        llamador.cancelAndJoin()
        assertTrue(fin.isCompleted)
        assertTrue(control.accesoPermitido)
        assertEquals(42, control.ejecutar { 42 })
        control.revocarYEsperar()
    }

    @Test fun flowConservaEmisionesYContextoDelRecolector() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val contexto = currentCoroutineContext()[kotlin.coroutines.ContinuationInterceptor]
        val valores = control.proteger(flow {
            assertEquals(contexto, currentCoroutineContext()[kotlin.coroutines.ContinuationInterceptor])
            emit(1)
            yield()
            emit(2)
        }).toList()
        assertEquals(listOf(1, 2), valores)
        control.revocarYEsperar()
    }

    @Test fun revocacionCancelaTodasLasOperacionesConcurrentes() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicios = List(8) { CompletableDeferred<Unit>() }
        val fines = List(8) { CompletableDeferred<Unit>() }
        val trabajos = inicios.indices.map { i ->
            launch {
                control.ejecutar {
                    try {
                        inicios[i].complete(Unit)
                        awaitCancellation()
                    } finally { fines[i].complete(Unit) }
                }
            }
        }
        inicios.forEach { it.await() }
        control.revocarYEsperar()
        trabajos.joinAll()
        assertTrue(fines.all { it.isCompleted })
        assertTrue(trabajos.all { it.isCancelled })
        try {
            control.ejecutar { fail("No debe ejecutar") }
            fail("Debe rechazar")
        } catch (_: IllegalStateException) {}
    }

    @Test fun esperaHijosEstructuradosDeOperacion() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val liberar = CompletableDeferred<Unit>()
        val llamador = launch {
            control.ejecutar {
                CoroutineScope(currentCoroutineContext()).launch {
                    try {
                        inicio.complete(Unit)
                        awaitCancellation()
                    } finally {
                        withContext(NonCancellable) { liberar.await() }
                    }
                }
            }
        }
        inicio.await()
        val cierre = launch { control.revocarYEsperar() }
        runCurrent()
        assertFalse(cierre.isCompleted)
        liberar.complete(Unit)
        cierre.join()
        llamador.join()
    }
}
