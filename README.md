<p align="center"><img src="assets/logo.svg" alt="Logo de ChekeaYa" width="104"></p>

<h1 align="center">ChekeaYa</h1>

<p align="center">
  Escucha los pagos de Yape de tu celular desde la tienda: los dice en voz alta, guarda el historial<br>
  y sigue funcionando cuando el celular se queda sin internet.
</p>

<p align="center">
  <a href="https://richardmalca.github.io/chekeaya/"><b>Abrir la web para PC</b></a>
</p>

<p align="center">
  <b>Android</b> · <b>Web para PC</b> · <b>Sin servidor propio</b> · <b>Modo claro y oscuro</b>
</p>

---

## Cómo funciona

```mermaid
flowchart LR
    Y["Celular con Yape<br/>(Emisor)"] -- "con internet" --> N[("ntfy.sh<br/>canal secreto")]
    Y -- "sin internet: SMS" --> T["Celular de la tienda<br/>(Receptor)"]
    N --> T
    N --> P["PC de la tienda<br/>(página web)"]
```

1. El **emisor** lee la notificación de Yape en el celular donde llega el dinero.
2. La manda a un **canal secreto** en [ntfy.sh](https://ntfy.sh). Si no hay internet, la manda por **SMS** al celular de la tienda.
3. El **receptor** (otro celular o la PC) la recibe y dice: *"Recibiste un yape de Juan Pérez de 3 soles con 40 céntimos"*.

Si Yape incluye el **código de seguridad** del pago, también lo dice en voz alta y lo guarda: el cliente lo ve en su pantalla, así que sirve para verificar que el pago es real.

Cada pago queda guardado en un historial con totales de hoy, de los últimos 7 días y en total. Las horas se muestran como en las notificaciones: *hace 1 minuto*, *hace 3 horas*, *Ayer 18:02*.

## Qué hay en este repositorio

```
chekeaya/
├── android/    App para Android (Kotlin, sin librerías externas): emisor y receptor
├── docs/       Receptor para PC (HTML + CSS + JS), listo para GitHub Pages
├── assets/     Logo (SVG), ícono 512 px e imagen para la vista previa en redes
└── README.md
```

| | Android | Web (PC) |
|---|---|---|
| Lee la notificación de Yape | Sí (emisor) | — |
| Dice el pago en voz alta | Sí | Sí |
| Historial y totales | Sí (SQLite) | Sí (en el navegador) |
| Funciona sin internet | Sí, por SMS | No |
| Modo claro / oscuro | Sí | Sí |

## Receptor para PC (GitHub Pages)

La carpeta [`docs/`](docs) es una página estática: no necesita compilar nada.

**Publicarla**

1. Sube este repositorio a GitHub.
2. En el repositorio: **Settings → Pages**.
3. En *Build and deployment* elige **Deploy from a branch**, rama `main`, carpeta **`/docs`**.
4. A los pocos minutos queda en `https://TU-USUARIO.github.io/NOMBRE-DEL-REPO/`.

**Usarla**

1. Abre la página en Chrome o Edge y ve a **Canal**.
2. Toca **Pegar código** (o pega con Ctrl+V en el cuadro): copia antes el código desde la app del celular. En cuanto el código es válido, empieza a escuchar solo.
3. Haz un clic en la página para activar la voz: los navegadores lo exigen antes de hablar.
4. Para probarlo, en el celular emisor toca **Enviar aviso de prueba** (pestaña **Canal**): la PC debe decir el pago en voz alta. La web es siempre receptor: solo escucha, no envía avisos.

> Truco: puedes guardar la página con el código ya puesto añadiendo `#tu-codigo` al final de la dirección.

Para probarla en tu máquina sin publicar:

```powershell
cd docs
python -m http.server 8000
```

y abre <http://localhost:8000>.

## App Android

**Requisitos:** Android Studio (o JDK 17 + Android SDK 34) y un celular con Android 7.0 o superior.

**Descargar e instalar (lo más fácil)**

1. Descarga [`ChekeaYa.apk`](https://github.com/richardmalca/chekeaya/releases/latest/download/ChekeaYa.apk) en el celular (también está en [Releases](https://github.com/richardmalca/chekeaya/releases)).
2. Ábrelo y acepta la instalación desde fuentes externas cuando Android lo pida.

El APK está firmado con una clave de depuración: sirve para instalar a mano, no para Google Play.

**Compilar tú mismo**

```powershell
cd android
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

En macOS o Linux usa `./gradlew`. También puedes abrir la carpeta `android/` con Android Studio y pulsar *Run*.

**Configurar los dos celulares**

1. En ambos, abre **Canal**. En uno toca **Generar** y luego **Copiar**; en el otro pega el mismo código.
2. **Celular con Yape:** elige *Emisor*, escribe el teléfono de la tienda (para el SMS de respaldo), toca **Activar emisor**, acepta el permiso de SMS y activa *ChekeaYa* en **Acceso a notificaciones**.
3. **Celular de la tienda:** elige *Receptor* y toca **Activar receptor**. Debe sonar una prueba. Quítale el ahorro de batería a la app para que no se duerma.
4. **Probar:** en el celular emisor toca **Enviar aviso de prueba** (pestaña **Canal**). El receptor no tiene ese botón: solo recibe.

## Actualizaciones dentro de la app

La app consulta cada vez que se abre (como máximo cada 30 minutos) el último [Release](https://github.com/richardmalca/chekeaya/releases) del repositorio. Si hay una versión más nueva, muestra un aviso arriba en **Pagos** con el botón **Actualizar**, y en **Ajustes → Actualizaciones**. Al tocarlo descarga el APK, verifica su huella y se lo entrega al instalador de Android, que pide confirmar.

La primera vez, Android pedirá permitir instalar desde ChekeaYa. Solo se instalan APK firmados con la misma clave que la app ya instalada.

## Publicar una versión nueva

1. Sube tus cambios:

```powershell
git add -A
git commit -m "Describe el cambio"
git push
```

2. Crea una etiqueta con el número de versión. **Eso dispara la publicación**:

```powershell
git tag v1.2.0
git push origin v1.2.0
```

[GitHub Actions](.github/workflows/release.yml) prueba el código, compila el APK, lo firma y crea el Release con `ChekeaYa.apk`. En unos minutos los celulares verán la versión nueva.

**Una sola vez**, el flujo necesita la clave de firma como secreto del repositorio (`KEYSTORE_BASE64`). Debe ser la misma clave con la que se instaló la primera versión: si cambia, Android rechaza las actualizaciones.

Cuando cambies la web (`docs/`), sube también el número de `?v=` de `index.html`, para que los navegadores no usen archivos viejos en caché.

## Seguridad y privacidad

- **El código del canal es la contraseña.** Quien lo tenga puede leer y mandar avisos. Usa el que genera la app (12 caracteres al azar) y no lo publiques; nunca lo subas al repositorio.
- Los avisos viajan por el servidor público de [ntfy.sh](https://ntfy.sh) y allí se guardan unas 12 horas. Solo contienen nombre y monto.
- Android entrega todas las notificaciones a cualquier app con *Acceso a notificaciones*; ChekeaYa **solo procesa las de Yape** y descarta el resto sin guardarlas. El historial se guarda únicamente en tu celular o en tu navegador.
- Puedes usar **tu propio servidor** en vez del público: ver [Servidor propio](#servidor-propio).

## Servidor propio

Por defecto los avisos viajan por el servidor público [ntfy.sh](https://ntfy.sh), que es gratis pero tiene límites de uso. Si tu negocio tiene muchos pagos, o prefieres que los avisos no pasen por un servidor ajeno, puedes instalar tu propio [servidor ntfy](https://docs.ntfy.sh/install/) y usarlo así:

- **App:** pestaña **Canal → Servidor de avisos**.
- **Web:** pestaña **Canal → Servidor de avisos**.

Escribe su dirección completa, que debe empezar con `https://` (por ejemplo `https://ntfy.tudominio.pe`). Si lo dejas vacío se usa ntfy.sh. **Todos los dispositivos de un mismo negocio deben usar el mismo servidor y el mismo código.**

## Limitaciones conocidas

- El texto de las notificaciones de Yape no es público y puede cambiar. El lector está probado con el formato actual (*«Jaime Mal\* te envió un pago por S/.0.1. El cód. de seguridad es 578»*), pero si Yape lo modifica hay que ajustarlo. Si un pago no suena, revisa el lector en `android/app/src/main/java/com/lumekostudio/chekeaya/Core.kt` (`Parser`).
- El respaldo por SMS necesita señal de celular y consume SMS de tu plan.
- Algunas marcas de Android detienen las apps en segundo plano; quita el ahorro de batería a ChekeaYa en el celular de la tienda.
- El historial de la PC y el del celular son independientes.

## Aviso legal

ChekeaYa es un proyecto independiente. **No es un producto oficial de Yape ni está afiliado a BCP.** Yape es una marca de su titular y se menciona solo para indicar con qué funciona.

## Créditos

- Tipografía [Inter](https://rsms.me/inter/), con licencia SIL Open Font License 1.1 (ver `LICENSE-Inter.txt` en las carpetas de fuentes).
- Mensajería con [ntfy](https://ntfy.sh).
- Para la imagen de vista previa en GitHub: **Settings → General → Social preview** y sube `assets/social-preview.png`.
