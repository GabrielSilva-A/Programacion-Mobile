package com.example.recordatoriocontextuales.data.sync
import com.example.recordatoriocontextuales.data.local.AdministradorBasesUsuario
import com.example.recordatoriocontextuales.data.remote.FirestoreRecordatoriosRepository
internal fun crearMotorFirestore(apertura: AdministradorBasesUsuario.Apertura): MotorFirestore? =
    MotorFirestore(apertura.database, FirestoreRecordatoriosRepository(apertura.uid))
