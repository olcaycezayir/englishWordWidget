package com.olcay.b2words

import android.content.Context

/** level: "B2–C1" ya da "C2" */
data class Word(
    val word: String,
    val pos: String,
    val definition: String,
    val example: String,
    val level: String,
)

/** Kelime listesi (assets/words.txt). Sıra dosyadaki sıradır; C2'ler liste boyunca dengeli dağıtılmıştır. */
object Words {
    @Volatile
    private var cache: List<Word>? = null

    /** Satır biçimi: kelime|tür|tanım|örnek cümle|seviye (seviye yoksa B2–C1 sayılır) */
    fun all(context: Context): List<Word> {
        cache?.let { return it }
        val list = context.assets.open("words.txt").bufferedReader().useLines { lines ->
            lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val p = line.split("|").map { it.trim() }
                    when (p.size) {
                        4 -> Word(p[0], p[1], p[2], p[3], "B2–C1")
                        5 -> Word(p[0], p[1], p[2], p[3], if (p[4] == "C2") "C2" else "B2–C1")
                        else -> null
                    }
                }
                .toList()
        }
        cache = list
        return list
    }
}
