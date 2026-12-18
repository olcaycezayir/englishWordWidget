package com.olcay.b2words.core

/**
 * Örnek cümlede vurgulanacak aralığı bulur (büyük/küçük harf duyarsız).
 * Önce veri setindeki `highlight` (cümledeki gerçek çekimli biçim) aranır;
 * bulunamazsa kelimenin kendisi, en son da kelime köküyle başlayan ilk sözcük denenir.
 */
object Highlight {
    private val token = Regex("[\\p{L}][\\p{L}'’-]*")

    fun range(example: String, highlight: String, word: String): IntRange? {
        for (needle in listOf(highlight, word)) {
            if (needle.isBlank()) continue
            val i = indexOfWord(example, needle)
            if (i >= 0) return i until i + needle.length
        }
        val stem = word.lowercase().let { if (it.length > 5) it.dropLast(2) else it }
        return token.findAll(example).firstOrNull { it.value.lowercase().startsWith(stem) }?.range
    }

    /** Sözcük sınırlarına dikkat ederek arar ("art" kelimesi "start" içinde eşleşmesin). */
    private fun indexOfWord(text: String, needle: String): Int {
        var from = 0
        while (true) {
            val i = text.indexOf(needle, from, ignoreCase = true)
            if (i < 0) return -1
            val before = text.getOrNull(i - 1)
            val after = text.getOrNull(i + needle.length)
            if ((before == null || !before.isLetter()) && (after == null || !after.isLetter())) return i
            from = i + 1
        }
    }
}
