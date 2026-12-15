package com.olcay.b2words

import android.content.Context
import java.time.LocalDate

data class Word(val word: String, val pos: String, val definition: String, val example: String)

object Words {
    const val DEFAULT_COUNT = 3
    val ALLOWED_COUNTS = listOf(3, 5)

    @Volatile
    private var cache: List<Word>? = null

    /** assets/words.txt dosyasını okur. Satır biçimi: kelime|tür|tanım|örnek cümle */
    fun all(context: Context): List<Word> {
        cache?.let { return it }
        val list = context.assets.open("words.txt").bufferedReader().useLines { lines ->
            lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val p = line.split("|")
                    if (p.size == 4) Word(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim()) else null
                }
                .toList()
        }
        cache = list
        return list
    }

    /** Listeyi baştan sona kaç günde bitirdiğimiz (günde [count] kelimeyle). */
    fun dayCount(context: Context, count: Int): Int = maxOf(1, all(context).size / count)

    /** Tarihe göre o günün kelimeleri. İnternet gerekmez. */
    fun forDate(context: Context, count: Int, date: LocalDate = LocalDate.now()): Pair<Int, List<Word>> {
        val words = all(context)
        val days = dayCount(context, count)
        val index = Math.floorMod(date.toEpochDay(), days.toLong()).toInt()
        val start = index * count
        return Pair(index + 1, words.subList(start, minOf(start + count, words.size)))
    }

    // ---- Widget başına ayar (3 ya da 5 kelime) ----
    private fun prefs(context: Context) = context.getSharedPreferences("b2words", Context.MODE_PRIVATE)

    fun countFor(context: Context, widgetId: Int): Int =
        prefs(context).getInt("count_$widgetId", DEFAULT_COUNT)

    fun setCountFor(context: Context, widgetId: Int, count: Int) =
        prefs(context).edit().putInt("count_$widgetId", count).apply()

    fun removeWidget(context: Context, widgetId: Int) =
        prefs(context).edit().remove("count_$widgetId").apply()

    /** Uygulama ekranı için: son seçilen sayı. */
    fun lastCount(context: Context): Int = prefs(context).getInt("last_count", DEFAULT_COUNT)
    fun setLastCount(context: Context, count: Int) = prefs(context).edit().putInt("last_count", count).apply()
}
