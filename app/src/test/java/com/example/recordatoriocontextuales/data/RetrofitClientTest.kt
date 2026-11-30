package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.data.remote.*
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class RetrofitClientTest {
    @Test
    fun consultaUsaUrlConfigurada() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "application/json").setBody("[]"))
            val api = RetrofitClient.crearApi(server.url("/api/").toString())
            val respuesta = api.obtenerTodos()
            assertEquals(200, respuesta.code())
            assertEquals(0, respuesta.body()?.size)
            assertEquals("/api/recordatorios", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }
    @Test fun crudHttp() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val api = RetrofitClient.crearApi(server.url("/").toString())
            val dto = RecordatorioDto(7, "Prueba", "", "Estudios", "Alta", "Pendiente")
            val json = com.google.gson.Gson().toJson(dto)
            for (codigo in listOf(201, 200)) server.enqueue(MockResponse().setResponseCode(codigo)
                .setHeader("Content-Type", "application/json").setBody(json))
            server.enqueue(MockResponse().setResponseCode(204))
            assertEquals(7, api.crear(dto).body()?.id)
            assertEquals(7, api.actualizar(7, dto).body()?.id)
            assertEquals(204, api.eliminar(7).code())
            for ((metodo, ruta) in listOf("POST" to "/recordatorios", "PUT" to "/recordatorios/7", "DELETE" to "/recordatorios/7")) {
                val solicitud = server.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS)!!
                assertEquals(metodo, solicitud.method)
                assertEquals(ruta, solicitud.path)
                if (metodo != "DELETE") assertEquals(dto, com.google.gson.Gson().fromJson(solicitud.body.readUtf8(), RecordatorioDto::class.java))
            }
        } finally { server.shutdown() }
    }
}
