# AudioClean

**Reproductor de música local para Android** — rápido, oscuro y sin cuentas ni nube.

[![Android CI](https://github.com/jediazl/AudioClean/actions/workflows/android-ci.yml/badge.svg)](https://github.com/jediazl/AudioClean/actions/workflows/android-ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)

AudioClean reproduce los archivos de audio del dispositivo usando MediaStore.
Organiza la biblioteca por pistas, géneros, carpetas, favoritos y más escuchadas,
y sigue sonando con la pantalla apagada o la app en segundo plano.

> **Todo es local.** La app no pide permiso de internet, no tiene registro ni
> sincronización: tus canciones, favoritos y contadores se quedan en tu teléfono.

---

## Características

| Función | Detalle |
|---|---|
| **Biblioteca** | Pistas, Más escuchadas, Géneros, Carpetas y Favoritos |
| **Orden** | Título (A-Z / Z-A), Artista, Álbum, Agregadas recientemente y Más escuchadas; se guarda entre sesiones |
| **Búsqueda** | Filtra por título, artista, álbum o género en todas las pestañas |
| **Título personalizado** | Cambia cómo se ve una pista sin tocar el archivo; se puede restablecer |
| **Género personalizado** | Género local normalizado (espacios y mayúscula inicial) |
| **Eliminar** | Doble confirmación, borrado real del archivo (`createDeleteRequest` en Android 11+) y limpieza de metadatos |
| **Segundo plano** | Servicio en primer plano con MediaSession: pantalla bloqueada, notificación y audífonos |
| **Persistencia** | Cola, posición, aleatorio y repetición guardadas; se reanudan al volver |
| **Favoritos y estadísticas** | Favoritos y contador de reproducciones por pista |
| **Potenciador de audio** | Ganancia de volumen, perfiles de ecualización y refuerzo de graves |
| **Errores** | Si un archivo está borrado o corrupto, avisa y salta a la siguiente canción |

### Qué NO hace (a propósito)

- **Sin cuentas, sin red y sin nube.** El manifiesto no incluye `INTERNET`.
- **Sin carátulas incrustadas (todavía).** La portada es el arte genérico de la app.
- **Renombrar no reescribe el archivo.** El título vive en la base local; el nombre del archivo no cambia.
- **Sin pestaña de Álbumes.** La biblioteca se organiza por pistas, géneros, carpetas, favoritos y más escuchadas.

### Formatos soportados

`mp3`, `wav`, `ogg`, `m4a`, `flac`, `aac`, `opus` y `mka` — los que ExoPlayer
reproduce y MediaStore indexa como música.

---

## Instalación

La app funciona en **Android 7.0 (API 24) o superior** y compila contra la
API 36.

### Opción 1: APK ya compilado

1. Entra en la pestaña **Actions** del repositorio y abre la última ejecución de
   *Android CI*.
2. Descarga el artefacto **audioclean-debug-&lt;sha&gt;** y descomprime el APK.
3. Actívalo en el teléfono (permitir orígenes desconocidos) e instálalo.

Las versiones etiquetadas (`v1.0.0`, `v1.1.0`…) aparecen en **Releases** con el
APK adjunto.

### Opción 2: compilar desde el código

Requisitos: **JDK 17** y el **Android SDK** (API 36). Android Studio los instala
por ti.

```bash
git clone https://github.com/jediazl/AudioClean.git
cd AudioClean
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

En Android Studio: *File → Open* → selecciona la carpeta del proyecto → *Run*.

> El APK de debug se instala como `com.jesus.audioclean.debug`, así que puede
> convivir con una versión de release firmada con otra clave.

---

## Uso rápido

- **Pestañas**: Pistas · Más escuchadas · Géneros · Carpetas · Favoritos.
- **Ordenar por**: el menú bajo las pestañas; la elección se recuerda.
- **Menú de una pista** (tres puntos): reproducir, favorito, renombrar, cambiar
  género y eliminar.
- **Reproductor ampliado**: toca el mini-reproductor para ver la portada, la
  barra de progreso, el aleatorio, la repetición y el potenciador de audio.
- **Bluetooth**: el icono de la barra superior abre los ajustes de Bluetooth y
  muestra si hay audio conectado.

---

## Arquitectura

```mermaid
flowchart LR
    UI[Compose UI<br/>SongsScreen · PlayerSheet · MiniPlayer] --> VM[SongsViewModel<br/>PlayerViewModel]
    VM --> REPO[MusicRepository]
    VM --> SVC[MediaPlayerService]
    REPO --> SCAN[MusicScanner]
    REPO --> ROOM[(Room<br/>song_metadata)]
    SCAN --> MS[(MediaStore)]
    SVC --> EXO[ExoPlayer + MediaSession]
    SVC --> FX[AudioFxManager<br/>Loudness · Bass · EQ]
```

### Stack

- **Kotlin** + **Jetpack Compose** con **Material 3** (tema oscuro propio).
- **Media3 / ExoPlayer** para reproducción, audio focus, wake lock y MediaSession.
- **Room** para metadatos locales (favoritos, reproducciones, título y género
  personalizados), versión 3 con migraciones 1→2 y 2→3 y esquemas exportados.
- **Coroutines + Flow** para estado reactivo; ViewModels con `StateFlow`.
- **Navigation Compose** para el flujo splash → biblioteca.

### Estructura de paquetes

```
com.jesus.audioclean/
├── player/           # MediaPlayerService, PlayerViewModel, PlayerState, AudioFx
├── data/
│   ├── local/        # Room: AppDatabase, DAO y entidad
│   ├── model/        # Song, SongWithMetadata, FolderWithSongs, SortOrder
│   ├── repository/   # MusicRepository (escaneo + metadatos + orden)
│   ├── scanner/      # MusicScanner (MediaStore)
│   └── util/         # normalizadores de título/género y ordenamiento
├── ui/
│   ├── components/   # equalizador animado, diálogo de audio, arte genérico
│   ├── navigation/   # AudioCleanNavHost
│   ├── player/       # PlayerSheet
│   ├── songs/        # SongsScreen, SongItem, MiniPlayer, SongsViewModel
│   ├── splash/       # SplashScreen y SplashViewModel
│   └── theme/        # colores, tipografía y tema
└── util/             # BluetoothHelper
```

### Persistencia y privacidad

| Dato | Dónde |
|---|---|
| Favoritos, reproducciones, título y género personalizados | Room (`audioclean.db`) |
| Cola, posición, aleatorio y repetición | `SharedPreferences` (`player_state`) |
| Orden de la biblioteca | `SharedPreferences` (`audioclean_prefs`) |
| Ajustes de audio | `SharedPreferences` (`audio_fx_settings`) |

Los backups del sistema están permitidos (`allowBackup`), con reglas que excluyen
los archivos de caché. Nada sale del dispositivo.

### Notificación única (sin spam)

Una sola notificación MediaStyle con ID fijo que solo se actualiza cuando cambia
la canción o el estado de reproducción, sin vibración ni sonido
(`setOnlyAlertOnce`), y se retira al cerrar el servicio.

---

## Permisos

| Permiso | Para qué | Cuándo se pide |
|---|---|---|
| `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` | Leer la biblioteca | Al abrir la app |
| `POST_NOTIFICATIONS` | Notificación de reproducción | Al abrir la app (Android 13+) |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Seguir sonando en segundo plano | Automático |
| `WAKE_LOCK` | Reproducir con la pantalla apagada | Automático |
| `BLUETOOTH_CONNECT` | Ver si hay audio Bluetooth conectado | Solo al tocar el icono de Bluetooth |
| `WRITE_EXTERNAL_STORAGE` (≤ API 28) | Borrar archivos en Android 9 o anterior | Solo al eliminar una canción |

Si se deniega el permiso de lectura, la app explica el motivo y ofrece un botón
para abrir los Ajustes del sistema.

---

## Pruebas y calidad

```bash
./gradlew testDebugUnitTest   # pruebas unitarias
./gradlew lintDebug           # Android Lint
./gradlew assembleDebug       # APK de debug
```

Las pruebas cubren la lógica pura, sin necesidad de dispositivo:

- Normalización de títulos y géneros.
- Ordenamiento por los seis criterios (incluye desempates y fechas desconocidas).
- Formatos aceptados por el escáner.
- Normalizador de volumen (loudness por pista).
- Estado del reproductor: progreso, siguiente/anterior y ciclo de repetición.
- Textos de reserva cuando MediaStore devuelve campos vacíos.

### Integración continua

`.github/workflows/android-ci.yml` se ejecuta en cada push y pull request a
`main` (y a mano con *Run workflow*):

1. Compila el APK de debug.
2. Ejecuta las pruebas unitarias.
3. Analiza el código con Android Lint (falla ante errores reales).
4. Publica el APK, los resultados de las pruebas y el reporte de lint como
   artefactos, y escribe un resumen en la ejecución.

`Dependabot` revisa cada lunes las dependencias de Gradle y de las acciones.

### Publicar una versión

```bash
git tag v1.0.0
git push origin v1.0.0
```

El workflow `release.yml` compila el APK de release y crea la release con notas
automáticas. Para firmarlo, configura estos secretos del repositorio
(*Settings → Secrets and variables → Actions*):

| Secreto | Contenido |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | Keystore `.jks` en base64 (`base64 -w0 release.jks`) |
| `RELEASE_KEYSTORE_PASSWORD` | Contraseña del keystore |
| `RELEASE_KEY_ALIAS` | Alias de la clave |
| `RELEASE_KEY_PASSWORD` | Contraseña de la clave |

Sin secretos, el workflow publica el APK sin firmar para poder probarlo.

---

## Hoja de ruta

- [ ] Carátulas incrustadas en los archivos y pestaña de Álbumes.
- [ ] Mover textos de la interfaz a `strings.xml` y añadir traducciones.
- [ ] Listas de reproducción propias y "reproducir después".
- [ ] Widget de pantalla de inicio y soporte de Android Auto.
- [ ] Pruebas instrumentadas de Room (migraciones 1→2→3) y de la interfaz.
- [ ] Contar las reproducciones por tiempo escuchado y no solo por aperturas.

---

## Contribuir

Las ideas y los reportes son bienvenidos: abre un issue con la plantilla
correspondiente. Antes de enviar código, lee [CONTRIBUTING.md](CONTRIBUTING.md)
y revisa los cambios en [CHANGELOG.md](CHANGELOG.md).

---

## Licencia

Todavía no se ha definido una licencia para este proyecto. Mientras no exista un
archivo `LICENSE`, el código queda protegido por derechos de autor y no se
autoriza su reutilización. Si quieres publicarlo como software libre, una
licencia permisiva como MIT o Apache-2.0 encaja bien con este tipo de app.

---

*AudioClean — Tu música, tu manera.*
