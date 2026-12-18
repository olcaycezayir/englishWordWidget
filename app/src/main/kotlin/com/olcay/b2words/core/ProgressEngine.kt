package com.olcay.b2words.core

import kotlin.random.Random

/**
 * Öğrenme durumu — Android'den bağımsız, saf Kotlin (birim testleriyle doğrulanır).
 *
 * Kelime durumları:
 *  - available    : henüz gösterilmemiş (pos'tan itibaren, known/learned/current dışında)
 *  - learning     : bugünün aktif kelimeleri  → [current] (sıra = satır sırası; ilk 3 Small, ilk 5 Large)
 *  - learned      : geçmiş günlerde çalışılmış → [learned]
 *  - alreadyKnown : kullanıcı "zaten biliyorum" dedi → [known]; bir daha gösterilmez, REVIEW'a girmez
 */
data class ProgressState(
    val current: MutableList<Int> = mutableListOf(),
    val known: MutableList<Int> = mutableListOf(),
    val learned: MutableList<Int> = mutableListOf(),
    val again: MutableList<Int> = mutableListOf(),   // yanlışlıkla bilinen işaretlenip geri alınanlar
    var pos: Int = 0,                                 // sıradaki gösterilmemiş kelime
    var reviewPos: Int = 0,                           // havuz tükenince learned içinde dönme imleci
    var lastDay: Long? = null,                        // son gün değişimi (epoch day)
    var reviewId: Int? = null,                        // günün REVIEW kelimesi
    var prevReviewId: Int? = null,                    // bir önceki günün REVIEW kelimesi
)

data class Counts(val total: Int, val learned: Int, val known: Int) {
    /** Kalan = toplam − öğrenilen − zaten bilinen (bugünün aktif kelimeleri kalana dahildir). */
    val remaining: Int get() = maxOf(0, total - learned - known)
    /** İlerleme = öğrenilen / (toplam − zaten bilinen). */
    val progress: Float get() {
        val target = total - known
        return if (target > 0) learned.toFloat() / target else 1f
    }
}

class ProgressEngine(private val total: Int, private val random: Random = Random.Default) {

    companion object {
        const val SLOTS = 5
    }

    fun counts(s: ProgressState) = Counts(total, s.learned.size, s.known.size)

    fun poolExhausted(s: ProgressState) = s.pos >= total

    /**
     * Gün değiştiyse: dünün gösterilen kelimeleri ([shownCount] kadar) learned'a geçer,
     * REVIEW yeniden seçilir. Aynı gün için tekrar çağrılırsa hiçbir şey değişmez.
     * Kullanılmayan günler için kelime üretilmez: aradaki gün sayısı ne olursa olsun tek bir geçiş yapılır.
     * @return gün değişimi yapıldıysa true
     */
    fun ensureDay(s: ProgressState, today: Long, shownCount: Int): Boolean {
        var changed = false
        if (s.lastDay != today) {
            if (s.lastDay != null) {
                repeat(minOf(shownCount, s.current.size)) {
                    val id = s.current.removeAt(0)
                    if (id !in s.known && id !in s.learned) s.learned.add(id)
                }
            }
            s.lastDay = today
            s.prevReviewId = s.reviewId
            s.reviewId = null
            changed = true
        }
        fill(s)
        ensureReview(s)
        return changed
    }

    /**
     * Eksi ikonu: "bu kelimeyi zaten biliyorum, yerine başka getir".
     * Yalnızca [slot] satırında hâlâ [wordId] varsa uygulanır — hızlı/art arda dokunmalarda
     * eski bir dokunuş yanlış kelimeyi silemez. Diğer satırların sırası ve REVIEW değişmez.
     * @return işlem yapıldıysa true
     */
    fun replace(s: ProgressState, slot: Int, wordId: Int): Boolean {
        if (s.current.getOrNull(slot) != wordId) return false
        if (wordId !in s.known) s.known.add(wordId)
        s.learned.remove(wordId)
        s.again.remove(wordId)
        val next = next(s, exclude = setOf(wordId))
        if (next != null) s.current[slot] = next else s.current.removeAt(slot)
        if (s.reviewId == wordId) { s.reviewId = null; ensureReview(s) }
        return true
    }

    /** Uygulamadaki listeden: kelimeyi alreadyKnown yapar (learned'dan da çıkar). */
    fun markKnown(s: ProgressState, wordId: Int) {
        val slot = s.current.indexOf(wordId)
        if (slot >= 0) { replace(s, slot, wordId); return }
        if (wordId !in s.known) s.known.add(wordId)
        s.learned.remove(wordId)
        if (s.reviewId == wordId) { s.reviewId = null; ensureReview(s) }
    }

    /** Yanlışlıkla bilinen işaretleneni geri al: sıradaki ilk yeni kelime olur. */
    fun undoKnown(s: ProgressState, wordId: Int) {
        if (!s.known.remove(wordId)) return
        if (wordId !in s.again) s.again.add(0, wordId)
        fill(s)
    }

    // ---------------------------------------------------------------------------------------

    private fun fill(s: ProgressState) {
        s.current.removeAll { it in s.known }
        while (s.current.size < SLOTS) s.current.add(next(s) ?: break)
    }

    private fun next(s: ProgressState, exclude: Set<Int> = emptySet()): Int? {
        while (s.again.isNotEmpty()) {
            val id = s.again.removeAt(0)
            if (id !in s.current && id !in s.known && id !in exclude) return id
        }
        while (s.pos < total) {
            val id = s.pos++
            if (id !in s.known && id !in s.current && id !in s.learned && id !in exclude) return id
        }
        // Havuz tükendi → öğrenilenleri sırayla tekrar göster (REVIEW kelimesiyle çakışmadan).
        if (s.learned.isEmpty()) return null
        repeat(s.learned.size) {
            val id = s.learned[s.reviewPos % s.learned.size]
            s.reviewPos = (s.reviewPos + 1) % s.learned.size
            if (id !in s.current && id != s.reviewId && id !in exclude) return id
        }
        return null
    }

    /** REVIEW: learned'dan rastgele; ekrandaki kelimelerle çakışmaz, mümkünse dünkünden farklı. */
    private fun ensureReview(s: ProgressState) {
        val r = s.reviewId
        if (r != null && r in s.learned && r !in s.known && r !in s.current) return
        val pool = s.learned.filter { it !in s.current && it !in s.known }
        if (pool.isEmpty()) { s.reviewId = null; return }
        val fresh = pool.filter { it != s.prevReviewId }
        val from = if (fresh.isNotEmpty()) fresh else pool
        s.reviewId = from[random.nextInt(from.size)]
    }
}
