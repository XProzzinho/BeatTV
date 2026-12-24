package com.geanalves.simulplay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Reações dos convidados na TV: cada toque no celular vira um emoji que sobe balançando do pé da tela.
 * Muita gente junto na mesma reação mostra o contador "🔥 x23".
 * Parado não desenha nada (não pesa no Fire Stick).
 */
class ReacoesView(c: Context) : View(c) {
    companion object {
        /** a ordem é o número que vem do celular */
        val EMOJIS = listOf("🔥", "❤️", "👏", "😂", "😍", "🎉")
        private const val MAXIMO = 60
        private const val JANELA = 4000L
        private const val COMBO = 12
    }
    private class P(val e: Int, val x: Float, val t0: Long, val dur: Long, val tam: Float, val balanco: Float, val fase: Float, val alt: Float, val nome: String)

    private val d = resources.displayMetrics.density
    private val vivos = ArrayList<P>()
    private val figuras = arrayOfNulls<Bitmap>(EMOJIS.size)
    private val r = RectF()
    private val pb = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val fundo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val letra = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; color = Color.WHITE; textAlign = Paint.Align.CENTER }
    private val rnd = Random(SystemClock.uptimeMillis())
    // quantas de cada uma nos últimos segundos: [hora, quantas]
    private val conta = Array(EMOJIS.size) { ArrayDeque<LongArray>() }
    private var comboE = -1; private var comboN = 0; private var comboMudou = 0L; private var comboAte = 0L
    private val ultimoNome = HashMap<String, Long>()

    init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** os emojis viram figura uma vez só: desenhar texto colorido a cada quadro é lento na TV */
    private fun figura(e: Int): Bitmap = figuras[e] ?: run {
        val lado = (64 * d).toInt()
        val b = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = lado * 0.76f; textAlign = Paint.Align.CENTER; color = Color.WHITE }
        val m = p.fontMetrics
        Canvas(b).drawText(EMOJIS[e], lado / 2f, lado / 2f - (m.ascent + m.descent) / 2, p)
        figuras[e] = b; b
    }

    fun mostra(e: Int, quantas: Int, nome: String) {
        if (e !in EMOJIS.indices || width == 0) return
        val agora = SystemClock.uptimeMillis()
        val n = quantas.coerceIn(1, 10)
        val base = 0.31f + rnd.nextFloat() * 0.61f     // longe do canto do QR; os toques da mesma pessoa saem de perto um do outro
        // o nome aparece só na primeira de cada pessoa (e de novo depois de 6 s)
        val quem = nome.trim().take(16)
        val comNome = quem.isNotEmpty() && agora - (ultimoNome[quem] ?: -99_999L) > 6000
        if (comNome) { if (ultimoNome.size > 100) ultimoNome.clear(); ultimoNome[quem] = agora }
        for (i in 0 until n) {
            while (vivos.size >= MAXIMO) vivos.removeAt(0)
            vivos += P(e, (base + (rnd.nextFloat() - 0.5f) * 0.10f * min(i, 4)).coerceIn(0.29f, 0.95f), agora + i * 90L, 2600L + rnd.nextInt(900),
                (38 + rnd.nextInt(18)) * d, (10 + rnd.nextInt(16)) * d, rnd.nextFloat() * 6.28f, 0.50f + rnd.nextFloat() * 0.25f, if (i == 0 && comNome) quem else "")
        }
        val q = conta[e]; q.addLast(longArrayOf(agora, n.toLong()))
        while (q.isNotEmpty() && agora - q.first()[0] > JANELA) q.removeFirst()
        val total = q.sumOf { it[1] }.toInt()
        // outra reação só toma o lugar do contador se já estiver maior
        if (total >= COMBO && (comboE == e || agora > comboAte || total > comboN)) { comboE = e; comboN = total; comboMudou = agora; comboAte = agora + 2200 }
        postInvalidateOnAnimation()
    }

    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        val agora = SystemClock.uptimeMillis()
        val w = width.toFloat(); val h = height.toFloat()
        val it = vivos.iterator()
        while (it.hasNext()) {
            val p = it.next()
            val u = (agora - p.t0) / p.dur.toFloat()
            if (u < 0f) continue
            if (u >= 1f) { it.remove(); continue }
            val sobe = 1f - (1f - u) * (1f - u)                       // sai rápido e vai parando
            val y = h + p.tam / 2 - sobe * h * p.alt
            val x = p.x * w + sin(u * 7f + p.fase) * p.balanco
            val s = p.tam * (if (u < 0.12f) 0.4f + u / 0.12f * 0.75f else if (u < 0.2f) 1.15f - (u - 0.12f) / 0.08f * 0.15f else 1f)
            val a = if (u > 0.7f) (1f - u) / 0.3f else 1f
            pb.alpha = (a * 255).toInt()
            cv.save(); cv.rotate(sin(u * 6f + p.fase) * 12f, x, y)
            r.set(x - s / 2, y - s / 2, x + s / 2, y + s / 2); cv.drawBitmap(figura(p.e), null, r, pb)
            cv.restore()
            if (p.nome.isNotEmpty()) {
                letra.textSize = 13 * d; letra.alpha = (a * 255).toInt()
                val lw = letra.measureText(p.nome) / 2 + 9 * d; val cy = y + s / 2 + 12 * d
                fundo.shader = null; fundo.color = Color.argb((a * 190).toInt(), 12, 20, 44)
                r.set(x - lw, cy - 10 * d, x + lw, cy + 10 * d); cv.drawRoundRect(r, 10 * d, 10 * d, fundo)
                cv.drawText(p.nome, x, cy + 4.6f * d, letra)
            }
        }
        if (comboE >= 0 && agora < comboAte) {
            val falta = comboAte - agora; val a = min(1f, falta / 400f)
            val pulo = 1f + 0.28f * (1f - min(1f, (agora - comboMudou) / 220f))
            val cx = w / 2; val cy = h * 0.80f
            letra.textSize = 34 * d; letra.alpha = (a * 255).toInt()
            val t = "x$comboN"; val tw = letra.measureText(t); val em = 44 * d; val meia = (em + 8 * d + tw) / 2 + 18 * d
            cv.save(); cv.scale(pulo, pulo, cx, cy)
            r.set(cx - meia, cy - 32 * d, cx + meia, cy + 32 * d)
            fundo.color = Color.BLACK; fundo.alpha = (a * 235).toInt()
            fundo.shader = LinearGradient(r.left, 0f, r.right, 0f, intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#3B82F6"), Color.parseColor("#1D4ED8")), null, Shader.TileMode.CLAMP)
            cv.drawRoundRect(r, 32 * d, 32 * d, fundo); fundo.shader = null
            val ex = cx - meia + 18 * d
            pb.alpha = (a * 255).toInt(); r.set(ex, cy - em / 2, ex + em, cy + em / 2); cv.drawBitmap(figura(comboE), null, r, pb)
            cv.drawText(t, ex + em + 8 * d + tw / 2, cy + 12 * d, letra)
            cv.restore()
        } else comboE = -1
        if (vivos.isNotEmpty() || comboE >= 0) postInvalidateOnAnimation()
    }

    /** pros testes */
    val naTela: Int get() = vivos.size
    val combo: Int get() = if (comboE >= 0) comboN else 0
}
