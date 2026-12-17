package com.lumekostudio.chekeaya

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Si el código usa un permiso y el manifiesto no lo declara, Android cierra la app. Esta prueba lo evita. */
class ManifestTest {
    private val manifest = File("src/main/AndroidManifest.xml").readText()

    @Test fun declaraLosPermisosQueUsaElCodigo() {
        listOf(
            "INTERNET",                 // enviar y recibir avisos
            "ACCESS_NETWORK_STATE",     // detectar que volvió el internet (cola de reenvío)
            "SEND_SMS", "RECEIVE_SMS",  // respaldo por SMS
            "POST_NOTIFICATIONS", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_DATA_SYNC", "RECEIVE_BOOT_COMPLETED",
            "REQUEST_INSTALL_PACKAGES"  // actualizarse desde la app
        ).forEach { assertTrue("Falta declarar android.permission.$it", manifest.contains("android.permission.$it")) }
    }

    @Test fun registraElLectorYElServicio() {
        assertTrue(manifest.contains(".YapeListener")); assertTrue(manifest.contains(".ReceptorService")); assertTrue(manifest.contains(".EmisorService"))
    }
}
