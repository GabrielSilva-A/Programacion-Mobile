package com.example.recordatoriocontextuales.data.sync
import android.content.Context
import com.example.recordatoriocontextuales.data.local.RecordatoriosDatabase
import com.example.recordatoriocontextuales.data.local.obtener
import com.example.recordatoriocontextuales.data.remote.ConfiguracionRemota
@Volatile private var instancia: RepositorioSincronizacion? = null
fun RepositorioSincronizacion.Companion.obtener(context: Context): RepositorioSincronizacion =
    instancia ?: synchronized(RepositorioSincronizacion::class.java) {
        instancia ?: RecordatoriosDatabase.obtener(context).let { db ->
            RepositorioSincronizacion(db, SincronizadorRecordatorios(db, ConfiguracionRemota.crearApi(context.applicationContext)))
        }.also { instancia = it }
    }
