package com.geanalves.simulplay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject

/**
 * Modo festa na TV (opção 5 "no canto do vídeo"): o vídeo continua em tela cheia,
 * em cima fica quem pediu a música atual e do lado a fila com quem pediu e quando toca.
 */
class PartyPanel(ctx: Context) : FrameLayout(ctx) {
    private val d = resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    /** cores de cada estilo da festa */
    private class Th(
        val panel: Int, val stroke: Int, val text: Int, val soft: Int, val accent: Int, val dim: Int,
        val firstBg: Int, val hiBg: Int, val hiStroke: Int, val hiText: Int, val hiSub: Int,
        val bannerBg: Int, val bannerStroke: Int, val bannerText: Int, val qrTitle: String, val head: String,
    )
    private val themes = mapOf(
        "luzes" to Th(Color.argb(190, 15, 23, 42), Color.argb(46, 255, 255, 255), Color.WHITE, Color.parseColor("#CBD5E1"),
            Color.parseColor("#60A5FA"), Color.parseColor("#94A3B8"), Color.argb(46, 59, 130, 246),
            Color.argb(72, 37, 99, 235), Color.parseColor("#60A5FA"), Color.WHITE, Color.parseColor("#93C5FD"),
            Color.parseColor("#4F46E5"), Color.argb(90, 255, 255, 255), Color.WHITE, "Peça sua música!", "A seguir"),
        "neon" to Th(Color.argb(190, 11, 4, 24), Color.argb(180, 103, 232, 249), Color.WHITE, Color.parseColor("#E9D5FF"),
            Color.parseColor("#67E8F9"), Color.parseColor("#E9D5FF"), Color.argb(40, 103, 232, 249),
            Color.argb(115, 134, 25, 143), Color.parseColor("#F0ABFC"), Color.WHITE, Color.parseColor("#F5D0FE"),
            Color.argb(170, 88, 28, 135), Color.parseColor("#F0ABFC"), Color.WHITE, "PEÇA SUA MÚSICA", "A SEGUIR"),
        "laser" to Th(Color.argb(210, 3, 8, 5), Color.argb(115, 74, 222, 128), Color.parseColor("#F0FDF4"), Color.parseColor("#BBF7D0"),
            Color.parseColor("#4ADE80"), Color.parseColor("#86EFAC"), Color.argb(40, 74, 222, 128),
            Color.parseColor("#4ADE80"), Color.parseColor("#4ADE80"), Color.parseColor("#03140A"), Color.parseColor("#14532D"),
            Color.argb(200, 20, 83, 45), Color.parseColor("#4ADE80"), Color.parseColor("#F0FDF4"), "Peça sua música", "Fila"),
        "claro" to Th(Color.argb(244, 255, 255, 255), Color.parseColor("#DCE6F5"), Color.parseColor("#0F172A"), Color.parseColor("#475569"),
            Color.parseColor("#2563EB"), Color.parseColor("#94A3B8"), Color.parseColor("#EFF6FF"),
            Color.parseColor("#DBEAFE"), Color.parseColor("#2563EB"), Color.parseColor("#0F172A"), Color.parseColor("#2563EB"),
            Color.parseColor("#2563EB"), Color.parseColor("#2563EB"), Color.WHITE, "Peça sua música!", "A seguir"),
    )
    private var style = "luzes"
    private var th = themes.getValue("luzes")
    private val ink get() = th.text
    private val soft get() = th.soft
    private val blue get() = th.accent
    private val bg = PartyBg(ctx)
    private var videoOn = false
    /** tem alguma coisa da festa em cima, à esquerda (o anúncio pequeno espera) */
    val cantoOcupado: Boolean get() = (rankCard.visibility == View.VISIBLE && rankCard.alpha > 0f) || (pill.visibility == View.VISIBLE && pill.alpha > 0f)

    private val pill = LinearLayout(ctx)
    private val pillAvatar = TextView(ctx)
    private val pillText = TextView(ctx)
    private val side = LinearLayout(ctx)
    private val leftText = TextView(ctx)
    private val list = LinearLayout(ctx)
    private val qr = ImageView(ctx)
    private var qrUrl = ""
    private val pillNext = TextView(ctx)
    private val qrCard = LinearLayout(ctx)
    // QR do Wi-Fi da festa (o dono digita nome e senha no celular)
    private val wifiName = TextView(ctx)
    private var wifiKey = ""
    // QR do canto durante o vídeo: troca sozinho entre Wi-Fi e música a cada 10 s
    private var qrPartyBmp: Bitmap? = null
    private var qrWifiBmp: Bitmap? = null
    private val swapInfo = LinearLayout(ctx)
    private val swapTitle = TextView(ctx)
    private val swapSub = TextView(ctx)
    private val swapDots = TextView(ctx)
    private var swapPhase = -1

    // ---------------------------------------------------------------- barra de rádio (durante o vídeo)
    private val radio = FrameLayout(ctx)
    private val rEq = EqView(ctx)
    private val rBy = TextView(ctx)
    private val rTitle = TextView(ctx)
    private val rArtist = TextView(ctx)
    private val rPosText = TextView(ctx)
    private val rDurText = TextView(ctx)
    private val rFill = View(ctx)
    private val rTrack = FrameLayout(ctx)
    private val rNext = LinearLayout(ctx)
    private val rNextCol = LinearLayout(ctx)
    private val rDivider = View(ctx)
    private val rQr = ImageView(ctx)
    // fila na lateral (começo de cada música) — fica aqui em cima porque o build() roda no init
    private val fila = LinearLayout(ctx)
    private var filaKey = ""
    private val hideFila = Runnable { hideFilaNow() }
    private var rKicker: TextView? = null       // "TOCANDO AGORA" (no anúncio vira "PRÓXIMA MÚSICA")
    private var radioFora: FrameLayout? = null  // no anúncio da troca de música a barra vai pra cima dele
    private var radioAte = 0L                   // depois do anúncio ela fica mais um pouco no vídeo
    private var radioOn = false      // tem música da festa tocando com vídeo
    private var radioShown = false   // a barra está na tela (aparece 10 s a cada minuto)
    // com a barra escondida o QR desce pro cartãozinho do canto de baixo
    private val rCorner = LinearLayout(ctx)
    private val rCornerQr = ImageView(ctx)
    private var cornerOn = false
    private val rCornerTitle = TextView(ctx)
    // aviso de pedido novo: cartão com a capa que entra pela direita, lá em cima
    private val req = LinearLayout(ctx)
    private val reqCover = FrameLayout(ctx)
    private val reqKicker = TextView(ctx)
    private val reqTitle = TextView(ctx)
    private val reqSub = TextView(ctx)
    private val carCol = LinearLayout(ctx)
    private val carRows = ArrayList<TextView>()
    private var carIdx = -1
    private val carOne = TextView(ctx)
    private fun carBase() = (dp(QR_DP + 8) - dp(ROW_DP)) / 2f - dp(ROW_DP)
    private var rPos = 0L; private var rDur = 0L; private var rAt = 0L; private var rPlaying = false
    private var rNextKey = ""

