# AudioClean

**Reproductor de música local para Android** con interfaz moderna, tema oscuro y reproducción en segundo plano.

---

## Descripción del proyecto

AudioClean es una aplicación de música que reproduce archivos locales del dispositivo. Escanea la biblioteca musical del usuario (MediaStore), organiza las canciones por pistas, reproducciones más escuchadas, géneros y carpetas, y las reproduce con un reproductor integrado que funciona en segundo plano.

### Características principales

| Función | Descripción |
|--------|-------------|
| **Biblioteca musical** | Escaneo de canciones locales con vista por Pistas, Más escuchadas, Géneros, Carpetas y Favoritos |
| **Orden** | Selector "Ordenar por" bajo las pestañas: Título (A-Z y Z-A), Artista, Álbum, Agregadas recientemente y Más escuchadas; la elección se guarda y se aplica a Pistas, Favoritos y dentro de cada género/carpeta (la pestaña "Más escuchadas" siempre clasifica por reproducciones) |
| **Búsqueda** | Filtrado por título, artista, álbum o género en todas las pestañas |
| **Renombrar título** | Título personalizado por canción desde el menú de cada pista (solo metadato local, el archivo no se modifica; se puede restablecer el original) |
| **Cambiar género** | Género personalizado por canción, normalizado (espacios y mayúscula inicial) |
| **Eliminar canción** | Disponible en todas las pestañas, con doble confirmación; borra el archivo del dispositivo (con `createDeleteRequest` en Android 11+) y limpia su metadato; si era la canción actual, deja de sonar |
| **Reproducción en segundo plano** | El servicio sigue activo al salir de la app o apagar la pantalla |
| **Controles externos** | Pantalla de bloqueo y barra de notificaciones vía MediaSession; Bluetooth solo abre Ajustes y muestra si hay audio conectado |
| **Persistencia** | Cola, posición, reproducción aleatoria y repetición guardadas; reanuda tras reinicio del servicio (la posición se limita a la duración del archivo) |
| **Reproductor ampliado** | Arte genérico de la app, barra de progreso, favoritos y controles completos |
| **Favoritos y estadísticas** | Marcar canciones favoritas y consultar el contador de reproducciones |
| **Más escuchadas** | Clasificación automática según las veces que se ha reproducido cada pista |
| **Tema oscuro** | Interfaz elegante con colores Material 3, animaciones y estados vacíos con acciones |
| **Acceso rápido a Bluetooth** | Menú superior para abrir la configuración de dispositivos |
| **Potenciador de audio** | Ganancia de volumen, perfiles de ecualización y refuerzo configurable de graves |
| **Errores de reproducción** | Si un archivo está borrado o corrupto, se muestra el error y se salta a la siguiente canción |

---

## Qué NO hace (a propósito)

- **Sin cuentas, sin red y sin nube.** Todo es local: no hay registro, ni sincronización, ni envío de datos. Por eso el manifiesto no pide permiso de internet.
- **Sin carátulas reales de álbum (todavía).** La portada es el arte genérico de la app; las carátulas incrustadas en los archivos aún no se muestran.
- **Renombrar no reescribe el archivo.** El título personalizado vive en la base local (Room); el nombre del archivo en el dispositivo no cambia.
- **Sin pestaña de Álbumes.** La biblioteca se organiza por pistas, géneros, carpetas, favoritos y más escuchadas.

---

## Arquitectura técnica

### Stack
- **Kotlin** + **Jetpack Compose** (UI declarativa)
- **Material 3** con una paleta oscura personalizada
- **ExoPlayer** (Media3) para reproducción, gestión de audio focus y bloqueo de CPU durante la reproducción
- **Room** para metadatos (favoritos, play count, título y género personalizados) — versión 3, con migraciones 1→2 y 2→3
- **Coroutines + Flow** para estado reactivo

### Estructura de paquetes
```
com.jesus.audioclean/
├── player/           # MediaPlayerService, PlayerViewModel, PlayerState
├── data/             # modelos, repositorio, escáner, Room, normalizadores
├── ui/               # Compose: SongsScreen, MiniPlayer, tema, navegación
└── util/             # BluetoothHelper
```

### Notificación única (sin spam)
- Una sola notificación MediaStyle con ID fijo
- Solo se actualiza cuando cambia la canción o play/pause
- Sin vibración, sin sonido, sin alertas repetidas (`setOnlyAlertOnce`)
- Se elimina al cerrar el servicio

### Formatos de audio
mp3, wav, ogg, m4a, flac, aac, opus y mka (los que ExoPlayer reproduce y MediaStore indexa como música).

---

## Permisos

- `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` – lectura de canciones
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` – reproducción en segundo plano
- `WAKE_LOCK` – mantiene el procesador activo mientras suena la música con la pantalla apagada
- `POST_NOTIFICATIONS` – notificación de reproducción
- `BLUETOOTH_CONNECT` – estado de conexión Bluetooth (Android 12+)
- `WRITE_EXTERNAL_STORAGE` (solo hasta API 28) – borrado de archivos en Android 9 o anterior

---

## Requisitos

- Android 7.0 (API 24) o superior
- Target: API 36

---

## Cómo ejecutar

1. Clonar o abrir el proyecto en Android Studio
2. Conectar un dispositivo o iniciar un emulador
3. Ejecutar `./gradlew assembleDebug` o usar Run en el IDE

## Tests y CI

- Tests unitarios: `./gradlew testDebugUnitTest` (normalizadores de título/género, ordenamiento, formatos del escáner, normalizador de volumen, géneros)
- Integración continua: el workflow `.github/workflows/android.yml` (`assembleDebug` + `testDebugUnitTest` en cada push/PR a `main`) está preparado, pero no se pudo subir con el token actual de GitHub (exige el permiso `workflow`); hay que añadirlo desde la web de GitHub con ese archivo.

---

*AudioClean — Tu música, tu manera*
