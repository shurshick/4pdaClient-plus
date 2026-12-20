package ru.slartus.http

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
}
