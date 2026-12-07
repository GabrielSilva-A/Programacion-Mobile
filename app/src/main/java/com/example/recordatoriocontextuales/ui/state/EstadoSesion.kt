package com.example.recordatoriocontextuales.ui.state

import com.example.recordatoriocontextuales.model.UsuarioAutenticado

sealed interface EstadoSesion {
    data object Inicializando : EstadoSesion
    data object NoAutenticado : EstadoSesion
    data class Autenticado(val usuario: UsuarioAutenticado) : EstadoSesion
    data object Error : EstadoSesion
}
