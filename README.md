# AudioClean

**Reproductor de música local para Android** con interfaz moderna, tema oscuro y reproducción en segundo plano.

---

## Descripción del proyecto

AudioClean es una aplicación de música que reproduce archivos locales del dispositivo. Escanea la biblioteca musical del usuario (MediaStore), organiza las canciones por pistas, reproducciones más escuchadas, géneros y carpetas, y las reproduce con un reproductor integrado que funciona en segundo plano.

### Características principales

| Función | Descripción |
|--------|-------------|
| **Biblioteca musical** | Escaneo de canciones locales con vista por Pistas, Más escuchadas, Géneros, Carpetas y Favoritos |
| **Búsqueda** | Filtrado por título, artista, álbum o género |
| **Reproducción en segundo plano** | El servicio sigue activo al salir de la app o apagar la pantalla |
| **Controles externos** | Pantalla de bloqueo, auriculares Bluetooth, controles en la barra de notificaciones |
| **Persistencia** | Cola, posición, reproducción aleatoria y repetición guardadas; reanuda tras reinicio del servicio |
| **Reproductor ampliado** | Portada grande, barra de progreso, favoritos y controles completos |
| **Favoritos y estadísticas** | Marcar canciones favoritas y consultar el contador de reproducciones |
| **Más escuchadas** | Clasificación automática según las veces que se ha reproducido cada pista |
| **Tema oscuro** | Interfaz elegante con colores Material 3, animaciones y estados vacíos con acciones |
| **Acceso rápido a Bluetooth** | Menú superior para abrir la configuración de dispositivos |
| **Potenciador de audio** | Ganancia de volumen, perfiles de ecualización y refuerzo configurable de graves |

---

## Arquitectura técnica

### Stack
- **Kotlin** + **Jetpack Compose** (UI declarativa)
- **Material 3** con una paleta oscura personalizada
- **ExoPlayer** (Media3) para reproducción, gestión de audio focus y bloqueo de CPU durante la reproducción
- **Room** para metadatos (favoritos, play count)
- **Coroutines + Flow** para estado reactivo

### Estructura de paquetes
```
com.jesus.audioclean/
├── player/           # MediaPlayerService, PlayerViewModel, PlayerState
├── data/             # modelos, repositorio, escáner, Room
├── ui/               # Compose: SongsScreen, MiniPlayer, tema, navegación
└── util/             # BluetoothHelper
```

### Notificación única (sin spam)
- Una sola notificación MediaStyle con ID fijo
- Solo se actualiza cuando cambia la canción o play/pause
- Sin vibración, sin sonido, sin alertas repetidas (`setOnlyAlertOnce`)
- Se elimina al cerrar el servicio

---

## Permisos

- `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` – lectura de canciones
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` – reproducción en segundo plano
- `WAKE_LOCK` – mantiene el procesador activo mientras suena la música con la pantalla apagada
- `POST_NOTIFICATIONS` – notificación de reproducción
- `BLUETOOTH_CONNECT` – estado de conexión Bluetooth (Android 12+)

---

## Requisitos

- Android 7.0 (API 24) o superior
- Target: API 36

---

## Cómo ejecutar

1. Clonar o abrir el proyecto en Android Studio
2. Conectar un dispositivo o iniciar un emulador
3. Ejecutar `./gradlew assembleDebug` o usar Run en el IDE

---

*AudioClean — Tu música, tu manera*
