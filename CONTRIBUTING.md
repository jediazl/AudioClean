# Cómo contribuir a AudioClean

Gracias por querer mejorar AudioClean. Esta guía resume lo necesario para que
un cambio se pueda revisar y fusionar sin idas y vueltas.

## Antes de empezar

- Busca en los issues abiertos y cerrados: puede que el tema ya esté discutido.
- Para cambios grandes (nuevas pestañas, rediseños, nuevas dependencias), abre
  primero un issue para acordar el enfoque.
- AudioClean es una app **local**: no se aceptan funciones que requieran
  cuentas, servidores o enviar datos del usuario.

## Preparar el entorno

Requisitos: JDK 17, Android SDK (API 36) y un dispositivo o emulador con
Android 7.0 o superior.

```bash
git clone https://github.com/jediazl/AudioClean.git
cd AudioClean
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Android Studio detecta el proyecto y crea `local.properties` automáticamente.
Ese archivo no se sube nunca al repositorio.

## Estilo de código

- Kotlin oficial (`kotlin.code.style=official`), 4 espacios y sin tabulaciones.
- Respeta el `.editorconfig` del repositorio.
- Nombres de clases y funciones en inglés, textos visibles en español.
- Comenta el **por qué** de una decisión no obvia, no el **qué** hace la línea.
- Sin imports sin usar, sin código comentado y sin `TODO` sin issue asociado.
- Los textos de la interfaz nuevos deberían poder moverse a `strings.xml` en el
  futuro: evita concatenaciones raras y usa recursos cuando sea posible.

## Pruebas

- La lógica pura (normalizadores, orden, modelos) va en `app/src/test` y debe
  poder ejecutarse sin dispositivo.
- Si cambias comportamiento existente, añade o actualiza su prueba.
- Antes de enviar:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

- Si el cambio toca la interfaz o el servicio de reproducción, pruébalo en un
  dispositivo real: indica modelo y versión de Android en el pull request.

## Commits

- Mensajes cortos en español, en imperativo y con la intención del cambio:
  `Corrige el salto al final de la cola`, `Añade orden por fecha`.
- Un commit por cambio lógico; evita mezclar refactor y funcionalidad.
- No incluyas archivos generados (`build/`, `.gradle/`, `local.properties`).

## Pull requests

1. Crea una rama descriptiva: `fix/repeat-all-ultima-pista`,
   `feat/caratulas-album`.
2. Rellena la plantilla del pull request: qué cambia, por qué y cómo se probó.
3. Asegúrate de que la CI pasa en verde (compilación, pruebas y lint).
4. Si cambia la interfaz, adjunta capturas de antes y después.

## Reportar errores

Usa la plantilla **Reportar un error**. Incluye pasos para reproducirlo,
dispositivo, versión de Android y, si puedes, el log:

```bash
adb logcat | grep com.jesus.audioclean
```

## Seguridad y privacidad

- No subas claves de firma, tokens ni archivos `local.properties`.
- No añadas permisos nuevos sin explicar en el pull request para qué sirven y
  cuándo se piden al usuario.
- No añadas dependencias que rastreen o envíen datos a terceros.
