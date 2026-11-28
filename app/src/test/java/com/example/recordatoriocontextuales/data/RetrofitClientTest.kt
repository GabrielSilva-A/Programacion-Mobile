package com.example.recordatoriocontextuales.data

import com.example.recordatoriocontextuales.data.remote.RetrofitClient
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
}
