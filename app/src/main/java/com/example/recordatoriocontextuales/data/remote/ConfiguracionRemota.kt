package com.example.recordatoriocontextuales.data.remote

import android.content.Context
import com.example.recordatoriocontextuales.BuildConfig

object ConfiguracionRemota {
    val usaHttp: Boolean get() = BuildConfig.REMOTE_BASE_URL.isNotBlank()

    fun crearApi(context: Context): RecordatoriosApi =
        if (usaHttp) RetrofitClient.crearApi(BuildConfig.REMOTE_BASE_URL)
        else RecordatoriosApiSimulada(context.filesDir.resolve("servidor_simulado.json"))
}
