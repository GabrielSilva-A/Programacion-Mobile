package com.example.recordatoriocontextuales.ui.viewmodel

import androidx.lifecycle.ViewModelStore
import com.example.recordatoriocontextuales.data.auth.FakeAuthRepository
import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import com.example.recordatoriocontextuales.ui.state.EstadoSesion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    @Before fun preparar() { Dispatchers.setMain(dispatcher) }
    @After fun limpiar() { store.clear(); Dispatchers.resetMain() }

    private fun crear(repo: FakeAuthRepository) = AuthViewModel(repo).also { store.put("auth", it) }
    private fun datos(vm: AuthViewModel) {
        vm.cambiarEmail(" prueba@example.com ")
        vm.cambiarPassword("123456")
        vm.cambiarConfirmarPassword("123456")
    }

    @Test fun correoInvalidoNoInvocaRepositorio() = runTest(dispatcher) {
        val repo = FakeAuthRepository()
        val vm = crear(repo)
        runCurrent()
        vm.cambiarEmail("incorrecto")
        vm.registrar()
        assertNotNull(vm.formulario.value.error)
        assertEquals(0, repo.llamadas)
    }

    @Test fun contrasenasDistintasNoRegistran() = runTest(dispatcher) {
        val repo = FakeAuthRepository()
        val vm = crear(repo)
        runCurrent()
        datos(vm)
        vm.cambiarConfirmarPassword("654321")
        vm.registrar()
        assertNotNull(vm.formulario.value.error)
        assertEquals(0, repo.llamadas)
    }

    @Test fun registroExitosoLimpiaCredenciales() = runTest(dispatcher) {
        val repo = FakeAuthRepository()
        val vm = crear(repo)
        runCurrent()
        datos(vm)
        vm.registrar()
        runCurrent()
        assertEquals(EstadoSesion.Autenticado(UsuarioAutenticado("uid-prueba", "prueba@example.com")), vm.sesion.value)
        assertEquals("", vm.formulario.value.password)
        assertFalse(vm.formulario.value.procesando)
    }

    @Test fun loginYCierreDeSesion() = runTest(dispatcher) {
        val vm = crear(FakeAuthRepository())
        runCurrent()
        datos(vm)
        vm.iniciarSesion()
        runCurrent()
        assertTrue(vm.sesion.value is EstadoSesion.Autenticado)
        vm.cerrarSesion()
        runCurrent()
        assertEquals(EstadoSesion.NoAutenticado, vm.sesion.value)
    }

    @Test fun recuperaSesionExistente() = runTest(dispatcher) {
        val usuario = UsuarioAutenticado("existente", "a@example.com")
        val vm = crear(FakeAuthRepository(usuario))
        assertEquals(EstadoSesion.Inicializando, vm.sesion.value)
        runCurrent()
        assertEquals(EstadoSesion.Autenticado(usuario), vm.sesion.value)
    }

    @Test fun errorDeConexionNoAutentica() = runTest(dispatcher) {
        val repo = FakeAuthRepository().apply { fallo = java.io.IOException("sin red") }
        val vm = crear(repo)
        runCurrent()
        datos(vm)
        vm.iniciarSesion()
        runCurrent()
        assertEquals(EstadoSesion.NoAutenticado, vm.sesion.value)
        assertNotNull(vm.formulario.value.error)
        assertFalse(vm.formulario.value.procesando)
    }

    @Test fun evitaSolicitudesSimultaneas() = runTest(dispatcher) {
        val espera = CompletableDeferred<Unit>()
        val repo = FakeAuthRepository().apply { antesDeResponder = { espera.await() } }
        val vm = crear(repo)
        runCurrent()
        datos(vm)
        vm.registrar()
        vm.registrar()
        runCurrent()
        assertTrue(vm.formulario.value.procesando)
        assertEquals(1, repo.llamadas)
        espera.complete(Unit)
        runCurrent()
        assertFalse(vm.formulario.value.procesando)
    }

    @Test fun recuperacionContrasena() = runTest(dispatcher) {
        val repo = FakeAuthRepository()
        val vm = crear(repo)
        runCurrent()
        vm.cambiarEmail("a@example.com")
        vm.recuperarContrasena()
        runCurrent()
        assertNotNull(vm.formulario.value.mensaje)
        assertEquals(1, repo.llamadas)
        assertEquals(EstadoSesion.NoAutenticado, vm.sesion.value)
    }
    @Test fun reintentaObservacionSinDuplicarla() = runTest(dispatcher) {
        val delegado = FakeAuthRepository()
        var intentos = 0
        var activos = 0
        val repo = object : com.example.recordatoriocontextuales.data.auth.AuthRepository by delegado {
            override fun observarUsuario() = kotlinx.coroutines.flow.flow<UsuarioAutenticado?> {
                intentos++
                if (intentos == 1) error("fallo simulado")
                activos++
                try {
                    emit(null)
                    kotlinx.coroutines.awaitCancellation()
                } finally { activos-- }
            }
        }
        val vm = AuthViewModel(repo).also { store.put("auth", it) }
        runCurrent()
        assertEquals(EstadoSesion.Error, vm.sesion.value)
        vm.reintentarObservacion()
        vm.reintentarObservacion()
        runCurrent()
        assertEquals(EstadoSesion.NoAutenticado, vm.sesion.value)
        assertEquals(2, intentos)
        assertEquals(1, activos)
    }
    @Test fun cierreSinSesionNoInvocaRepositorio() = runTest(dispatcher) {
        val repo = FakeAuthRepository()
        val vm = crear(repo)
        runCurrent()
        vm.cerrarSesion()
        runCurrent()
        assertEquals(0, repo.cierres)
    }

    @Test fun cierreEsperaConfirmacionYEvitaDuplicados() = runTest(dispatcher) {
        val repo = FakeAuthRepository(UsuarioAutenticado("a", "a@example.com")).apply { confirmarCierre = false }
        val vm = crear(repo)
        runCurrent()
        datos(vm)
        vm.cerrarSesion()
        runCurrent()
        vm.cerrarSesion()
        assertTrue(vm.formulario.value.procesando)
        assertEquals(1, repo.cierres)
        repo.emitirUsuario(null)
        runCurrent()
        assertEquals(EstadoSesion.NoAutenticado, vm.sesion.value)
        assertEquals(com.example.recordatoriocontextuales.ui.state.AuthUiState(), vm.formulario.value)
    }

    @Test fun errorCierreConservaSesionYPermiteReintentar() = runTest(dispatcher) {
        val repo = FakeAuthRepository(UsuarioAutenticado("a", "a@example.com")).apply { falloCierre = IllegalStateException() }
        val vm = crear(repo)
        runCurrent()
        vm.cerrarSesion()
        runCurrent()
        assertTrue(vm.sesion.value is EstadoSesion.Autenticado)
        assertNotNull(vm.formulario.value.error)
        assertFalse(vm.formulario.value.procesando)
        repo.falloCierre = null
        vm.cerrarSesion()
        runCurrent()
        assertEquals(EstadoSesion.NoAutenticado, vm.sesion.value)
    }

    @Test fun cierreSinConfirmacionReconsultaYNoInventaExito() = runTest(dispatcher) {
        val repo = FakeAuthRepository(UsuarioAutenticado("a", "a@example.com")).apply { confirmarCierre = false }
        val vm = crear(repo)
        runCurrent()
        vm.cerrarSesion()
        runCurrent()
        advanceTimeBy(5001)
        runCurrent()
        assertTrue(vm.sesion.value is EstadoSesion.Autenticado)
        assertFalse(vm.formulario.value.procesando)
        assertNotNull(vm.formulario.value.error)
    }

    @Test fun perdidaDeSesionLimpiaFormulario() = runTest(dispatcher) {
        val repo = FakeAuthRepository(UsuarioAutenticado("a", "a@example.com"))
        val vm = crear(repo)
        runCurrent()
        datos(vm)
        repo.emitirUsuario(null)
        runCurrent()
        assertEquals(com.example.recordatoriocontextuales.ui.state.AuthUiState(), vm.formulario.value)
    }
}
