package com.librarium.reader

import android.content.Context
import android.net.Uri
import org.w3c.dom.Element
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

object CoverStore {
    fun extract(context: Context, uri: Uri, title: String, author: String): String = runCatching {
        val key = MessageDigest.getInstance("SHA-256").digest(uri.toString().toByteArray()).joinToString("") { "%02x".format(it) }
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val cached = dir.listFiles()?.firstOrNull { it.name.startsWith(key) }
        if (cached != null && cached.length() > 0) return cached.absolutePath
        val temp = File.createTempFile("cover_", ".epub", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input -> temp.outputStream().use { input.copyTo(it) } } ?: return ""
            ZipFile(temp).use { zip ->
                val container = zip.getEntry("META-INF/container.xml") ?: return@use
                val factory = DocumentBuilderFactory.newInstance().apply {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                    setFeature("http://xml.org/sax/features/external-general-entities", false)
                    setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                }
                val containerDoc = factory.newDocumentBuilder().parse(zip.getInputStream(container))
                val root = containerDoc.getElementsByTagNameNS("*", "rootfile").item(0) as? Element ?: return@use
                val opfPath = root.getAttribute("full-path")
                val opfEntry = zip.getEntry(opfPath) ?: return@use
                val opf = factory.newDocumentBuilder().parse(zip.getInputStream(opfEntry))
                val items = opf.getElementsByTagNameNS("*", "item")
                var href = ""
                var coverId = ""
                for (i in 0 until items.length) {
                    val item = items.item(i) as? Element ?: continue
                    if (item.getAttribute("properties").split(" ").contains("cover-image")) {
                        href = item.getAttribute("href"); coverId = item.getAttribute("id"); break
                    }
                }
                if (href.isBlank()) {
                    val metas = opf.getElementsByTagNameNS("*", "meta")
                    for (i in 0 until metas.length) {
                        val meta = metas.item(i) as? Element ?: continue
                        if (meta.getAttribute("name") == "cover") coverId = meta.getAttribute("content")
                    }
                    for (i in 0 until items.length) {
                        val item = items.item(i) as? Element ?: continue
                        if (item.getAttribute("id") == coverId) { href = item.getAttribute("href"); break }
                    }
                }
                if (href.isBlank()) return@use
                val base = opfPath.substringBeforeLast("/", "")
                val path = (if (base.isBlank()) href else "$base/$href").split("/").fold(mutableListOf<String>()) { parts, part ->
                    when (part) { "", "." -> Unit; ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex); else -> parts.add(part) }; parts
                }.joinToString("/")
                val entry = zip.getEntry(path) ?: return@use
                if (entry.size > 20_000_000) return@use
                val ext = entry.name.substringAfterLast('.', "jpg").take(5)
                val output = File(dir, "$key.$ext")
                zip.getInputStream(entry).use { input -> output.outputStream().use { input.copyTo(it) } }
                if (output.length() > 0) return output.absolutePath
            }
            // If the EPUB has no cover, try Google Books and keep the result only on-device.
            runCatching {
                val q = URLEncoder.encode("intitle:$title inauthor:$author", "UTF-8")
                val connection = URL("https://www.googleapis.com/books/v1/volumes?q=$q&maxResults=1&fields=items(volumeInfo/imageLinks)").openConnection() as HttpURLConnection
                connection.connectTimeout = 5000; connection.readTimeout = 5000
                val json = connection.inputStream.bufferedReader().use { it.readText() }; connection.disconnect()
                val imageUrl = JSONObject(json).optJSONArray("items")?.optJSONObject(0)?.optJSONObject("volumeInfo")?.optJSONObject("imageLinks")?.optString("thumbnail")?.takeIf { it.isNotBlank() }?.replace("\\u0026", "&")?.replace("http://", "https://") ?: return@runCatching ""
                val image = URL(imageUrl).openConnection() as HttpURLConnection
                image.connectTimeout = 5000; image.readTimeout = 5000
                val output = File(dir, "$key.jpg")
                image.inputStream.use { input -> FileOutputStream(output).use { input.copyTo(it) } }; image.disconnect()
                if (output.length() > 0) output.absolutePath else ""
            }.getOrDefault("")
        } finally { temp.delete() }
    }.getOrDefault("")
}