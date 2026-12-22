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
    // ---------------------------------------------------------------- vídeo do SoundMusic (4 cenas com o QR do link)
    // feito com imagens animadas pelo próprio Android (leve e liso até em TV fraca, sem página web)
    @Volatile var promoLink = ""
    private var promoBox: FrameLayout? = null
    private val cenas = ArrayList<ImageView>()
    private var promoBar: View? = null
    private var qrFeito = ""
    private val INICIO = longArrayOf(0, 2300, 4700, 7000)
    private fun qrBmp(texto: String, lado: Int): Bitmap? = try {
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(texto, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
            mapOf(com.google.zxing.EncodeHintType.MARGIN to 0, com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M))
        val n = m.width
        val b = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b); c.drawColor(Color.WHITE)
        val p = android.graphics.Paint().apply { color = Color.rgb(11, 20, 48) }
        val k = lado.toFloat() / n
        for (y in 0 until n) for (x in 0 until n) if (m.get(x, y)) c.drawRect(x * k, y * k, (x + 1) * k + 0.5f, (y + 1) * k + 0.5f, p)
        b
    } catch (_: Throwable) { null }
    private fun cena(i: Int): Bitmap? = try { context.assets.open("promo/cena$i.jpg").use { BitmapFactory.decodeStream(it) } } catch (_: Throwable) { null }
    private fun criaPromo(): FrameLayout? {
        promoBox?.let { return it }
        return try {
            val box = FrameLayout(context).apply { setBackgroundColor(Color.rgb(5, 7, 13)); visibility = View.GONE }
            for (i in 1..4) {
                val iv = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageBitmap(cena(i)); alpha = 0f }
                cenas.add(iv); box.addView(iv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            val bar = View(context).apply {
                background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(56, 189, 248), Color.rgb(59, 130, 246), Color.rgb(29, 78, 216)))
                pivotX = 0f; scaleX = 0f
            }
            promoBar = bar
            box.addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, (resources.displayMetrics.heightPixels / 90).coerceAtLeast(4), android.view.Gravity.BOTTOM))
            promoBox = box
            addView(box, indexOfChild(barra), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            box
        } catch (_: Throwable) { null }
    }
    /** desenha o QR do link dentro do quadro branco da última cena (só quando o link muda) */
    private fun acertaQr() {
        val link = promoLink
        if (link.isBlank() || link == qrFeito || cenas.size < 4) return
        val base = cena(4) ?: return
        val b = base.copy(Bitmap.Config.ARGB_8888, true)
        val sx = b.width / 1280f; val sy = b.height / 720f
        val lado = (336 * sx).toInt()
        qrBmp(link, lado)?.let { android.graphics.Canvas(b).drawBitmap(it, 792 * sx, 142 * sy, null) }
        cenas[3].setImageBitmap(b)
        qrFeito = link
    }
    private fun mostraPromo() {
        val box = criaPromo() ?: return
        acertaQr()
        box.visibility = View.VISIBLE
        cenas.forEachIndexed { i, iv ->
            iv.animate().cancel()
            iv.alpha = 0f; iv.scaleX = 1.05f; iv.scaleY = 1.05f
            iv.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(INICIO[i]).setDuration(if (i == 0) 350 else 600)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).withLayer().start()
        }
        promoBar?.let { it.animate().cancel(); it.scaleX = 0f; it.animate().scaleX(1f).setStartDelay(0).setDuration(9000).setInterpolator(android.view.animation.LinearInterpolator()).withLayer().start() }
    }
    private fun escondePromo() {
        promoBox?.visibility = View.GONE
        cenas.forEach { it.animate().cancel(); it.alpha = 0f }
        promoBar?.animate()?.cancel()
    }

    /** o anúncio de baixar o app (o do link, feito no painel): também aparece na tela da festa */
    var divulga = ""
    /** avisa a tela da festa (imagem em data URL, ou "" pra tirar) */
    var aoDivulga: ((String) -> Unit)? = null
    private var divulgaFeito = "-"
    private fun confereDivulga() {
        val id = divulga
        val f = if (id.isEmpty()) null else File(pasta, id).takeIf { it.isFile && it.length() > 0 }
        val chave = if (f == null) "" else "$id:${f.length()}"
        if (chave == divulgaFeito) return
        divulgaFeito = chave
        val url = if (f == null) "" else "data:image/jpeg;base64," + android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP)
        Handler(Looper.getMainLooper()).post { aoDivulga?.invoke(url) }
    }

    fun prepara(host: String, ids: JSONArray, cantos: JSONArray?, promo: String? = null, divulgaId: String? = null) {
        if (promo != null) promoLink = promo
        if (divulgaId != null) divulga = if (valido(divulgaId)) divulgaId else ""
        // já deixa o vídeo carregado escondido: na hora de passar ele entra liso, sem travar nem cortar o começo
        if (promoLink.isNotBlank()) Handler(Looper.getMainLooper()).post { criaPromo(); acertaQr() }
        val l = (0 until ids.length()).map { ids.optString(it) }.filter { valido(it) }
        val c = if (cantos == null) l else (0 until cantos.length()).map { cantos.optString(it) }.filter { valido(it) }
        if (c != lista) { lista = c; escondeCanto() }
        rede.execute {
            val todos = if (valido(divulga) && divulga !in l) l + divulga else l
            pasta.listFiles()?.forEach { if (it.name !in todos) it.delete() }
            todos.forEach { baixa(host, it) }
            confereDivulga()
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
