# Librarium 📚

Aplicación Android en español para organizar y leer EPUB en una biblioteca local.

## Incluye

- Escaneo recursivo de una carpeta elegida por el usuario; la selección se conserva entre aperturas.
- Biblioteca visual tipo estantería y listas agrupadas por autor, saga y categoría.
- Búsqueda por título, autor, saga y categoría; edición local de esos metadatos cuando el EPUB no los trae.
- Lectura EPUB 2 y EPUB 3 con Readium. El progreso se guarda automáticamente por libro y se restaura al abrirlo de nuevo.
- Portadas extraídas del EPUB. Si no incluye una, intenta buscarlas en Google Books y guarda la imagen localmente.
- Los archivos originales no se modifican y los libros locales se leen sin conexión.

## Instalar la APK

Abre **Actions → Android APK**, entra a la ejecución exitosa más reciente, descarga el artefacto `librarium-debug-apk`, descomprímelo e instala `app-debug.apk` en Android. Android podría pedir autorización para instalar aplicaciones de esta fuente.

## Consideraciones

- La organización automática depende de los metadatos integrados; se pueden corregir desde el botón de edición del libro.
- Las portadas externas requieren internet y pueden no coincidir exactamente. Si falla la búsqueda, la app muestra el libro con una cubierta de color.
- EPUB protegidos con DRM comercial podrían no abrirse.
- Ajustes de tipografía/tema, marcadores y sincronización en la nube no están incluidos en esta versión.

## Tecnología

Kotlin · Jetpack Compose · Readium Kotlin Toolkit · Android Storage Access Framework · GitHub Actions.
