package com.example.recordatoriocontextuales.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [RecordatorioEntity::class, OperacionPendienteEntity::class], version = 3, exportSchema = true)
abstract class RecordatoriosDatabase : RoomDatabase() {
    abstract fun recordatorioDao(): RecordatorioDao

    abstract fun operacionPendienteDao(): OperacionPendienteDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS operaciones_pendientes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, recordatorioId INTEGER NOT NULL, tipo TEXT NOT NULL, contenido TEXT, intentos INTEGER NOT NULL, ultimoError TEXT)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recordatorios ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE operaciones_pendientes ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                val ids = mutableSetOf<Int>()
                db.query("SELECT id FROM recordatorios UNION SELECT recordatorioId FROM operaciones_pendientes").use {
                    while (it.moveToNext()) ids.add(it.getInt(0))
                }
                for (id in ids) {
                    val uuid = java.util.UUID.randomUUID().toString()
                    db.execSQL("UPDATE recordatorios SET uuid = ? WHERE id = ?", arrayOf<Any>(uuid, id))
                    db.execSQL("UPDATE operaciones_pendientes SET uuid = ? WHERE recordatorioId = ?", arrayOf<Any>(uuid, id))
                }
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_recordatorios_uuid ON recordatorios(uuid)")
            }
        }

        internal fun construirParaUsuario(context: Context, uid: String): RecordatoriosDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                RecordatoriosDatabase::class.java,
                NombreBaseDatosUsuario.generar(uid)
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

    }
}