    /** equalizador animado (só anima com música tocando) */
    private inner class EqView(c: android.content.Context) : View(c) {
        var on = true
        private val pnt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: android.graphics.Canvas) {
            val n = 5; val gap = width / (n * 3f); val w = gap * 2
            pnt.shader = android.graphics.LinearGradient(0f, 0f, 0f, height.toFloat(),
                Color.parseColor("#F0ABFC"), Color.parseColor("#22D3EE"), android.graphics.Shader.TileMode.CLAMP)
            val t = android.os.SystemClock.uptimeMillis() / 140.0
            for (i in 0 until n) {
                val h = if (on) (0.3 + 0.7 * kotlin.math.abs(kotlin.math.sin(t * (0.7 + i * 0.23) + i))) else 0.25
                val x = i * (w + gap)
                cv.drawRoundRect(x, (height * (1 - h)).toFloat(), x + w, height.toFloat(), w / 2, w / 2, pnt)
            }
            if (on && isShown) postInvalidateDelayed(110)
        }
    }
    private var idle = false
    // QR da festa e do Wi-Fi em imagem, pra tela inicial do app
    private var idleQrData = ""
    private var idleWifiData = ""
    private var partyOn = false
    /** tema de festa da tela inicial (balada, rodeio, verão, palco, disco): a tela é a página do app, sem o fundo de laser */
    private var webTheme = ""
    /** a tela inicial animada (na MainActivity) quer saber quando o QR muda */
    var onHomeData: (() -> Unit)? = null

    /** comandos pra página da tela inicial: QR da festa (vazio = festa desligada) e Wi-Fi */
    /** anúncio de baixar o app na tela da festa (data URL; vazio = sem anúncio) */
    var divulgaImg = ""
    fun homeJs(): String {
        val q = if (partyOn) idleQrData else ""
        val w = if (partyOn) idleWifiData else ""
        val link = if (partyOn && idleQrData.isNotEmpty()) qrUrl else ""
        // festa ligada: a TV vai direto pra tela da festa (o tema escolhido, ou a tela azul padrão com o QR grande)
        val theme = if (partyOn) webTheme.ifEmpty { "musica" } else ""
        val bar = if (partyOn) JSONObject.quote(barNome) else "''"
        return "if(window.setBar)setBar($bar, ${partyOn && barFechado});" + "setQr('$q');setWifi('$w', ${JSONObject.quote("Aponte a câmera e conecte")});setLink(${JSONObject.quote(link)});setTheme('$theme');setAnuncio('${if (partyOn) divulgaImg else ""}');"
    }
    /** modo bar: nome do bar no topo da tela da festa e aviso de pedidos fechados */
    private var barNome = ""
    private var barFechado = false
    private val rCornerStep = TextView(ctx)
    private var cornerStep = -1
    private val qrInfo = LinearLayout(ctx)   // passo a passo do QR: aparece 20 s a cada 2 min
    private var infoShown = true
    // ranking da festa: aparece 15 s a cada 5 minutos
    private val rankCard = LinearLayout(ctx)
    private var rankKey = ""
    private var hasRank = false
    private var lastSeq = -1
    private var forceUntil = 0L
    private var newIdx = -1
    private var listShown = true
    private var last: JSONObject? = null
    private var listKey = ""
    private val timeViews = mutableListOf<Triple<TextView, Int, String>>()
    private val bigIdx = 0

    private val avatarColors = listOf(
        "#FCE7F3" to "#9D174D", "#E0E7FF" to "#3730A3", "#CCFBF1" to "#115E59",
        "#FEF3C7" to "#92400E", "#DCFCE7" to "#166534", "#DBEAFE" to "#1E3A8A",
    )

    init {
        visibility = View.GONE
        isFocusable = false
        build()
    }

    private fun build() {
        val ctx = context
        removeAllViews(); pill.removeAllViews(); side.removeAllViews(); list.removeAllViews(); qrCard.removeAllViews()
        for (v in listOf<View>(qr, pillAvatar, pillText, pillNext, leftText, list, pill, side, qrCard, rankCard))
            (v.parent as? android.view.ViewGroup)?.removeView(v)
        // fundo animado (só quando não tem vídeo passando)
        bg.style = style
        bg.visibility = if (videoOn || webTheme.isNotEmpty()) View.GONE else View.VISIBLE
        addView(bg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        // quem pediu a música atual (em cima, à esquerda)
        pill.orientation = LinearLayout.HORIZONTAL
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.background = round(th.panel, 999, th.stroke)
        pill.setPadding(dp(8), dp(7), dp(16), dp(7))
        pill.addView(pillAvatar, LinearLayout.LayoutParams(dp(26), dp(26)))
        pillText.textSize = 14f; pillText.setTextColor(ink); pillText.maxLines = 1
        pillText.ellipsize = TextUtils.TruncateAt.END
        pillText.setPadding(dp(9), 0, 0, 0)
        val pc = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        pc.addView(pillText)
        pillNext.textSize = 12f; pillNext.setTextColor(soft); pillNext.maxLines = 1
        pillNext.ellipsize = TextUtils.TruncateAt.END; pillNext.setPadding(dp(9), 0, 0, 0)
        pc.addView(pillNext)
        pill.addView(pc, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(pill, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
            topMargin = dp(24); leftMargin = dp(27); rightMargin = dp(330)
        })

        // fila: "Destaque do próximo" no canto de baixo, à direita
        side.orientation = LinearLayout.VERTICAL
        side.background = null
        side.setPadding(0, 0, 0, 0)
        list.orientation = LinearLayout.VERTICAL
        side.addView(list, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        leftText.textSize = 12f; leftText.setTextColor(Color.WHITE); leftText.gravity = Gravity.END
        leftText.setShadowLayer(4f, 0f, 1f, Color.BLACK)
        side.addView(leftText, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
        addView(side, LayoutParams(dp(380), LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
            bottomMargin = dp(24); rightMargin = dp(27)
        })

        // QR code no cantinho de baixo, com o passo a passo
        qrCard.orientation = LinearLayout.HORIZONTAL
        qrCard.gravity = Gravity.CENTER_VERTICAL
        qrCard.background = round(th.panel, 16, if (style == "neon") th.bannerStroke else th.stroke)
        qrCard.setPadding(dp(8), dp(8), dp(8), dp(8))
        (qr.parent as? android.view.ViewGroup)?.removeView(qr)
        val qf = faixa(8f).also { qrFaixa = it }
        qrCard.clipChildren = false; qrCard.clipToPadding = false
        qrCard.addView(FrameLayout(ctx).apply {
            clipChildren = false; clipToPadding = false
            addView(qr, FrameLayout.LayoutParams(dp(60), dp(60), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(16) })
            addView(qf, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        })
        // com Wi-Fi configurado: legenda curta que acompanha o QR que está aparecendo
        for (v in listOf<View>(swapInfo, swapTitle, swapSub, swapDots)) (v.parent as? android.view.ViewGroup)?.removeView(v)
        swapInfo.removeAllViews()
        swapInfo.orientation = LinearLayout.VERTICAL
        swapInfo.setPadding(dp(10), 0, dp(8), 0)
        swapTitle.textSize = 14f; swapTitle.typeface = Typeface.DEFAULT_BOLD; swapTitle.setTextColor(Color.WHITE)
        swapSub.textSize = 11f; swapSub.setTextColor(Color.parseColor("#CBD5E1")); swapSub.maxLines = 1
        swapDots.textSize = 10f; swapDots.setTextColor(Color.parseColor("#22D3EE"))
        swapInfo.addView(swapTitle); swapInfo.addView(swapSub); swapInfo.addView(swapDots)
        swapInfo.visibility = View.GONE
        qrCard.addView(swapInfo)
        swapPhase = -1
        val qc = qrInfo.apply { removeAllViews(); orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, dp(8), 0) }
        qc.addView(text(th.qrTitle, 15f, if (style == "neon") th.bannerStroke else blue, true))
        qc.addView(text("1. Aponte a câmera do celular aqui", 11f, ink, false))
        qc.addView(text("2. Abra o link (no mesmo Wi-Fi)", 11f, ink, false))
        qc.addView(text("3. Cole um link ou mande sua música", 11f, ink, false))
        qrCard.addView(qc)
        qc.visibility = if (infoShown) View.VISIBLE else View.GONE
        addView(qrCard, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
            bottomMargin = dp(24); leftMargin = dp(27)
        })

        // barra de rádio: embaixo, de ponta a ponta (capa, nome, tempo, as próximas 3 e o QR)
        for (v in listOf<View>(rEq, rBy, rTitle, rArtist, rPosText, rDurText, rFill, rTrack, rNext, rNextCol, rDivider, rQr, carCol))
            (v.parent as? android.view.ViewGroup)?.removeView(v)
        radio.removeAllViews(); rTrack.removeAllViews(); rNext.removeAllViews(); rNextCol.removeAllViews()
        rNextKey = ""
        radio.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.TRANSPARENT, Color.argb(215, 8, 6, 20), Color.argb(240, 8, 6, 20)))
        val rRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM; setPadding(dp(27), dp(34), dp(27), dp(18)) }
        // esquerda: QR menor e, do lado, as frases num carrossel que sobe (uma por vez)
        rRow.gravity = Gravity.CENTER_VERTICAL
        val qrCol = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val qrBox = FrameLayout(ctx).apply {
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(10).toFloat() }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            elevation = dp(10).toFloat()
            addView(rQr, FrameLayout.LayoutParams(dp(QR_DP), dp(QR_DP)))
        }
        // QR com a faixa "PEÇA SUA MÚSICA" atravessando embaixo
        val bf = faixa(9f).also { barFaixa = it }
        qrCol.clipChildren = false; rRow.clipChildren = false; rRow.clipToPadding = false
        qrCol.addView(FrameLayout(ctx).apply {
            clipChildren = false; clipToPadding = false
            addView(qrBox, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(17) })
            addView(bf, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        })
        val carBox = FrameLayout(ctx).apply { clipChildren = true; clipToPadding = true }
        carCol.orientation = LinearLayout.VERTICAL; carCol.removeAllViews(); carRows.clear()
        repeat(4) {
            val tv = TextView(ctx).apply {
                typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.03f; maxLines = 2
                ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER_VERTICAL
                setShadowLayer(dp(4).toFloat(), 0f, 0f, Color.BLACK)
            }
            carRows += tv
            carCol.addView(tv, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(ROW_DP)))
        }
        // uma frase de cada vez, grande, no meio do espaço ao lado do QR
        carOne.typeface = Typeface.DEFAULT_BOLD; carOne.letterSpacing = 0.03f; carOne.maxLines = 3
        carOne.ellipsize = TextUtils.TruncateAt.END; carOne.gravity = Gravity.CENTER_VERTICAL
        carOne.setShadowLayer(dp(4).toFloat(), 0f, 0f, Color.BLACK); styleRow(carOne, true); carOne.textSize = 15f
        (carOne.parent as? android.view.ViewGroup)?.removeView(carOne)
        carBox.addView(carOne, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        carIdx = -1
        qrCol.addView(carBox, LinearLayout.LayoutParams(dp(200), dp(QR_DP + 8)).apply { leftMargin = dp(12) })
        rRow.addView(qrCol)
        rRow.addView(View(ctx).apply { setBackgroundColor(Color.argb(40, 255, 255, 255)) },
            LinearLayout.LayoutParams(dp(1), dp(QR_DP)).apply { leftMargin = dp(8); rightMargin = dp(10) })
        val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(6), 0, dp(16), 0) }
        val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(rEq, LinearLayout.LayoutParams(dp(20), dp(16)))
        top.addView(text(if (radioFora != null) "PRÓXIMA MÚSICA" else "TOCANDO AGORA", 11f, Color.parseColor("#A5F3FC"), true).apply { letterSpacing = 0.06f; setPadding(dp(8), 0, dp(10), 0); rKicker = this })
        rBy.textSize = 11f; rBy.setTextColor(Color.parseColor("#CBD5E1")); rBy.maxLines = 1; rBy.ellipsize = TextUtils.TruncateAt.END
        top.addView(rBy)
        info.addView(top)
        rTitle.textSize = 22f; rTitle.typeface = Typeface.DEFAULT_BOLD; rTitle.setTextColor(Color.WHITE)
        rTitle.maxLines = 1; rTitle.ellipsize = TextUtils.TruncateAt.END; rTitle.setPadding(0, dp(2), 0, 0)
        info.addView(rTitle)
        rArtist.textSize = 13f; rArtist.setTextColor(Color.parseColor("#CBD5E1")); rArtist.maxLines = 1; rArtist.ellipsize = TextUtils.TruncateAt.END
        info.addView(rArtist)
        val prog = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, 0) }
        rPosText.textSize = 11f; rPosText.setTextColor(Color.parseColor("#CBD5E1"))
        rDurText.textSize = 11f; rDurText.setTextColor(Color.parseColor("#CBD5E1"))
        prog.addView(rPosText)
        rTrack.background = GradientDrawable().apply { setColor(Color.argb(55, 255, 255, 255)); cornerRadius = dp(3).toFloat() }
        rFill.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#22D3EE"), Color.parseColor("#E879F9"))).apply { cornerRadius = dp(3).toFloat() }
        rTrack.addView(rFill, LayoutParams(0, LayoutParams.MATCH_PARENT))
        prog.addView(rTrack, LinearLayout.LayoutParams(0, dp(4), 1f).apply { leftMargin = dp(10); rightMargin = dp(10) })
        prog.addView(rDurText)
        info.addView(prog)
        rRow.addView(info, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        rDivider.setBackgroundColor(Color.argb(40, 255, 255, 255))
        rRow.addView(rDivider, LinearLayout.LayoutParams(dp(1), dp(78)).apply { rightMargin = dp(16) })
        rNextCol.orientation = LinearLayout.VERTICAL
        rNextCol.addView(text("A SEGUIR", 11f, Color.parseColor("#A5F3FC"), true).apply { letterSpacing = 0.06f; setPadding(0, 0, 0, dp(6)) })
        rNext.orientation = LinearLayout.HORIZONTAL
        rNextCol.addView(rNext)
        rRow.addView(rNextCol, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        radio.addView(rRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        radio.visibility = if (radioShown) View.VISIBLE else View.GONE
        if (radioFora == null) addView(radio, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))


        // ranking da festa (em cima, à esquerda)
        rankCard.orientation = LinearLayout.VERTICAL
        rankCard.background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.argb(235, 20, 64, 168), Color.argb(235, 12, 12, 12))).apply {
            cornerRadius = dp(20).toFloat(); setStroke(dp(2), Color.parseColor("#FACC15"))
        }
        rankCard.setPadding(dp(18), dp(14), dp(22), dp(14))
        rankCard.visibility = View.GONE
        rankKey = ""
        addView(rankCard, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
            topMargin = dp(24); leftMargin = dp(27)
        })


        // cartãozinho do QR no canto de baixo (quando a barra some)
        for (v in listOf<View>(rCorner, rCornerQr, req, reqCover, reqKicker, reqTitle, reqSub)) (v.parent as? android.view.ViewGroup)?.removeView(v)
        rCorner.removeAllViews()
        rCorner.orientation = LinearLayout.HORIZONTAL; rCorner.gravity = Gravity.CENTER_VERTICAL
        rCorner.background = GradientDrawable().apply {
            setColor(Color.argb(205, 15, 12, 30)); cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.argb(40, 255, 255, 255))
        }
        rCorner.setPadding(dp(6), dp(6), dp(10), dp(6))
        val cf = faixa(8.5f).also { cantoFaixa = it }
        rCorner.clipChildren = false; rCorner.clipToPadding = false
        rCorner.addView(FrameLayout(ctx).apply {
            clipChildren = false; clipToPadding = false
            addView(FrameLayout(ctx).apply {
                background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(8).toFloat() }
                setPadding(dp(3), dp(3), dp(3), dp(3))
                addView(rCornerQr, FrameLayout.LayoutParams(dp(64), dp(64)))
            }, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(16) })
            addView(cf, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        })
        rCorner.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(8), 0, 0, 0)
            addView(rCornerTitle.apply { textSize = 12f; text = Icones.musica(context, textSize, " Peça a sua"); setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
                (parent as? android.view.ViewGroup)?.removeView(this) })
            (rCornerStep.parent as? android.view.ViewGroup)?.removeView(rCornerStep)
            rCornerStep.textSize = 10f; rCornerStep.setTextColor(Color.parseColor("#FDE68A")); rCornerStep.typeface = Typeface.DEFAULT_BOLD
            rCornerStep.maxLines = 2; rCornerStep.setPadding(0, dp(3), 0, 0)
            cornerStep = -1
            addView(rCornerStep)
        }, LinearLayout.LayoutParams(dp(104), LayoutParams.WRAP_CONTENT))
        rCorner.visibility = if (cornerOn) View.VISIBLE else View.GONE
        addView(rCorner, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
            leftMargin = dp(16); bottomMargin = dp(16)
        })

        // aviso de pedido novo (cartão com capa, entra pela direita)
        req.removeAllViews(); reqCover.removeAllViews()
        req.orientation = LinearLayout.HORIZONTAL; req.gravity = Gravity.CENTER_VERTICAL
        req.background = android.graphics.drawable.LayerDrawable(arrayOf(
            GradientDrawable().apply { setColor(Color.parseColor("#22D3EE")); cornerRadius = dp(14).toFloat() },
            GradientDrawable().apply { setColor(Color.argb(235, 15, 12, 30)); cornerRadius = dp(14).toFloat() },
        )).apply { setLayerInset(1, dp(4), 0, 0, 0) }
        req.elevation = dp(12).toFloat()
        req.setPadding(dp(14), dp(12), dp(18), dp(12))
        reqCover.clipToOutline = true
        reqCover.background = GradientDrawable().apply { setColor(Color.parseColor("#1E3A8A")); cornerRadius = dp(9).toFloat() }
        req.addView(reqCover, LinearLayout.LayoutParams(dp(84), dp(56)))
        val rc = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        reqKicker.textSize = 11f; reqKicker.typeface = Typeface.DEFAULT_BOLD; reqKicker.letterSpacing = 0.06f; reqKicker.setTextColor(Color.parseColor("#A5F3FC"))
        reqTitle.textSize = 19f; reqTitle.typeface = Typeface.DEFAULT_BOLD; reqTitle.setTextColor(Color.WHITE); reqTitle.maxLines = 1; reqTitle.ellipsize = TextUtils.TruncateAt.END
        reqSub.textSize = 12f; reqSub.setTextColor(Color.parseColor("#CBD5E1")); reqSub.maxLines = 1; reqSub.ellipsize = TextUtils.TruncateAt.END
        rc.addView(reqKicker); rc.addView(reqTitle); rc.addView(reqSub)
        req.addView(rc, LinearLayout.LayoutParams(dp(250), LayoutParams.WRAP_CONTENT))
        req.visibility = View.GONE
        addView(req, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(28); rightMargin = dp(28)
        })

        // fila na lateral direita (aparece no começo de cada música)
        (fila.parent as? android.view.ViewGroup)?.removeView(fila)
        fila.orientation = LinearLayout.VERTICAL
        fila.visibility = View.GONE
        addView(fila, LayoutParams(dp(380), LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(24); rightMargin = dp(20)
        })
    }

    // ---------------------------------------------------------------- INGRESSOS: anúncio no meio + lista

    private var centro: LinearLayout? = null
    private var filaAt = 0L                        // quando a lista apareceu pela última vez
    private val FILA_CADA = 40L * 60_000L          // a lista aparece de 40 em 40 minutos…
    private val FILA_FICA = 15_000L                // …e fica 15 segundos

    /** cor mais clara (pra o degradê do canhoto do ingresso) */
    private fun clara(c: Int, f: Float = 0.38f) = Color.rgb(
        (Color.red(c) + (255 - Color.red(c)) * f).toInt(), (Color.green(c) + (255 - Color.green(c)) * f).toInt(), (Color.blue(c) + (255 - Color.blue(c)) * f).toInt())

    /** risquinho pontilhado entre o ingresso e o canhoto */
    private inner class Picote(c: android.content.Context) : View(c) {
        private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); strokeWidth = d * 2 }
        // sem altura própria: estica só até a altura do ingresso
        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else 0)
        override fun onDraw(cv: android.graphics.Canvas) { var y = 0f; val x = width / 2f; while (y < height) { cv.drawLine(x, y, x, y + d * 5, p); y += d * 10 } }
    }

    /** "Netto Brito - MEGA HAIR (Ao Vivo)" -> artista "Netto Brito" */
    private fun artista(t: String): String {
        val c = t.replace(Regex("""\s*[\(\[][^\)\]]*[\)\]]"""), "").replace(Regex("""\s*\|.*$"""), "").trim()
        return if (c.contains(" - ")) c.substringBefore(" - ").trim() else ""
    }

    /** um ingresso: à esquerda a música (fundo claro), à direita o canhoto colorido "PEDIDO POR FULANO" */
    private fun ingresso(title: String, sub: String, by: String, kicker: String, grande: Boolean, now: Boolean, likes: Int = 0, curtida: Boolean = false,
                         banner: String = "", bthumb: String = ""): View {
        val (ini, cor) = avatarFor(by)
        // "Gean · 💎 Diamante": o nome em cima e o nível do Premium embaixo
        val partes = by.split(" · ", limit = 2)
        val nome = when {
            by.isBlank() -> "ALGUÉM"
            by.startsWith("DJ") || by.contains("automátic") -> "DJ AUTOMÁTICO"
            else -> partes[0].trim().substringBefore(' ').uppercase() + (partes.getOrNull(1)?.let { " · $it" } ?: "")
        }
        val r = if (grande) 22 else 14
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; elevation = dp(6).toFloat() }
        val esq = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.WHITE, Color.parseColor("#F1F5FF"))).apply {
                cornerRadii = floatArrayOf(dp(r).toFloat(), dp(r).toFloat(), 0f, 0f, 0f, 0f, dp(r).toFloat(), dp(r).toFloat())
            }
            setPadding(dp(if (grande) 22 else 14), dp(if (grande) 18 else 9), dp(10), dp(if (grande) 18 else 9))
        }
        val topo = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topo.addView(text(kicker, if (grande) 12f else 9.5f, cor, true).apply { letterSpacing = 0.18f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END },
            LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        if (likes > 0 && !grande) topo.addView(text("👍 $likes", if (curtida) 11f else 10f, if (curtida) Color.WHITE else Color.parseColor("#0B1230"), true).apply {
            tag = "likes"
            background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(if (curtida) Color.parseColor("#EC4899") else Color.parseColor("#E2E8F0")) }
            setPadding(dp(7), dp(1), dp(7), dp(1))
        })
        esq.addView(topo, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        esq.addView(text(title, if (grande) 28f else (if (now) 17f else 15f), Color.parseColor("#0B1230"), true).apply {
            maxLines = if (grande) 2 else 1; ellipsize = TextUtils.TruncateAt.END
        })
        if (sub.isNotBlank()) esq.addView(text(sub, if (grande) 14f else 11f, Color.parseColor("#64748B"), false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        row.addView(esq, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        row.addView(Picote(context).apply { setBackgroundColor(Color.parseColor("#F1F5FF")) }, LinearLayout.LayoutParams(dp(4), LayoutParams.MATCH_PARENT))
        val dir = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(cor, clara(cor))).apply {
                cornerRadii = floatArrayOf(0f, 0f, dp(r).toFloat(), dp(r).toFloat(), dp(r).toFloat(), dp(r).toFloat(), 0f, 0f)
            }
            setPadding(dp(8), dp(if (grande) 14 else 7), dp(8), dp(if (grande) 14 else 7))
        }
        val av = if (grande) 64 else (if (now) 36 else 30)
        dir.addView(TextView(context).apply {
            text = ini; gravity = Gravity.CENTER; textSize = if (grande) 24f else 13f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cor); setStroke(dp(2), Color.WHITE) }
        }, LinearLayout.LayoutParams(dp(av), dp(av)))
        // pedido pelo app ("Gean · SoundMusic"): o nome no carimbo e o app embaixo
        val quemApp = nome.split(" · ", limit = 2)
        dir.addView(text("PEDIDO POR\n${quemApp[0]}", if (grande) 15f else 9f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; rotation = -6f; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setStroke(dp(if (grande) 2 else 1), Color.WHITE) }
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(if (grande) 8 else 4) })
        if (quemApp.size > 1) {
            val nv = quemApp[1].trim()
            val premium = nv.contains("Prata") || nv.contains("Ouro") || nv.contains("Diamante")
            val embP = if (premium) emblemaDe(nv) else null
            if (embP != null) dir.addView(ImageView(context).apply { setImageResource(embP) },
                LinearLayout.LayoutParams(dp(if (grande) 58 else 34), dp(if (grande) 58 else 34)).apply { topMargin = dp(if (grande) 6 else 2) })
            else dir.addView(text(if (premium) "PREMIUM " + nv.uppercase() else "pelo $nv", if (grande) 12f else 8f, Color.WHITE, premium).apply {
                gravity = Gravity.CENTER; alpha = if (premium) 1f else 0.85f; maxLines = 1
                if (premium) { setShadowLayer(dp(3).toFloat(), 0f, 0f, Color.BLACK)
                    background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(Color.argb(120, 0, 0, 0)) }; setPadding(dp(6), dp(1), dp(6), dp(1)) }
            }, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(if (grande) 6 else 2) })
        }
        val largDir = dp(if (grande) 190 else if (banner.isNotBlank() || bthumb.isNotBlank()) 150 else 96)
        if (banner.isNotBlank() || bthumb.isNotBlank()) {
            // banner de quem pediu atrás do canhoto: vídeo no ingresso grande do meio, foto na lista do lado
            val rr = dp(r).toFloat()
            val stub = FrameLayout(context).apply {
                clipToOutline = true
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(-dp(r + 4), 0, v.width, v.height, rr) }
                }
            }
            // fundo escuro por baixo: nunca fica transparente mostrando o vídeo de trás
            stub.setBackgroundColor(Color.parseColor("#0B1230"))
            if ((grande || bthumb.isBlank()) && banner.isNotBlank()) stub.addView(videoBanner(banner), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            else if (bthumb.isNotBlank()) {
                val img = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                covers[bthumb]?.let { img.setImageBitmap(it) } ?: loadCover(bthumb)
                stub.addView(img, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            // a cor do canhoto fica por cima, meio transparente, pra o nome continuar legível
            dir.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.argb(20, 0, 0, 0), Color.argb(120, 0, 0, 0)))
            stub.addView(dir, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            row.addView(stub, LinearLayout.LayoutParams(largDir, LayoutParams.MATCH_PARENT))
        } else row.addView(dir, LinearLayout.LayoutParams(largDir, LayoutParams.MATCH_PARENT))
        if (curtida) row.background = GradientDrawable().apply { cornerRadius = dp(r + 2).toFloat(); setStroke(dp(3), Color.parseColor("#EC4899")) }
        else if (now && !grande) row.background = GradientDrawable().apply { cornerRadius = dp(r + 2).toFloat(); setStroke(dp(2), cor) }
        return row
    }

    /** o escudo do nível do Premium (Silver, Gold ou Diamond) */
    private fun emblemaDe(nivel: String): Int? = when {
        nivel.contains("Diamante") -> R.drawable.emblema_diamante
        nivel.contains("Ouro") -> R.drawable.emblema_ouro
        nivel.contains("Prata") -> R.drawable.emblema_prata
        else -> null
    }

    /** cartaz do pedido pelo app: o banner da conta ocupando tudo, o nome, o nível do Premium e a música */
    private fun cartaz(musica: String, sub: String, nome: String, nivel: String, banner: String, bthumb: String): View {
        val (ini, cor) = avatarFor(nome)
        val (c1, c2, corNv) = when {
            nivel.contains("Diamante") -> Triple("#0E7490", "#4C1D95", "#A5F3FC")
            nivel.contains("Ouro") -> Triple("#B45309", "#78350F", "#FDE68A")
            nivel.contains("Prata") -> Triple("#4B5563", "#111827", "#E5E7EB")
            else -> Triple("#1D4ED8", "#0B1A4A", "#BFDBFE")
        }
        val raio = dp(28).toFloat()
        val f = FrameLayout(context).apply {
            elevation = dp(12).toFloat(); clipToOutline = true
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor(c1), Color.parseColor(c2))).apply { cornerRadius = raio }
            outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, raio) } }
        }
        // o banner da conta no fundo (vídeo; se não der, a foto dele)
        if (banner.isNotBlank()) f.addView(videoBanner(banner), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        else if (bthumb.isNotBlank()) f.addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP
            covers[bthumb]?.let { setImageBitmap(it) } ?: loadCover(bthumb) }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        f.addView(View(context).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(40, 0, 0, 0), Color.argb(90, 0, 0, 0), Color.argb(225, 0, 0, 0))) }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        f.addView(View(context).apply { background = GradientDrawable().apply { cornerRadius = raio; setStroke(dp(3), Color.parseColor(corNv)) } },
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(30), dp(26), dp(30), dp(26)) }
        // topo: a bolinha com a inicial, o nome da conta e o nível
        val topo = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topo.addView(TextView(context).apply {
            text = ini; gravity = Gravity.CENTER; textSize = 26f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cor); setStroke(dp(3), Color.parseColor(corNv)) }
        }, LinearLayout.LayoutParams(dp(68), dp(68)).apply { rightMargin = dp(16) })
        val qn = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        qn.addView(text("PEDIDO DE", 12f, Color.parseColor("#CBD5E1"), true).apply { letterSpacing = 0.2f })
        qn.addView(text(nome.ifBlank { "Alguém" }, 34f, Color.WHITE, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setShadowLayer(dp(6).toFloat(), 0f, dp(1).toFloat(), Color.BLACK) })
        topo.addView(qn, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val emb = emblemaDe(nivel)
        if (emb != null) topo.addView(ImageView(context).apply { setImageResource(emb); elevation = dp(6).toFloat() }, LinearLayout.LayoutParams(dp(104), dp(104)).apply { topMargin = -dp(14) })
        else if (nivel.isNotBlank()) topo.addView(text("PREMIUM  " + nivel.uppercase(), 15f, Color.parseColor(corNv), true).apply {
            letterSpacing = 0.08f; setPadding(dp(14), dp(7), dp(14), dp(7))
            background = GradientDrawable().apply { cornerRadius = dp(99).toFloat(); setColor(Color.argb(150, 0, 0, 0)); setStroke(dp(2), Color.parseColor(corNv)) }
        })
        col.addView(topo, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        col.addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        // embaixo: a música pedida
        col.addView(text("♪  " + musica, 30f, Color.WHITE, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setShadowLayer(dp(8).toFloat(), 0f, dp(1).toFloat(), Color.BLACK) })
        if (sub.isNotBlank()) col.addView(text(sub, 16f, Color.parseColor("#E2E8F0"), false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(6), 0, 0) })
        f.addView(col, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        return f
    }

    /** o vídeo do banner rodando mudo, em loop, cortado pra preencher */
    private fun videoBanner(url: String): View = android.view.TextureView(context).apply {
        var mp: android.media.MediaPlayer? = null
        fun acerta(vw: Int, vh: Int) {
            if (vw <= 0 || vh <= 0 || width <= 0 || height <= 0) return
            val s = maxOf(width.toFloat() / vw, height.toFloat() / vh)
            setTransform(android.graphics.Matrix().apply { setScale(vw * s / width, vh * s / height, width / 2f, height / 2f) })
        }
        surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                try {
                    mp = android.media.MediaPlayer().apply {
                        setDataSource(url); setSurface(android.view.Surface(st)); isLooping = true; setVolume(0f, 0f)
                        setOnVideoSizeChangedListener { _, vw, vh -> acerta(vw, vh) }
                        setOnPreparedListener { it.start(); acerta(it.videoWidth, it.videoHeight) }
                        setOnErrorListener { _, _, _ -> true }
                        prepareAsync()
                    }
                } catch (_: Exception) {}
            }
            override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) { mp?.let { acerta(it.videoWidth, it.videoHeight) } }
            override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean { try { mp?.release() } catch (_: Exception) {}; mp = null; return true }
            override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
        }
    }

    /** pedido novo: o ingresso aparece GRANDE no meio da tela (música e quem pediu), depois entra a lista */
    private fun anunciaPedido(nw: JSONObject, j: JSONObject) {
        val by = nw.optString("by").ifBlank { "alguém" }
        val now = nw.optBoolean("now")
        val t = nw.optString("title")
        removeCallbacks(hideReq); removeCallbacks(hideFila); removeCallbacks(fimAnuncio); hideFilaNow()
        req.visibility = View.GONE
        centro?.let { removeView(it) }
        val c = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        c.addView(text(if (now) "🎟️  TOCANDO AGORA" else "🎟️  NOVO PEDIDO NA FILA", 16f, Color.WHITE, true).apply {
            letterSpacing = 0.15f; setShadowLayer(dp(6).toFloat(), 0f, dp(1).toFloat(), Color.BLACK); setPadding(0, 0, 0, dp(10))
        })
        val quando = if (now) "começa agora" else "toca em ${fmt(nw.optLong("in"))}"
        // pedido pelo app SoundMusic (com conta e nível): o cartaz grande com o banner da pessoa
        val partesBy = by.split(" · ", limit = 2)
        if (partesBy.size > 1 || nw.optString("banner").isNotBlank()) {
            c.addView(cartaz(songName(t), listOf(artista(t), quando).filter { it.isNotBlank() }.joinToString("  ·  "), partesBy[0].trim(),
                partesBy.getOrNull(1)?.trim().orEmpty(), nw.optString("banner"), nw.optString("bthumb")),
                LinearLayout.LayoutParams(dp(640), dp(360)))
        } else c.addView(ingresso(songName(t), listOf(artista(t), quando).filter { it.isNotBlank() }.joinToString("  ·  "), by,
            "♪ PEDIDO DE ${by.split(" · ")[0].uppercase()}", true, now, banner = nw.optString("banner"), bthumb = nw.optString("bthumb")), LinearLayout.LayoutParams(dp(560), LayoutParams.WRAP_CONTENT))
        centro = c
        addView(c, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        c.alpha = 0f; c.scaleX = 0.7f; c.scaleY = 0.7f
        c.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(450).setInterpolator(android.view.animation.OvershootInterpolator(1.4f)).start()
        pendente = j
        // pra onde o ingresso vai voar: a linha dele na lista (0 = tocando agora, 1.. = Nº 01..)
        alvoLinha = if (now) 0 else nw.optInt("idx", -1).let { if (it in 0..3) it + 1 else -1 }
        postDelayed(fimAnuncio, 6_000)
    }
    private var lastLike = -1

    /** o símbolo do Wi-Fi (azul) pequenininho, do tamanho do texto */
    private fun wifiIcone(px: Float): CharSequence {
        val d = context.getDrawable(R.drawable.wifi_ico) ?: return "📶"
        d.setBounds(0, 0, px.toInt(), px.toInt())
        return android.text.SpannableString("W").apply {
            setSpan(android.text.style.ImageSpan(d, android.text.style.DynamicDrawableSpan.ALIGN_BASELINE), 0, 1, 0)
        }
    }

    /** alguém curtiu: a lista abre com a faixa "FULANO CURTIU" no topo e joinhas sobem da música até ela */
    private fun anunciaCurtida(lk: JSONObject, j: JSONObject) {
        if (!videoOn || idle || centro != null || j.optJSONObject("now") == null) return
        val quem = lk.optString("by").ifBlank { "Alguém" }
        val t = lk.optString("title")
        val idx = lk.optInt("idx", -1)
        val linha = if (lk.optBoolean("now")) 0 else if (idx in 0..3) idx + 1 else -1
        val onde = when { linha == 0 -> "agora no palco"; idx >= 0 -> "Nº " + String.format("%02d", idx + 1) + " da fila"; else -> "" }
        val (ini, cor) = avatarFor(quem)
        val faixa = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; elevation = dp(8).toFloat()
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#EC4899"), Color.parseColor("#9333EA"))).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(12), dp(10), dp(14), dp(10))
        }
        faixa.addView(TextView(context).apply {
            text = ini; gravity = Gravity.CENTER; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cor); setStroke(dp(3), Color.WHITE) }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        val txt = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(6), 0) }
        txt.addView(text(quem.trim().substringBefore(' ').uppercase() + " CURTIU", 17f, Color.WHITE, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        txt.addView(text(listOf(songName(t), onde).filter { it.isNotBlank() }.joinToString(" · "), 12f, Color.parseColor("#FCE7F3"), false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        faixa.addView(txt, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val joia = text("👍", 30f, Color.WHITE, false)
        faixa.addView(joia)
        removeCallbacks(hideReq); removeCallbacks(hideFila); req.visibility = View.GONE
        mostraFila(j, -1, linha, faixa)
        faixa.alpha = 0f; faixa.scaleX = 0.6f; faixa.scaleY = 0.6f
        faixa.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).start()
        joia.postDelayed({ joia.animate().rotation(-18f).scaleX(1.35f).scaleY(1.35f).setDuration(220).withEndAction {
            joia.animate().rotation(0f).scaleX(1f).scaleY(1f).setDuration(260).start() }.start() }, 450)
        val destino = filaRows.getOrNull(linha) ?: return
        // joinhas sobem da música curtida até a faixa
        postDelayed({
            if (destino.width == 0 || faixa.width == 0) return@postDelayed
            val me = IntArray(2); val a = IntArray(2); val b = IntArray(2)
            getLocationInWindow(me); destino.getLocationInWindow(a); faixa.getLocationInWindow(b)
            for (n in 0 until 6) {
                val v = text("👍", (18 + (n % 3) * 5).toFloat(), Color.WHITE, false)
                addView(v, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                val x0 = (a[0] - me[0] + destino.width * (0.55f + 0.08f * (n % 4))); val y0 = (a[1] - me[1]).toFloat()
                v.x = x0; v.y = y0; v.alpha = 0f
                v.animate().setStartDelay(n * 140L).alpha(1f).x(x0 + (if (n % 2 == 0) -1 else 1) * dp(18)).y((b[1] - me[1] + faixa.height / 2).toFloat())
                    .scaleX(1.3f).scaleY(1.3f).setDuration(900).setInterpolator(android.view.animation.DecelerateInterpolator())
                    .withEndAction { v.animate().alpha(0f).setDuration(250).withEndAction { removeView(v) }.start() }.start()
            }
            destino.scaleX = 1.06f; destino.scaleY = 1.06f
            destino.animate().scaleX(1f).scaleY(1f).setDuration(300).start()
            destino.findViewWithTag<View>("likes")?.let { bd -> bd.scaleX = 1.6f; bd.scaleY = 1.6f; bd.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(android.view.animation.OvershootInterpolator(2f)).start() }
        }, 750)
    }
    private var pendente: JSONObject? = null
    private var alvoLinha = -1
    private var filaRows: List<View> = emptyList()

    /** o ingresso do meio VOA até o lugar dele na lista e fica lá */
    private val fimAnuncio = Runnable {
        val c = centro ?: return@Runnable
        val j = last ?: pendente ?: return@Runnable
        val alvo = alvoLinha
        filaRows = emptyList()
        mostraFila(j, alvo)
        val ticket = c.getChildAt(1)
        val destino = filaRows.getOrNull(alvo)
        if (ticket == null || destino == null) {
            // a música ficou lá no fim da fila: só some devagar
            c.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(350).withEndAction { removeView(c); if (centro === c) centro = null }.start()
            return@Runnable
        }
        // espera a lista se arrumar na tela pra saber onde fica a linha
        fila.post { fila.post {
            val a = IntArray(2); val b = IntArray(2)
            ticket.getLocationInWindow(a); destino.getLocationInWindow(b)
            if (ticket.width == 0 || destino.width == 0) { removeView(c); centro = null; destino.alpha = 1f; return@post }
            c.getChildAt(0)?.animate()?.alpha(0f)?.setDuration(250)?.start() // some o "NOVO PEDIDO"
            ticket.pivotX = 0f; ticket.pivotY = 0f
            ticket.animate()
                .translationX((b[0] - a[0]).toFloat()).translationY((b[1] - a[1]).toFloat())
                .scaleX(destino.width.toFloat() / ticket.width).scaleY(destino.height.toFloat() / ticket.height)
                .setDuration(750).setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())
                .withEndAction {
                    // encaixou: a linha da lista aparece no lugar e o ingresso voador some
                    destino.alpha = 1f
                    destino.scaleX = 1.08f; destino.scaleY = 1.08f
                    destino.animate().scaleX(1f).scaleY(1f).setDuration(260).start()
                    removeView(c); if (centro === c) centro = null
                }.start()
        } }
    }

    /** pedido novo: o cartão entra pela direita, fica 7 s e sai (não mexe no vídeo) */
    private fun showRequest(nw: JSONObject, j: JSONObject) {
        if (videoOn) { anunciaPedido(nw, j); return }
        val by = nw.optString("by").ifBlank { "alguém" }
        val idx = nw.optInt("idx", -1)
        val item = j.optJSONArray("items")?.optJSONObject(idx)
        val now = nw.optBoolean("now")
        val clean = nw.optString("title").replace(Regex("""\s*[\(\[][^\)\]]*[\)\]]"""), "").trim()
        reqKicker.text = if (now) "TOCANDO AGORA" else "ENTROU NA FILA"
        reqTitle.text = clean.substringAfter(" - ", clean)
        reqSub.text = if (now) "pedido de $by" else "pedido de $by · toca em ${fmt(nw.optLong("in"))}"
        reqCover.removeAllViews()
        val src = item ?: j.optJSONObject("now")?.takeIf { now }
        if (src != null && src.optString("thumb").isNotBlank())
            reqCover.addView(cover(src, 84, 9), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        reqCover.visibility = if (reqCover.childCount > 0) View.VISIBLE else View.GONE
        removeCallbacks(hideReq); removeCallbacks(hideFila); hideFilaNow()
        req.animate().cancel()
        req.visibility = View.VISIBLE
        req.post {
            req.translationX = (req.width + dp(40)).toFloat(); req.alpha = 1f
            req.animate().translationX(0f).setDuration(450).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }
        postDelayed(hideReq, 7_000)
    }

    // ---------------------------------------------------------------- fila na lateral (começo de cada música)

    private fun hideFilaNow() {
        if (fila.visibility != View.VISIBLE) return
        fila.animate().cancel()
        fila.animate().alpha(0f).setDuration(400).withEndAction { fila.visibility = View.GONE; fila.alpha = 1f }.start()
    }

    /** "Ana Castela - Boiadeira (Clipe Oficial)" -> "Boiadeira" */
    private fun songName(t: String): String {
        val c = t.replace(Regex("""\s*[\(\[][^\)\]]*[\)\]]"""), "").replace(Regex("""\s*\|.*$"""), "").trim()
        return c.substringAfter(" - ", c).ifBlank { t }
    }

    private fun avatarFor(by: String): Pair<String, Int> {
        if (by.isBlank()) return "?" to Color.parseColor("#64748B")
        if (by.startsWith("DJ") || by.contains("automátic")) return "🎧" to Color.parseColor("#7C3AED")
        val cols = intArrayOf(0xFFDB2777.toInt(), 0xFF0891B2.toInt(), 0xFF16A34A.toInt(), 0xFFEA580C.toInt(), 0xFF7C3AED.toInt(), 0xFFE11D48.toInt(), 0xFF2563EB.toInt())
        return by.trim().first().uppercaseChar().toString() to cols[Math.floorMod(by.lowercase().hashCode(), cols.size)]
    }

    private fun filaRow(title: String, by: String, now: Boolean): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.argb(if (now) 215 else 185, 15, 12, 30)); cornerRadius = dp(99).toFloat()
                if (now) setStroke(dp(2), Color.parseColor("#22D3EE"))
            }
            setPadding(dp(6), dp(6), dp(16), dp(6))
        }
        val (ini, col) = avatarFor(by)
        row.addView(TextView(context).apply {
            text = ini; gravity = Gravity.CENTER; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(col) }
        }, LinearLayout.LayoutParams(dp(34), dp(34)))
        val col2 = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        val top = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(text(title, if (now) 16f else 15f, Color.WHITE, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END },
            LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        if (now) top.addView(EqView(context), LinearLayout.LayoutParams(dp(16), dp(13)).apply { leftMargin = dp(6) })
        col2.addView(top, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        val who = when {
            by.isBlank() -> if (now) "tocando agora" else "na fila"
            by.startsWith("DJ") || by.contains("automátic") -> if (now) "DJ automático · tocando" else "DJ automático"
            else -> if (now) "$by pediu · tocando" else "$by pediu"
        }
        col2.addView(text(who, 12f, if (now) Color.parseColor("#A5F3FC") else Color.parseColor("#CBD5E1"), false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        row.addView(col2, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        return row
    }

    /** com vídeo passando: a lista de ingressos aparece de 40 em 40 minutos (e depois de cada pedido novo) */
    private fun maybeShowFila(j: JSONObject) {
        if (j.optJSONObject("now") == null || !videoOn || idle || centro != null) return
        val agora = android.os.SystemClock.elapsedRealtime()
        if (filaAt != 0L && agora - filaAt < FILA_CADA) return
        mostraFila(j)
    }

    /** INGRESSOS DA FILA: a que está tocando ("agora no palco") e as próximas, cada uma com "pedido por" */
    private fun mostraFila(j: JSONObject, esconde: Int = -1, curtida: Int = -1, faixa: View? = null) {
        val now = j.optJSONObject("now") ?: return
        if (!videoOn || idle) return
        filaAt = android.os.SystemClock.elapsedRealtime()
        fila.removeAllViews()
        fila.addView(text("🎟️  INGRESSOS DA FILA", 14f, Color.WHITE, true).apply {
            letterSpacing = 0.12f; setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), Color.BLACK); setPadding(dp(4), 0, 0, dp(8))
        })
        if (faixa != null) fila.addView(faixa, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(26) })
        val rows = ArrayList<View>()
        val tn = now.optString("title")
        rows += ingresso(songName(tn), artista(tn), now.optString("by"), "▶ AGORA NO PALCO", false, true, now.optInt("likes"), curtida == 0,
            bthumb = now.optString("bthumb"))
        val items = j.optJSONArray("items")
        for (k in 0 until minOf(4, items?.length() ?: 0)) items!!.optJSONObject(k)?.let {
            val t = it.optString("title")
            val dest = k == newIdx && android.os.SystemClock.elapsedRealtime() < forceUntil
            rows += ingresso(songName(t), listOf(artista(t), "em ${fmt(it.optLong("in"))}").filter { x -> x.isNotBlank() }.joinToString(" · "),
                it.optString("by"), (if (dest) "★ NOVO · " else "") + "Nº " + String.format("%02d", k + 1), false, dest,
                it.optInt("likes"), curtida == k + 1, bthumb = it.optString("bthumb"))
        }
        rows.forEach { fila.addView(it, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }) }
        removeCallbacks(hideReq); req.animate().cancel(); req.visibility = View.GONE
        fila.animate().cancel(); fila.alpha = 1f
        fila.visibility = View.VISIBLE
        filaRows = rows
        rows.forEachIndexed { i, r ->
            if (i == esconde) { r.alpha = 0f; r.translationX = 0f; return@forEachIndexed } // o ingresso voando ocupa esse lugar
            r.alpha = 0f; r.translationX = dp(70).toFloat()
            r.animate().alpha(1f).translationX(0f).setStartDelay(150L + i * 120L).setDuration(380)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }
        removeCallbacks(hideFila); postDelayed(hideFila, FILA_FICA)
    }

    private val hideReq = Runnable {
        req.animate().translationX((req.width + dp(40)).toFloat()).setDuration(400)
            .withEndAction { req.visibility = View.GONE }.start()
    }

    private fun round(color: Int, r: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(r).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    /** escolhido no celular: luzes, neon, laser ou claro */
    fun setStyle(s: String) {
        if (s == style || s !in themes) return
        style = s; th = themes.getValue(s)
        build()
        listShown = true
        last?.let { update(it) }
    }

    /** com vídeo passando o fundo some e fica só o vídeo por trás */
    private fun fillRank(r: JSONObject?) {
        val ppl = r?.optJSONArray("people"); val songs = r?.optJSONArray("songs")
        val key = r?.toString() ?: ""
        if (key == rankKey) return
        rankKey = key
        hasRank = (ppl?.length() ?: 0) >= 2 || (songs?.length() ?: 0) >= 1
        rankCard.removeAllViews()
        if (!hasRank) { rankCard.visibility = View.GONE; return }
        rankCard.addView(text("🏆  RANKING DA FESTA", 16f, Color.parseColor("#FACC15"), true))
        val cols = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        val medals = listOf("🥇", "🥈", "🥉")
        if ((ppl?.length() ?: 0) > 0) {
            val c = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            c.addView(text("Quem mais pediu", 12f, Color.parseColor("#C4B5FD"), true))
            for (i in 0 until ppl!!.length()) {
                val o = ppl.getJSONObject(i); val n = o.optInt("c")
                c.addView(text("${medals[i]} ${o.optString("n")} · $n música${if (n == 1) "" else "s"}", 15f, Color.WHITE, i == 0).apply { maxWidth = dp(260) })
            }
            cols.addView(c)
        }
        if ((songs?.length() ?: 0) > 0) {
            val c = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(if (cols.childCount > 0) dp(28) else 0, 0, 0, 0) }
            c.addView(text("Mais curtidas", 12f, Color.parseColor("#C4B5FD"), true))
            for (i in 0 until songs!!.length()) {
                val o = songs.getJSONObject(i)
                c.addView(text("👍 ${o.optInt("l")}  ${o.optString("t")}", 15f, Color.WHITE, i == 0).apply { maxWidth = dp(320) })
            }
            cols.addView(c)
        }
        rankCard.addView(cols)
    }

    private fun pushIdleQr() {
        onHomeData?.invoke()
    }

    /** nada tocando: mostra a tela de espera com o QR grande (e esconde o resto) */
    private fun setIdle(on: Boolean) {
        if (on == idle) { if (on) { pill.visibility = View.GONE; side.visibility = View.GONE; qrCard.visibility = View.GONE }; return }
        idle = on
        if (on) {
            // nada tocando: quem aparece é a tela inicial do app (por baixo deste painel)
            pill.visibility = View.GONE; side.visibility = View.GONE; qrCard.visibility = View.GONE
        } else {
            qrCard.visibility = View.VISIBLE
            listShown = !listShown; applyCycle(true)
        }
    }

    fun setVideo(on: Boolean) {
        if (on == videoOn) return
        videoOn = on
        bg.visibility = if (on || webTheme.isNotEmpty()) View.GONE else View.VISIBLE
        if (!on) bg.invalidate()
        if (on) pill.visibility = View.GONE else last?.let { update(it) }
        last?.let { fillRadio(it) }
    }

    /** barra de rádio: aparece com vídeo passando e uma música da festa tocando */
    private fun fillRadio(j: JSONObject) {
        maybeShowFila(j)
        val now = j.optJSONObject("now")
        val on = videoOn && !idle && now != null
        if (on != radioOn) {
            radioOn = on
            applyRadioShow()
            qrCard.visibility = if (on || idle) View.GONE else View.VISIBLE
            if (on) { side.visibility = View.GONE; pill.visibility = View.GONE }
            swapPhase = -1
        }
        if (now == null) return
        // "Ana Castela - Boiadeira (Clipe Oficial)" -> nome e cantor
        val full = now.optString("title").replace(Regex("""\s*[\(\[][^\)\]]*[\)\]]"""), "").trim()
        val dash = full.indexOf(" - ")
        rTitle.text = if (dash > 0) full.substring(dash + 3).trim() else full
        rArtist.text = if (dash > 0) full.substring(0, dash).trim() else ""
        rArtist.visibility = if (rArtist.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        val by = now.optString("by"); val likes = now.optInt("likes")
        rBy.text = listOfNotNull(
            if (by.isNotBlank()) (if (by == "DJ da Festa") "🎧 DJ automático" else "pedido de $by") else null,
            if (likes > 0) "👍 $likes" else null).joinToString("  ·  ")
        rPos = now.optLong("pos"); rDur = now.optLong("dur"); rAt = android.os.SystemClock.elapsedRealtime(); rPlaying = now.optBoolean("playing", true)
        rEq.on = rPlaying; rEq.invalidate()
        val items = j.optJSONArray("items")
        val nk = buildString { for (k in 0 until minOf(3, items?.length() ?: 0)) items!!.optJSONObject(k)?.let { append(it.optString("title")).append('|') }; append(covers.size) }
        if (nk != rNextKey) {
            rNextKey = nk
            rNext.removeAllViews()
            for (k in 0 until minOf(3, items?.length() ?: 0)) {
                val it = items!!.getJSONObject(k)
                val c = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
                val cv = cover(it, 44, 8)
                c.addView(cv, LinearLayout.LayoutParams(dp(78), dp(46)))
                val t = it.optString("title").replace(Regex("""\s*[\(\[][^\)\]]*[\)\]]"""), "").let { x -> x.substringAfter(" - ", x) }
                c.addView(text(t, 11f, Color.WHITE, true).apply { maxWidth = dp(78); setPadding(0, dp(4), 0, 0) })
                c.addView(text("em ${fmt(it.optLong("in"))}", 10f, Color.parseColor("#CBD5E1"), false).apply { tag = "in$k" })
                rNext.addView(c, LinearLayout.LayoutParams(dp(78), LayoutParams.WRAP_CONTENT).apply { if (k > 0) leftMargin = dp(10) })
            }
        } else for (k in 0 until rNext.childCount) {
            (rNext.findViewWithTag<TextView>("in$k"))?.text = "em ${fmt(items?.optJSONObject(k)?.optLong("in") ?: 0)}"
        }
        val hasNext = rNext.childCount > 0
        rNextCol.visibility = if (hasNext) View.VISIBLE else View.GONE
        rDivider.visibility = if (hasNext) View.VISIBLE else View.GONE
        tickRadio()
    }

    private fun tickRadio() {
        if (!radioOn) return
        val pos = (rPos + if (rPlaying) android.os.SystemClock.elapsedRealtime() - rAt else 0L).coerceAtLeast(0)
        val dur = rDur
        rPosText.text = fmtClock(if (dur > 0) minOf(pos, dur) else pos)
        rDurText.text = if (dur > 0) fmtClock(dur) else ""
        val w = rTrack.width
        if (w > 0) rFill.layoutParams = (rFill.layoutParams as LayoutParams).apply {
            width = if (dur > 0) (w * (pos.toFloat() / dur).coerceIn(0f, 1f)).toInt() else 0
        }
        rFill.requestLayout()
    }

    /** anúncio da troca de música: a barra sobe pra cima dele (onde = o lugar dela no anúncio) e, quando ele sai, volta
     *  pro vídeo sem sumir (onde = null) */
    fun barraNoAnuncio(onde: FrameLayout?) {
        if (onde === radioFora) return
        radioFora = onde
        (radio.parent as? android.view.ViewGroup)?.removeView(radio)
        (onde ?: this).addView(radio, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        rKicker?.text = if (onde != null) "PRÓXIMA MÚSICA" else "TOCANDO AGORA"
        if (onde == null) radioAte = android.os.SystemClock.elapsedRealtime() + 6_000
        applyRadioShow()
    }

    /** a música que vai entrar, na hora (a festa só manda a lista nova daqui a pouco) */
    fun vaiTocar(titulo: String) {
        val j = last ?: return
        val n = JSONObject(j.toString())
        val fila = j.optJSONArray("items") ?: org.json.JSONArray()
        val pulou = fila.optJSONObject(0)?.optString("title") == titulo
        n.put("now", (if (pulou) JSONObject(fila.getJSONObject(0).toString()) else JSONObject()).put("title", titulo).put("pos", 0).put("dur", 0).put("playing", false))
        if (pulou) n.put("items", org.json.JSONArray().also { a -> for (k in 1 until fila.length()) a.put(fila.get(k)) })
        fillRadio(n)
    }

    /** a barra fica escondida e aparece 10 s a cada minuto (no mesmo segundo em todas as TVs) */
    private fun applyRadioShow() {
        val show = radioOn && (radioFora != null || android.os.SystemClock.elapsedRealtime() < radioAte || (System.currentTimeMillis() / 1000) % 60 >= 50)
        setCorner(radioOn && !show)
        if (show == radioShown) return
        radioShown = show
        radio.animate().cancel()
        if (show) {
            tickRadio(); syncRadioQr()
            radio.visibility = View.VISIBLE; radio.alpha = 0f; radio.translationY = dp(30).toFloat()
            radio.animate().alpha(1f).translationY(0f).setDuration(450).start()
        } else radio.animate().alpha(0f).translationY(dp(30).toFloat()).setDuration(400)
            .withEndAction { if (!radioShown) radio.visibility = View.GONE }.start()
    }

    /** QR no cartãozinho do canto de baixo: desce da barra quando ela some e volta quando ela aparece */
    private fun setCorner(on: Boolean) {
        if (on == cornerOn) return
        cornerOn = on
        rCorner.animate().cancel()
        if (on) {
            syncRadioQr()
            rCorner.visibility = View.VISIBLE; rCorner.alpha = 0f
            rCorner.translationY = dp(36).toFloat(); rCorner.scaleX = 0.85f; rCorner.scaleY = 0.85f
            rCorner.pivotX = 0f; rCorner.pivotY = dp(80).toFloat()
            rCorner.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setStartDelay(250).setDuration(500)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        } else rCorner.animate().alpha(0f).translationY(dp(36).toFloat()).setStartDelay(0).setDuration(300)
            .withEndAction { if (!cornerOn) rCorner.visibility = View.GONE }.start()
    }

    /** QR da barra (música; o Wi-Fi entra a cada 10 s se estiver configurado) e o carrossel das frases */
    private fun syncRadioQr() {
        val wifi = qrWifiBmp
        val showWifi = wifi != null && (System.currentTimeMillis() / 10_000) % 2 == 0L
        val bmp = if (showWifi) wifi else qrPartyBmp
        if (rQr.tag !== bmp) { rQr.tag = bmp; rQr.setImageBitmap(bmp) }
        if (rCornerQr.tag !== bmp) { rCornerQr.tag = bmp; rCornerQr.setImageBitmap(bmp) }
        val fv = if (showWifi) View.INVISIBLE else View.VISIBLE
        barFaixa?.let { if (it.visibility != fv) it.visibility = fv }
        cantoFaixa?.let { if (it.visibility != fv) it.visibility = fv }
        // cartãozinho do canto: o passo a passo vai trocando (3 s cada)
        val st = if (showWifi) 9 else ((System.currentTimeMillis() / 3_000) % 3).toInt()
        if (st != cornerStep) {
            // Wi-Fi: sem mostrar o nome da rede, só "Wi-Fi" bem grande (o QR já conecta)
            val txt: CharSequence = if (showWifi) android.text.SpannableStringBuilder().apply {
                append(wifiIcone(rCornerStep.textSize * 1.9f)); append(" Wi-Fi"); setSpan(android.text.style.RelativeSizeSpan(1.9f), 0, length, 0)
                setSpan(android.text.style.ForegroundColorSpan(Color.parseColor("#22D3EE")), 0, length, 0)
                append("\nAponte a câmera")
            } else Icones.troca(context, CORNER_STEPS[st], rCornerStep.textSize)
            val first = cornerStep < 0
            cornerStep = st
            // no QR do Wi-Fi não tem "Peça a sua" (isso é só no QR da música)
            rCornerTitle.visibility = View.GONE
            if (first || !cornerOn) rCornerStep.text = txt
            else rCornerStep.animate().alpha(0f).translationY(-dp(8).toFloat()).setDuration(220).withEndAction {
                rCornerStep.text = txt; rCornerStep.translationY = dp(8).toFloat()
                rCornerStep.animate().alpha(1f).translationY(0f).setDuration(260).start()
            }.start()
        }
        // carrossel: troca de frase a cada 3 s; a de cima sobe e a de baixo vira a principal
        val idx = ((System.currentTimeMillis() / 3_000) % PHRASES.size).toInt()
        if (idx == carIdx || carRows.size < 4) return
        val first = carIdx < 0 || !radioShown
        carIdx = idx
        if (first) { carOne.text = PHRASES[idx]; carOne.alpha = 1f; carOne.translationY = 0f; return }
        // a frase sai subindo e a próxima entra de baixo (só uma na tela)
        carOne.animate().cancel()
        carOne.animate().alpha(0f).translationY(-dp(14).toFloat()).setDuration(260).withEndAction {
            carOne.text = PHRASES[idx]; carOne.translationY = dp(14).toFloat()
            carOne.animate().alpha(1f).translationY(0f).setDuration(320)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }.start()
    }

    private fun fillCar(idx: Int) {
        val n = PHRASES.size
        for (k in 0 until 4) {
            carRows[k].text = PHRASES[((idx - 1 + k) % n + n) % n]
            styleRow(carRows[k], k == 1)
        }
    }

    private fun styleRow(tv: TextView, main: Boolean) {
        tv.textSize = if (main) 13f else 10f
        tv.setTextColor(if (main) Color.parseColor("#FDE68A") else Color.argb(110, 253, 230, 138))
    }

    private companion object Frases {
        const val QR_DP = 68
        /** temas da tela inicial -> cores do painel */
        val WEB_THEMES = mapOf("balada" to "neon", "rodeio" to "luzes", "verao" to "luzes", "palco" to "luzes", "disco" to "neon",
            "funk" to "neon", "arraia" to "luzes", "samba" to "luzes", "niver" to "claro", "rave" to "neon")
        val CORNER_STEPS = listOf("📷 1. Aponte a câmera\ndo celular aqui", "🔎 2. Busque e toque\nna sua música", "📺 3. Pronto! Ela toca\naqui na TV")
        const val ROW_DP = 34
        /** frases que passam embaixo do QR (uma de cada vez) */
        val PHRASES = listOf(
            "NÃO GOSTOU DA MÚSICA? A CULPA É SUA.",
            "A PISTA É SUA: ESCOLHA O HIT.",
            "AQUI TODO MUNDO É DJ.",
            "SEM FILA NO DJ: ESCANEIE E TOQUE.",
            "ESCANEOU, TOCOU. VOCÊ É O DJ!",
            "VOCÊ NO COMANDO DO SOM",
        )
    }

    private fun fmtClock(ms: Long): String { val s = ms / 1000; return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

    private fun text(s: String, size: Float, color: Int, bold: Boolean) = TextView(context).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }

    private fun avatar(v: TextView, name: String) {
        val (bg, fg) = avatarColors[(name.hashCode() and 0x7fffffff) % avatarColors.size]
        v.text = name.trim().take(1).uppercase().ifBlank { "♪" }
        v.gravity = Gravity.CENTER
        v.textSize = 12f; v.typeface = Typeface.DEFAULT_BOLD
        v.setTextColor(Color.parseColor(fg))
        v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(bg)) }
    }

    private fun fmt(ms: Long): String {
        val t = ms / 1000
        return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, (t / 60) % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
    }

    /** chega do celular a cada 2 s */
    fun update(j: JSONObject) {
        if (!j.optBoolean("on")) { visibility = View.GONE; last = null; if (partyOn) { partyOn = false; pushIdleQr() }; return }
        visibility = View.VISIBLE
        if (!partyOn) { partyOn = true; pushIdleQr() }
        last = j
        if (j.has("style")) {
            val st = j.optString("style")
            val web = if (st in WEB_THEMES) st else ""
            if (web != webTheme) {
                webTheme = web
                bg.visibility = if (videoOn || web.isNotEmpty()) View.GONE else View.VISIBLE
                pushIdleQr()
            }
            // as cores do painel (fila, barra) seguem o tema mais parecido
            setStyle(WEB_THEMES[st] ?: st)
        }
        val nw = j.optJSONObject("new")
        if (nw != null && nw.optInt("seq") != lastSeq) {
            val first = lastSeq == -1
            lastSeq = nw.optInt("seq")
            if (!first) {
                // pedido novo: mostra a lista agora, com a música da pessoa destacada
                newIdx = nw.optInt("idx", -1)
                forceUntil = android.os.SystemClock.elapsedRealtime() + 30_000
                val by = nw.optString("by").ifBlank { "alguém" }
                // aviso de pedido novo: cartão com a capa que entra pela direita (o vídeo continua normal)
                if (by.isNotEmpty()) showRequest(nw, j)
                applyCycle(true)
            }
        } else if (nw != null) newIdx = nw.optInt("idx", -1)
        val lk = j.optJSONObject("like")
        if (lk != null && lk.optInt("seq") != lastLike) {
            val first = lastLike == -1
            lastLike = lk.optInt("seq")
            if (!first) anunciaCurtida(lk, j)
        }
        val now = j.optJSONObject("now")
        if (now != null) {
            pill.visibility = View.VISIBLE
            val by = now.optString("by")
            avatar(pillAvatar, by)
            pillText.text = android.text.SpannableStringBuilder().apply {
                val st = length; append(now.optString("title"))
                setSpan(android.text.style.StyleSpan(Typeface.BOLD), st, length, 0)
                if (by.isNotBlank()) append(" · pedido por $by")
            }
        } else pill.visibility = View.GONE
        val firstItem = j.optJSONArray("items")?.optJSONObject(0)
        pillNext.text = firstItem?.let { "a seguir: ${it.optString("title")} · em ${fmt(it.optLong("in"))}" } ?: ""
        pillNext.visibility = if (firstItem == null) View.GONE else View.VISIBLE
        if (now == null && firstItem != null) {
            pill.visibility = View.VISIBLE; avatar(pillAvatar, ""); pillText.text = "A festa vai começar"
        }
        // tela limpa: a faixa de cima só aparece quando não tem vídeo passando
        if (videoOn) pill.visibility = View.GONE

        val left = j.optLong("left")
        val items = j.optJSONArray("items")
        val n = items?.length() ?: 0
        val count = j.optInt("count").coerceAtLeast(n)
        leftText.text = listOfNotNull(
            if (count > 3) "+ ${count - 3} na fila" else null,
            if (left > 0) "fila: ${(left + 59_999) / 60_000} min" else null,
        ).joinToString("  ·  ")
        val highlight = if (android.os.SystemClock.elapsedRealtime() < forceUntil) newIdx else -1
        // só redesenha o cartão quando a fila muda; senão atualiza só os tempos (Fire Stick agradece)
        val key = buildString {
            append(highlight).append('|')
            for (k in 0 until minOf(n, 3)) items!!.optJSONObject(k)?.let { append(it.optString("title")).append(it.optString("by")).append(it.optString("thumb")).append('|') }
            if (highlight >= 3) append(highlight)
            append(covers.size)
        }
        if (key == listKey && timeViews.isNotEmpty()) {
            timeViews.forEach { (tv, idx, prefix) -> items?.optJSONObject(idx)?.let { tv.text = prefix + "em ${fmt(it.optLong("in"))}" } }
        } else {
            listKey = key
            timeViews.clear()
            list.removeAllViews()
            if (n == 0) {
                list.addView(bigCard(null, false))
            } else {
                list.addView(bigCard(items!!.getJSONObject(0), highlight == 0))
                // as duas de depois, pequenas; um pedido novo mais pro fim aparece no lugar da segunda
                val small = mutableListOf<Int>()
                if (n > 1) small += 1
                if (highlight >= 2) small += highlight else if (n > 2) small += 2
                if (small.isNotEmpty()) {
                    val rowL = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                    small.forEachIndexed { k, idx ->
                        val o = items.optJSONObject(idx) ?: j.optJSONObject("new")?.let { nw ->
                            JSONObject().put("title", nw.optString("title")).put("by", nw.optString("by")).put("in", nw.optLong("in"))
                        } ?: return@forEachIndexed
                        rowL.addView(smallCard(idx, o, highlight == idx), LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (k > 0) leftMargin = dp(8)
                        })
                    }
                    list.addView(rowL, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
                }
            }
        }

        val url = j.optString("url")
        if (url != qrUrl && url.isNotBlank()) {
            qrUrl = url
            try { qrPartyBmp = fancyQr(url, 300, MUSIC_A, MUSIC_B, "🎵"); qr.setImageBitmap(qrPartyBmp); swapPhase = -1 } catch (_: Exception) {}
            try {
                val big = fancyQr(url, 600, MUSIC_A, MUSIC_B, "🎵")
                val out = java.io.ByteArrayOutputStream()
                big.compress(Bitmap.CompressFormat.PNG, 100, out)
                idleQrData = "data:image/png;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                pushIdleQr()
            } catch (_: Exception) {}
        }
        // Wi-Fi da festa: QR que conecta o celular direto na rede
        val w = j.optString("wifi")
        if (w != wifiKey) {
            wifiKey = w
            if (w.isNotEmpty()) try {
                val wb = fancyQr(w, 600, WIFI_A, WIFI_B, "📶")
                val out = java.io.ByteArrayOutputStream()
                wb.compress(Bitmap.CompressFormat.PNG, 100, out)
                idleWifiData = "data:image/png;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                qrWifiBmp = fancyQr(w, 300, WIFI_A, WIFI_B, "📶")
            } catch (_: Exception) {} else qrWifiBmp = null
            swapPhase = -1
            if (w.isEmpty()) idleWifiData = ""
            wifiName.text = j.optString("wifiName")
            pushIdleQr()
        }
        val bn = j.optString("bar"); val bf = j.optBoolean("fechado")
        if (bn != barNome || bf != barFechado) { barNome = bn; barFechado = bf; pushIdleQr() }
        setIdle(j.optBoolean("idle") && url.isNotBlank())
        fillRadio(j)
        fillRank(j.optJSONObject("rank"))
    }

    /** cartão grande: a próxima música, com capa e contagem */
    private fun bigCard(it: JSONObject?, mine: Boolean): View {
        val c = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(16), dp(12))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.argb(235, 124, 58, 237), Color.argb(235, 14, 116, 144))).apply {
                cornerRadius = dp(20).toFloat()
                if (mine) setStroke(dp(3), th.hiStroke)
            }
        }
        if (it == null) {
            c.addView(text("A fila está vazia.\nPeça a primeira pelo QR Code!", 17f, Color.WHITE, true).apply { isSingleLine = false; maxLines = 3 })
            return c
        }
        c.addView(cover(it, 104, 16), LinearLayout.LayoutParams(dp(104), dp(104)))
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        col.addView(text(if (mine) "PEDIDO NOVO · PRÓXIMA" else "PRÓXIMA MÚSICA", 11f, Color.parseColor("#CFFAFE"), true))
        col.addView(text(it.optString("title"), 17f, Color.WHITE, true).apply { isSingleLine = false; maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        val by = it.optString("by")
        val likes = it.optInt("likes")
        val byLine = listOfNotNull(if (by.isNotBlank()) (if (by == "DJ da Festa") "🎧 DJ automático" else "pedido de $by") else null,
            if (likes > 0) "👍 $likes" else null).joinToString("  ·  ")
        if (byLine.isNotBlank()) col.addView(text(byLine, 12f, Color.parseColor("#F5D0FE"), true))
        col.addView(text("em ${fmt(it.optLong("in"))}", 22f, Color.WHITE, true).also { tv -> timeViews += Triple(tv, bigIdx, "") })
        c.addView(col, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        return c
    }

    /** cartão pequeno: as que vêm depois */
    private fun smallCard(i: Int, it: JSONObject, mine: Boolean): View {
        val c = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(10), dp(6))
            background = if (mine) GradientDrawable().apply { setColor(th.hiBg); cornerRadius = dp(14).toFloat(); setStroke(dp(2), th.hiStroke) }
                else round(Color.argb(218, 15, 18, 34), 14)
        }
        c.addView(cover(it, 44, 10), LinearLayout.LayoutParams(dp(44), dp(44)))
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), 0, 0, 0) }
        col.addView(text(it.optString("title"), 12f, Color.WHITE, true))
        val prefix = if (mine) "pedido novo · " else "${i + 1}ª · "
        col.addView(text(prefix + "em ${fmt(it.optLong("in"))}", 11f,
            if (mine) Color.parseColor("#F5D0FE") else Color.parseColor("#CBD5E1"), mine).also { tv -> timeViews += Triple(tv, i, prefix) })
        c.addView(col, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        return c
    }

    /** capa da música (baixa da internet); sem capa, um quadrado colorido com a inicial */
    private fun cover(it: JSONObject, size: Int, radius: Int): View {
        val title = it.optString("title")
        val pair = avatarColors[(title.hashCode() and 0x7fffffff) % avatarColors.size]
        val f = FrameLayout(context).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor(pair.second)); cornerRadius = dp(radius).toFloat() }
            clipToOutline = true
        }
        f.addView(TextView(context).apply {
            text = title.trim().take(1).uppercase(); gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            textSize = size / 2.6f; typeface = Typeface.DEFAULT_BOLD
        }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val url = it.optString("thumb").replace("hqdefault", "mqdefault")
        if (url.startsWith("http")) {
            val img = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            f.addView(img, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            val got = covers[url]
            if (got != null) img.setImageBitmap(got) else loadCover(url)
        }
        return f
    }

    private val covers = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?) = size > 30
    }
    private val loading = HashSet<String>()

    private fun loadCover(url: String) {
        if (!loading.add(url)) return
        Thread {
            val bmp = try {
                val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 6000; c.readTimeout = 8000
                val b = c.inputStream.use { s -> s.readBytes() }
                android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)
            } catch (_: Exception) { null }
            post {
                loading.remove(url)
                if (bmp != null) { covers[url] = bmp; last?.let { update(it) } }
            }
        }.start()
    }



    /** a lista aparece a cada 1 minuto e fica 30 s; um pedido novo mostra na hora */
    private val cycle = object : Runnable {
        override fun run() {
            applyCycle(false)
            postDelayed(this, 1000)
        }
    }

    private fun applyCycle(now: Boolean) {
        tickRadio()
        // ranking: 15 s a cada 5 minutos (todas as TVs juntas)
        val showRank = hasRank && !idle && (System.currentTimeMillis() / 1000) % 300 in 150 until 165
        if (showRank != (rankCard.visibility == View.VISIBLE)) {
            rankCard.animate().cancel()
            if (showRank) { rankCard.visibility = View.VISIBLE; rankCard.alpha = 0f; rankCard.animate().alpha(1f).setDuration(400).start() }
            else rankCard.animate().alpha(0f).setDuration(400).withEndAction { rankCard.visibility = View.GONE }.start()
        }
        applyRadioShow()
        if (idle || radioOn) { side.visibility = View.GONE; if (radioOn) syncRadioQr(); return }
        val t = android.os.SystemClock.elapsedRealtime()
        // com Wi-Fi: o QR do canto troca entre Wi-Fi e música a cada 10 s (a explicação longa fica escondida)
        val wifiBmp = qrWifiBmp
        if (wifiBmp != null && qrPartyBmp != null) {
            val phase = ((System.currentTimeMillis() / 10_000) % 2).toInt()
            if (phase != swapPhase) {
                swapPhase = phase
                qrInfo.visibility = View.GONE; infoShown = false
                swapInfo.visibility = View.VISIBLE
                val wifi = phase == 0
                qr.animate().cancel(); qr.alpha = 0f
                qr.setImageBitmap(if (wifi) wifiBmp else qrPartyBmp)
                qrFaixa?.visibility = if (wifi) View.INVISIBLE else View.VISIBLE
                qr.animate().alpha(1f).setDuration(350).start()
                swapTitle.text = if (wifi) android.text.SpannableStringBuilder(wifiIcone(swapTitle.textSize * 1.3f)).append("  Wi-Fi") else Icones.musica(context, swapTitle.textSize, "  2. Peça sua música")
                swapSub.text = if (wifi) "Aponte a câmera e conecte" else "Escolha e já começa na TV"
                swapDots.text = if (wifi) "●  ○" else "○  ●"
                swapDots.setTextColor(Color.parseColor(if (wifi) "#22D3EE" else "#F0ABFC"))
                qrCard.background = round(th.panel, 16, Color.parseColor(if (wifi) "#22D3EE" else "#F0ABFC"))
            }
        } else {
            if (swapInfo.visibility == View.VISIBLE) {
                swapInfo.visibility = View.GONE; swapPhase = -1
                qrPartyBmp?.let { qr.setImageBitmap(it) }
                qrFaixa?.visibility = View.VISIBLE
                qrCard.background = round(th.panel, 16, if (style == "neon") th.bannerStroke else th.stroke)
            }
            // explicação do QR code: aparece 20 s a cada 2 minutos (o QR fica sempre)
            val info = (System.currentTimeMillis() / 1000) % 120 < 20
            if (info != infoShown || now) {
                infoShown = info
                qrInfo.animate().cancel()
                if (info) { qrInfo.visibility = View.VISIBLE; qrInfo.alpha = 0f; qrInfo.animate().alpha(1f).setDuration(400).start() }
                else qrInfo.animate().alpha(0f).setDuration(400).withEndAction { qrInfo.visibility = View.GONE }.start()
            }
        }
        // mesmo relógio do dia em todas as TVs: aparecem e somem juntas
        val show = t < forceUntil || (System.currentTimeMillis() / 1000) % 60 < 30
        if (t >= forceUntil && newIdx >= 0 && !show) newIdx = -1
        if (show == listShown && !now) return
        listShown = show
        side.animate().cancel()
        if (show) {
            side.visibility = View.VISIBLE
            side.animate().alpha(1f).translationX(0f).setDuration(350).start()
            last?.let { update(it) }
        } else {
            side.animate().alpha(0f).translationX(dp(60).toFloat()).setDuration(350)
                .withEndAction { side.visibility = View.GONE }.start()
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(cycle) }

    override fun onDetachedFromWindow() { removeCallbacks(cycle); super.onDetachedFromWindow() }

    /**
     * QR no visual do SoundBeat (prévia 5): pontinhos em losango com azul em degradê, "olhos" arredondados
     * e uma bolinha azul com o ícone branco no meio (o QR aguenta porque usa a correção de erro mais forte).
     */
    private fun fancyQr(text: String, size: Int, c1: Int, c2: Int, icon: String): Bitmap {
        val margin = 2
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
            mapOf(com.google.zxing.EncodeHintType.MARGIN to margin,
                com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.H))
        val n = m.width
        val n0 = n - 2 * margin
        val cell = size.toFloat() / n
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), c1, c2, android.graphics.Shader.TileMode.CLAMP)
        }
        val eyes = listOf(margin to margin, n - margin - 7 to margin, margin to n - margin - 7)
        fun inEye(x: Int, y: Int) = eyes.any { (ex, ey) -> x in ex until ex + 7 && y in ey until ey + 7 }
        val mid = n / 2; val hole = (n0 * 0.11).toInt() // espaço do ícone no meio
        val path = android.graphics.Path()
        for (y in 0 until n) for (x in 0 until n) {
            if (!m[x, y] || inEye(x, y)) continue
            if (kotlin.math.abs(x - mid) <= hole && kotlin.math.abs(y - mid) <= hole) continue
            // losango que encosta no vizinho (o leitor vê os quadradinhos inteiros)
            val l = x * cell; val t = y * cell; val e = cell * 0.02f
            path.moveTo(l + cell / 2, t + e); path.lineTo(l + cell - e, t + cell / 2)
            path.lineTo(l + cell / 2, t + cell - e); path.lineTo(l + e, t + cell / 2); path.close()
        }
        c.drawPath(path, p)
        // os 3 "olhos" dos cantos: quadrados arredondados (é o que a câmera procura primeiro)
        val white = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for ((ex, ey) in eyes) {
            val l = ex * cell; val t = ey * cell
            c.drawRoundRect(android.graphics.RectF(l, t, l + 7 * cell, t + 7 * cell), cell * 2.2f, cell * 2.2f, p)
            c.drawRoundRect(android.graphics.RectF(l + cell, t + cell, l + 6 * cell, t + 6 * cell), cell * 1.5f, cell * 1.5f, white)
            c.drawRoundRect(android.graphics.RectF(l + 2 * cell, t + 2 * cell, l + 5 * cell, t + 5 * cell), cell, cell, p)
        }
        // ícone no meio: bolinha azul em degradê com o símbolo branco
        val r = (hole + 0.5f) * cell
        val cx = size / 2f; val cy = size / 2f
        c.drawCircle(cx, cy, r, white)
        c.drawCircle(cx, cy, r * 0.92f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(cx - r, cy - r, cx + r, cy + r, c1, c2, android.graphics.Shader.TileMode.CLAMP)
        })
        if (icon == "📶" || icon == "🎵") {
            val d = context.getDrawable(if (icon == "📶") R.drawable.wifi_ico else R.drawable.musica_ico)!!.mutate()
            d.setTint(Color.WHITE)
            val ir = (r * 0.55f).toInt()
            d.setBounds((cx - ir).toInt(), (cy - ir).toInt(), (cx + ir).toInt(), (cy + ir).toInt()); d.draw(c)
        } else {
            val tp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = r * 1.0f; textAlign = android.graphics.Paint.Align.CENTER }
            val fm = tp.fontMetrics
            c.drawText(icon, cx, cy - (fm.ascent + fm.descent) / 2f, tp)
        }
        return bmp
    }

    /** faixa azul inclinada "PEÇA SUA MÚSICA" (igual à do SoundBeat), por cima da parte de baixo do QR */
    private fun faixa(sp: Float) = TextView(context).apply {
        text = "PEÇA SUA MÚSICA"; textSize = sp; setTextColor(Color.WHITE)
        typeface = Fonte.de(context, 700) ?: Typeface.DEFAULT_BOLD; letterSpacing = 0.04f
        gravity = Gravity.CENTER; maxLines = 1
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#3B82F6"), Color.parseColor("#1D4ED8")))
        setPadding(dp(7), dp(3), dp(7), dp(3))
        rotation = -3f; elevation = dp(14).toFloat()
    }
    private var barFaixa: TextView? = null
    private var cantoFaixa: TextView? = null
    private var qrFaixa: TextView? = null

    private val MUSIC_A = Color.parseColor("#38BDF8")
    private val MUSIC_B = Color.parseColor("#1D4ED8")
    private val WIFI_A = Color.parseColor("#0369A1")
    private val WIFI_B = Color.parseColor("#0891B2")

}
