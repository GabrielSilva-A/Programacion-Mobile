package com.example.recordatoriocontextuales.data.remote

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.util.UUID

internal interface FuenteFirestore {
    suspend fun guardar(uuid: String, datos: RecordatorioDto)
    suspend fun eliminar(uuid: String)
    suspend fun obtenerTodos(): List<Pair<String, RecordatorioDto>>
}

/** Fuente remota por identidad. Room sigue siendo la fuente de presentación. */
internal class FirestoreRecordatoriosRepository(
    private val uid: String,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : FuenteFirestore {
    private fun coleccion() = firestore.collection("users").document(uid).collection("reminders").also {
        check(auth.currentUser?.uid == uid) { "Sesion no autorizada" }
    }

    override suspend fun guardar(uuid: String, datos: RecordatorioDto) {
        validarUuid(uuid)
        datos.toDomain()
        coleccion().document(uuid).set(FirestoreRecordatorioMapper.aMapa(datos)).await()
    }

    override suspend fun eliminar(uuid: String) {
        validarUuid(uuid)
        coleccion().document(uuid).delete().await()
    }

    override suspend fun obtenerTodos(): List<Pair<String, RecordatorioDto>> =
        coleccion().get(Source.SERVER).await().documents.map { documento ->
            validarUuid(documento.id)
            documento.id to FirestoreRecordatorioMapper.desdeMapa(requireNotNull(documento.data))
        }

    private fun validarUuid(uuid: String) {
        require(UUID.fromString(uuid).toString() == uuid) { "UUID invalido" }
    }
}
