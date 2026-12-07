package com.example.recordatoriocontextuales.data.session

import com.example.recordatoriocontextuales.data.RecordatorioRepository
import com.example.recordatoriocontextuales.data.remote.ResultadoRemoto
import com.example.recordatoriocontextuales.data.sync.*
import com.example.recordatoriocontextuales.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RepositoriosProtegidosTest {
    private val registro = Recordatorio(
        id = 1, titulo = "Prueba", descripcion = "Detalle",
        categoria = Categoria.Personal, prioridad = Prioridad.Media,
        estado = EstadoRecordatorio.Pendiente, fechaVencimiento = null,
        ubicacion = null, aviso = null, sincronizado = false
    )
    private class Crud(val registro: Recordatorio) : RecordatorioRepository {
        val llamadas = mutableListOf<String>()
        override fun observarTodos(): Flow<List<Recordatorio>> {
            llamadas += "todosFlow"; return flowOf(listOf(registro))
        }
        override fun observarPorEstado(estado: EstadoRecordatorio): Flow<List<Recordatorio>> {
            llamadas += "estado"; return flowOf(listOf(registro).filter { it.estado == estado })
        }
        override fun observarErroresSincronizacion(): Flow<Map<Int, String>> {
            llamadas += "errores"; return flowOf(mapOf(1 to "error"))
        }
        override suspend fun obtenerTodos(): List<Recordatorio> {
            llamadas += "todos"; return listOf(registro)
        }
        override suspend fun obtenerPorId(id: Int): Recordatorio? {
            llamadas += "id"; return registro.takeIf { it.id == id }
        }
        override suspend fun crear(titulo: String, descripcion: String, categoria: Categoria, prioridad: Prioridad): Recordatorio {
            llamadas += "crear"; return registro.copy(titulo = titulo, descripcion = descripcion, categoria = categoria, prioridad = prioridad)
        }
        override suspend fun actualizar(recordatorio: Recordatorio): Boolean {
            llamadas += "actualizar"; return recordatorio == registro
        }
        override suspend fun eliminar(id: Int): Boolean {
            llamadas += "eliminar"; return id == registro.id
        }
    }
    private class Sync : SincronizacionRepository {
        val llamadas = mutableListOf<String>()
        override val pendientes: Flow<Int>
            get() { llamadas += "pendientes"; return flowOf(3) }
        override val estadoServicio = EstadoServicioRemoto.NoDisponible
        override suspend fun sincronizar(): ResultadoSincronizacion {
            llamadas += "sync"; return ResultadoSincronizacion(0, "No disponible", false)
        }
        override suspend fun consultarRemoto(): ResultadoRemoto<Int> {
            llamadas += "consulta"; return ResultadoRemoto.NoDisponible
        }
    }
    private suspend fun rechazada(accion: suspend () -> Unit) {
        try { accion(); fail("Debe rechazar la operación") }
        catch (_: IllegalStateException) {}
    }

    @Test fun crudDelegaLasOchoOperaciones() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val fake = Crud(registro)
        val repo = RecordatorioRepositoryProtegido(fake, control)
        assertEquals(listOf(registro), repo.observarTodos().first())
        assertEquals(listOf(registro), repo.observarPorEstado(registro.estado).first())
        assertEquals(mapOf(1 to "error"), repo.observarErroresSincronizacion().first())
        assertEquals(listOf(registro), repo.obtenerTodos())
        assertEquals(registro, repo.obtenerPorId(1))
        assertEquals(registro.copy(titulo = "Nuevo"), repo.crear("Nuevo", registro.descripcion, registro.categoria, registro.prioridad))
        assertTrue(repo.actualizar(registro))
        assertTrue(repo.eliminar(1))
        assertEquals(listOf("todosFlow","estado","errores","todos","id","crear","actualizar","eliminar"), fake.llamadas)
        control.revocarYEsperar()
    }

    @Test fun crudRevocadoNoInvocaDelegadoNiFlowsAntiguos() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val fake = Crud(registro)
        val repo = RecordatorioRepositoryProtegido(fake, control)
        val todos = repo.observarTodos()
        val estado = repo.observarPorEstado(registro.estado)
        val errores = repo.observarErroresSincronizacion()
        control.revocarYEsperar()
        rechazada { todos.first() }
        rechazada { estado.first() }
        rechazada { errores.first() }
        rechazada { repo.obtenerTodos() }
        rechazada { repo.obtenerPorId(1) }
        rechazada { repo.crear("Nuevo", "", registro.categoria, registro.prioridad) }
        rechazada { repo.actualizar(registro) }
        rechazada { repo.eliminar(1) }
        assertTrue(fake.llamadas.isEmpty())
    }

    @Test fun sincronizacionDelegaYConservaEstado() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val fake = Sync()
        val repo = SincronizacionRepositoryProtegido(fake, control)
        assertFalse(repo.servicioDisponible)
        assertEquals(EstadoServicioRemoto.NoDisponible, repo.estadoServicio)
        assertEquals(3, repo.pendientes.first())
        assertEquals(ResultadoSincronizacion(0, "No disponible", false), repo.sincronizar())
        assertEquals(ResultadoRemoto.NoDisponible, repo.consultarRemoto())
        assertEquals(listOf("pendientes","sync","consulta"), fake.llamadas)
        control.revocarYEsperar()
    }

    @Test fun sincronizacionRevocadaNoInvocaDelegado() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val fake = Sync()
        val repo = SincronizacionRepositoryProtegido(fake, control)
        val flujo = repo.pendientes
        control.revocarYEsperar()
        rechazada { flujo.first() }
        rechazada { repo.sincronizar() }
        rechazada { repo.consultarRemoto() }
        assertTrue(fake.llamadas.isEmpty())
    }

    @Test fun revocacionCancelaObservadorDelRepositorio() = runTest {
        val control = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val inicio = CompletableDeferred<Unit>()
        val fin = CompletableDeferred<Unit>()
        val fake = object : RecordatorioRepository by Crud(registro) {
            override fun observarTodos() = flow {
                try { emit(listOf(registro)); awaitCancellation() }
                finally { fin.complete(Unit) }
            }
        }
        val repo = RecordatorioRepositoryProtegido(fake, control)
        val observador = launch { repo.observarTodos().collect { inicio.complete(Unit) } }
        inicio.await()
        control.revocarYEsperar()
        observador.join()
        assertTrue(fin.isCompleted)
        assertTrue(observador.isCancelled)
    }

    @Test fun revocarUnRepositorioNoAfectaOtraSesion() = runTest {
        val a = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val b = ControlAccesoSesion(StandardTestDispatcher(testScheduler))
        val repoA = RecordatorioRepositoryProtegido(Crud(registro), a)
        val repoB = RecordatorioRepositoryProtegido(Crud(registro.copy(id = 2)), b)
        a.revocarYEsperar()
        rechazada { repoA.obtenerTodos() }
        assertEquals(2, repoB.obtenerTodos().single().id)
        b.revocarYEsperar()
    }
}
