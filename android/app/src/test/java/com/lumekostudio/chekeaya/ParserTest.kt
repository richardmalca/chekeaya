package com.lumekostudio.chekeaya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ParserTest {
    private val t0 = 1_797_000_000_000L

    @Test fun notificacionRealDeYape() {
        val p = Parser.parse("Confirmación de Pago", "Jaime Mal* te envió un pago por S/.0.1. El cód. de seguridad es 578", t0)
        assertNotNull(p)
        assertEquals("Jaime Mal*", p!!.nombre)
        assertEquals(0.1, p.monto, 0.0001)
        assertEquals("578", p.codigo)
        assertEquals(t0, p.ts)
    }

    @Test fun notificacionDeOtroCelularConEspacioYDosPuntos() {
        // Texto real: "S/ 0.5" (con espacio) y "es: 324" (con dos puntos)
        val p = Parser.parse("Confirmación de Pago", "Alicia Mal* te envió un pago por S/ 0.5. El cód. de seguridad es: 324", t0)!!
        assertEquals("Alicia Mal*", p.nombre); assertEquals(0.5, p.monto, 0.0); assertEquals("324", p.codigo)
    }

    @Test fun montosEnDistintosFormatos() {
        fun m(s: String) = Parser.parse("Confirmación de Pago", "Ana Ruiz* te envió un pago por $s. El cód. de seguridad es 123", t0)!!.monto
        assertEquals(3.40, m("S/.3.40"), 0.0001)
        assertEquals(12.5, m("S/ 12.50"), 0.0001)
        assertEquals(1250.5, m("S/.1,250.50"), 0.0001)
        assertEquals(3.4, m("S/. 3,40"), 0.0001)
        assertEquals(100.0, m("S/.100"), 0.0001)
    }

    @Test fun sinCodigoSigueFuncionando() {
        val p = Parser.parse("Yape", "Luis Torres te yapeó S/ 5", t0)
        assertNotNull(p)
        assertEquals("", p!!.codigo)
        assertEquals(5.0, p.monto, 0.0001)
    }

    @Test fun ignoraLoQueNoEsUnPagoRecibido() {
        assertNull(Parser.parse("Yape", "Yapeaste S/ 10 a Juan", t0))
        assertNull(Parser.parse("Yape", "Enviaste S/ 10 a Juan", t0))
        assertNull(Parser.parse("Promoción", "Gana premios con tu tarjeta", t0))
    }

    @Test fun dosPagosIgualesEnMomentosDistintosSonDosPagos() {
        val txt = "Richard Mal* te envió un pago por S/.0.1."
        val a = Parser.parse("Confirmación de Pago", txt, t0)!!
        val b = Parser.parse("Confirmación de Pago", txt, t0 + 60_000)!!
        assertEquals("", a.codigo)
        assertNotEquals(a.id, b.id)                     // antes se descartaba el segundo
    }

    @Test fun elCodigoPuedeVenirEnOtraParteDeLaNotificacion() {
        val p = Parser.parse("Confirmación de Pago", "Jaime Mal* te envió un pago por S/.0.1.", t0, extra = "El cód. de seguridad es 578")
        assertEquals("578", p!!.codigo)
    }

    @Test fun otroCodigoOOtraPersonaEsOtroPago() {
        val a = Parser.parse("Confirmación de Pago", "Jaime Mal* te envió un pago por S/.0.1. El cód. de seguridad es 578", t0)!!
        val b = Parser.parse("Confirmación de Pago", "Jaime Mal* te envió un pago por S/.0.1. El cód. de seguridad es 901", t0)!!
        val c = Parser.parse("Confirmación de Pago", "Rosa Peña* te envió un pago por S/.0.1. El cód. de seguridad es 578", t0)!!
        assertNotEquals(a.id, b.id)
        assertNotEquals(a.id, c.id)
    }
}
