package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.data.remote.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RecordatoriosApiSimuladaTest {
    private val dto = RecordatorioDto(1, "Estudiar", "Room", "Estudios", "Alta", "Pendiente")

    @Test
    fun cicloCrud() = runBlocking {
        val api = RecordatoriosApiSimulada()
        assertEquals(201, api.crear(dto).code())
        assertEquals(listOf(dto), api.obtenerTodos().body())
        assertEquals(dto, api.obtenerPorId(1).body())
        val editado = dto.copy(titulo = "Retrofit")
        assertEquals(200, api.actualizar(1, editado).code())
        assertEquals(editado, api.obtenerPorId(1).body())
        assertEquals(204, api.eliminar(1).code())
        assertEquals(404, api.obtenerPorId(1).code())
        assertTrue(api.obtenerTodos().body()!!.isEmpty())
    }

    @Test
    fun rechazaDatosInvalidos() = runBlocking {
        val api = RecordatoriosApiSimulada()
        assertEquals(400, api.crear(dto.copy(titulo = "")).code())
        assertTrue(api.obtenerTodos().body()!!.isEmpty())
    }

    @Test
    fun reintentosNoDuplicanRegistros() = runBlocking {
        val api = RecordatoriosApiSimulada()
        assertEquals(201, api.crear(dto).code())
        assertEquals(200, api.crear(dto).code())
        assertEquals(409, api.crear(dto.copy(titulo = "Otro")).code())
        assertEquals(1, api.obtenerTodos().body()!!.size)
        assertEquals(204, api.eliminar(1).code())
        assertEquals(204, api.eliminar(1).code())
    }
}
