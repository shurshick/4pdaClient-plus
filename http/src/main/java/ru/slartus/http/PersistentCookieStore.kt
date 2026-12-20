package ru.slartus.http

/*
 * Copyright (c) 2015 Fran Montiel
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import android.content.Context
import android.preference.PreferenceManager
import android.util.Log
import org.softeg.slartus.hosthelper.HostHelper
import io.reactivex.subjects.BehaviorSubject
import ru.slartus.http.prefs.AppJsonSharedPrefs
import java.io.File
import java.net.CookieStore
import java.net.HttpCookie
import java.net.URI
import java.net.URISyntaxException

class PersistentCookieStore internal constructor(cookieFilePath: String) : CookieStore {
    private val sharedPreferences: AppJsonSharedPrefs = AppJsonSharedPrefs(cookieFilePath)
    val memberId = BehaviorSubject.createDefault("")
    private val allCookies: MutableMap<URI, MutableSet<HttpCookie>> = HashMap()
    private val cloudFlareCookies = mutableSetOf<HttpCookie>()
    private val cloudFlareDesktopCookies = mutableSetOf<HttpCookie>()

    init {
        loadAllFromPersistence()
    }

    @Synchronized
    fun reload() {
        sharedPreferences.reload()
        loadAllFromPersistence()
    }

    private fun loadAllFromPersistence() {
        allCookies.clear()
        cloudFlareCookies.clear()
        cloudFlareDesktopCookies.clear()

        for ((key, value) in sharedPreferences.all.orEmpty()) {
            try {
                val parts = key.split(SP_KEY_DELIMITER, limit = 3)
                if (parts.size < 2 || value !is String) continue
                val uri = URI(parts[0])
                val cookie = SerializableHttpCookie().decode(value) ?: continue
                if (cookie.hasExpired()) continue
                if (parts.size == 3) {
                    cookie.domain = HostHelper.host
                    cookie.path = "/"
                    cookie.secure = true
                    val set = if (parts[2].toBoolean()) cloudFlareDesktopCookies else cloudFlareCookies
                    set.add(cookie)
                } else {
                    allCookies.getOrPut(uri) { mutableSetOf() }.add(cookie)
                }
            } catch (ex: Exception) {
                Log.w(TAG, "Skipping invalid stored cookie", ex)
            }
        }
        updateMemberId()
    }

    private fun updateMemberId() {
        val cookie = getValidCookies(forumUri).firstOrNull {
            it.name == "member_id" && it.value.isNotBlank() && it.value != "deleted" && it.value != "0"
        }
        val id = cookie?.value.orEmpty()
        if (memberId.value != id) memberId.onNext(id)
    }

    fun addCustom(key: String, value: String) {
        add(m_URI, HttpCookie(key, value))
    }

    @Synchronized
    fun addCloudFlare(key: String, value: String) = addCloudFlareCookie(key, value, false)

    @Synchronized
    fun addCloudFlareDesktop(key: String, value: String) = addCloudFlareCookie(key, value, true)

    private fun addCloudFlareCookie(key: String, value: String, desktop: Boolean) {
        val cookie = HttpCookie(key, value).apply {
            domain = HostHelper.host
            path = "/"
            secure = true
        }
        val cookies = if (desktop) cloudFlareDesktopCookies else cloudFlareCookies
        cookies.removeAll { it.name == key }
        cookies.add(cookie)
        saveToPersistenceCloudFlare(forumUri, cookie, desktop)
    }

    @Synchronized
    fun clearCloudFlareCookies() {
        cloudFlareCookies.clear()
        cloudFlareDesktopCookies.clear()
        for (key in sharedPreferences.all.orEmpty().keys) {
            if (key.split(SP_KEY_DELIMITER, limit = 3).size == 3) sharedPreferences.remove(key)
        }
        sharedPreferences.apply()
    }

    @Synchronized
    override fun add(uri: URI, cookie: HttpCookie) {
        val cookieUri = cookieUri(uri, cookie)

        allCookies[cookieUri] = (allCookies[cookieUri] ?: mutableSetOf()).apply {
            remove(cookie)
            add(cookie)
        }

        saveToPersistence(cookieUri, cookie)
        if (cookie.name == "member_id" && isForumUri(cookieUri)) updateMemberId()
    }

    private fun saveToPersistence(uri: URI, cookie: HttpCookie) {
        sharedPreferences.putString(
            uri.toString() + SP_KEY_DELIMITER + cookie.name,
            SerializableHttpCookie().encode(cookie)!!
        )
        sharedPreferences.apply()

    }

    private fun saveToPersistenceCloudFlare(uri: URI, cookie: HttpCookie, desktop: Boolean) {
        sharedPreferences.putString(
            uri.toString() + SP_KEY_DELIMITER + cookie.name + SP_KEY_DELIMITER + desktop,
            SerializableHttpCookie().encode(cookie)!!
        )
        sharedPreferences.apply()

    }

    @Synchronized
    override fun get(uri: URI): List<HttpCookie> {
        val cookies = getValidCookies(uri).filterNot { it.name == "4pda.User" || it.name == "4pda.K" }
        if (!isForumUri(uri) || uri.scheme != "https") return cookies
        val mode = requestMode.get()
        val clearance = getCloudFlareCookies().filterNot { it.hasExpired() }
        val filtered = cookies.filterNot { it.name == "deskver" || clearance.any { cf -> cf.name == it.name } }
        val desktopCookie = HttpCookie("deskver", if (mode?.desktopView == true) "1" else "0").apply {
            domain = HostHelper.host
            path = "/"
            secure = true
        }
        return filtered + clearance + desktopCookie
    }

    @Synchronized
    override fun getCookies(): List<HttpCookie> =
        allCookies.values.flatten().filterNot { it.hasExpired() }.distinct() + getCloudFlareCookies()

    private fun getValidCookies(uri: URI): List<HttpCookie> {
        val host = uri.host ?: return emptyList()
        val path = uri.path.orEmpty().ifEmpty { "/" }
        val targetCookies = ArrayList<HttpCookie>()
        var expired = false
        for ((storedUri, cookies) in allCookies) {
            if (!checkDomainsMatch(storedUri.host.orEmpty(), host) ||
                !checkPathsMatch(storedUri.path.orEmpty().ifEmpty { "/" }, path)) continue
            val iterator = cookies.iterator()
            while (iterator.hasNext()) {
                val cookie = iterator.next()
                if (cookie.hasExpired()) {
                    iterator.remove()
                    sharedPreferences.remove(storedUri.toString() + SP_KEY_DELIMITER + cookie.name)
                    expired = true
                    if (cookie.name == "member_id" && isForumUri(storedUri) && memberId.value == cookie.value)
                        memberId.onNext("")
                } else if (!cookie.secure || uri.scheme == "https") {
                    targetCookies.add(cookie)
                }
            }
        }
        if (expired) sharedPreferences.apply()
        return targetCookies
    }

    /* http://tools.ietf.org/html/rfc6265#section-5.1.3
    A string domain-matches a given domain string if at least one of the
    following conditions hold:
    o  The domain string and the string are identical.  (Note that both
    the domain string and the string will have been canonicalized to
    lower case at this point.)
    o  All of the following conditions hold:
        *  The domain string is a suffix of the string.
        *  The last character of the string that is not included in the
           domain string is a %x2E (".") character.
        *  The string is a host name (i.e., not an IP address). */

    private fun checkDomainsMatch(cookieHost: String, requestHost: String): Boolean {
        return requestHost == cookieHost || requestHost.endsWith(".$cookieHost")
    }

    /*  http://tools.ietf.org/html/rfc6265#section-5.1.4
        A response-path path-matches a given cookie-path if at least one of
        the following conditions holds:
        o  The cookie-path and the response-path are identical.
        o  The cookie-path is a prefix of the response-path, and the last
        character of the cookie-path is %x2F ("/").
        o  The cookie-path is a prefix of the response-path, and the first
        character of the response-path that is not included in the cookie-
        path is a %x2F ("/") character. */

    private fun checkPathsMatch(cookiePath: String, requestPath: String): Boolean {
        if (cookiePath.isEmpty() && requestPath.isEmpty())
            return true
        if (cookiePath.isEmpty())
            return false
        return requestPath == cookiePath ||
                requestPath.startsWith(cookiePath) && cookiePath[cookiePath.length - 1] == '/' ||
                requestPath.startsWith(cookiePath) && requestPath.substring(cookiePath.length)[0] == '/'
    }

    @Synchronized
    override fun getURIs(): List<URI> {
        return ArrayList(allCookies.keys)
    }

    @Synchronized
    override fun remove(uri: URI, cookie: HttpCookie): Boolean {
        val storedUri = cookieUri(uri, cookie)
        val targetCookies = allCookies[storedUri]
        val cookieRemoved = targetCookies != null && targetCookies.remove(cookie)
        if (cookieRemoved) {
            removeFromPersistence(storedUri, cookie)
        }
        return cookieRemoved

    }

    private fun removeFromPersistence(uri: URI, cookieToRemove: HttpCookie) {
        sharedPreferences.remove(
            uri.toString() + SP_KEY_DELIMITER
                    + cookieToRemove.name
        )
        sharedPreferences.apply()
        if (cookieToRemove.name == "member_id" && isForumUri(uri)) updateMemberId()
    }

    @Synchronized
    override fun removeAll(): Boolean {
        allCookies.clear()
        cloudFlareCookies.clear()
        cloudFlareDesktopCookies.clear()
        sharedPreferences.clear().apply()
        memberId.onNext("")
        return true
    }

    @Synchronized
    fun clearSession() {
        allCookies.clear()
        for (key in sharedPreferences.all.orEmpty().keys) {
            if (key.split(SP_KEY_DELIMITER, limit = 3).size != 3) sharedPreferences.remove(key)
        }
        sharedPreferences.apply()
        memberId.onNext("")
    }

    fun flush() = sharedPreferences.flush()

    private fun getCloudFlareCookies(): Set<HttpCookie> =
        if (requestMode.get()?.desktopCookies == true) cloudFlareDesktopCookies else cloudFlareCookies

    companion object {
        private val TAG = PersistentCookieStore::class.java.simpleName

        // In memory

        private var INSTANCE: PersistentCookieStore? = null
        private val SP_KEY_DELIMITER = "|" // Unusual char in URL
        private val SP_KEY_DELIMITER_REGEX = "\\" + SP_KEY_DELIMITER
        private val m_URI = URI.create("http://slartus.ru")

        private val forumUri = URI.create("https://${HostHelper.host}/forum/")
        private data class RequestMode(val desktopCookies: Boolean, val desktopView: Boolean)
        private val requestMode = ThreadLocal<RequestMode>()

        internal fun <T> withRequestMode(desktopCookies: Boolean, desktopView: Boolean, action: () -> T): T {
            val previous = requestMode.get()
            requestMode.set(RequestMode(desktopCookies, desktopView))
            try {
                return action()
            } finally {
                if (previous == null) requestMode.remove() else requestMode.set(previous)
            }
        }

        private fun isForumUri(uri: URI): Boolean {
            val host = uri.host ?: return false
            return host == HostHelper.host || host.endsWith(".${HostHelper.host}")
        }

        @Synchronized
        fun getInstance(context: Context): PersistentCookieStore {
            if (INSTANCE == null)
                INSTANCE = PersistentCookieStore(getCookieFilePath(context))
            return INSTANCE!!
        }

        @Suppress("DEPRECATION")
        private fun getSharedPreferences(context: Context) =
            PreferenceManager.getDefaultSharedPreferences(context)

        private fun getSystemDir(context: Context): String {
            var dir: File? = context.filesDir
            if (dir == null)
                dir = context.getExternalFilesDir(null)

            assert(dir != null)
            var res = getSharedPreferences(context).getString("path.system_path", dir!!.path)
            if (!res!!.endsWith(File.separator))
                res += File.separator
            return res
        }

        @JvmStatic
        fun getCookieFilePath(context: Context): String {
            val custom = getSharedPreferences(context).getString("cookies.path", "").orEmpty()
            if (custom.isNotBlank()) return custom.replace("/", File.separator)
            val privateFile = File(context.filesDir, "cookieStore.json")
            val oldFile = File(getSystemDir(context), "cookieStore.json")
            if (!privateFile.exists() && oldFile != privateFile && oldFile.isFile) {
                try {
                    oldFile.copyTo(privateFile)
                } catch (ex: Exception) {
                    Log.w(TAG, "Could not migrate cookies from the old data directory", ex)
                }
            }
            return privateFile.path
        }

        /**
         * Get the real URI from the cookie "domain" and "path" attributes, if they
         * are not set then uses the URI provided (coming from the response)
         */
        private fun cookieUri(uri: URI, cookie: HttpCookie): URI {
            var cookieUri = uri
            if (cookie.domain != null) {
                // Remove the starting dot character of the domain, if exists (e.g: .domain.com -> domain.com)
                var domain = cookie.domain
                if (domain[0] == '.') {
                    domain = domain.substring(1)
                }
                try {
                    cookieUri = URI(
                        if (uri.scheme == null)
                            "http"
                        else
                            uri.scheme, domain,
                        if (cookie.path == null) "/" else cookie.path, null
                    )
                } catch (e: URISyntaxException) {
                    Log.w(TAG, e)
                }

            }
            return cookieUri
        }
    }
}