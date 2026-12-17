package com.librarium.reader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

private val forest = Color(0xFF173D34)
private val cream = Color(0xFFF6F2E9)
private val gold = Color(0xFFD0A866)
private val walnut = Color(0xFF775439)

data class Book(
    val uri: Uri, val title: String, val author: String, val series: String,
    val category: String, val order: String, val fileName: String, val coverPath: String = ""
)

class MainActivity : ComponentActivity() {
    private val books = mutableStateListOf<Book>()
    private var folder by mutableStateOf<Uri?>(null)
    private var reading by mutableStateOf<Book?>(null)
    private var notice by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        folder = getSharedPreferences("librarium", MODE_PRIVATE).getString("folder", null)?.let(Uri::parse)
        folder?.let { scan(it) }
        setContent {
            val chooser = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                if (uri != null) {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    folder = uri
                    getSharedPreferences("librarium", MODE_PRIVATE).edit().putString("folder", uri.toString()).apply()
                    scan(uri)
                }
            }
            MaterialTheme(colorScheme = lightColorScheme(primary = forest, background = cream, surface = cream)) {
                LibraryScreen(
                    books = books, hasFolder = folder != null, notice = notice,
                    chooseFolder = { chooser.launch(null) },
                    refresh = { folder?.let(::scan) }, openBook = { book -> startActivity(Intent(this, EpubReaderActivity::class.java).putExtra("uri", book.uri.toString()).putExtra("title", book.title)) }, saveBook = ::saveMetadata
                )
            }
        }
    }

    private fun scan(root: Uri) {
        books.clear()
        notice = "Explorando biblioteca…"
        Thread {
            try {
                val found = mutableListOf<Book>()
                fun walk(node: DocumentFile) {
                    for (entry in node.listFiles()) {
                        if (entry.isDirectory) walk(entry)
                        else if (entry.isFile && entry.name?.endsWith(".epub", true) == true) {
                            val name = entry.name ?: "Sin título.epub"
                            val parsed = parseBook(entry.uri, name)
                            val prefs = getSharedPreferences("librarium", MODE_PRIVATE)
                            found += parsed.copy(
                                title = prefs.getString("title:" + parsed.uri, parsed.title) ?: parsed.title,
                                author = prefs.getString("author:" + parsed.uri, parsed.author) ?: parsed.author,
                                series = prefs.getString("series:" + parsed.uri, parsed.series) ?: parsed.series,
                                category = prefs.getString("category:" + parsed.uri, parsed.category) ?: parsed.category
                            )
                        }
                    }
                }
                DocumentFile.fromTreeUri(this, root)?.let(::walk)
                runOnUiThread {
                    books.addAll(found.sortedWith(compareBy({ it.author.lowercase() }, { it.series.lowercase() }, { it.order }, { it.title.lowercase() })))
                    notice = "${books.size} libros encontrados"
                }
            } catch (e: Exception) {
                runOnUiThread { notice = "No se pudo explorar la carpeta: ${e.message}" }
            }
        }.start()
    }

    private fun saveMetadata(book: Book, title: String, author: String, series: String, category: String) {
        getSharedPreferences("librarium", MODE_PRIVATE).edit()
            .putString("title:" + book.uri, title).putString("author:" + book.uri, author)
            .putString("series:" + book.uri, series).putString("category:" + book.uri, category).apply()
        folder?.let(::scan)
    }
    private fun parseBook(uri: Uri, filename: String): Book {
        var title = filename.removeSuffix(".epub")
        var author = "Autor desconocido"
        var series = ""
        var category = "Sin categoría"
        var number = ""
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val zip = ZipInputStream(stream)
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.endsWith(".opf", ignoreCase = true)) {
                        val factory = DocumentBuilderFactory.newInstance()
                        factory.isNamespaceAware = true
                        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                        factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
                        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                        val document = factory.newDocumentBuilder().parse(zip)
                        fun text(tag: String): String? = document.getElementsByTagNameNS("*", tag).item(0)?.textContent?.trim()?.takeIf { it.isNotBlank() }
                        title = text("title") ?: title
                        author = text("creator") ?: author
                        category = text("subject") ?: category
                        val meta = document.getElementsByTagNameNS("*", "meta")
                        val refinements = mutableMapOf<String, String>()
                        for (i in 0 until meta.length) {
                            val m = meta.item(i)
                            val a = m.attributes ?: continue
                            val key = a.getNamedItem("name")?.nodeValue ?: a.getNamedItem("property")?.nodeValue ?: ""
                            val value = a.getNamedItem("content")?.nodeValue ?: m.textContent?.trim().orEmpty()
                            when (key) {
                                "calibre:series" -> series = value
                                "calibre:series_index" -> number = value
                                "belongs-to-collection" -> series = value
                                "group-position" -> number = value
                            }
                        }
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
                zip.close()
            }
        } catch (_: Exception) {
            // An EPUB with broken metadata remains accessible by file name.
        }
        val cover = runCatching { CoverStore.extract(this, uri, title, author) }.getOrDefault("")
        return Book(uri, title, author, series, category, number, filename, cover)
    }
}

