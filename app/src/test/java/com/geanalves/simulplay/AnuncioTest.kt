package com.geanalves.simulplay

import android.os.Looper
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** o anúncio cobre a TV e só sai quando a música nova está tocando de verdade */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class AnuncioTest {
    private fun idle(ms: Long = 300) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }
    private fun <T> campo(o: Any, n: String): T { @Suppress("UNCHECKED_CAST") return o.javaClass.getDeclaredField(n).apply { isAccessible = true }.get(o) as T }

    @Test fun cobreAteTocar() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle(1000); a.onConnected("Celular", "127.0.0.1"); idle()
        val link = campo<Any>(a, "link")
        link.javaClass.getDeclaredField("synced").apply { isAccessible = true }.setBoolean(link, true)
        val ad = campo<Anuncio>(a, "anuncio")
        fun yt(st: Int) { (a.YtBridge(campo(a, "web"))).onState(st, 100.0, 200_000.0); idle(100) }
        fun load(id: Int) = a.onMessage(JSONObject().put("t", "load").put("id", id).put("kind", "youtube").put("url", "aaaaaaaaaaa")
            .put("title", "Música").put("anuncio", "abc123").put("anuncioMs", 10_000))
        fun state(id: Int, tocando: Boolean, at: Long) = a.onMessage(JSONObject().put("t", "state").put("id", id).put("playing", tocando).put("pos", 0).put("at", at))
        a.onMessage(JSONObject().put("t", "anuncios").put("ids", JSONArray().put("abc123").put("cheia1")).put("cantos", JSONArray().put("abc123")))

        load(1); state(1, false, 0); idle(1000)
        assertTrue("o anúncio não apareceu", ad.naTela)
        yt(1); assertTrue("saiu antes da hora (só pré-carregando)", ad.naTela)
        yt(5); idle(7500)
        state(1, true, SystemClock.elapsedRealtime() + 1500); yt(1)
        assertTrue("saiu antes da música começar", ad.naTela)
        yt(3); idle(1600)
        assertTrue("saiu com o vídeo ainda carregando", ad.naTela)
        yt(1); idle(200)
        assertFalse("não saiu quando a música começou", ad.naTela)

        // música começou cedo: o anúncio fica os 10 segundos dele, com ela tocando por baixo
        val entrou = SystemClock.elapsedRealtime()
        load(4); state(4, true, entrou + 500); idle(1000); yt(1)
        while (ad.naTela && SystemClock.elapsedRealtime() - entrou < 40_000) idle(100)
        val ficou = SystemClock.elapsedRealtime() - entrou
        assertTrue("ficou $ficou ms", ficou in 9_900..11_500)

        // anúncio pequeno no canto: espera um pouco, fica 20 s, some e volta depois de 2 minutos
        val arq = java.io.File(java.io.File(a.cacheDir, "anuncios").apply { mkdirs() }, "abc123")
        arq.outputStream().use { android.graphics.Bitmap.createBitmap(160, 90, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
        fun canto() = ad.canto.visibility == android.view.View.VISIBLE
        fun quando(aparece: Boolean): Long { val t = SystemClock.elapsedRealtime(); while (canto() != aparece && SystemClock.elapsedRealtime() - t < 300_000) { idle(200); Thread.sleep(2) }; return SystemClock.elapsedRealtime() - t }
        assertFalse(canto())
        quando(true).let { assertTrue("apareceu em $it", it in 20_000..45_000) }
        quando(false).let { assertTrue("ficou $it", it in 15_000..22_000) }
        quando(true).let { assertTrue("voltou em $it", it in 110_000..135_000) }
        // parou todos os do canto: some na hora
        a.onMessage(JSONObject().put("t", "anuncios").put("ids", JSONArray().put("abc123")).put("cantos", JSONArray()))
        idle(100); assertFalse("ficou depois de parado", canto())
        state(4, false, 0); idle(500); assertFalse("ficou com o vídeo pausado", canto())

        // barra da próxima música por cima do anúncio, já com o nome certo, e continua no vídeo quando ele sai
        val party = campo<PartyPanel>(a, "party"); val radio = campo<android.widget.FrameLayout>(party, "radio")
        fun txt(v: android.view.View): List<String> = if (v is android.widget.TextView) listOf(v.text.toString()) else if (v is android.view.ViewGroup) (0 until v.childCount).flatMap { txt(v.getChildAt(it)) } else emptyList()
        fun festa(estilo: String) = JSONObject().put("t", "party").put("on", true).put("style", estilo).put("url", "http://192.168.1.10:47802/festa")
            .put("now", JSONObject().put("title", "Velha").put("pos", 1000).put("dur", 200_000).put("playing", true))
            .put("items", JSONArray().put(JSONObject().put("title", "Ana Castela - Boiadeira").put("by", "Léo").put("in", 5000)))
        a.onMessage(festa("neon")); idle(500)
        a.onMessage(JSONObject().put("t", "load").put("id", 5).put("kind", "youtube").put("url", "bbbbbbbbbbb").put("title", "Ana Castela - Boiadeira").put("anuncio", "abc123").put("anuncioMs", 8000)); idle(600)
        assertTrue("a barra não subiu pro anúncio", radio.parent === ad.barra && radio.visibility == android.view.View.VISIBLE)
        assertTrue("nome errado: ${txt(radio)}", txt(radio).containsAll(listOf("PRÓXIMA MÚSICA", "Boiadeira", "Ana Castela", "pedido de Léo")))
        a.onMessage(festa("claro")); idle(300)   // trocar o estilo no meio não pode quebrar
        assertTrue(radio.parent === ad.barra)
        state(5, true, SystemClock.elapsedRealtime()); yt(1)
        while (ad.naTela) idle(100)
        assertTrue("a barra não voltou pro vídeo", radio.parent === party && radio.visibility == android.view.View.VISIBLE)
        assertTrue(txt(radio).contains("TOCANDO AGORA"))

        // vídeo que nunca começa: o anúncio não fica preso
        load(2); idle(500); assertTrue(ad.naTela)
        idle(31_000); assertFalse("ficou preso na tela", ad.naTela)
        // parar tudo tira o anúncio
        load(3); idle(300); assertTrue(ad.naTela)
        a.onMessage(JSONObject().put("t", "stop")); idle(); assertFalse(ad.naTela)
    }
}
