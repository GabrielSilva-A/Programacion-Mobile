package com.example.recordatoriocontextuales.data.local

import org.junit.Assert.*
import org.junit.Test

class NombreBaseDatosUsuarioTest {
    @Test fun determinista() = assertEquals(NombreBaseDatosUsuario.generar("A"), NombreBaseDatosUsuario.generar("A"))
    @Test fun diferentes() = assertNotEquals(NombreBaseDatosUsuario.generar("A"), NombreBaseDatosUsuario.generar("B"))
    @Test(expected = IllegalArgumentException::class) fun vacio() { NombreBaseDatosUsuario.generar("") }
    @Test(expected = IllegalArgumentException::class) fun espacios() { NombreBaseDatosUsuario.generar("   ") }
    @Test fun especiales() = assertTrue(NombreBaseDatosUsuario.generar("../á:usuario").matches(Regex("recordatorios_[0-9a-f]{64}\\.db")))
    @Test fun distingueMayusculas() = assertNotEquals(NombreBaseDatosUsuario.generar("a"), NombreBaseDatosUsuario.generar("A"))
    @Test fun vectorConocido() = assertEquals("recordatorios_ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad.db", NombreBaseDatosUsuario.generar("abc"))
    @Test fun noEsHistorica() = assertNotEquals("recordatorios.db", NombreBaseDatosUsuario.generar("recordatorios"))
}
