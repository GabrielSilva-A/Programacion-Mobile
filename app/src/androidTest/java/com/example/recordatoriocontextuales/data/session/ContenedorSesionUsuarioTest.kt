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
    @Test fun cierresConcurrentesYCancelacionDelSolicitante() = runBlocking {
        withContext(Dispatchers.Main) {
            val admin = AdministradorBasesUsuario(context)
            val uid = UUID.randomUUID().toString()
            val apertura = admin.abrir(uid)
            val contenedor = ContenedorSesionUsuario(admin, apertura, PreferenciasRepository(context))
            val inicio = CompletableDeferred<Unit>()
            val limpiando = CompletableDeferred<Unit>()
            val liberar = CompletableDeferred<Unit>()
            val flujoAnterior = contenedor.recordatorios.observarTodos()
            val observador = launch {
                flujoAnterior.collect {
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
                val primero = launch { contenedor.cerrar() }
                withTimeout(10000) { limpiando.await() }
                assertEquals(EstadoContenedor.Cerrando, contenedor.estado.value)
                val segundo = launch(start = CoroutineStart.UNDISPATCHED) { contenedor.cerrar() }
                primero.cancel()
                assertFalse(primero.isCompleted)
                assertFalse(segundo.isCompleted)
                assertTrue(apertura.database.isOpen)
                try { contenedor.recordatoriosViewModel(); fail("Sesión cerrando") }
                catch (_: IllegalStateException) {}
                try { contenedor.configuracionViewModel(); fail("Sesión cerrando") }
                catch (_: IllegalStateException) {}
                try { contenedor.recordatorios.obtenerTodos(); fail("Sesión cerrando") }
                catch (_: IllegalStateException) {}
                liberar.complete(Unit)
                withTimeout(10000) { primero.join(); segundo.join(); observador.join() }
                assertTrue(primero.isCancelled)
                assertFalse(segundo.isCancelled)
                assertEquals(EstadoContenedor.Cerrado, contenedor.estado.value)
                assertFalse(apertura.database.isOpen)
                try { flujoAnterior.first(); fail("Flujo revocado") }
                catch (_: IllegalStateException) {}
                try { contenedor.sincronizacion.pendientes.first(); fail("Sesión revocada") }
                catch (_: IllegalStateException) {}
            } finally {
                liberar.complete(Unit)
                observador.cancelAndJoin()
                contenedor.cerrar()
                admin.liberar()
                context.deleteDatabase(NombreBaseDatosUsuario.generar(uid))
            }
        }
    }

    @Test fun aperturaObsoletaNoCierraNuevaSesionYPermaneceRevocada() = runBlocking {
        withContext(Dispatchers.Main) {
            val admin = AdministradorBasesUsuario(context)
            val uid = UUID.randomUUID().toString()
            val anterior = admin.abrir(uid)
            val viejo = ContenedorSesionUsuario(admin, anterior, PreferenciasRepository(context))
            var nuevo: ContenedorSesionUsuario? = null
            try {
                // Simula una pérdida de propiedad sin operaciones activas.
                assertTrue(admin.cerrar(anterior))
                val aperturaNueva = admin.abrir(uid)
                val actual = ContenedorSesionUsuario(admin, aperturaNueva, PreferenciasRepository(context))
                nuevo = actual
                val vm = actual.recordatoriosViewModel()
                repeat(2) {
                    try { viejo.cerrar(); fail("Apertura obsoleta") }
                    catch (_: IllegalStateException) {}
                    assertEquals(EstadoContenedor.Error, viejo.estado.value)
                    assertTrue(aperturaNueva.database.isOpen)
                    try { viejo.recordatorios.obtenerTodos(); fail("Sesión revocada") }
                    catch (_: IllegalStateException) {}
                    try { viejo.recordatoriosViewModel(); fail("Sesión revocada") }
                    catch (_: IllegalStateException) {}
                    assertTrue(vm.viewModelScope.isActive)
                }
                actual.recordatorios.crear("Nueva sesión", "", Categoria.Personal, Prioridad.Media)
                assertEquals("Nueva sesión", actual.recordatorios.obtenerTodos().single().titulo)
            } finally {
                nuevo?.cerrar()
                admin.liberar()
                context.deleteDatabase(NombreBaseDatosUsuario.generar(uid))
            }
        }
    }


    @Test fun falloDeCierrePermiteReintentarSinReactivarSesion() = runBlocking {
        withContext(Dispatchers.Main) {
            val uid = UUID.randomUUID().toString()
            var intentos = 0
            val admin = AdministradorBasesUsuario(
                construir = { com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase.construirParaUsuario(context, it) },
                cerrarBase = { db ->
                    if (++intentos == 1) throw IllegalStateException("Fallo de cierre simulado")
                    db.close()
                }
            )
            val apertura = admin.abrir(uid)
            val contenedor = ContenedorSesionUsuario(admin, apertura, PreferenciasRepository(context))
            try {
                val vm = contenedor.recordatoriosViewModel()
                val config = contenedor.configuracionViewModel()
                contenedor.recordatorios.crear("Persistente", "", Categoria.Personal, Prioridad.Media)
                try { contenedor.cerrar(); fail("Debe fallar el primer cierre") }
                catch (_: IllegalStateException) {}
                assertEquals(EstadoContenedor.Error, contenedor.estado.value)
                assertTrue(apertura.database.isOpen)
                assertFalse(vm.viewModelScope.isActive)
                assertFalse(config.viewModelScope.isActive)
                try { admin.abrir("otra-$uid"); fail("No debe abrir otra sesión") }
                catch (_: IllegalStateException) {}
                try { contenedor.recordatorios.obtenerTodos(); fail("Acceso revocado") }
                catch (_: IllegalStateException) {}
                contenedor.cerrar()
                assertEquals(EstadoContenedor.Cerrado, contenedor.estado.value)
                assertEquals(2, intentos)
                val nueva = admin.abrir(uid)
                val reabierto = ContenedorSesionUsuario(admin, nueva, PreferenciasRepository(context))
                try {
                    assertEquals("Persistente", reabierto.recordatorios.obtenerTodos().single().titulo)
                    assertEquals(1, reabierto.sincronizacion.pendientes.first())
                } finally { reabierto.cerrar() }
            } finally {
                contenedor.cerrar()
                admin.liberar()
                context.deleteDatabase(NombreBaseDatosUsuario.generar(uid))
            }
        }
    }

    @Test fun cancelarUnViewModelNoCancelaElOtro() = runBlocking {
        withContext(Dispatchers.Main) {
            val uid = UUID.randomUUID().toString()
            val admin = AdministradorBasesUsuario(context)
            val contenedor = ContenedorSesionUsuario(admin, admin.abrir(uid), PreferenciasRepository(context))
            try {
                val vm = contenedor.recordatoriosViewModel()
                val config = contenedor.configuracionViewModel()
                vm.viewModelScope.coroutineContext.job.cancelAndJoin()
                assertFalse(vm.viewModelScope.isActive)
                assertTrue(config.viewModelScope.isActive)
                contenedor.recordatorios.crear("Independiente", "", Categoria.Personal, Prioridad.Media)
                withTimeout(10000) { config.pendientes.first { it == 1 } }
                contenedor.cerrar()
                assertFalse(config.viewModelScope.isActive)
            } finally {
                contenedor.cerrar()
                admin.liberar()
                context.deleteDatabase(NombreBaseDatosUsuario.generar(uid))
            }
        }
    }
}
