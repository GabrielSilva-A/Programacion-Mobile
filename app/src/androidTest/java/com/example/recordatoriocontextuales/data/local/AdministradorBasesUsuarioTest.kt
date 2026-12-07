package com.example.recordatoriocontextuales.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class AdministradorBasesUsuarioTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val a = "test-" + UUID.randomUUID()
    private val b = "test-" + UUID.randomUUID()
    private val admin = AdministradorBasesUsuario(context)

    @After fun limpiar() {
        runBlocking { admin.liberar() }
        listOf(a, b).forEach { context.deleteDatabase(NombreBaseDatosUsuario.generar(it)) }
    }

    @Test fun aperturaYReutilizacion() = runBlocking {
        val primera = admin.abrir(a)
        assertTrue(primera.database.isOpen)
        assertSame(primera, admin.abrir(a))
        assertEquals(EstadoBaseUsuario.Disponible(a), admin.estado.value)
    }

    @Test fun aperturasConcurrentes() = runBlocking {
        val aperturas = List(8) { async { admin.abrir(a) } }.awaitAll()
        aperturas.forEach { assertSame(aperturas.first(), it) }
    }

    @Test fun rechazaOtraCuentaActiva() = runBlocking {
        val primera = admin.abrir(a)
        try {
            admin.abrir(b)
            fail("No debe abrir otra cuenta")
        } catch (_: IllegalStateException) { }
        assertSame(primera, admin.abrir(a))
        assertFalse(context.getDatabasePath(NombreBaseDatosUsuario.generar(b)).exists())
    }

    @Test fun cierreAntiguoNoAfectaNuevaApertura() = runBlocking {
        val anterior = admin.abrir(a)
        assertTrue(admin.cerrar(anterior))
        assertFalse(anterior.database.isOpen)
        val nueva = admin.abrir(a)
        assertNotSame(anterior, nueva)
        assertFalse(admin.cerrar(anterior))
        assertTrue(nueva.database.isOpen)
    }

    @Test fun aislamientoCrudColasYPersistencia() = runBlocking {
        val primera = admin.abrir(a)
        val repoA = RoomRecordatorioRepository(primera.database)
        val registroA = repoA.crear("Estudiar Kotlin", "", Categoria.Estudios, Prioridad.Media)
        repoA.crear("Entregar actividad", "", Categoria.Estudios, Prioridad.Alta)
        assertTrue(repoA.actualizar(registroA.copy(titulo = "Estudiar Room")))
        assertEquals(3, primera.database.operacionPendienteDao().obtenerTodas().size)
        admin.cerrar(primera)
        val segunda = admin.abrir(b)
        val repoB = RoomRecordatorioRepository(segunda.database)
        assertTrue(repoB.obtenerTodos().isEmpty())
        assertTrue(segunda.database.operacionPendienteDao().obtenerTodas().isEmpty())
        val registroB = repoB.crear("Comprar alimentos", "", Categoria.Personal, Prioridad.Baja)
        assertEquals(registroA.id, registroB.id)
        assertTrue(repoB.eliminar(registroB.id))
        assertTrue(repoB.obtenerTodos().isEmpty())
        assertEquals(listOf("CREAR", "ELIMINAR"), segunda.database.operacionPendienteDao().obtenerTodas().map { it.tipo })
        admin.cerrar(segunda)
        val recuperada = admin.abrir(a)
        val repoRecuperado = RoomRecordatorioRepository(recuperada.database)
        assertEquals("Estudiar Room", repoRecuperado.obtenerPorId(registroA.id)?.titulo)
        assertEquals(2, repoRecuperado.obtenerTodos().size)
        assertEquals(listOf("CREAR", "CREAR", "ACTUALIZAR"), recuperada.database.operacionPendienteDao().obtenerTodas().map { it.tipo })
        admin.cerrar(recuperada)
        val recuperadaB = admin.abrir(b)
        assertTrue(RoomRecordatorioRepository(recuperadaB.database).obtenerTodos().isEmpty())
        assertEquals(2, recuperadaB.database.operacionPendienteDao().obtenerTodas().size)
    }

    @Test fun falloSinAlternativa() = runBlocking {
        val fallido = AdministradorBasesUsuario { throw IllegalStateException("fallo simulado") }
        try {
            fallido.abrir(a)
            fail("Debe propagar el error")
        } catch (_: IllegalStateException) { }
        assertEquals(EstadoBaseUsuario.Error, fallido.estado.value)
        fallido.liberar()
        assertEquals(EstadoBaseUsuario.SinBase, fallido.estado.value)
    }

    @Test fun noModificaArchivoHistorico() = runBlocking {
        val historica = context.getDatabasePath("recordatorios.db")
        val existia = historica.exists()
        val fecha = historica.lastModified()
        val apertura = admin.abrir(a)
        admin.cerrar(apertura)
        assertEquals(existia, historica.exists())
        assertEquals(fecha, historica.lastModified())
    }
}
