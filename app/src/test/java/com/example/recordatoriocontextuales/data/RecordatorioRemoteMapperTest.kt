package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.data.remote.*
import com.example.recordatoriocontextuales.model.*
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class RecordatorioRemoteMapperTest {
    private val original = Recordatorio(1, "Prueba", "Descripcion", Categoria.Trabajo,
        Prioridad.Alta, EstadoRecordatorio.EnCurso,
        LocalDateTime.of(2026, 12, 1, 10, 0), Ubicacion(-34.6, -58.4, "Lugar"),
        LocalDateTime.of(2026, 12, 1, 9, 0))

    @Test fun conversionCompleta() {
        assertEquals(original.copy(sincronizado = true), original.toDto().toDomain())
    }

    @Test fun conversionSinOpcionales() {
        val simple = original.copy(fechaVencimiento = null, ubicacion = null, aviso = null)
        assertEquals(simple.copy(sincronizado = true), simple.toDto().toDomain())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaCoordenadasIncompletas() {
        original.toDto().copy(longitud = null).toDomain()
    }
}
