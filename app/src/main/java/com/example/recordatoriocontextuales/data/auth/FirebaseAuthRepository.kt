package com.example.recordatoriocontextuales.data.auth

import com.example.recordatoriocontextuales.model.UsuarioAutenticado
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthRepository {

    override fun observarUsuario(): Flow<UsuarioAutenticado?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toDomain())
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun registrar(email: String, password: String): UsuarioAutenticado =
        requireNotNull(auth.createUserWithEmailAndPassword(email.trim(), password).await().user).toDomain()

    override suspend fun iniciarSesion(email: String, password: String): UsuarioAutenticado =
        requireNotNull(auth.signInWithEmailAndPassword(email.trim(), password).await().user).toDomain()

    override fun cerrarSesion() {
        auth.signOut()
    }

    override suspend fun recuperarContrasena(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    private fun FirebaseUser.toDomain() = UsuarioAutenticado(uid, email)
}
