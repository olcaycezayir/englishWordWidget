package com.olcay.b2words

import android.content.Context
import org.json.JSONArray

/** Tek bir kelime kaydı (assets/words.json). [id] kalıcıdır; kullanıcı ilerlemesi bu ID'lerle saklanır. */
data class Word(
    val id: Int,
    val word: String,
    val type: String,
    val level: String,        // B1 / B2 / C1 / C2
    val definition: String,
    val example: String,
    val highlight: String,    // örnek cümlede vurgulanacak gerçek (çekimli) biçim
)

/** Kelime veri seti: tamamen çevrimdışı, uygulamanın içinde. Kullanıcı ilerlemesinden ayrı tutulur. */
object Words {
    @Volatile
    private var cache: List<Word>? = null

    fun all(context: Context): List<Word> {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val json = context.assets.open("words.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(json)
            val list = ArrayList<Word>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Word(
                        id = o.getInt("id"),
                        word = o.getString("word"),
                        type = o.getString("type"),
                        level = o.getString("level"),
                        definition = o.getString("definition"),
                        example = o.getString("example"),
                        highlight = o.optString("highlight", ""),
                    )
                )
            }
            // ID = konum olacak şekilde sırala (ilerleme verisi ID ile tutulur).
            list.sortBy { it.id }
            cache = list
            return list
        }
    }

    fun byId(context: Context, id: Int): Word? = all(context).getOrNull(id)?.takeIf { it.id == id }
        ?: all(context).firstOrNull { it.id == id }

    fun total(context: Context) = all(context).size
}
