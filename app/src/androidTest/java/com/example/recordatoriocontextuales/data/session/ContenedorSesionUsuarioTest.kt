package com.example.recordatoriocontextuales.data.session

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.recordatoriocontextuales.data.local.AdministradorBasesUsuario
import com.example.recordatoriocontextuales.data.local.NombreBaseDatosUsuario
import com.example.recordatoriocontextuales.data.preferences.PreferenciasRepository
import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ContenedorSesionUsuarioTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun aislamientoPersistenciaYViewModelsPorApertura() = runBlocking {
        withContext(Dispatchers.Main) {
            val admin = AdministradorBasesUsuario(context)
            val a = UUID.randomUUID().toString()
            val b = UUID.randomUUID().toString()
            var actual: ContenedorSesionUsuario? = null
            suspend fun abrir(uid: String): ContenedorSesionUsuario {
                return ContenedorSesionUsuario(admin, admin.abrir(uid), PreferenciasRepository(context))
                    .also { actual = it }
            }
            try {
                val primero = abrir(a)
                val vm = primero.recordatoriosViewModel()
                val config = primero.configuracionViewModel()
                assertSame(vm, primero.recordatoriosViewModel())
                assertSame(config, primero.configuracionViewModel())
                assertFalse(config.servicioDisponible)
                primero.recordatorios.crear("Cuenta A", "", Categoria.Personal, Prioridad.Media)
                assertEquals(1, primero.sincronizacion.pendientes.first())
                primero.cerrar()
                assertEquals(EstadoContenedor.Cerrado, primero.estado.value)
                assertFalse(vm.viewModelScope.isActive)
                assertFalse(config.viewModelScope.isActive)
                try { primero.recordatoriosViewModel(); fail("Sesión cerrada") }
                catch (_: IllegalStateException) {}
                try { primero.recordatorios.obtenerTodos(); fail("Sesión cerrada") }
                catch (_: IllegalStateException) {}
                val segundo = abrir(b)
                assertNotSame(vm, segundo.recordatoriosViewModel())
                assertTrue(segundo.recordatorios.obtenerTodos().isEmpty())
                assertEquals(0, segundo.sincronizacion.pendientes.first())
                primero.cerrar()
                segundo.recordatorios.crear("Cuenta B", "", Categoria.Personal, Prioridad.Media)
                segundo.cerrar()
                val tercero = abrir(a)
                assertNotSame(vm, tercero.recordatoriosViewModel())
                assertEquals("Cuenta A", tercero.recordatorios.obtenerTodos().single().titulo)
                assertEquals(1, tercero.sincronizacion.pendientes.first())
                tercero.cerrar()
            } finally {
                actual?.cerrar()
                admin.liberar()
                listOf(a,b).forEach { context.deleteDatabase(NombreBaseDatosUsuario.generar(it)) }
            }
        }
    }

    @Test fun cierreEsperaLimpiezaDeObservadorExterno() = runBlocking {
        withContext(Dispatchers.Main) {
            val admin = AdministradorBasesUsuario(context)
            val uid = UUID.randomUUID().toString()
            val apertura = admin.abrir(uid)
            val contenedor = ContenedorSesionUsuario(admin, apertura, PreferenciasRepository(context))
            val inicio = CompletableDeferred<Unit>()
            val liberar = CompletableDeferred<Unit>()
            val limpiando = CompletableDeferred<Unit>()
            val observador = launch {
                contenedor.recordatorios.observarTodos().collect {
                    try { inicio.complete(Unit); awaitCancellation() }
                    finally {
                        withContext(NonCancellable) {
                            limpiando.complete(Unit)
                            liberar.await()
                        }
                    }
                }
            }
            try {
                withTimeout(10000) { inicio.await() }
                val cierre = launch { contenedor.cerrar() }
                withTimeout(10000) { limpiando.await() }
                assertTrue(apertura.database.isOpen)
                assertFalse(cierre.isCompleted)
                liberar.complete(Unit)
                withTimeout(10000) { cierre.join(); observador.join() }
                assertFalse(apertura.database.isOpen)
                assertEquals(EstadoContenedor.Cerrado, contenedor.estado.value)
            } finally {
                liberar.complete(Unit)
                observador.cancelAndJoin()
                contenedor.cerrar()
                context.deleteDatabase(NombreBaseDatosUsuario.generar(uid))
            }
        }
    }
}
