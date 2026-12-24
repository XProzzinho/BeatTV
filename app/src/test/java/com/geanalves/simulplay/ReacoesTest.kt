package com.geanalves.simulplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReacoesTest {
    private fun tela() = ReacoesView(RuntimeEnvironment.getApplication()).apply {
        measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY)); layout(0, 0, 1280, 720) }
    private fun ReacoesView.pinta() = draw(Canvas(Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)))

    @Test fun `sobe e some sozinha`() {
        val v = tela(); v.mostra(0, 3, "Ana"); assertEquals(3, v.naTela)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(5)); v.pinta(); assertEquals(0, v.naTela)
    }
    @Test fun `numero errado nao quebra`() { val v = tela(); v.mostra(-1, 1, ""); v.mostra(99, 1, ""); v.mostra(1, 9999, "x".repeat(200)); assertEquals(10, v.naTela); v.pinta() }
    @Test fun `muita gente nao passa do limite e mostra o contador`() {
        val v = tela(); repeat(50) { v.mostra(0, 10, "P$it") }
        assertTrue(v.naTela <= 60); assertEquals(500, v.combo); v.pinta()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(6)); v.pinta(); assertEquals(0, v.combo)
    }
}
