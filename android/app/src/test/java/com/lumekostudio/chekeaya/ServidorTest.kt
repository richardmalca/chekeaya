package com.lumekostudio.chekeaya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServidorTest {
    @Test fun vacioUsaElPredeterminado() {
        assertEquals("", Servidor.normalizar(""))
        assertEquals("", Servidor.normalizar("   "))
    }
    @Test fun limpiaEspaciosYBarraFinal() {
        assertEquals("https://ntfy.midominio.pe", Servidor.normalizar("  https://ntfy.midominio.pe/ "))
        assertEquals("https://midominio.pe/ntfy", Servidor.normalizar("https://midominio.pe/ntfy/"))
    }
    @Test fun soloAceptaHttps() {
        assertNull(Servidor.normalizar("http://ntfy.midominio.pe"))
        assertNull(Servidor.normalizar("ntfy.midominio.pe"))
        assertNull(Servidor.normalizar("https://"))
        assertNull(Servidor.normalizar("https://con espacio.pe"))
    }
}
