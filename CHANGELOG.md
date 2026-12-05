# Changelog

Todos los cambios relevantes de AudioClean se documentan aquí. El formato sigue
[Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa
[Versionado Semántico](https://semver.org/lang/es/).

## [No publicado]

### Añadido

- Exportación de esquemas de Room (`app/schemas`) para revisar cada versión de
  la base de datos y poder escribir pruebas de migración.
- Firma de release opcional mediante variables de entorno
  (`RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
  `RELEASE_KEY_PASSWORD`).
- Workflow de release: una etiqueta `v*` compila el APK y crea la release.
- Workflow de envío del grafo de dependencias a GitHub.
- Dependabot para Gradle y GitHub Actions.
- Plantillas de issues (error y mejora) y de pull request.
- Guía de contribución, changelog y reglas de editor (`.editorconfig`).
- Pruebas unitarias del estado del reproductor, del ciclo de repetición y de los
  textos de reserva de las canciones.
- Android Lint en la integración continua, con reporte publicado como artefacto.
- Icono monocromático para los iconos temáticos de Android 13 y superior.

### Corregido

- Con "Repetir todo" activo, la última pista de la cola no indicaba que existía
  una siguiente canción.
- La app pedía `BLUETOOTH_CONNECT` al arrancar; ahora solo se solicita al usar
  la función de Bluetooth.
- El tema claro del sistema provocaba un destello blanco al abrir la app; ahora
  la ventana usa el mismo fondo oscuro que Compose desde el primer fotograma.
- El README indicaba un workflow inexistente y daba por pendiente una CI que ya
  estaba subida.
- Indentación del listener de reproducción en `MediaPlayerService`.
- Etiqueta redundante en la actividad principal del manifiesto.

### Eliminado

- Prueba de ejemplo de la plantilla de Android Studio (`ExampleUnitTest`).
- Colores y vectores de la plantilla que no se usaban.

## [1.0.0] - 2026-11-28

### Añadido

- Biblioteca local por pistas, más escuchadas, géneros, carpetas y favoritos.
- Selector de orden persistente: título A-Z/Z-A, artista, álbum, fecha y
  reproducciones.
- Búsqueda por título, artista, álbum o género.
- Título y género personalizados por canción, sin modificar el archivo.
- Eliminación con doble confirmación y limpieza de metadatos.
- Reproducción en segundo plano con MediaSession y notificación única.
- Persistencia de cola, posición, aleatorio y repetición.
- Potenciador de audio: ganancia, presets de ecualización y graves.
- Manejo de errores de reproducción con salto automático a la siguiente pista.

[No publicado]: https://github.com/jediazl/AudioClean/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/jediazl/AudioClean/releases/tag/v1.0.0
