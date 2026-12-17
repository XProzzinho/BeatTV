package com.geanalves.simulplay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import org.json.JSONArray
import java.io.File
import java.util.concurrent.Executors

/**
 * Anúncio por cima de tudo enquanto a próxima música carrega.
 * Só sai quando o vídeo novo já está passando de verdade (assim não aparece tela preta nem o YouTube carregando).
 */
class Anuncio(ctx: Context) : FrameLayout(ctx) {
    private val ui = Handler(Looper.getMainLooper())
    private val rede = Executors.newSingleThreadExecutor()
    private val pasta = File(ctx.cacheDir, "anuncios").apply { mkdirs() }
    private val img = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private var atual = ""
    private var limite = 0L
    val naTela: Boolean get() = visibility == View.VISIBLE

    init {
        setBackgroundColor(Color.BLACK)
        visibility = View.GONE
        addView(img, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun valido(id: String) = id.isNotEmpty() && id.all { it.isLetterOrDigit() }

    /** baixa do celular uma vez só e guarda */
    private fun baixa(host: String, id: String): File? {
        val f = File(pasta, id)
        if (f.isFile) return f
        return try {
            val c = java.net.URL("http://$host:${Proto.HTTP_PORT}/anuncio/$id").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 4000; c.readTimeout = 8000
            val tmp = File(pasta, "$id.tmp")
            try { c.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } } } finally { c.disconnect() }
            if (tmp.renameTo(f)) f else null
        } catch (_: Exception) { null }
    }

    /** a lista do celular: baixa as novas e apaga as que saíram */
    fun prepara(host: String, ids: JSONArray) {
        val l = (0 until ids.length()).map { ids.optString(it) }.filter { valido(it) }
        rede.execute {
            pasta.listFiles()?.forEach { if (it.name !in l) it.delete() }
            l.forEach { baixa(host, it) }
        }
    }

    fun mostra(host: String, id: String, ms: Long) {
        if (!valido(id)) return
        atual = id
        // segurança: se o vídeo não começar nunca, o anúncio não fica preso na tela
        limite = SystemClock.elapsedRealtime() + ms + 20_000
        img.setImageDrawable(null)
        visibility = View.VISIBLE
        rede.execute {
            val b = baixa(host, id)?.let { le(it) }
            ui.post { if (atual == id && naTela && b != null) img.setImageBitmap(b) }
        }
    }

    private fun le(f: File): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / s > 2560) s *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
    } catch (_: Throwable) { null }

    /** chamado o tempo todo: sai quando a música começou de verdade */
    fun confere(tocando: Boolean) { if (naTela && (tocando || SystemClock.elapsedRealtime() > limite)) some() }

    fun some() { atual = ""; visibility = View.GONE; img.setImageDrawable(null) }
}
