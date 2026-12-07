package com.example.recordatoriocontextuales.data.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.recordatoriocontextuales.data.local.*
import com.example.recordatoriocontextuales.data.remote.ResultadoRemoto
import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RepositorioSincronizacionUsuarioTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val a = "sync-" + UUID.randomUUID()
    private val b = "sync-" + UUID.randomUUID()
    private val admin = AdministradorBasesUsuario(context)

    @After fun limpiar() {
        runBlocking { admin.liberar() }
        listOf(a, b).forEach { context.deleteDatabase(NombreBaseDatosUsuario.generar(it)) }
    }

    @Test fun contadoresAisladosYPersistentes() = runBlocking {
        val aperturaA = admin.abrir(a)
        val crudA = RoomRecordatorioRepository(aperturaA.database)
        val syncA = RepositorioSincronizacion.paraUsuario(aperturaA)
        assertEquals(0, syncA.pendientes.first())
        val registroA = crudA.crear("Estudiar Kotlin", "", Categoria.Estudios, Prioridad.Media)
        crudA.crear("Estudiar Room", "", Categoria.Estudios, Prioridad.Media)
        assertEquals(2, withTimeout(5000L) { syncA.pendientes.first { it == 2 } })
        val colaA = aperturaA.database.operacionPendienteDao().obtenerTodas()
        admin.cerrar(aperturaA)
        val aperturaB = admin.abrir(b)
        val syncB = RepositorioSincronizacion.paraUsuario(aperturaB)
        assertEquals(0, syncB.pendientes.first())
        val registroB = RoomRecordatorioRepository(aperturaB.database)
            .crear("Comprar alimentos", "", Categoria.Personal, Prioridad.Baja)
        assertEquals(registroA.id, registroB.id)
        assertEquals(1, syncB.pendientes.first())
        assertEquals(0, syncB.sincronizar().confirmadas)
        admin.cerrar(aperturaB)
        val recuperada = admin.abrir(a)
        assertEquals(2, RepositorioSincronizacion.paraUsuario(recuperada).pendientes.first())
        assertEquals(colaA, recuperada.database.operacionPendienteDao().obtenerTodas())
    }

    @Test fun bloqueoConservaColaCompletaYRegistros() = runBlocking {
        val apertura = admin.abrir(a)
        val crud = RoomRecordatorioRepository(apertura.database)
        val registro = crud.crear("Estudiar Kotlin", "", Categoria.Estudios, Prioridad.Media)
        assertTrue(crud.actualizar(registro.copy(titulo = "Estudiar Room")))
        val otro = crud.crear("Comprar alimentos", "", Categoria.Personal, Prioridad.Baja)
        assertTrue(crud.eliminar(otro.id))
        val dao = apertura.database.operacionPendienteDao()
        dao.registrarFallo(dao.obtenerTodas().first().id, "Error previo")
        val antes = dao.obtenerTodas()
        val registros = crud.obtenerTodos()
        val sync = RepositorioSincronizacion.paraUsuario(apertura)
        assertEquals(EstadoServicioRemoto.NoDisponible, sync.estadoServicio)
        assertFalse(sync.servicioDisponible)
        repeat(3) {
            val resultado = sync.sincronizar()
            assertEquals(0, resultado.confirmadas)
            assertNotNull(resultado.error)
            assertFalse(resultado.reintentable)
            assertEquals(ResultadoRemoto.NoDisponible, sync.consultarRemoto())
        }
        assertEquals(antes, dao.obtenerTodas())
        assertEquals(registros, crud.obtenerTodos())
        assertFalse(crud.obtenerPorId(registro.id)!!.sincronizado)
        assertEquals(4, sync.pendientes.first())
    }

    @Test fun consultaVaciaNoImportaDatos() = runBlocking {
        val apertura = admin.abrir(a)
        val sync = RepositorioSincronizacion.paraUsuario(apertura)
        assertEquals(ResultadoRemoto.NoDisponible, sync.consultarRemoto())
        assertTrue(RoomRecordatorioRepository(apertura.database).obtenerTodos().isEmpty())
        assertEquals(0, sync.pendientes.first())
    }

    @Test fun noConstruyeServicioHistorico() = runBlocking {
        val archivo = context.filesDir.resolve("servidor_simulado.json")
        val existia = archivo.exists()
        val contenido = if (existia) archivo.readBytes().toList() else null
        val apertura = admin.abrir(a)
        val sync = RepositorioSincronizacion.paraUsuario(apertura)
        sync.sincronizar()
        sync.consultarRemoto()
        assertEquals(existia, archivo.exists())
        assertEquals(contenido, if (archivo.exists()) archivo.readBytes().toList() else null)
    }

    @Test fun rechazaAperturaCerrada() = runBlocking {
        val apertura = admin.abrir(a)
        admin.cerrar(apertura)
        try {
            RepositorioSincronizacion.paraUsuario(apertura)
            fail("No debe aceptar una apertura cerrada")
        } catch (_: IllegalStateException) { }
    }
}
