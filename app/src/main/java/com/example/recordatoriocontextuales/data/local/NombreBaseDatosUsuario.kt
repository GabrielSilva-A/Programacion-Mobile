package com.example.recordatoriocontextuales.data.local

import java.security.MessageDigest

object NombreBaseDatosUsuario {
    fun generar(uid: String): String {
        require(uid.isNotBlank()) { "El UID no puede estar vacío" }
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return "recordatorios_$hash.db"
    }
}
