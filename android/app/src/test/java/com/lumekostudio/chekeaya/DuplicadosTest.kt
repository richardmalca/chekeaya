package com.lumekostudio.chekeaya

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DuplicadosTest {
    @Before fun limpiar() = Duplicados.limpiar()

    private fun pago(ts: Long, codigo: String = "") = Pago("id$ts", "Richard Mal*", 0.10, codigo, ts)

    @Test fun elMismoAvisoRepublicadoAlRatoEsRepetido() {
        assertFalse(Duplicados.repetido(pago(1000), 1000))
        assertTrue(Duplicados.repetido(pago(3000), 3000))             // 2 s después: Yape lo actualizó
    }

    @Test fun otroPagoIgualMasTardeNoEsRepetido() {
        assertFalse(Duplicados.repetido(pago(1000), 1000))
        assertFalse(Duplicados.repetido(pago(61_000), 61_000))        // un minuto después: es otro pago
        assertFalse(Duplicados.repetido(pago(121_000), 121_000))      // y otro más
    }

    @Test fun otroCodigoNuncaEsRepetido() {
        assertFalse(Duplicados.repetido(pago(1000, "578"), 1000))
        assertFalse(Duplicados.repetido(pago(2000, "901"), 2000))
    }
}
