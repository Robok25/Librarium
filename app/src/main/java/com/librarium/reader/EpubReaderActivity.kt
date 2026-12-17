package com.librarium.reader

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commitNow
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.readium.r2.navigator.Navigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.publication.Locator
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import java.io.File

class EpubReaderActivity : FragmentActivity() {
    private var progressJob: kotlinx.coroutines.Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = Uri.parse(intent.getStringExtra("uri") ?: run { finish(); return })
        val title = intent.getStringExtra("title") ?: "Librarium"
        val prefs = getSharedPreferences("librarium", MODE_PRIVATE)
        val progressKey = "progress:" + uri.toString()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(android.graphics.Color.rgb(246, 242, 233)) }
        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(12, 12, 16, 12) }
        val back = TextView(this).apply { text = "‹"; textSize = 32f; setPadding(8, 0, 20, 0); setTextColor(android.graphics.Color.rgb(23, 61, 52)); setOnClickListener { finish() } }
        val label = TextView(this).apply { text = title; textSize = 18f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor(android.graphics.Color.rgb(23, 61, 52)) }
        toolbar.addView(back); toolbar.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
        val host = FrameLayout(this).apply { id = View.generateViewId() }
        root.addView(toolbar); root.addView(host, LinearLayout.LayoutParams(-1, 0, 1f)); setContentView(root)
        if (savedInstanceState != null) { supportFragmentManager.fragmentFactory = EpubNavigatorFragment.createDummyFactory(); return }
        lifecycleScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    File(cacheDir, "reading.epub").also { f -> contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use(input::copyTo) } ?: error("No se pudo leer el archivo seleccionado") }
                }
                val publication = withContext(Dispatchers.IO) {
                    val httpClient = DefaultHttpClient(); val retriever = AssetRetriever(contentResolver, httpClient)
                    val parser = DefaultPublicationParser(this@EpubReaderActivity, httpClient, retriever, null)
                    val asset = retriever.retrieve(file).getOrElse { throw IllegalStateException(it.message) }
                    PublicationOpener(parser).open(asset, allowUserInteraction = true).getOrElse { throw IllegalStateException(it.message) }
                }
                val saved = prefs.getString(progressKey, null)?.let { runCatching { Locator.fromJSON(JSONObject(it)) }.getOrNull() }
                supportFragmentManager.fragmentFactory = EpubNavigatorFactory(publication).createFragmentFactory(initialLocator = saved)
                supportFragmentManager.commitNow { add(host.id, EpubNavigatorFragment::class.java, Bundle(), "epub-reader") }
                val navigator = supportFragmentManager.findFragmentByTag("epub-reader") as? Navigator
                if (navigator != null) progressJob = lifecycleScope.launch {
                    navigator.currentLocator.collect { locator -> prefs.edit().putString(progressKey, locator.toJSON().toString()).apply() }
                }
            } catch (e: Exception) {
                root.addView(TextView(this@EpubReaderActivity).apply { text = "No se pudo abrir este EPUB.\n\n${e.message ?: "Comprueba que el archivo no esté dañado o protegido."}"; textSize = 16f; gravity = Gravity.CENTER; setPadding(24, 24, 24, 24); setTextColor(android.graphics.Color.rgb(23, 61, 52)) })
            }
        }
    }
    override fun onDestroy() { progressJob?.cancel(); super.onDestroy() }
}
