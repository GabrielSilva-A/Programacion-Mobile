package com.example.recordatoriocontextuales

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatoriocontextuales.data.auth.QaAuthRepository
import com.example.recordatoriocontextuales.data.local.NombreBaseDatosUsuario
import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import com.example.recordatoriocontextuales.ui.viewmodel.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class SesionUsuarioViewModelTest {
    @Test fun cambioCuentaYPersistencia() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val a = UUID.randomUUID().toString() + "@example.com"
        val b = UUID.randomUUID().toString() + "@example.com"
        val repo = QaAuthRepository()
        val owner = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
        val vm = withContext(Dispatchers.Main) {
            val auth = ViewModelProvider(owner, viewModelFactory { initializer { AuthViewModel(repo) } })[AuthViewModel::class.java]
            ViewModelProvider(owner, viewModelFactory { initializer { SesionUsuarioViewModel(context, auth) } })[SesionUsuarioViewModel::class.java]
        }
        suspend fun disponible(uid: String) = withTimeout(10000) {
            vm.recursos.filterIsInstance<EstadoRecursosSesion.Disponible>().first { it.contenedor.uid == uid }.contenedor
        }
        try {
            val ua = repo.iniciarSesion(a, "123456")
            val ca = disponible(ua.uid)
            ca.recordatorios.crear("Registro privado A", "", Categoria.Personal, Prioridad.Media)
            val ub = repo.iniciarSesion(b, "123456")
            val cb = disponible(ub.uid)
            assertTrue(cb.recordatorios.obtenerTodos().isEmpty())
            try { ca.recordatorios.obtenerTodos(); fail("Acceso anterior permitido") }
            catch (_: IllegalStateException) {}
            repo.iniciarSesion(a, "123456")
            val nueva = disponible(ua.uid)
            assertNotSame(ca, nueva)
            assertEquals("Registro privado A", nueva.recordatorios.obtenerTodos().single().titulo)
            withContext(Dispatchers.Main) { vm.cerrarSesion() }
            withTimeout(10000) { vm.recursos.first { it == EstadoRecursosSesion.SinSesion } }
        } finally {
            withContext(Dispatchers.Main) { owner.viewModelStore.clear() }
        }
    }
}
