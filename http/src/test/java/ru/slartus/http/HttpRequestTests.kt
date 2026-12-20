package ru.slartus.http

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class HttpRequestTests {
    @Test
    fun keepsConnectionsReusable() {
        assertNull(Http.buildRequestHeaders("ForPDA+ test")["Connection"])
    }

    @Test
    fun oldForumLinksUseCurrentHttpsHost() {
        assertEquals("https://4pda.to/forum/index.php?showtopic=271502",
            normalizeRequestUrl("http://4pda.ru/forum/index.php?showtopic=271502"))
        assertEquals("https://4pda.to/forum/index.php?showtopic=271502",
            normalizeRequestUrl("//www.4pda.ru/forum/index.php?showtopic=271502"))
        assertEquals("https://4pda.to/s/image.gif", normalizeRequestUrl("//4pda.to/s/image.gif"))
    }

    @Test
    fun forumIconsUseReachableCdnPath() {
        assertEquals("https://4pda.to/s/icon.gif", normalizeRequestUrl("https://ds-assets.cdn.devapps.ru/icon.gif"))
    }

    @Test
    fun externalUrlsAreNotRewritten() {
        assertEquals("http://example.com/4pda.ru", normalizeRequestUrl("http://example.com/4pda.ru"))
        assertEquals("https://4pda.ru.example.com/path", normalizeRequestUrl("https://4pda.ru.example.com/path"))
    }

    @Test
    fun downloadResolutionDoesNotConnectToTheFileServer() {
        val fileRequests = AtomicInteger()
        ServerSocket(0, 2, InetAddress.getByName("127.0.0.1")).use { server ->
            val target = "http://localhost:${server.localPort}/123/file.zip?s=signed-token"
            val worker = thread(isDaemon = true) {
                try {
                    while (!server.isClosed) {
                        server.accept().use { socket ->
                            val reader = socket.getInputStream().bufferedReader()
                            val requestLine = reader.readLine()
                            while (!reader.readLine().isNullOrEmpty()) { }
                            val response = if (requestLine.startsWith("GET /forum/")) {
                                "HTTP/1.1 302 Found\r\nLocation: $target\r\n"
                            } else {
                                fileRequests.incrementAndGet()
                                "HTTP/1.1 503 Unavailable\r\n"
                            }
                            socket.getOutputStream().write((response + "Content-Length: 0\r\nConnection: close\r\n\r\n").toByteArray())
                        }
                    }
                } catch (ex: SocketException) {
                    if (!server.isClosed) throw ex
                }
            }
            try {
                val request = Request.Builder()
                    .url("http://127.0.0.1:${server.localPort}/forum/dl/post/123/file.zip").build()
                assertEquals(target, resolveDownloadUrl(OkHttpClient(), request))
                assertEquals(0, fileRequests.get())
            } finally {
                server.close()
                worker.join(1000)
            }
        }
    }

    @Test
    fun downloadResolutionFollowsRelativeForumRedirects() {
        val requested = mutableListOf<String>()
        val request = Request.Builder().url("https://4pda.to/forum/index.php?act=attach&id=123").build()
        val target = "https://cs1.4pda.ws/123/file.zip?s=signed-token"
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url
            requested.add(url.encodedPath)
            val location = if (url.encodedPath == "/forum/index.php") "/forum/dl/post/123/file.zip" else target
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(302).message("Found").header("Location", location)
                .body("".toResponseBody()).build()
        }.build()

        assertEquals(target, resolveDownloadUrl(client, request))
        assertEquals(listOf("/forum/index.php", "/forum/dl/post/123/file.zip"), requested)
    }

    @Test
    fun downloadResolutionKeepsDirectFilesAndReportsHttpErrors() {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val code = if (chain.request().url.encodedPath == "/missing.zip") 404 else 200
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(code).message("Test").body("".toResponseBody()).build()
        }.build()
        val direct = Request.Builder().url("https://example.org/file.zip").build()
        val missing = Request.Builder().url("https://example.org/missing.zip").build()

        assertEquals(direct.url.toString(), resolveDownloadUrl(client, direct))
        assertEquals("HTTP 404", assertThrows(HttpException::class.java) {
            resolveDownloadUrl(client, missing)
        }.message)
    }
}
