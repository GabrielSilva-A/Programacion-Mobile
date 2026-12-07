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

    @Test fun esperaOperacionExternaRegistrada() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val liberar = CompletableDeferred<Unit>()
        val operacion = launch {
            control.ejecutar {
                inicio.complete(Unit)
                liberar.await()
            }
        }
        inicio.await()
        val cierre = launch { control.revocarYEsperar() }
        runCurrent()
        assertFalse(cierre.isCompleted)
        liberar.complete(Unit)
        cierre.join()
        operacion.join()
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
}