@Composable
private fun LibraryScreen(books: List<Book>, hasFolder: Boolean, notice: String, chooseFolder: () -> Unit, refresh: () -> Unit, openBook: (Book) -> Unit, saveBook: (Book, String, String, String, String) -> Unit) {
    var tab by remember { mutableStateOf("Estantería") }
    var search by remember { mutableStateOf("") }
    var editBook by remember { mutableStateOf<Book?>(null) }
    val filtered = books.filter { search.isBlank() || listOf(it.title, it.author, it.series, it.category).any { field -> field.contains(search, ignoreCase = true) } }
    Column(Modifier.fillMaxSize().background(cream).padding(16.dp)) {
        Text("LIBRARIUM", color = forest, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 24.sp)
        Text("Tu biblioteca, tu universo.", color = walnut, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = chooseFolder, colors = ButtonDefaults.buttonColors(containerColor = forest)) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(5.dp)); Text(if (hasFolder) "Cambiar carpeta" else "Elegir carpeta") }
            if (hasFolder) OutlinedButton(onClick = refresh) { Icon(Icons.Default.Refresh, null); Text("Actualizar") }
        }
        if (notice.isNotBlank()) Text(notice, color = walnut, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Buscar título, autor o saga") }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, null) })
        Spacer(Modifier.height(10.dp))
        ScrollableTabRow(selectedTabIndex = listOf("Estantería", "Autores", "Sagas", "Categorías").indexOf(tab), edgePadding = 0.dp, containerColor = cream) {
            listOf("Estantería", "Autores", "Sagas", "Categorías").forEach { name -> Tab(selected = tab == name, onClick = { tab = name }, text = { Text(name) }) }
        }
        if (books.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (hasFolder) "No hay EPUB en la carpeta seleccionada." else "Selecciona una carpeta para crear tu biblioteca.", color = forest)
            }
        } else if (tab == "Estantería") {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 18.dp)) {
                items(filtered.chunked(3)) { row ->
                    Row(Modifier.fillMaxWidth().background(Color(0xFFEDE4D6)).padding(horizontal = 10.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { book -> BookSpine(book, Modifier.weight(1f), { openBook(book) }, { editBook = book }) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Box(Modifier.fillMaxWidth().height(9.dp).background(walnut))
                    Spacer(Modifier.height(18.dp))
                }
            }
        } else {
            val groups = filtered.groupBy { when (tab) { "Autores" -> it.author; "Sagas" -> it.series.ifBlank { "Sin saga" }; else -> it.category } }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
            LazyColumn {
                groups.forEach { (key, collection) ->
                    item { Text(key, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp), color = forest, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                    items(collection) { book ->
                        ListItem(headlineContent = { Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }, supportingContent = { Text("${book.author} · ${book.series.ifBlank { book.category }}") }, leadingContent = { Icon(Icons.Default.MenuBook, null, tint = walnut) }, modifier = Modifier.clickable { openBook(book) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
    editBook?.let { book ->
        var title by remember(book) { mutableStateOf(book.title) }
        var author by remember(book) { mutableStateOf(book.author) }
        var series by remember(book) { mutableStateOf(book.series) }
        var category by remember(book) { mutableStateOf(book.category) }
        AlertDialog(onDismissRequest = { editBook = null }, title = { Text("Editar datos del libro") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(author, { author = it }, label = { Text("Autor") }, singleLine = true)
                OutlinedTextField(series, { series = it }, label = { Text("Saga") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Categoría") }, singleLine = true)
            } },
            confirmButton = { TextButton(onClick = { saveBook(book, title, author, series, category); editBook = null }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { editBook = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun BookSpine(book: Book, modifier: Modifier, onClick: () -> Unit, onEdit: () -> Unit) {
    val colors = listOf(Color(0xFF456A65), Color(0xFF9E7653), Color(0xFF685B82), Color(0xFF846D48), Color(0xFF3E5C72))
    val color = colors[(book.title.hashCode().toLong().let { kotlin.math.abs(it) } % colors.size).toInt()]
    Box(modifier.height(144.dp).background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        if (book.coverPath.isNotBlank()) {
            val bitmap = remember(book.coverPath) { runCatching { android.graphics.BitmapFactory.decodeFile(book.coverPath)?.asImageBitmap() }.getOrNull() }
            if (bitmap != null) androidx.compose.foundation.Image(bitmap, book.title, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
        IconButton(onClick = onEdit, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Default.Edit, "Editar datos", tint = Color.White) }
        Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(book.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 5, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Text(book.author, color = Color.White.copy(alpha = .8f), fontSize = 9.sp, maxLines = 2)
        }
    }
}

@Composable
private fun ReaderScreen(book: Book, back: () -> Unit, openStream: (Uri) -> java.io.InputStream?) {
    var message by remember { mutableStateOf("El motor de lectura EPUB se integrará en la siguiente etapa.") }
    Column(Modifier.fillMaxSize().background(cream).padding(20.dp)) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
        Spacer(Modifier.height(40.dp))
        Text(book.title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = forest)
        Text(book.author, color = walnut)
        if (book.series.isNotBlank()) Text("${book.series} ${book.order}", color = walnut)
        Spacer(Modifier.height(30.dp))
        Text(message, color = forest)
        Spacer(Modifier.height(16.dp))
        Text("Archivo: ${book.fileName}", fontSize = 12.sp, color = walnut)
    }
}
