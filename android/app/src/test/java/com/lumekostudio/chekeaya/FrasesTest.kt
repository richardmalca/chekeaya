package com.lumekostudio.chekeaya

import org.junit.Assert.assertEquals
import org.junit.Test

class FrasesTest {
    private fun p(nombre: String, monto: Double, codigo: String = "") = Pago("id$nombre$monto", nombre, monto, codigo)

    @Test fun montosHablados() {
        assertEquals("10 céntimos", Frases.soles(0.10))
        assertEquals("1 sol", Frases.soles(1.0))
        assertEquals("3 soles con 40 céntimos", Frases.soles(3.40))
        assertEquals("25 soles", Frases.soles(25.0))
    }

    @Test fun pagoConCodigoLoDiceDigitoPorDigito() {
        assertEquals("Recibiste un yape de Jaime Mal de 10 céntimos. Código de seguridad 5 7 8", Frases.pago(p("Jaime Mal*", 0.10, "578")))
    }

    @Test fun resumenDeUnaRacha() {
        val lista = listOf(p("A", 10.0), p("B", 20.5), p("C", 0.5), p("D", 3.0))
        assertEquals("Llegaron 4 yapes por un total de 34 soles", Frases.resumen(lista, recuperados = false))
    }

    @Test fun resumenDeLosRecuperados() {
        val lista = listOf(p("A", 1.0), p("B", 1.0), p("C", 1.5))
        assertEquals("Se recuperaron 3 yapes por un total de 3 soles con 50 céntimos", Frases.resumen(lista, recuperados = true))
    }
}
