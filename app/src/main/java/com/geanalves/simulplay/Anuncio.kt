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
 * Anúncio por cima de tudo na passagem de uma música pra outra, com a música tocando por baixo.
 * Fica o tempo combinado e só sai quando o vídeo novo já está passando de verdade (não aparece tela preta nem o YouTube carregando).
 * Durante o vídeo, o [canto] mostra um anúncio pequeno em cima, à esquerda, de tempo em tempo.
 */
class Anuncio(ctx: Context) : FrameLayout(ctx) {
    private val ui = Handler(Looper.getMainLooper())
    private val rede = Executors.newSingleThreadExecutor()
    private val pasta = File(ctx.cacheDir, "anuncios").apply { mkdirs() }
    private val img = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private val fundo = View(ctx)
    /** lugar da barra da próxima música, por cima do anúncio */
    val barra = FrameLayout(ctx)
    /** o anúncio saiu da tela */
    var aoSair: (() -> Unit)? = null
    private var atual = ""
    private var limite = 0L
    private var minimo = 0L
    @Volatile private var lista: List<String> = emptyList()   // os do canto do vídeo
    val naTela: Boolean get() = visibility == View.VISIBLE

    init {
        setBackgroundColor(Color.rgb(8, 6, 20))   // a cor da barra
        visibility = View.GONE
        addView(fundo, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(img, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(barra, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** com a barra embaixo, o anúncio fica inteiro em cima dela (ela não tampa o telefone nem o QR code dele) */
    private fun acertaBarra() {
        val b = barra.getChildAt(0)
        // o comecinho da barra é só um degradê transparente: emenda por cima do anúncio
        val h = if (b != null && b.visibility == View.VISIBLE) (b.height - 24 * resources.displayMetrics.density).toInt().coerceAtLeast(0) else 0
        for (v in listOf(img, fundo)) {
            val lp = v.layoutParams as LayoutParams
            if (lp.bottomMargin != h) { lp.bottomMargin = h; v.layoutParams = lp }
        }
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

    /** a lista do celular: baixa as novas e apaga as que saíram. cantos = as pequenas (BeatPlay antigo não manda: usa todas) */
    // ---------------------------------------------------------------- vídeo do SoundMusic (animação com o QR do link)
    @Volatile var promoLink = ""
    private var promoWeb: android.webkit.WebView? = null
    private fun qrData(texto: String): String = try {
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(texto, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
            mapOf(com.google.zxing.EncodeHintType.MARGIN to 1, com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M))
        val n = m.width; val k = maxOf(1, 600 / n)
        val b = Bitmap.createBitmap(n * k, n * k, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b); c.drawColor(Color.WHITE)
        val p = android.graphics.Paint().apply { color = Color.rgb(11, 20, 48) }
        for (y in 0 until n) for (x in 0 until n) if (m.get(x, y)) c.drawRect((x * k).toFloat(), (y * k).toFloat(), ((x + 1) * k).toFloat(), ((y + 1) * k).toFloat(), p)
        val o = java.io.ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.PNG, 100, o)
        "data:image/png;base64," + android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP)
    } catch (_: Throwable) { "" }
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private fun mostraPromo() {
        val link = promoLink
        val w = promoWeb ?: criaPromo() ?: return
        w.visibility = View.VISIBLE
        w.evaluateJavascript("setQr('${qrData(link)}');recomeca();", null)
    }
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private fun criaPromo(): android.webkit.WebView? {
        return try {
            android.webkit.WebView(context).apply {
                settings.javaScriptEnabled = true; isFocusable = false; setBackgroundColor(Color.rgb(5, 7, 13))
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun onPageFinished(v: android.webkit.WebView?, u: String?) { v?.evaluateJavascript("setQr('${qrData(promoLink)}');", null) }
                }
                loadUrl("file:///android_asset/promo/promo.html")
            }.also { promoWeb = it; addView(it, indexOfChild(barra), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)) }
        } catch (_: Throwable) { null }
    }
    private fun escondePromo() { promoWeb?.visibility = View.GONE }

    fun prepara(host: String, ids: JSONArray, cantos: JSONArray?, promo: String? = null) {
        if (promo != null) promoLink = promo
        // já deixa o vídeo carregado escondido: na hora de passar ele entra liso, sem travar nem cortar o começo
        if (promoLink.isNotBlank()) Handler(Looper.getMainLooper()).post { if (promoWeb == null) { criaPromo(); promoWeb?.visibility = View.GONE } }
        val l = (0 until ids.length()).map { ids.optString(it) }.filter { valido(it) }
        val c = if (cantos == null) l else (0 until cantos.length()).map { cantos.optString(it) }.filter { valido(it) }
        if (c != lista) { lista = c; escondeCanto() }
        rede.execute {
            pasta.listFiles()?.forEach { if (it.name !in l) it.delete() }
            l.forEach { baixa(host, it) }
        }
    }

    fun mostra(host: String, id: String, ms: Long) {
        if (!valido(id)) return
        if (id == "promo") {
            if (promoLink.isBlank()) return
            atual = id
            minimo = SystemClock.elapsedRealtime() + ms
            limite = minimo + 20_000
            escondeCanto()
            img.setImageDrawable(null); fundo.background = null
            visibility = View.VISIBLE
            mostraPromo()
            return
        }
        escondePromo()
        atual = id
        // segurança: se o vídeo não começar nunca, o anúncio não fica preso na tela
        minimo = SystemClock.elapsedRealtime() + ms
        limite = minimo + 20_000
        escondeCanto()
        img.setImageDrawable(null); fundo.background = null
        visibility = View.VISIBLE
        rede.execute {
            val b = baixa(host, id)?.let { le(it, 2560) }
            val bordas = try { b?.let { bordas(it) } } catch (_: Throwable) { null }
            ui.post { if (atual == id && naTela && b != null) { img.setImageBitmap(b); fundo.background = bordas } }
        }
    }

    /** as sobras em volta continuam a cor da borda do anúncio, pra não aparecer a emenda */
    private fun bordas(b: Bitmap): android.graphics.drawable.Drawable {
        // média da borda: dos lados (imagem deitada) ou de cima e de baixo (muito mais larga que a TV)
        fun media(x0: Int, y0: Int, dx: Int, dy: Int): Int {
            var r = 0; var g = 0; var a = 0; val n = 24
            for (i in 0 until n) { val c = b.getPixel(x0 + dx * i / n, y0 + dy * i / n); r += Color.red(c); g += Color.green(c); a += Color.blue(c) }
            return Color.rgb(r / n, g / n, a / n)
        }
        val larga = b.width > b.height * 2.2f
        val cores = if (larga) intArrayOf(media(0, 0, b.width, 0), media(0, b.height - 1, b.width, 0)) else intArrayOf(media(0, 0, 0, b.height), media(b.width - 1, 0, 0, b.height))
        // metade de cada cor, com a troca escondida atrás da imagem
        return android.graphics.drawable.GradientDrawable(if (larga) android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM else android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(cores[0], cores[0], cores[0], cores[1], cores[1], cores[1]))
    }

    private fun le(f: File, max: Int): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / s > max) s *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
    } catch (_: Throwable) { null }

    /** chamado o tempo todo: sai quando já ficou o tempo dele e a música nova está tocando de verdade */
    fun confere(tocando: Boolean) {
        val agora = SystemClock.elapsedRealtime()
        acertaBarra()
        if (naTela && ((tocando && agora >= minimo) || agora > limite)) some()
    }

    fun some() {
        val estava = naTela
        atual = ""; visibility = View.GONE; img.setImageDrawable(null); fundo.background = null; escondePromo()
        if (estava) aoSair?.invoke()
    }

    // ---------------------------------------------------------------- anúncio pequeno no canto do vídeo

    /** vai na tela em cima, à esquerda, por baixo do anúncio grande */
    val canto = ImageView(ctx).apply {
        visibility = View.GONE
        scaleType = ImageView.ScaleType.FIT_XY
        val r = 12 * resources.displayMetrics.density
        outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(v: View, o: android.graphics.Outline) = o.setRoundRect(0, 0, v.width, v.height, r)
        }
        clipToOutline = true
    }
    private var cantoAte = 0L        // enquanto > 0 está na tela
    private var cantoProximo = 0L    // quando aparece de novo
    private var cantoVez = 0

    /** chamado o tempo todo. pode = tem vídeo passando e o canto está livre */
    fun passoCanto(pode: Boolean) {
        val agora = SystemClock.elapsedRealtime()
        if (naTela || !pode) {
            escondeCanto()
            cantoProximo = maxOf(cantoProximo, agora + CANTO_ESPERA_MS)
            return
        }
        if (cantoAte > 0) {
            if (agora >= cantoAte) { escondeCanto(); cantoProximo = agora + CANTO_CADA_MS }
            return
        }
        val l = lista
        if (l.isEmpty() || agora < cantoProximo) return
        val id = l[cantoVez++ % l.size]
        cantoAte = agora + CANTO_FICA_MS
        val ate = cantoAte
        rede.execute {
            val b = File(pasta, id).takeIf { it.isFile }?.let { le(it, 1280) }
            ui.post {
                if (cantoAte != ate || naTela) return@post   // já passou a vez
                if (b == null || b.width == 0 || b.height == 0) { escondeCanto(); cantoProximo = SystemClock.elapsedRealtime() + CANTO_ESPERA_MS; return@post }
                // cabe em 30% da largura e 34% da altura da tela, sem deformar
                val tela = resources.displayMetrics
                val k = minOf(tela.widthPixels * 0.30f / b.width, tela.heightPixels * 0.34f / b.height)
                canto.layoutParams = canto.layoutParams.apply { width = (b.width * k).toInt(); height = (b.height * k).toInt() }
                canto.setImageBitmap(b)
                canto.animate().cancel()
                canto.alpha = 0f; canto.visibility = View.VISIBLE
                canto.animate().alpha(1f).setDuration(400).start()
            }
        }
    }
    private fun escondeCanto() {
        if (cantoAte == 0L && canto.visibility == View.GONE) return
        cantoAte = 0L
        canto.animate().cancel()
        canto.visibility = View.GONE; canto.setImageDrawable(null)
    }

    companion object {
        const val CANTO_FICA_MS = 20_000L      // quanto tempo fica
        const val CANTO_CADA_MS = 120_000L     // de quanto em quanto tempo volta
        const val CANTO_ESPERA_MS = 30_000L    // depois que o vídeo começa
    }
}
