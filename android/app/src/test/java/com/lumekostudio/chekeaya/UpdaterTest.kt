package com.lumekostudio.chekeaya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun comparaVersiones() {
        assertTrue(Updater.esMayor("v1.1.0", "1.0"))
        assertTrue(Updater.esMayor("1.10.0", "1.9.0"))
        assertTrue(Updater.esMayor("2.0", "1.99.99"))
        assertFalse(Updater.esMayor("1.0.0", "1.0"))
        assertFalse(Updater.esMayor("v1.0.9", "1.1.0"))
        assertFalse(Updater.esMayor("1.1.0", "1.1.0"))
    }
    @Test fun leeLaEtiquetaDeGitHub() {
        assertEquals(listOf(1, 2, 3), Updater.partes("v1.2.3"))
        assertEquals(listOf(1, 2, 3), Updater.partes("1.2.3-beta"))
    }
}
