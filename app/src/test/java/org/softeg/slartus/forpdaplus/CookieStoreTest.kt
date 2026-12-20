package org.softeg.slartus.forpdaplus

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.slartus.http.PersistentCookieStore
import ru.slartus.http.SerializableHttpCookie
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpCookie
import java.net.URI

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class CookieStoreTest {
    @Test
    fun cookiePersistenceAndDomainIsolation() {
        val store = PersistentCookieStore.getInstance(RuntimeEnvironment.getApplication())
        store.removeAll()
        val forum = URI("https://4pda.to/forum/index.php")
        val foreign = URI("https://example.com/")
        val manager = CookieManager(store, CookiePolicy.ACCEPT_ORIGINAL_SERVER)
        manager.put(forum, mapOf("Set-Cookie" to listOf("member_id=123; Domain=.4pda.to; Path=/; Secure", "pass_hash=sample; Path=/; Secure")))
        manager.put(foreign, mapOf("Set-Cookie" to listOf("member_id=456; Path=/")))
        assertEquals("123", store.memberId.value)
        store.addCloudFlare("cf_clearance", "mobile")
        store.addCloudFlareDesktop("cf_clearance", "desktop")
        store.addCustom("4pda.K", "test-auth-key")
        assertEquals("mobile", store.get(forum).first { it.name == "cf_clearance" }.value)
        assertFalse(store.get(foreign).any { it.name == "cf_clearance" || it.name == "pass_hash" })
        assertFalse(store.get(URI("https://slartus.ru/")).any { it.name == "4pda.K" })
        store.flush()
        store.reload()
        assertEquals("123", store.memberId.value)
        assertEquals("mobile", store.get(forum).first { it.name == "cf_clearance" }.value)
        store.clearSession()
        assertEquals("", store.memberId.value)
        assertTrue(store.get(forum).any { it.name == "cf_clearance" })
        store.removeAll()
        store.flush()
        store.reload()
        assertFalse(store.get(forum).any { it.name == "cf_clearance" })
    }

    @Test
    fun corruptCookieDoesNotCrashLoading() {
        assertNull(SerializableHttpCookie().decode("not-a-cookie"))
        val cookie = HttpCookie("session_id", "value").apply { path = "/"; secure = true }
        val restored = SerializableHttpCookie().decode(SerializableHttpCookie().encode(cookie))
        assertEquals("value", restored.value)
        assertTrue(restored.secure)
    }
}
