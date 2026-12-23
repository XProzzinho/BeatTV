package com.geanalves.simulplay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject

/**
 * Karaokê na TV: a letra que o celular mandou aparece grande embaixo do vídeo,
 * no tempo da música. A linha que está sendo cantada vai pintando de azul, e a próxima fica logo embaixo.
 * posicao() = onde a música está agora (ms), ou null se não é a música desta letra.
 */
class KaraokeView(ctx: Context, private val posicao: (Int) -> Long?) : FrameLayout(ctx) {
    private val ui = Handler(Looper.getMainLooper())
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private var ligado = false
    private var id = -1
    private var linhas: List<String> = emptyList()
    private var tempos: List<Long> = emptyList()
    private var atraso = 0L
    @Volatile var ajuste = 0
    private var ultimaLinha = -2
    private var ultimoCorte = -1

    private val fundo = View(ctx).apply {
        background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
            intArrayOf(Color.argb(235, 3, 6, 18), Color.argb(170, 3, 6, 18), Color.TRANSPARENT))
    }
    private val caixa = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
    private val selo = TextView(ctx).apply {
        textSize = 15f; setTextColor(Color.WHITE); typeface = Fonte.de(ctx, 700) ?: Typeface.DEFAULT_BOLD
        letterSpacing = 0.12f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#DB2777"), Color.parseColor("#7C3AED"))).apply { cornerRadius = dp(99).toFloat() }
        setPadding(dp(16), dp(6), dp(16), dp(6))
    }
    private val atual = TextView(ctx).apply {
        textSize = 44f; setTextColor(Color.WHITE); typeface = Fonte.de(ctx, 700) ?: Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER; maxLines = 2; setShadowLayer(14f, 0f, 3f, Color.BLACK)
        setLineSpacing(0f, 0.95f)
    }
    private val proxima = TextView(ctx).apply {
        textSize = 28f; setTextColor(Color.parseColor("#A5B4FC")); typeface = Fonte.de(ctx, 500) ?: Typeface.DEFAULT
        gravity = Gravity.CENTER; maxLines = 2; alpha = 0.85f; setShadowLayer(10f, 0f, 2f, Color.BLACK)
    }

    private val passo = object : Runnable {
        override fun run() { try { pinta() } catch (_: Exception) {}; if (ligado) ui.postDelayed(this, 80) }
    }

    init {
        visibility = View.GONE
        isClickable = false; isFocusable = false
        addView(fundo, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply { })
        caixa.addView(selo, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
        caixa.addView(atual, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        caixa.addView(proxima, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        addView(caixa, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            leftMargin = dp(60); rightMargin = dp(60); bottomMargin = dp(34) })
        // o fundo escuro só embaixo (o vídeo continua aparecendo em cima)
        (fundo.layoutParams as LayoutParams).apply { height = dp(300); gravity = Gravity.BOTTOM }
    }

    /** mensagem "karaoke" do celular */
    fun update(j: JSONObject) {
        if (!j.optBoolean("on")) { desliga(); return }
        id = j.optInt("id", -1)
        if (j.has("ajuste")) ajuste = j.optInt("ajuste")
        val titulo = j.optString("title")
        selo.text = "🎤 KARAOKÊ" + if (titulo.isNotBlank()) "  ·  $titulo" else ""
        val ls = j.optJSONArray("linhas"); val ts = j.optJSONArray("tempos")
        linhas = if (ls != null) List(ls.length()) { ls.optString(it) } else emptyList()
        tempos = if (ts != null) List(ts.length()) { ts.optLong(it) } else emptyList()
        atraso = j.optLong("atraso")
        ultimaLinha = -2; ultimoCorte = -1
        when {
            j.optBoolean("procurando") -> { atual.text = "Procurando a letra..."; atual.setTextColor(Color.WHITE); proxima.text = "" }
            linhas.isEmpty() || tempos.size != linhas.size -> { atual.text = "Essa música não tem letra no tempo"; atual.setTextColor(Color.WHITE); proxima.text = "Escolha outra versão no celular" }
        }
        visibility = View.VISIBLE
        if (!ligado) { ligado = true; ui.post(passo) }
    }

    fun desliga() {
        ligado = false; ui.removeCallbacks(passo)
        linhas = emptyList(); tempos = emptyList(); id = -1
        visibility = View.GONE
    }

    /** some quando a TV para (e volta quando o celular mandar a próxima letra) */
    fun esconde(v: Boolean) { if (ligado) visibility = if (v) View.GONE else View.VISIBLE }

    private fun pinta() {
        if (linhas.isEmpty() || tempos.size != linhas.size) return
        val p0 = posicao(id) ?: return
        val p = p0 - atraso - ajuste
        var i = -1
        for (k in tempos.indices) { if (tempos[k] <= p) i = k else break }
        if (i < 0) {
            // antes da primeira linha: contagem pra começar
            if (ultimaLinha != -1) {
                ultimaLinha = -1; ultimoCorte = -1
                atual.setTextColor(Color.WHITE)
                proxima.text = linhas[0]
            }
            val falta = tempos[0] - p
            atual.text = if (falta in 1..3999) "${(falta / 1000) + 1}..." else "♪ ♪ ♪"
            return
        }
        val linha = linhas[i]
        val ini = tempos[i]
        val fim = tempos.getOrNull(i + 1) ?: (ini + 5000)
        // a linha vai pintando conforme é cantada (até 85% do tempo dela, depois fica toda pintada)
        val dur = ((fim - ini) * 0.85).toLong().coerceAtLeast(400)
        val frac = ((p - ini).toFloat() / dur).coerceIn(0f, 1f)
        val corte = (linha.length * frac).toInt()
        if (i != ultimaLinha) {
            ultimaLinha = i
            proxima.text = linhas.getOrNull(i + 1) ?: ""
            atual.alpha = 0.4f; atual.animate().alpha(1f).setDuration(180).start()
        }
        if (corte != ultimoCorte) {
            ultimoCorte = corte
            val sp = SpannableString(linha)
            if (corte > 0) sp.setSpan(ForegroundColorSpan(Color.parseColor("#38BDF8")), 0, corte, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            atual.setTextColor(Color.WHITE)
            atual.text = sp
        }
    }
}
