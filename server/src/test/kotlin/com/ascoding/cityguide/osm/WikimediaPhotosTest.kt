package com.ascoding.cityguide.osm

import com.ascoding.cityguide.model.Photo
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class WikimediaPhotosTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `file name is normalized, categories are skipped`() {
        assertEquals("Green bazaar.jpg", commonsFile(mapOf("wikimedia_commons" to "File:green_bazaar.jpg")))
        assertNull(commonsFile(mapOf("wikimedia_commons" to "Category:Almaty")))
    }

    @Test
    fun `photo keeps author and license`() {
        val page = json.decodeFromString<CommonsPage>(
            """{"title":"File:A.jpg","imageinfo":[{"thumburl":"https://thumb.wikimedia.org/960px-A.jpg?utm_source=x",
                "descriptionurl":"https://commons.wikimedia.org/wiki/File:A.jpg",
                "extmetadata":{"Artist":{"value":"<a href=\"//x\">Irene</a>"},"LicenseShortName":{"value":"CC BY 2.0"}}}]}""",
        )
        assertEquals(
            Photo(
                "https://thumb.wikimedia.org/960px-A.jpg",
                "https://commons.wikimedia.org/wiki/File:A.jpg",
                "Irene, CC BY 2.0, Wikimedia Commons",
            ),
            page.toPhoto(),
        )
        assertNull(CommonsPage("File:Нет.jpg").toPhoto())
    }

    @Test
    fun `wikidata image is read, missing one is skipped`() {
        val response = json.decodeFromString<WikidataResponse>(
            """{"entities":{"Q1":{"claims":{"P18":[{"mainsnak":{"datavalue":{"value":"A.jpg"}}}],
                "P31":[{"mainsnak":{"datavalue":{"value":{"id":"Q5"}}}}]}},"Q2":{"missing":""}}}""",
        )
        assertEquals("A.jpg", response.entities["Q1"]?.image())
        assertNull(response.entities["Q2"]?.image())
    }

    @Test
    fun `waiting out a rate limit does not count as a timeout`() {
        var requests = 0
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                val body = """{"entities":{}}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(if (requests++ == 0) 429 else 200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }
        try {
            val sight = OsmElement("node", 1, tags = mapOf("wikidata" to "Q1"))
            val photos = WikimediaPhotos(
                wikidata = "http://127.0.0.1:${server.address.port}/",
                requestTimeout = 500.milliseconds,
                retryDelay = 1.seconds,
            ).use { runBlocking { it.find(listOf(sight)) } }
            assertEquals(emptyMap(), photos)
            assertEquals(2, requests)
        } finally {
            server.stop(0)
        }
    }
}
