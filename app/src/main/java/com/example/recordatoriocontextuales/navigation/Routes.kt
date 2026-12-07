package com.example.recordatoriocontextuales.navigation

object Routes {
    const val LOGIN = "login"
    const val REGISTRO = "registro"
    const val RECUPERAR_PASSWORD = "recuperar_password"
    const val CONFIGURACION = "configuracion"
    const val LISTA = "recordatorios"
    const val CREAR = "crear"
    const val ID = "id"
    const val DETALLE = "detalle/{id}"
    fun detalle(id: Int) = "detalle/$id"
}
