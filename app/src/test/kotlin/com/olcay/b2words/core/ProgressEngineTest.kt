package com.olcay.b2words.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ProgressEngineTest {

    private fun engine(total: Int = 100, seed: Int = 1) = ProgressEngine(total, Random(seed))

    @Test fun `ilk kullanim - 5 aktif kelime, REVIEW gizli`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 3)
        assertEquals(listOf(0, 1, 2, 3, 4), s.current)
        assertNull(s.reviewId)
        assertEquals(0, e.counts(s).learned)
        assertEquals(100, e.counts(s).remaining)
    }

    @Test fun `small - gun sonunda 3 kelime learned, sonraki gun REVIEW gorunur`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 3)
        e.ensureDay(s, 2, 3)
        assertEquals(listOf(0, 1, 2), s.learned)
        assertEquals(listOf(3, 4, 5, 6, 7), s.current)   // görünmeyen 4. ve 5. kelime ertesi güne kalır
        assertNotNull(s.reviewId)
        assertTrue(s.reviewId in s.learned)
        assertEquals(97, e.counts(s).remaining)
    }

    @Test fun `large veya ikisi birlikte - gunde 5 kelime, cift sayim yok`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 5)
        e.ensureDay(s, 2, 5)
        assertEquals(listOf(0, 1, 2, 3, 4), s.learned)
        assertEquals(s.learned.size, s.learned.toSet().size)
    }

    @Test fun `ayni gun tekrar calistirilinca hicbir sey degismez`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 3); e.ensureDay(s, 2, 3)
        val before = s.copy(current = s.current.toMutableList(), learned = s.learned.toMutableList())
        assertFalse(e.ensureDay(s, 2, 3))
        assertEquals(before.current, s.current)
        assertEquals(before.learned, s.learned)
        assertEquals(before.reviewId, s.reviewId)
    }

    @Test fun `kullanilmayan gunler icin otomatik kelime uretilmez`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 3)
        e.ensureDay(s, 30, 3)          // 29 gün sonra açıldı
        assertEquals(3, s.learned.size)
    }

    @Test fun `eksi - sadece ilgili satir degisir, sira ve REVIEW korunur`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 3); e.ensureDay(s, 2, 3)
        val review = s.reviewId
        val before = s.current.toList()
        assertTrue(e.replace(s, 1, before[1]))
        assertEquals(before[0], s.current[0])
        assertEquals(before[2], s.current[2])
        assertNotEquals(before[1], s.current[1])
        assertTrue(before[1] in s.known)
        assertEquals(review, s.reviewId)
        assertEquals(3, s.learned.size)               // learned artmaz
        assertEquals(100 - 3 - 1, e.counts(s).remaining)
    }

    @Test fun `bayat dokunus yanlis kelimeyi silmez`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 3)
        val old = s.current[0]
        assertTrue(e.replace(s, 0, old))
        assertFalse(e.replace(s, 0, old))             // aynı ikona ikinci hızlı dokunuş
        assertEquals(1, s.known.size)
    }

    @Test fun `art arda 10 degistirme - veri tutarli`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 5)
        repeat(10) { i -> val slot = i % 5; e.replace(s, slot, s.current[slot]) }
        assertEquals(10, s.known.size)
        assertEquals(5, s.current.size)
        assertEquals(5, s.current.toSet().size)
        assertTrue(s.current.none { it in s.known })
        e.ensureDay(s, 2, 5)
        assertTrue(s.learned.none { it in s.known })   // bilinenler learned/REVIEW'a girmez
    }

    @Test fun `bilinen kelime bir daha gelmez ve REVIEW olmaz`() {
        val e = engine(total = 20); val s = ProgressState()
        e.ensureDay(s, 1, 3)
        val k = s.current[0]; e.replace(s, 0, k)
        for (d in 2L..20L) {
            e.ensureDay(s, d, 3)
            assertFalse(k in s.current)
            assertNotEquals(k, s.reviewId)
        }
    }

    @Test fun `REVIEW gun icinde sabit, ertesi gun mumkunse farkli`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 5); e.ensureDay(s, 2, 5)
        val r1 = s.reviewId
        e.ensureDay(s, 2, 5); assertEquals(r1, s.reviewId)
        e.ensureDay(s, 3, 5); assertNotEquals(r1, s.reviewId)
    }

    @Test fun `havuz tukenince hata yok, learned tekrar edilir`() {
        val e = engine(total = 7); val s = ProgressState()
        for (d in 1L..10L) e.ensureDay(s, d, 3)
        assertTrue(e.poolExhausted(s))
        assertTrue(s.current.isNotEmpty())
        assertTrue(s.current.all { it in s.learned })
        assertEquals(s.current.size, s.current.toSet().size)
        assertFalse(s.reviewId in s.current)
    }

    @Test fun `hepsi bilinirse bos liste, hata yok`() {
        val e = engine(total = 4); val s = ProgressState()
        e.ensureDay(s, 1, 5)
        while (s.current.isNotEmpty()) e.replace(s, 0, s.current[0])
        e.ensureDay(s, 2, 5)
        assertTrue(s.current.isEmpty())
        assertNull(s.reviewId)
        assertEquals(1f, e.counts(s).progress)
    }

    @Test fun `ilerleme hesabi spesifikasyondaki ornekle ayni`() {
        val c = Counts(total = 2000, learned = 50, known = 20)
        assertEquals(1930, c.remaining)
        assertEquals(0.02525, c.progress.toDouble(), 0.0001)
    }

    @Test fun `geri al - kelime siradaki ilk yeni kelime olur`() {
        val e = engine(); val s = ProgressState()
        e.ensureDay(s, 1, 3)
        val k = s.current[0]; e.replace(s, 0, k)
        e.undoKnown(s, k)
        assertFalse(k in s.known)
        e.ensureDay(s, 2, 5)
        assertTrue(k in s.current || k in s.learned)
    }
}
