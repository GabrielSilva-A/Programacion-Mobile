package com.example.recordatoriocontextuales.data.sync

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.recordatoriocontextuales.data.local.*
import com.example.recordatoriocontextuales.data.remote.*
import com.example.recordatoriocontextuales.model.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MotorFirestoreTest {
    private lateinit var db: RecordatoriosDatabase
    private lateinit var repo: RoomRecordatorioRepository
    private lateinit var remoto: RemotoSimulado
    private lateinit var motor: MotorFirestore

    private class RemotoSimulado : FuenteFirestore {
        val datos = linkedMapOf<String, RecordatorioDto>()
        var antesDeGuardar: suspend (String, RecordatorioDto) -> Unit = { _, _ -> }
        var despuesDeGuardar: suspend () -> Unit = {}
        override suspend fun guardar(uuid: String, datos: RecordatorioDto) {
            antesDeGuardar(uuid, datos)
            this.datos[uuid] = datos
            despuesDeGuardar()
        }
        override suspend fun eliminar(uuid: String) { datos.remove(uuid) }
        override suspend fun obtenerTodos() = datos.toList()
    }

    @Before fun preparar() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            RecordatoriosDatabase::class.java
        ).build()
        repo = RoomRecordatorioRepository(db)
        remoto = RemotoSimulado()
        motor = MotorFirestore(db, remoto)
    }

    @After fun cerrar() { db.close() }

    private suspend fun crear() = repo.crear("Prueba local", "", Categoria.Estudios, Prioridad.Alta)
    private suspend fun uuid(id: Int) = requireNotNull(db.recordatorioDao().obtenerPorId(id)).uuid
    private suspend fun pendientes() = db.operacionPendienteDao().obtenerTodas()

    @Test fun confirmaCreacion() = runBlocking {
        val r = crear()
        val clave = uuid(r.id)
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        assertEquals(1, motor.sincronizar().confirmadas)
        assertTrue(pendientes().isEmpty())
        assertTrue(repo.obtenerPorId(r.id)!!.sincronizado)
        assertEquals(r.titulo, remoto.datos[clave]?.titulo)
    }

    @Test fun conservaPendienteAnteFalloYReintenta() = runBlocking {
        val r = crear()
        remoto.antesDeGuardar = { _, _ -> throw java.io.IOException("Sin conexion") }
        val fallo = motor.sincronizar()
        assertTrue(fallo.reintentable)
        assertEquals(0, fallo.confirmadas)
        assertEquals(1, pendientes().single().intentos)
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        remoto.antesDeGuardar = { _, _ -> }
        assertEquals(1, motor.sincronizar().confirmadas)
        assertTrue(pendientes().isEmpty())
        assertTrue(repo.obtenerPorId(r.id)!!.sincronizado)
    }

    @Test fun reintentoTrasEscrituraSinConfirmacionNoDuplica() = runBlocking {
        val r = crear()
        val clave = uuid(r.id)
        remoto.despuesDeGuardar = { throw java.io.IOException("Confirmacion perdida") }
        assertEquals(0, motor.sincronizar().confirmadas)
        assertEquals(1, pendientes().size)
        assertEquals(setOf(clave), remoto.datos.keys)
        remoto.despuesDeGuardar = {}
        assertEquals(1, motor.sincronizar().confirmadas)
        assertEquals(0, motor.sincronizar().confirmadas)
        assertEquals(setOf(clave), remoto.datos.keys)
        assertTrue(pendientes().isEmpty())
    }

    @Test fun noConfirmaMientrasQuedeUnaEdicionPendiente() = runBlocking {
        val r = crear()
        val clave = uuid(r.id)
        assertTrue(repo.actualizar(r.copy(titulo = "Edicion local")))
        remoto.antesDeGuardar = { _, dto ->
            if (dto.titulo == "Edicion local") throw java.io.IOException("Fallo")
        }
        assertEquals(1, motor.sincronizar().confirmadas)
        assertEquals("ACTUALIZAR", pendientes().single().tipo)
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        remoto.antesDeGuardar = { _, _ -> }
        assertEquals(1, motor.sincronizar().confirmadas)
        assertEquals("Edicion local", remoto.datos[clave]?.titulo)
        assertTrue(repo.obtenerPorId(r.id)!!.sincronizado)
    }

    @Test fun consultaProtegeEdicionYEliminacionPendientes() = runBlocking {
        val editado = crear()
        val eliminado = crear()
        val clave = uuid(editado.id)
        val claveEliminada = uuid(eliminado.id)
        assertEquals(2, motor.sincronizar().confirmadas)
        assertTrue(repo.actualizar(editado.copy(titulo = "Edicion local")))
        assertTrue(repo.eliminar(eliminado.id))
        val nuevo = UUID.randomUUID().toString()
        remoto.datos[nuevo] = remoto.datos.getValue(clave).copy(id = 100, titulo = "Remoto nuevo")
        repeat(2) {
            assertTrue(motor.consultarRemoto() is ResultadoRemoto.Exito)
        }
        assertEquals("Edicion local", repo.obtenerPorId(editado.id)!!.titulo)
        assertNull(db.recordatorioDao().obtenerPorUuid(claveEliminada))
        assertEquals("Remoto nuevo", db.recordatorioDao().obtenerPorUuid(nuevo)?.titulo)
        assertEquals(2, pendientes().size)
    }

    @Test fun eliminaRemotoYConfirmaCola() = runBlocking {
        val r = crear()
        val clave = uuid(r.id)
        assertEquals(1, motor.sincronizar().confirmadas)
        assertTrue(repo.eliminar(r.id))
        assertEquals(1, motor.sincronizar().confirmadas)
        assertFalse(remoto.datos.containsKey(clave))
        assertNull(repo.obtenerPorId(r.id))
        assertTrue(pendientes().isEmpty())
    }

    @Test fun cancelacionConservaOperacionPendiente() = runBlocking {
        val r = crear()
        val inicio = CompletableDeferred<Unit>()
        remoto.antesDeGuardar = { _, _ ->
            inicio.complete(Unit)
            awaitCancellation()
        }
        val trabajo = launch { motor.sincronizar() }
        withTimeout(5_000) { inicio.await() }
        trabajo.cancelAndJoin()
        assertTrue(trabajo.isCancelled)
        assertEquals(0, pendientes().single().intentos)
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        remoto.antesDeGuardar = { _, _ -> }
        assertEquals(1, motor.sincronizar().confirmadas)
        assertTrue(pendientes().isEmpty())
    }
}
