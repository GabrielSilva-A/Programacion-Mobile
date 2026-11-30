package com.example.recordatoriocontextuales

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase
import com.example.recordatoriocontextuales.data.local.RoomRecordatorioRepository
import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import com.example.recordatoriocontextuales.navigation.AppNavigation
import com.example.recordatoriocontextuales.ui.theme.RecordatorioContextualesTheme
import com.example.recordatoriocontextuales.ui.viewmodel.RecordatoriosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.Rule
import org.junit.Test

class AppNavigationTest {
    private val compose = createComposeRule()
    private lateinit var database: RecordatoriosDatabase
    private lateinit var repositorio: RoomRecordatorioRepository

    // Una base Room independiente por prueba; nunca se abre recordatorios.db.
    private val almacenamiento = object : ExternalResource() {
        override fun before() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            database = Room.inMemoryDatabaseBuilder(context, RecordatoriosDatabase::class.java).build()
            repositorio = RoomRecordatorioRepository(database)
        }

        override fun after() {
            database.close()
        }
    }

    @get:Rule
    val reglas: RuleChain = RuleChain.outerRule(almacenamiento).around(compose)

    @Before
    fun prepararNavegacion() {
        runBlocking {
            repositorio.crear(
                "Entregar informe",
                "Finalizar y enviar el informe semanal",
                Categoria.Trabajo,
                Prioridad.Alta
            )
        }
        val factory = viewModelFactory {
            initializer { RecordatoriosViewModel(repositorio) }
        }
        compose.setContent {
            RecordatorioContextualesTheme {
                val modelo: RecordatoriosViewModel = viewModel(factory = factory)
                AppNavigation(viewModel = modelo)
            }
        }
    }

    private fun esperarTexto(texto: String) {
        compose.waitUntil(10000) {
            compose.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun abreDetalleYRegresa() {
        esperarTexto("Entregar informe")
        compose.onNodeWithText("Entregar informe").performClick()
        esperarTexto("Detalle del recordatorio")
        esperarTexto("Finalizar y enviar el informe semanal")
        compose.onNodeWithText("Volver al listado").performClick()
        esperarTexto("Mis recordatorios")
    }

    @Test fun creaRecordatorioYActualizaLista() {
        esperarTexto("Entregar informe")
        compose.onNodeWithText("Nuevo +").performClick()
        compose.onNodeWithText("Título *").performTextInput("Prueba navegación")
        compose.onNodeWithText("Personal").performScrollTo().performClick()
        compose.onNodeWithText("Media").performScrollTo().performClick()
        compose.onNodeWithText("Guardar recordatorio").performScrollTo().performClick()
        esperarTexto("Mis recordatorios")
        esperarTexto("Entregar informe")
        esperarTexto("Prueba navegación")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Prueba navegación"))
        compose.onNodeWithText("Prueba navegación").assertIsDisplayed().performClick()
        esperarTexto("Detalle del recordatorio")
        esperarTexto("Prueba navegación")
    }

    @Test fun cancelarDescartaFormulario() {
        esperarTexto("Entregar informe")
        compose.onNodeWithText("Nuevo +").performClick()
        compose.onNodeWithText("Título *").performTextInput("Borrador")
        compose.onNodeWithText("Cancelar").performScrollTo().performClick()
        esperarTexto("Mis recordatorios")
        compose.onNodeWithText("Nuevo +").performClick()
        compose.onNodeWithText("Borrador").assertDoesNotExist()
        compose.onNodeWithText("Guardar recordatorio").performScrollTo().assertIsNotEnabled()
    }
}
