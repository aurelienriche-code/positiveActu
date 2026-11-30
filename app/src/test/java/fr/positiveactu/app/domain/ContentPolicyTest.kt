package fr.positiveactu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentPolicyTest {

    @Test
    fun `un texte court est retourne inchange`() {
        val text = "Un article très court."
        assertEquals(text, ContentPolicy.limitToExcerpt(text, ContentPolicy.MAX_EXCERPT_CHARS))
    }

    @Test
    fun `un texte long est coupe sur une fin de phrase`() {
        val text = "Phrase numéro une. ".repeat(100)
        val excerpt = ContentPolicy.limitToExcerpt(text, 100)

        assertTrue("Doit signaler la troncature", excerpt.endsWith("…"))
        assertTrue("Longueur max dépassée : ${excerpt.length}", excerpt.length <= 101)
        assertTrue("Doit se terminer par une ponctuation", excerpt.dropLast(1).trimEnd().endsWith("."))
    }

    @Test
    fun `un texte sans ponctuation est coupe sur un espace`() {
        val text = "mot ".repeat(200)
        val excerpt = ContentPolicy.limitToExcerpt(text, 50)

        assertTrue(excerpt.endsWith("…"))
        assertTrue(excerpt.length <= 51)
        assertFalse(excerpt.contains("  "))
    }

    @Test
    fun `les sources non partenaires sont limitees a un extrait`() {
        assertEquals(ContentPolicy.MAX_EXCERPT_CHARS, ContentPolicy.maxDisplayChars(false))
        assertEquals(Int.MAX_VALUE, ContentPolicy.maxDisplayChars(true))
    }

    @Test
    fun `le fetch est declenche uniquement sous le seuil`() {
        assertTrue(ContentPolicy.shouldFetchFullContent(300, requiresPartnerAuthorization = false))
        assertFalse(ContentPolicy.shouldFetchFullContent(2600, requiresPartnerAuthorization = false))
        assertTrue(ContentPolicy.shouldFetchFullContent(300, requiresPartnerAuthorization = true))
        assertFalse(ContentPolicy.shouldFetchFullContent(2500, requiresPartnerAuthorization = true))
    }
}
