package com.example.recordatoriocontextuales.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    fun crearApi(baseUrl: String, client: OkHttpClient = httpClient): RecordatoriosApi =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(if (baseUrl == "http://10.0.2.2:8080/") client.newBuilder()
                .addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("Connection", "close").build())
                }.build() else client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(RecordatoriosApi::class.java)
}
