package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.data.local.*
import com.example.recordatoriocontextuales.model.*
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordatorioMapperTest {
    @Test fun conservaTodosLosCampos() {
        val fecha = LocalDateTime.of(2026, 11, 28, 10, 30)
        val original = Recordatorio(1, "Prueba", "Descripción", Categoria.Salud,
            Prioridad.Alta, EstadoRecordatorio.EnCurso, fecha,
            Ubicacion(-34.6, -58.4, "Lugar"), fecha.plusHours(1), true)
        assertEquals(original, original.toEntity().toDomain())
    }

    @Test fun conservaCamposOpcionalesNulos() {
        val original = Recordatorio(2, "Prueba", "", Categoria.Personal,
            Prioridad.Baja, EstadoRecordatorio.Pendiente)
        assertEquals(original, original.toEntity().toDomain())
    }
}
