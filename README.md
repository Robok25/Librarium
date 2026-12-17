# Librarium 📚

Lector y biblioteca personal de EPUB para Android. Interfaz en español, sin cuentas, sin anuncios y sin conexión obligatoria.

## Primera etapa (0.1.0)

- Selector de carpeta con permisos persistentes de Android.
- Exploración recursiva de archivos EPUB.
- Lectura local de metadatos OPF (título, autor, categoría y saga cuando están disponibles).
- Estantería decorativa y vistas agrupadas por autor, saga y categoría.
- Búsqueda y actualización manual de biblioteca.
- Compilación de APK debug por GitHub Actions.

**Importante:** la pantalla de lectura todavía es un marcador de posición. Esta etapa valida importación y biblioteca; no es un lector EPUB funcional aún. Portadas, caché de catálogo, progreso y motor Readium se integrarán después. Algunos archivos sin metadatos de saga se clasificarán como «Sin saga».

## APK

Abre la pestaña **Actions**, selecciona **Android APK** y descarga el artefacto `librarium-debug-apk` de una ejecución exitosa. Extrae el ZIP y abre `app-debug.apk` en Android.

## Tecnología

Android nativo · Kotlin · Jetpack Compose · Storage Access Framework. Sin permisos invasivos de almacenamiento.

## Siguientes etapas

1. Incorporar motor Readium para lectura, índice y progreso.
2. Extraer portadas, cachear metadatos y reconocer sagas EPUB 3/Calibre con refinamientos.
3. Personalización de temas, tipografía, marcadores, notas y estadísticas.
