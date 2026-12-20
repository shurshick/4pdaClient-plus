package org.softeg.slartus.forpdacommon

import android.net.Uri
import android.text.TextUtils
import android.webkit.JavascriptInterface
import org.json.JSONObject

object HtmlOutUtils {
    @JvmStatic
    fun getHtmlout(methodName: String, val1: String?, val2: String?): String? {
        return getHtmlout( methodName, arrayOf(val1, val2))
    }

    @JvmStatic
    private fun getHtmlout(methodName: String, val1: String): String? {
        return getHtmlout( methodName, arrayOf<String?>(val1))
    }

    @JvmStatic
    fun getHtmlout(methodName: String): String? {
        return getHtmlout( methodName, arrayOfNulls(0))
    }

    @JvmStatic
    private fun getHtmlout(methodName: String, paramValues: Array<String?>): String? {
        return getHtmlout(methodName, paramValues, true)
    }

    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    fun getHtmlout(methodName: String?, paramValues: Array<String?>, modifyParams: Boolean, webViewAllowJs: Boolean? = null): String {
        val method = requireNotNull(methodName)
        require(method.matches(Regex("[A-Za-z_][A-Za-z0-9_]*")))
        val useJs = webViewAllowJs ?: Functions.isWebviewAllowJavascriptInterface()
        if (useJs) {
            val arguments = paramValues.joinToString(",") { JSONObject.quote(it.toString()) }
            return " onclick=\"${TextUtils.htmlEncode("window.HTMLOUT.$method($arguments)")}\""
        }
        val uri = Uri.Builder().scheme("https").authority("www.HTMLOUT.ru").appendPath(method)
        paramValues.forEachIndexed { index, value -> uri.appendQueryParameter("val$index", value.toString()) }
        return "href=\"${TextUtils.htmlEncode(uri.build().toString())}\""
    }

    @JvmStatic
    fun dispatchLegacyLink(url: String, target: Any): Boolean {
        val uri = Uri.parse(url)
        if (uri.scheme != "https" || !uri.host.equals("www.HTMLOUT.ru", ignoreCase = true)) return false
        val function = uri.pathSegments.singleOrNull() ?: return true
        val names = uri.queryParameterNames
        val values = (0 until names.size).map { index ->
            uri.getQueryParameters("val$index").singleOrNull() ?: return true
        }
        val method = target.javaClass.methods.firstOrNull {
            it.name == function && it.isAnnotationPresent(JavascriptInterface::class.java) &&
                it.parameterTypes.size == values.size && it.parameterTypes.all { type -> type == String::class.java }
        } ?: return true
        try {
            method.invoke(target, *values.toTypedArray())
        } catch (ex: Exception) {
            android.util.Log.w("HtmlOutUtils", "Bridge action failed", ex)
        }
        return true
    }
}
