package com.ascoding.cityguide.osm

import com.sun.net.httpserver.HttpServer
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

class OverpassClientTest {

    private val requests = mutableListOf<String>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            val path = exchange.requestURI.path
            requests += path
            val body = """{"elements":[{"type":"node","id":1}]}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(path.drop(1).toInt(), body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }

    @AfterTest
    fun stop() = server.stop(0)

    /** Код ответа сервер берёт из пути. */
    private fun url(status: Int) = "http://127.0.0.1:${server.address.port}/$status"

    private fun query(vararg endpoints: String) = runBlocking {
        OverpassClient(endpoints.toList(), initialRetryDelay = 1.milliseconds).use { it.query("out;") }
    }

    @Test
    fun overloadedServerIsReplacedByBackup() {
        assertEquals(1, query(url(502), url(200)).elements.single().id)
        assertEquals(listOf("/502", "/200"), requests)
    }

    @Test
    fun unreachableServerIsReplacedByBackup() {
        val closedPort = ServerSocket(0).use { it.localPort }
        assertEquals(1, query("http://127.0.0.1:$closedPort/", url(200)).elements.single().id)
    }

    @Test
    fun givesUpAfterFourAttempts() {
        assertFailsWith<ResponseException> { query(url(502), url(504)) }
        assertEquals(listOf("/502", "/504", "/502", "/504"), requests)
    }

    @Test
    fun badRequestIsNotRepeated() {
        assertFailsWith<ResponseException> { query(url(400), url(200)) }
        assertEquals(listOf("/400"), requests)
    }
}
