package fr.positiveactu.app.data.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HttpClientFactoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val server = MockWebServer()
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server.start()
        client = HttpClientFactory.create(tempFolder.newFolder())
    }

    @After
    fun tearDown() {
        server.shutdown()
        client.cache?.close()
    }

    private fun page(body: String) = MockResponse()
        .setHeader("Content-Type", "text/html; charset=utf-8")
        .setHeader("Cache-Control", "no-cache, must-revalidate")
        .setBody(body)

    @Test
    fun articlePage_isServedFromCacheEvenIfServerForbidsIt() {
        server.enqueue(page("<html>article</html>"))
        val url = server.url("/article").toString()

        assertEquals("<html>article</html>", fetchArticleHtml(client, url))
        assertEquals("<html>article</html>", fetchArticleHtml(client, url))

        assertEquals("Une seule requête réseau attendue", 1, server.requestCount)
    }

    @Test
    fun articlePage_offline_fallsBackToCachedCopy() {
        server.enqueue(page("<html>hors ligne</html>"))
        val url = server.url("/article").toString()
        assertEquals("<html>hors ligne</html>", fetchArticleHtml(client, url))

        server.shutdown()

        assertEquals("<html>hors ligne</html>", fetchArticleHtml(client, url))
    }

    @Test
    fun feed_isRevalidatedOnEveryRefresh() {
        server.enqueue(MockResponse().setHeader("ETag", "\"v1\"").setBody("<rss>1</rss>"))
        server.enqueue(MockResponse().setResponseCode(304))
        val request = Request.Builder().url(server.url("/feed/")).build()

        val first = client.newCall(request).execute().use { it.body!!.string() }
        val second = client.newCall(request).execute().use { it.body!!.string() }

        assertEquals("<rss>1</rss>", first)
        assertEquals("<rss>1</rss>", second)
        assertEquals(2, server.requestCount)
        server.takeRequest()
        assertEquals("\"v1\"", server.takeRequest().getHeader("If-None-Match"))
    }

    @Test
    fun defaultHeaders_areSent() {
        server.enqueue(MockResponse().setBody("ok"))
        client.newCall(Request.Builder().url(server.url("/")).build()).execute().close()

        val recorded = server.takeRequest()
        assertNotNull(recorded.getHeader("User-Agent"))
        assertTrue(recorded.getHeader("User-Agent")!!.contains("PositiveActuApp"))
        assertTrue(recorded.getHeader("Accept-Language")!!.startsWith("fr"))
    }
}
