package com.example.recordatoriocontextuales.data.local
import android.content.Context
import androidx.room.Room
@Volatile private var instancia: RecordatoriosDatabase? = null
fun RecordatoriosDatabase.Companion.obtener(context: Context): RecordatoriosDatabase =
    instancia ?: synchronized(RecordatoriosDatabase::class.java) {
        instancia ?: Room.databaseBuilder(context.applicationContext, RecordatoriosDatabase::class.java, "recordatorios.db")
            .addMigrations(RecordatoriosDatabase.MIGRATION_1_2, RecordatoriosDatabase.MIGRATION_2_3).build().also { instancia = it }
    }
