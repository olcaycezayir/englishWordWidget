package com.olcay.b2words

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import java.time.LocalDate

/**
 * Öğrenme durumu (telefonda saklanır, internet gerekmez).
 *
 *  - current : şu an ekranda olan kelimeler (en fazla 5; 3'lük widget ilk 3'ünü gösterir)
 *  - pos     : listede sıradaki gösterilmemiş kelime
 *  - known   : "✓ Biliyorum" denen kelimeler → SİLİNİR, bir daha gösterilmez, Öğrendiklerim'e GİRMEZ
 *  - learned : gün bitince ekranda kalmış (Biliyorum denmemiş) kelimeler → Öğrendiklerim
 *  - again   : yanlışlıkla silinip geri alınanlar; önce bunlar gösterilir
 *
 * Akış:
 *  - "✓ Biliyorum" → kelime silinir, yerine hemen yenisi gelir.
 *  - Gece yarısı → ekranda gösterilen kelimeler (3 ya da 5) Öğrendiklerim'e geçer, sıradakiler gelir.
 *  - 5000 kelime bitince → widget yalnızca Öğrendiklerim'i sırayla tekrar gösterir.
 *    Tekrarda "✓ Biliyorum" → kelime Öğrendiklerim'den de silinir.
 */
object Progress {
    const val SLOTS = 5
    const val DEFAULT_COUNT = 3
    val ALLOWED_COUNTS = listOf(3, 5)

    private fun prefs(c: Context) = c.getSharedPreferences("molly_v2", Context.MODE_PRIVATE)

    private fun ints(s: String?): MutableList<Int> =
        s?.split(",")?.mapNotNull { it.toIntOrNull() }?.toMutableList() ?: mutableListOf()

    private fun str(list: List<Int>) = list.joinToString(",")

    // ---------- Widget başına 3/5 ayarı ----------
    fun countFor(c: Context, widgetId: Int) = prefs(c).getInt("count_$widgetId", DEFAULT_COUNT)
    fun setCountFor(c: Context, widgetId: Int, n: Int) = prefs(c).edit().putInt("count_$widgetId", n).apply()
    fun removeWidget(c: Context, widgetId: Int) = prefs(c).edit().remove("count_$widgetId").apply()

    /** Ekrandaki widget'ların en büyük kelime sayısı (gece kaç kelimenin Öğrendiklerim'e geçeceği). */
    fun shownCount(c: Context): Int {
        val ids = AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, WordWidget::class.java))
        return ids.maxOfOrNull { countFor(c, it) } ?: DEFAULT_COUNT
    }

    // ---------- Okuma ----------
    @Synchronized
    fun current(c: Context): List<Int> {
        ensureToday(c)
        return ints(prefs(c).getString("current", null))
    }

    @Synchronized fun known(c: Context): List<Int> = ints(prefs(c).getString("known", null))
    @Synchronized fun learned(c: Context): List<Int> = ints(prefs(c).getString("learned", null))

    fun seenCount(c: Context): Int = minOf(prefs(c).getInt("pos", 0), Words.all(c).size)
    fun inReview(c: Context): Boolean = prefs(c).getInt("pos", 0) >= Words.all(c).size

    // ---------- Gün değişimi ----------
    /** Gün değiştiyse ekranda gösterilmiş kelimeleri Öğrendiklerim'e taşır, boşlukları doldurur. */
    @Synchronized
    fun ensureToday(c: Context) {
        val p = prefs(c)
        val today = LocalDate.now().toEpochDay()
        val last = p.getLong("lastDay", Long.MIN_VALUE)
        val current = ints(p.getString("current", null))
        if (last != today) {
            if (last != Long.MIN_VALUE) {
                val known = ints(p.getString("known", null))
                val learned = ints(p.getString("learned", null))
                repeat(minOf(shownCount(c), current.size)) {
                    val i = current.removeAt(0)
                    // Biliyorum denenler asla Öğrendiklerim'e girmez; tekrardaki kelime zaten oradadır.
                    if (i !in known && i !in learned) learned.add(i)
                }
                p.edit().putString("learned", str(learned)).apply()
            }
            p.edit().putLong("lastDay", today).apply()
        }
        fill(c, current)
    }

    // ---------- Biliyorum ----------
    /** Kelimeyi siler: Öğrendiklerim'e girmez (oradaysa çıkar), yerine yenisi gelir. */
    @Synchronized
    fun markKnown(c: Context, index: Int) {
        val p = prefs(c)
        val known = ints(p.getString("known", null)).apply { if (index !in this) add(index) }
        val learned = ints(p.getString("learned", null)).apply { remove(index) }
        val current = ints(p.getString("current", null)).apply { remove(index) }
        p.edit().putString("known", str(known)).putString("learned", str(learned)).apply()
        fill(c, current)
    }

    /** Yanlışlıkla silineni geri al: kelime tekrar gösterilecekler sırasının en önüne girer. */
    @Synchronized
    fun undoKnown(c: Context, index: Int) {
        val p = prefs(c)
        val known = ints(p.getString("known", null)).apply { remove(index) }
        val again = ints(p.getString("again", null)).apply { if (index !in this) add(0, index) }
        p.edit().putString("known", str(known)).putString("again", str(again)).apply()
        fill(c, ints(p.getString("current", null)))
    }

    // ---------- Doldurma ----------
    private fun fill(c: Context, current: MutableList<Int>) {
        val p = prefs(c)
        val size = Words.all(c).size
        val known = ints(p.getString("known", null))
        val learned = ints(p.getString("learned", null))
        val again = ints(p.getString("again", null))
        var pos = p.getInt("pos", 0)
        var reviewPos = p.getInt("reviewPos", 0)

        current.removeAll { it in known }

        fun next(): Int? {
            while (again.isNotEmpty()) {
                val i = again.removeAt(0)
                if (i !in current && i !in known) return i
            }
            while (pos < size) {
                val i = pos++
                if (i !in known && i !in current && i !in learned) return i
            }
            // 5000 kelime bitti → yalnızca Öğrendiklerim sırayla tekrar edilir.
            if (learned.isEmpty()) return null
            repeat(learned.size) {
                val i = learned[reviewPos % learned.size]
                reviewPos = (reviewPos + 1) % learned.size
                if (i !in current) return i
            }
            return null
        }

        while (current.size < SLOTS) current.add(next() ?: break)
        p.edit()
            .putString("current", str(current))
            .putString("again", str(again))
            .putInt("pos", pos)
            .putInt("reviewPos", reviewPos)
            .apply()
    }
}
