package com.lumekostudio.chekeaya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CabecerasTest {
    @Test fun sinCodigoNuncaDiceActivo() {
        // aunque el lector ya esté activado, sin código no hay nada que activar
        val c = Cabeceras.de("emisor", hayCodigo = false, lectorActivo = true, receptorActivo = false)
        assertEquals("Falta el código", c.texto); assertFalse(c.ok); assertTrue(c.pideCodigo)
    }
    @Test fun emisorConCodigoDependeDelLector() {
        assertEquals("Activo", Cabeceras.de("emisor", true, lectorActivo = true, receptorActivo = false).texto)
        assertEquals("Sin activar", Cabeceras.de("emisor", true, lectorActivo = false, receptorActivo = false).texto)
    }
    @Test fun receptorConCodigoDependeDelServicio() {
        assertEquals("Activo", Cabeceras.de("receptor", true, lectorActivo = false, receptorActivo = true).texto)
        assertEquals("Sin activar", Cabeceras.de("receptor", true, lectorActivo = true, receptorActivo = false).texto)
    }
    @Test fun mensajesDeCodigo() {
        assertEquals("Genera un código y pégalo en el receptor", Cabeceras.mensajeDeCodigo("emisor"))
        assertEquals("Pega el código que generó el emisor", Cabeceras.mensajeDeCodigo("receptor"))
    }
}
