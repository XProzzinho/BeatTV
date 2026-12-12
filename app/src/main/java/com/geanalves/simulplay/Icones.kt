package com.geanalves.simulplay

import android.content.Context
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.DynamicDrawableSpan
import android.text.style.ImageSpan

/** símbolos azuis (música e Wi-Fi) no lugar dos emojis 🎵 e 📶 */
object Icones {
    fun span(ctx: Context, res: Int, px: Float): CharSequence {
        val d = ctx.getDrawable(res) ?: return ""
        d.setBounds(0, 0, px.toInt(), px.toInt())
        return SpannableString("W").apply { setSpan(ImageSpan(d, DynamicDrawableSpan.ALIGN_BASELINE), 0, 1, 0) }
    }
    /** "🎵 texto" com o símbolo de música do tamanho do texto */
    fun musica(ctx: Context, textPx: Float, resto: String): CharSequence =
        SpannableStringBuilder(span(ctx, R.drawable.musica_ico, textPx * 1.2f)).append(resto)

    private val MAPA = listOf("📷" to R.drawable.camera_ico, "🔎" to R.drawable.busca_ico, "🔍" to R.drawable.busca_ico,
        "📺" to R.drawable.tv_ico, "🎵" to R.drawable.musica_ico, "📶" to R.drawable.wifi_ico)
    /** troca os emojis do texto (📷 🔎 📺 🎵 📶) pelos símbolos desenhados */
    fun troca(ctx: Context, texto: CharSequence, textPx: Float): CharSequence {
        val sb = SpannableStringBuilder(texto)
        for ((e, res) in MAPA) {
            var i = sb.indexOf(e)
            while (i >= 0) {
                val d = ctx.getDrawable(res) ?: break
                val px = (textPx * 1.25f).toInt(); d.setBounds(0, 0, px, px)
                sb.setSpan(ImageSpan(d, DynamicDrawableSpan.ALIGN_BASELINE), i, i + e.length, 0)
                i = sb.indexOf(e, i + e.length)
            }
        }
        return sb
    }
}
