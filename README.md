# Librarium 📚

Aplicación Android en español para organizar y leer EPUB en una biblioteca local.

## Funciones

- Escanea una carpeta elegida por el usuario y sus subcarpetas buscando EPUB.
- Ordena y filtra por autor, saga y categoría a partir de metadatos del libro.
- Extrae las portadas incluidas en el EPUB; si no hay portada, intenta obtenerla de Google Books y la guarda en el teléfono.
- Presenta los libros en una estantería visual y en listas agrupadas.
- Abre EPUB mediante Readium, con navegación de lectura compatible con EPUB 2 y EPUB 3.
- Conserva la carpeta seleccionada entre aperturas. Los archivos originales no se modifican.
- Funciona sin conexión para libros y portadas ya almacenados; la consulta de portadas externas requiere internet.

## Compilar e instalar

Abre **Actions → Android APK**, descarga `librarium-debug-apk`, descomprime el archivo y ejecuta `app-debug.apk` en Android.

## Alcance actual

La organización por saga/categoría depende de que el archivo EPUB incluya esos datos; en esta versión los metadatos incompletos pueden aparecer como «Sin saga» o «Sin categoría». No se incluye edición manual todavía. La compilación automatizada debe finalizar correctamente antes de instalar esta revisión. Las funciones de marcadores, personalización, progreso persistente y respaldo aún no están integradas.

Readium da soporte a EPUB, pero EPUB con DRM comercial propietario puede no abrirse. Las portadas faltantes se buscan por título y autor en Google Books; un resultado externo puede no coincidir exactamente y la búsqueda no se realiza si el teléfono está sin conexión.

## Tecnología

Kotlin · Jetpack Compose · Readium Kotlin Toolkit · Android Storage Access Framework · GitHub Actions.
