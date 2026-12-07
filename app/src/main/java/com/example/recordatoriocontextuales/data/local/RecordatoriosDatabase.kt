package com.example.recordatoriocontextuales.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [RecordatorioEntity::class, OperacionPendienteEntity::class], version = 2, exportSchema = true)
abstract class RecordatoriosDatabase : RoomDatabase() {
    abstract fun recordatorioDao(): RecordatorioDao

    abstract fun operacionPendienteDao(): OperacionPendienteDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS operaciones_pendientes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, recordatorioId INTEGER NOT NULL, tipo TEXT NOT NULL, contenido TEXT, intentos INTEGER NOT NULL, ultimoError TEXT)")
            }
        }

        internal fun construirParaUsuario(context: Context, uid: String): RecordatoriosDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                RecordatoriosDatabase::class.java,
                NombreBaseDatosUsuario.generar(uid)
            ).addMigrations(MIGRATION_1_2).build()

        // Acceso histórico: se conserva para regresión, no para sesiones autenticadas.
        @Volatile private var instancia: RecordatoriosDatabase? = null

        fun obtener(context: Context): RecordatoriosDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecordatoriosDatabase::class.java,
                    "recordatorios.db"
                ).addMigrations(MIGRATION_1_2).build().also { instancia = it }
            }
    }
}
