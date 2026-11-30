package fr.positiveactu.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleCachePolicyTest {

    private val now = 1_800_000_000_000L
    private val dayMs = 24L * 60 * 60 * 1000

    @Test
    fun `un article recent est conserve`() {
        assertFalse(ArticleCachePolicy.isExpired(now - dayMs, now))
    }

    @Test
    fun `un article de six jours est conserve`() {
        assertFalse(ArticleCachePolicy.isExpired(now - 6 * dayMs, now))
    }

    @Test
    fun `un article de plus de sept jours est purge`() {
        assertTrue(ArticleCachePolicy.isExpired(now - 7 * dayMs - 1, now))
    }

    @Test
    fun `la limite exacte de sept jours est conservee`() {
        assertFalse(ArticleCachePolicy.isExpired(now - 7 * dayMs, now))
    }

    @Test
    fun `une date absente ou invalide est purgee`() {
        assertTrue(ArticleCachePolicy.isExpired(0L, now))
        assertTrue(ArticleCachePolicy.isExpired(-1L, now))
    }

    @Test
    fun `une date dans le futur est conservee`() {
        assertFalse(ArticleCachePolicy.isExpired(now + dayMs, now))
    }
}
