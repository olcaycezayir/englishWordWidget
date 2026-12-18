package com.olcay.b2words.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HighlightTest {
    private fun hl(ex: String, h: String, w: String) = Highlight.range(ex, h, w)?.let { ex.substring(it) }

    @Test fun `buyuk kucuk harf duyarsiz`() = assertEquals("Domestic", hl("Domestic flights are cheap.", "domestic", "domestic"))
    @Test fun `cekimli bicim`() = assertEquals("sought", hl("They sought shelter.", "sought", "seek"))
    @Test fun `highlight yoksa kok ile bulur`() = assertEquals("abolished", hl("They abolished the rule.", "", "abolish"))
    @Test fun `kelime icinde eslesme yapmaz`() = assertEquals("art", hl("Start the art class.", "art", "art"))
    @Test fun `tireli`() = assertEquals("tech-savvy", hl("She's very tech-savvy.", "tech-savvy", "savvy"))
    @Test fun `bulunamazsa null`() = assertNull(hl("Nothing here.", "zebra", "zebra"))
}
