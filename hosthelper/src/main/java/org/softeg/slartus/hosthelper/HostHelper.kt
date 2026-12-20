package org.softeg.slartus.hosthelper


fun String?.is4pdaHost(): Boolean {
    val value = this ?: return false
    val uri = runCatching {
        java.net.URI(when {
            value.startsWith("//") -> "https:$value"
            value.contains("://") -> value
            else -> "https://$value"
        })
    }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", true) && !uri.scheme.equals("http", true)) return false
    val host = uri.host?.lowercase(java.util.Locale.ROOT) ?: return false
    return host == "4pda.to" || host == "4pda.ru" ||
        host.endsWith(".4pda.to") || host.endsWith(".4pda.ru")
}

class HostHelper {
    companion object {
        @JvmStatic
        val host = "4pda.to"

        @JvmStatic
        val hostPattern = "(?:^|.*[^a-zA-Z0-9])4pda\\.(?:to|ru)"
    }
}