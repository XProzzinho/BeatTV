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
        a.onMessage(JSONObject().put("t", "anuncios").put("ids", JSONArray().put("abc123")))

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

        // vídeo que nunca começa: o anúncio não fica preso
        load(2); idle(500); assertTrue(ad.naTela)
        idle(31_000); assertFalse("ficou preso na tela", ad.naTela)
        // parar tudo tira o anúncio
        load(3); idle(300); assertTrue(ad.naTela)
        a.onMessage(JSONObject().put("t", "stop")); idle(); assertFalse(ad.naTela)
    }
}
