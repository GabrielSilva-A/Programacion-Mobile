package com.example.recordatoriocontextuales.data.remote

import retrofit2.Response
import retrofit2.http.*

interface RecordatoriosApi {
    @GET("recordatorios")
    suspend fun obtenerTodos(): Response<List<RecordatorioDto>>

    @GET("recordatorios/{id}")
    suspend fun obtenerPorId(@Path("id") id: Int): Response<RecordatorioDto>

    @POST("recordatorios")
    suspend fun crear(@Body recordatorio: RecordatorioDto): Response<RecordatorioDto>

    @PUT("recordatorios/{id}")
    suspend fun actualizar(
        @Path("id") id: Int,
        @Body recordatorio: RecordatorioDto
    ): Response<RecordatorioDto>

    @DELETE("recordatorios/{id}")
    suspend fun eliminar(@Path("id") id: Int): Response<Unit>
}
