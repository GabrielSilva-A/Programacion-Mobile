package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.data.remote.*
import org.junit.Assert.*
import org.junit.Test

class FirestoreRecordatorioMapperTest {
    @Test fun conservaDatosSinIdLocal() {
        val dto = RecordatorioDto(42, "Prueba remota", "Descripcion", "Personal", "Media", "Pendiente")
        val mapa = FirestoreRecordatorioMapper.aMapa(dto)
        assertFalse(mapa.containsKey("id"))
        assertEquals(dto.copy(id = 1), FirestoreRecordatorioMapper.desdeMapa(mapa))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaTituloVacio() {
        val dto = RecordatorioDto(1, "", "", "Personal", "Media", "Pendiente")
        FirestoreRecordatorioMapper.desdeMapa(FirestoreRecordatorioMapper.aMapa(dto))
    }
}
