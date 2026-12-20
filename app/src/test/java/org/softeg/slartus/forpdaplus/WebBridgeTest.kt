package org.softeg.slartus.forpdaplus

import android.webkit.JavascriptInterface
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.softeg.slartus.forpdacommon.HtmlOutUtils
import org.softeg.slartus.hosthelper.is4pdaHost

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class WebBridgeTest {
    class Bridge {
        var received: String? = null

        @JavascriptInterface
        fun open(value: String) {
            received = value
        }

        fun privateAction(value: String) {
            received = value
        }
    }

    @Test
    fun legacyBridgeOnlyInvokesExposedMethods() {
        val bridge = Bridge()
        assertTrue(HtmlOutUtils.dispatchLegacyLink("https://www.HTMLOUT.ru/open?val0=a%26b", bridge))
        assertEquals("a&b", bridge.received)
        assertTrue(HtmlOutUtils.dispatchLegacyLink("https://www.HTMLOUT.ru/privateAction?val0=invalid", bridge))
        assertFalse(HtmlOutUtils.dispatchLegacyLink("https://www.HTMLOUT.ru.example.org/open?val0=invalid", bridge))
        assertTrue(HtmlOutUtils.dispatchLegacyLink("https://www.HTMLOUT.ru/open?val0=invalid&val0=duplicate", bridge))
        assertEquals("a&b", bridge.received)
    }

    @Test
    fun hostChecksUseActualAuthority() {
        assertTrue("4pda.to".is4pdaHost())
        assertTrue("https://www.4pda.ru/forum/".is4pdaHost())
        assertFalse("https://4pda.to.example.com/".is4pdaHost())
        assertFalse("https://example.com/4pda.to/forum/".is4pdaHost())
        assertFalse("https://4pda.to@example.com/".is4pdaHost())
    }

    @Test
    fun javascriptParametersAreEncoded() {
        val output = HtmlOutUtils.getHtmlout("open", arrayOf("a\"&<b>"), true, true)
        assertTrue(output.contains("&quot;"))
        assertTrue(output.contains("&amp;"))
        assertTrue(output.contains("&lt;b&gt;"))
    }
}
