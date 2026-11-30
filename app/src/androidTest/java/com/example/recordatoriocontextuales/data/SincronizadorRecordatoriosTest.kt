package com.example.recordatoriocontextuales.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.recordatoriocontextuales.data.local.*
import com.example.recordatoriocontextuales.data.remote.*
import com.example.recordatoriocontextuales.data.sync.SincronizadorRecordatorios
import com.example.recordatoriocontextuales.model.*
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SincronizadorRecordatoriosTest {
    private lateinit var db: RecordatoriosDatabase
    private lateinit var repo: RoomRecordatorioRepository
    private lateinit var servidor: RecordatoriosApiSimulada
    private lateinit var api: ApiConFallosSimulados
    private lateinit var sync: SincronizadorRecordatorios

    @Before fun preparar() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            RecordatoriosDatabase::class.java
        ).build()
        repo = RoomRecordatorioRepository(db)
        servidor = RecordatoriosApiSimulada()
        api = ApiConFallosSimulados(servidor)
        sync = SincronizadorRecordatorios(db, api)
    }

    @After fun cerrar() { db.close() }

    private suspend fun crear() = repo.crear("Prueba local", "", Categoria.Estudios, Prioridad.Alta)

    @Test fun confirmaCreacion() = runBlocking {
        val r = crear()
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        assertEquals(1, sync.sincronizar().confirmadas)
        assertTrue(db.operacionPendienteDao().obtenerTodas().isEmpty())
        assertTrue(repo.obtenerPorId(r.id)!!.sincronizado)
        assertEquals(r.id, servidor.obtenerPorId(r.id).body()?.id)
    }

    @Test fun procesaCrudEnOrden() = runBlocking {
        val r = crear()
        assertTrue(repo.actualizar(r.copy(titulo = "Titulo editado")))
        assertTrue(repo.eliminar(r.id))
        assertEquals(listOf("CREAR", "ACTUALIZAR", "ELIMINAR"),
            db.operacionPendienteDao().obtenerTodas().map { it.tipo })
        assertEquals(3, sync.sincronizar().confirmadas)
        assertTrue(db.operacionPendienteDao().obtenerTodas().isEmpty())
        assertNull(repo.obtenerPorId(r.id))
        assertEquals(404, servidor.obtenerPorId(r.id).code())
    }

    @Test fun recuperaErroresTransitorios() = runBlocking {
        val r = crear()
        for (escenario in listOf(EscenarioRemoto.ERROR_500, EscenarioRemoto.TIMEOUT, EscenarioRemoto.SIN_CONEXION)) {
            api.escenario = escenario
            val resultado = sync.sincronizar()
            assertTrue(resultado.reintentable)
            assertEquals(0, resultado.confirmadas)
            assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        }
        assertEquals(3, db.operacionPendienteDao().obtenerTodas().single().intentos)
        api.escenario = EscenarioRemoto.NORMAL
        assertEquals(1, sync.sincronizar().confirmadas)
        assertTrue(repo.obtenerPorId(r.id)!!.sincronizado)
    }

    @Test fun errorPermanenteNoReintenta() = runBlocking {
        val r = crear()
        api.escenario = EscenarioRemoto.ERROR_400
        assertFalse(sync.sincronizar().reintentable)
        api.escenario = EscenarioRemoto.NORMAL
        assertEquals(0, sync.sincronizar().confirmadas)
        val op = db.operacionPendienteDao().obtenerTodas().single()
        assertEquals(1, op.intentos)
        assertEquals("PERMANENTE: HTTP 400", op.ultimoError)
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
    }

    @Test fun noMarcaSincronizadoConCambiosPendientes() = runBlocking {
        val r = crear()
        repo.actualizar(r.copy(titulo = "Titulo editado"))
        val parcial = object : RecordatoriosApi by servidor {
            override suspend fun actualizar(id: Int, recordatorio: RecordatorioDto): retrofit2.Response<RecordatorioDto> =
                retrofit2.Response.error(500, "Fallo".toResponseBody())
        }
        assertEquals(1, SincronizadorRecordatorios(db, parcial).sincronizar().confirmadas)
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        assertEquals("Titulo editado", repo.obtenerPorId(r.id)!!.titulo)
        assertEquals("ACTUALIZAR", db.operacionPendienteDao().obtenerTodas().single().tipo)
        assertEquals(1, sync.sincronizar().confirmadas)
        assertTrue(repo.obtenerPorId(r.id)!!.sincronizado)
        assertEquals("Titulo editado", servidor.obtenerPorId(r.id).body()?.titulo)
    }

    @Test fun recupera404AnteriorYEliminacion() = runBlocking {
        val r = crear()
        assertEquals(1, sync.sincronizar().confirmadas)
        repo.actualizar(r.copy(titulo = "Editado"))
        repo.eliminar(r.id)
        val dao = db.operacionPendienteDao()
        dao.registrarFallo(dao.obtenerTodas().first().id, "PERMANENTE: HTTP 404")
        val servidorNuevo = RecordatoriosApiSimulada()
        val resultado = SincronizadorRecordatorios(db, servidorNuevo).sincronizar()
        assertEquals(2, resultado.confirmadas)
        assertNull(resultado.error)
        assertTrue(dao.obtenerTodas().isEmpty())
        assertEquals(404, servidorNuevo.obtenerPorId(r.id).code())
    }

    @Test fun errorPermanenteSoloBloqueaSuRecordatorio() = runBlocking {
        val primero = crear()
        val segundo = crear()
        repo.actualizar(primero.copy(titulo = "Editado"))
        val dao = db.operacionPendienteDao()
        dao.registrarFallo(dao.obtenerTodas().first().id, "PERMANENTE: HTTP 400")
        val resultado = sync.sincronizar()
        assertEquals(1, resultado.confirmadas)
        assertEquals("PERMANENTE: HTTP 400", resultado.error)
        assertEquals(listOf(primero.id, primero.id), dao.obtenerTodas().map { it.recordatorioId })
        assertTrue(repo.obtenerPorId(segundo.id)!!.sincronizado)
    }

    @Test fun servidorPersistenteConservaRegistro() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val archivo = java.io.File.createTempFile("servidor", ".json", contexto.cacheDir)
        archivo.delete()
        try {
            val r = crear()
            val primero = RecordatoriosApiSimulada(archivo)
            assertEquals(1, SincronizadorRecordatorios(db, primero).sincronizar().confirmadas)
            val segundo = RecordatoriosApiSimulada(archivo)
            assertEquals(r.id, segundo.obtenerPorId(r.id).body()?.id)
            repo.actualizar(r.copy(titulo = "Persistido"))
            assertEquals(1, SincronizadorRecordatorios(db, segundo).sincronizar().confirmadas)
            assertEquals("Persistido", RecordatoriosApiSimulada(archivo).obtenerPorId(r.id).body()?.titulo)
        } finally {
            android.util.AtomicFile(archivo).delete()
        }
    }
    @Test fun incorporaRespuestaRemota() = runBlocking {
        val r = crear()
        val remoto = object : RecordatoriosApi by servidor {
            override suspend fun crear(recordatorio: RecordatorioDto): retrofit2.Response<RecordatorioDto> =
                retrofit2.Response.success(recordatorio.copy(titulo = "Normalizado por servidor"))
        }
        assertEquals(1, SincronizadorRecordatorios(db, remoto).sincronizar().confirmadas)
        assertEquals("Normalizado por servidor", repo.obtenerPorId(r.id)!!.titulo)
        assertTrue(repo.obtenerPorId(r.id)!!.sincronizado)
    }

    @Test fun respuestaInvalidaConservaDatosLocales() = runBlocking {
        val r = crear()
        val remoto = object : RecordatoriosApi by servidor {
            override suspend fun crear(recordatorio: RecordatorioDto): retrofit2.Response<RecordatorioDto> =
                retrofit2.Response.success(recordatorio.copy(id = r.id + 1))
        }
        val resultado = SincronizadorRecordatorios(db, remoto).sincronizar()
        assertEquals(0, resultado.confirmadas)
        assertEquals("PERMANENTE: Respuesta remota invalida", resultado.error)
        assertEquals("Prueba local", repo.obtenerPorId(r.id)!!.titulo)
        assertFalse(repo.obtenerPorId(r.id)!!.sincronizado)
        assertEquals(1, db.operacionPendienteDao().obtenerTodas().size)
    }
    @Test fun consultaProtegePendientesEIncorporaNuevos() = runBlocking {
        val editado = crear()
        val eliminado = crear()
        repo.actualizar(editado.copy(titulo = "Edicion local"))
        repo.eliminar(eliminado.id)
        val dto = editado.toDto()
        val remoto = object : RecordatoriosApi by servidor {
            override suspend fun obtenerTodos() = retrofit2.Response.success(listOf(
                dto, dto.copy(id = eliminado.id), dto.copy(id = 100, titulo = "Remoto")
            ))
        }
        val motor = SincronizadorRecordatorios(db, remoto)
        repeat(2) { assertEquals(1, (motor.consultarRemoto() as ResultadoRemoto.Exito).datos) }
        assertEquals("Edicion local", repo.obtenerPorId(editado.id)!!.titulo)
        assertNull(repo.obtenerPorId(eliminado.id))
        assertEquals("Remoto", repo.obtenerPorId(100)!!.titulo)
        assertTrue(repo.obtenerPorId(100)!!.sincronizado)
    }
}
