package com.geanalves.simulplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Gera prints da tela da TV (só pra conferir o visual). Rode com -Dshots=1 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class ScreensTest {
    private fun shot(v: View, name: String) {
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val dir = File("build/shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun screens() {
        if (System.getProperty("shots").isNullOrEmpty()) return
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val root = a.window.decorView.rootView
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        a.onSearching(); shadowOf(Looper.getMainLooper()).idle()
        shot(root, "tv_1_procurando")
        a.onConnected("Galaxy do Gean", "127.0.0.1"); shadowOf(Looper.getMainLooper()).idle()
        shot(root, "tv_2_conectado")
        a.onMessage(JSONObject().put("t", "audio").put("on", true).put("delay", 300))
        shadowOf(Looper.getMainLooper()).idle()
        shot(root, "tv_3_caixinha")
        a.onMessage(JSONObject().put("t", "audio").put("on", false))
        val items = org.json.JSONArray()
        listOf("Ai Se Eu Te Pego" to "João", "Garota de Ipanema" to "Bia", "Tá Escrito" to "Carlos",
            "Sorriso Maroto" to "Ana", "Asa Branca" to "").forEachIndexed { i, (t, b) ->
            items.put(JSONObject().put("title", t).put("by", b).put("in", 106_000L + i * 205_000L))
        }
        a.onMessage(JSONObject().put("t", "party").put("on", true).put("url", "http://192.168.0.10:47802/festa")
            .put("now", JSONObject().put("title", "Evidências").put("by", "Ana"))
            .put("items", items).put("count", 9).put("left", 2_530_000L))
        shadowOf(Looper.getMainLooper()).idle()
        shot(root, "tv_4_festa")
        // pedido novo: lista aparece com a música da pessoa destacada
        items.put(JSONObject().put("title", "Evidências (ao vivo)").put("by", "Maria").put("in", 1_131_000L))
        fun party(seq: Int) = JSONObject().put("t", "party").put("on", true).put("url", "http://192.168.0.10:47802/festa")
            .put("now", JSONObject().put("title", "Evidências").put("by", "Ana"))
            .put("items", items).put("count", 10).put("left", 2_740_000L)
            .put("new", JSONObject().put("seq", seq).put("title", "Evidências (ao vivo)").put("by", "Maria").put("idx", 2).put("in", 1_131_000L))
        a.onMessage(party(1)); shadowOf(Looper.getMainLooper()).idle()
        a.onMessage(party(2)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        shot(root, "tv_5_pedido_novo")
        for (st in listOf("luzes", "neon", "laser")) {
            a.onMessage(party(2).put("style", st)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
            a.onMessage(party(3 + st.length)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
            shot(root, "tv_6_estilo_$st")
        }
        // com vídeo passando: lista de ingressos, anúncio de pedido no meio e depois a lista
        val pp = MainActivity::class.java.getDeclaredField("party").apply { isAccessible = true }.get(a) as PartyPanel
        MainActivity::class.java.getDeclaredField("kind").apply { isAccessible = true }.set(a, "youtube")
        pp.setVideo(true)
        a.onMessage(party(20)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500))
        shot(root, "tv_7_ingressos")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16000))
        pp.setVideo(true)
        a.onMessage(party(21)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900))
        shot(root, "tv_8_anuncio_pedido")
        pp.setVideo(true)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5500))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(800))
        shot(root, "tv_8b_voando")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2000))
        shot(root, "tv_9_lista_depois")
        // curtida: a lista abre com a faixa "LUCAS CURTIU"
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16000))
        items.getJSONObject(0).put("likes", 3); items.getJSONObject(2).put("likes", 1)
        fun curtiu(seq: Int) = party(21).put("like", JSONObject().put("seq", seq).put("by", "Lucas").put("title", "Ai Se Eu Te Pego").put("idx", 0).put("now", false).put("likes", 3))
        a.onMessage(curtiu(1)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        pp.setVideo(true)
        a.onMessage(curtiu(2)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1300))
        shot(root, "tv_10_curtiu")
        // pedido pelo app com conta Premium: o cartaz com o nome, o nível e a música
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16000))
        pp.setVideo(true)
        a.onMessage(party(30).put("new", JSONObject().put("seq", 30).put("title", "Wesley Safadão - Devagarinho")
            .put("by", "Gean · Premium Diamante").put("idx", 2).put("in", 214_000L)))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900))
        shot(root, "tv_11_cartaz_premium")
        // reações dos convidados subindo por cima do vídeo
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16000))
        fun reage(e: Int, c: Int, n: String) { a.onMessage(JSONObject().put("t", "reacao").put("e", e).put("c", c).put("n", n)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(170)) }
        reage(1, 2, "Ana"); reage(2, 3, "Bia"); reage(4, 1, "Carlos"); reage(3, 2, "João"); reage(5, 2, "Lucas")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        shot(root, "tv_12_reacoes")
        repeat(5) { reage(0, 5, "Gean") }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        shot(root, "tv_13_reacoes_combo")
    }
}
