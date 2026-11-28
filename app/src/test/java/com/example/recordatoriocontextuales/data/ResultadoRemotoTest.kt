package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.data.remote.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test

class ResultadoRemotoTest {
    private val api = ApiConFallosSimulados(RecordatoriosApiSimulada())
    private val dto = RecordatorioDto(1, "Estudiar", "Room", "Estudios", "Alta", "Pendiente")

    @Test fun exito() = runBlocking {
        assertEquals(ResultadoRemoto.Exito(dto, 201), ejecutarRemoto { api.crear(dto) })
        assertEquals(ResultadoRemoto.Exito(dto, 200), ejecutarRemoto { api.obtenerPorId(1) })
    }
    @Test fun error400() = runBlocking {
        api.escenario = EscenarioRemoto.ERROR_400
        assertEquals(ResultadoRemoto.ErrorHttp(400), ejecutarRemoto { api.crear(dto) })
        assertFalse(ResultadoRemoto.ErrorHttp(400).reintentable)
    }
    @Test fun error500() = runBlocking {
        api.escenario = EscenarioRemoto.ERROR_500
        assertEquals(ResultadoRemoto.ErrorHttp(500), ejecutarRemoto { api.crear(dto) })
        assertTrue(ResultadoRemoto.ErrorHttp(500).reintentable)
    }
    @Test fun timeout() = runBlocking {
        api.escenario = EscenarioRemoto.TIMEOUT
        assertEquals(ResultadoRemoto.Timeout, ejecutarRemoto { api.crear(dto) })
    }
    @Test fun sinConexionYRecuperacion() = runBlocking {
        api.crear(dto)
        api.escenario = EscenarioRemoto.SIN_CONEXION
        assertEquals(ResultadoRemoto.ErrorConexion, ejecutarRemoto { api.eliminar(1) })
        api.escenario = EscenarioRemoto.NORMAL
        assertEquals(dto, api.obtenerPorId(1).body())
    }
    @Test fun conservaCancelacion() = runBlocking {
        try {
            ejecutarRemoto<Unit> { throw CancellationException("cancelado") }
            fail("Debe propagar la cancelacion")
        } catch (e: CancellationException) {
            assertEquals("cancelado", e.message)
        }
    }
}
