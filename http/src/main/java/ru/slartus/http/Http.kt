package ru.slartus.http


import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.util.Log
import android.webkit.MimeTypeMap
import android.webkit.MimeTypeMap.getFileExtensionFromUrl
import okhttp3.*
import okhttp3.Headers.Companion.headersOf
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.softeg.slartus.hosthelper.HostHelper
import java.io.*
import java.net.CookieManager
import java.net.CookiePolicy.ACCEPT_ORIGINAL_SERVER
import java.net.HttpCookie
import java.net.URI
import java.nio.charset.Charset
import java.util.*
import java.util.concurrent.TimeUnit

@Suppress("unused")
/*
 * Created by slartus on 25.01.2015.
 */
class Http private constructor(context: Context, appName: String, appVersion: String) {
    private var client: OkHttpClient
    var cookieStore: PersistentCookieStore = PersistentCookieStore.getInstance(context)

    val userAgent: String =
        String.format(
            Locale.getDefault(),
            "%s/%s (Android %s; %s; %s %s; %s)",
            appName,
            appVersion,
            Build.VERSION.RELEASE,
            Build.MODEL,
            Build.BRAND,
            Build.DEVICE,
            Locale.getDefault().language
        )

    init {
        val builder = newClientBuilder(context)

        if (BuildConfig.DEBUG)
            builder.addInterceptor(DebugLoggingInterceptor())

        client = builder.build()
    }

    fun newImageClient(): OkHttpClient = client.newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .addInterceptor { chain ->
            val request = chain.request()
            val url = normalizeRequestUrl(request.url.toString())
            val builder = request.newBuilder().url(url)
            if (url.toHttpUrlOrNull()?.host == HostHelper.host) {
                builder.header("User-Agent", userAgent)
            }
            chain.proceed(builder.build())
        }
        .build()

    private fun buildRequestHeaders(userAgent: String = this.userAgent): Headers {
        return buildRequestHeaders(userAgent, false)
    }

    fun callRequest(url: String): Response = callRequest(url, false)

    fun callRequest(url: String, timeoutMillis: Long): Response =
        callRequest(url, false, timeoutMillis)

    fun callRequestWithDesktopAgent(url: String, timeoutMillis: Long): Response =
        callRequest(url, false, timeoutMillis, desktopAgent = true)

    private fun callRequest(
        url: String,
        desktopVersion: Boolean,
        timeoutMillis: Long = 0,
        desktopAgent: Boolean = desktopVersion
    ): Response = newRequestCall(url, desktopVersion, timeoutMillis, desktopAgent).execute()

    private fun newRequestCall(
        url: String,
        desktopVersion: Boolean,
        timeoutMillis: Long,
        desktopAgent: Boolean
    ): Call {
        val request = Request.Builder()
            .headers(buildRequestHeaders(if (desktopAgent) FULL_USER_AGENT else userAgent))
            .tag(Boolean::class.javaObjectType, desktopVersion)
            .url(normalizeRequestUrl(url))
            .build()
        val call = client.newCall(request)
        if (timeoutMillis > 0) call.timeout().timeout(timeoutMillis, TimeUnit.MILLISECONDS)
        return call
    }

    fun newGetCall(url: String, timeoutMillis: Long): Call =
        newRequestCall(url, false, timeoutMillis, false)

    fun cookieHeaderForUrl(url: String): String {
        val uri = URI.create(url)
        if (uri.scheme != "https") return ""
        return cookieStore.get(uri).joinToString("; ") { "${it.name}=${it.value}" }
    }

    @JvmOverloads
    fun performGet(url: String, timeoutMillis: Long = 20_000): AppResponse =
        performGet(url, newGetCall(url, timeoutMillis))

    fun performGet(url: String, call: Call): AppResponse =
        call.execute().use { response ->
            AppResponse(url, response.request.url.toString(), response.body?.string().orEmpty(), response.code)
        }

    fun resolveDownloadUrl(url: String): String =
        resolveDownloadUrl(client, newGetCall(url, 20_000).request())

    fun performGetFull(url: String): AppResponse =
        callRequest(url, true, 20_000).use { response ->
            AppResponse(url, response.request.url.toString(), response.body?.string().orEmpty(), response.code)
        }

    fun postMultipart(url: String, values: List<Pair<String, String>>): AppResponse {
        // Use the imgur image upload API as documented at https://api.imgur.com/endpoints/image
        val formBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
        for (nameValuePair in values) {
            formBuilder.addFormDataPart(nameValuePair.first, nameValuePair.second)
        }

        val requestBody = formBuilder.build()

        val request = Request.Builder()
            .headers(buildRequestHeaders(userAgent))
            .url(normalizeRequestUrl(url))
            .post(requestBody)
            .build()

        try {
            return client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw HttpException("Unexpected code $response")
                AppResponse(url, response.request.url.toString(), response.body?.string().orEmpty(), response.code)
            }
        } catch (ex: Exception) {
            throw HttpException(ex)
        }
    }

    @JvmOverloads
    fun performPostDesktop(
        url: String,
        values: List<Pair<String, String>> = ArrayList(),
        charsetName: String = "UTF-8"
    ): AppResponse {
        // отправка с windows-1251 не отправляет É или Ç в qms и топики
        // windows-1251 для логина кирилицей
        val formBuilder = FormBody.Builder(Charset.forName(charsetName))
        values
            .forEach { formBuilder.add(it.first, it.second) }

        val formBody = formBuilder.build()

        val request = Request.Builder()
            .headers(buildRequestHeaders(FULL_USER_AGENT))
            .url(normalizeRequestUrl(url))
            .cacheControl(CacheControl.FORCE_NETWORK)
            .post(formBody)
            .build()


        try {
            return client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw HttpException("Unexpected code $response")
                AppResponse(url, response.request.url.toString(), response.body?.string().orEmpty(), response.code)
            }
        } catch (ex: Exception) {
            throw HttpException(ex)
        }

    }

    @JvmOverloads
    fun performPost(
        url: String,
        values: List<Pair<String, String>> = ArrayList(),
        charsetName: String = "UTF-8"
    ): AppResponse {
        // отправка с windows-1251 не отправляет É или Ç в qms и топики
        // windows-1251 для логина кирилицей
        val formBuilder = FormBody.Builder(Charset.forName(charsetName))
        values
            .forEach { formBuilder.add(it.first, it.second) }

        val formBody = formBuilder.build()

        val request = Request.Builder()
            .headers(buildRequestHeaders(userAgent))
            .url(normalizeRequestUrl(url))
            .cacheControl(CacheControl.FORCE_NETWORK)
            .post(formBody)
            .build()


        try {
            return client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw HttpException("Unexpected code $response")
                AppResponse(url, response.request.url.toString(), response.body?.string().orEmpty(), response.code)
            }
        } catch (ex: Exception) {
            throw HttpException(ex)
        }

    }

    fun performPost(url: String, json: String): AppResponse {

        val body =
            json.toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .headers(buildRequestHeaders(userAgent))
            .url(normalizeRequestUrl(url))
            .cacheControl(CacheControl.FORCE_NETWORK)
            .post(body)
            .build()


        try {
            return client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw HttpException("Unexpected code $response")
                AppResponse(url, response.request.url.toString(), response.body?.string().orEmpty(), response.code)
            }
        } catch (ex: Exception) {
            throw HttpException(ex)
        }

    }

    fun uploadFile(
        url: String,
        fileNameO: String,
        filePath: String,
        fileForm: FileForm = FileForm.FileUpload,
        formDataParts: List<Pair<String, String>> = emptyList(),
        progressListener: CountingFileRequestBody.ProgressListener? = null
    ): AppResponse {
        val fileName = Translit.translit(fileNameO).replace(' ', '_')
        val file = File(filePath)
        val totalSize = file.length()
        if (totalSize == 0L)
            throw HttpException("File is empty")
        val mediaType = "text/plain".toMediaType()

        var progress = 0L
        val fileFormDataName = fileForm.formName

        val requestBody = MultipartBody.Builder().setType(MultipartBody.FORM).apply {
            if (progressListener != null) {
                addPart(
                    headersOf(
                        "Content-Disposition",
                        "form-data; name=\"$fileFormDataName\"; filename=\"$fileName\""
                    ),
                    CountingFileRequestBody(file, mediaType) { num ->
                        val newProgress = (num.toFloat() / totalSize.toFloat() * 100.0).toLong()
                        if (progress != newProgress) {
                            progress = newProgress
                            progressListener.transferred(progress)
                        }
                    })
            } else {
                addFormDataPart(fileFormDataName, fileName, file.asRequestBody(mediaType))
            }
            if (!formDataParts.any { it.first.equals("size", ignoreCase = true) })
                addFormDataPart("size", file.length().toString())
            if (!formDataParts.any { it.first.equals("md5", ignoreCase = true) })
                addFormDataPart("md5", FileUtils.calculateMD5(file))
            formDataParts.forEach {
                addFormDataPart(it.first, it.second)
            }
        }.build()

        val request = Request.Builder()
            .headers(buildRequestHeaders(userAgent))
            .url(normalizeRequestUrl(url))
            .post(requestBody)
            .build()
        try {
            return client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw HttpException("Unexpected code $response")
                AppResponse(url, response.request.url.toString(), response.body?.string().orEmpty(), response.code)
            }
        } catch (ex: Exception) {
            throw HttpException(ex)
        }
    }


    companion object {
        const val TAG = "Http"
        private var INSTANCE: Http? = null
        const val FULL_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 6.0; Nexus 5 Build/MRA58N) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/111.0.0.0 Mobile Safari/537.36"

        fun init(context: Context, appName: String, appVersion: String) {
            INSTANCE = Http(context, appName, appVersion)
        }

        val instance by lazy { INSTANCE!! }

        @Suppress("DEPRECATION")
        fun isOnline(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val netInfo = cm.activeNetworkInfo
            return netInfo != null && netInfo.isConnectedOrConnecting
        }

        private fun getMimeType(url: String): String? {
            var type: String? = null
            val extension = getFileExtensionFromUrl(url)
            if (extension != null) {
                type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            }
            return type
        }

        @JvmStatic
        fun newClientBuilder(context: Context): OkHttpClient.Builder {
            return OkHttpClient.Builder()
                .retryOnConnectionFailure(true)
                .connectTimeout(8, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request()
                    PersistentCookieStore.withRequestMode(
                        request.header("User-Agent") == FULL_USER_AGENT,
                        request.tag(Boolean::class.javaObjectType) == true
                    ) { chain.proceed(request) }
                }
                .cookieJar(
                    JavaNetCookieJar(
                        CookieManager(
                            PersistentCookieStore.getInstance(context),
                            ACCEPT_ORIGINAL_SERVER
                        )
                    )
                )
        }

        @JvmStatic
        fun buildRequestHeaders(userAgent: String, b: Boolean = false): Headers {
            val headersBuilder = Headers.Builder()
            headersBuilder.add(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3"
            )
            headersBuilder.add(
                "Accept-Language",
                "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7,vi;q=0.6,bg;q=0.5"
            )
            headersBuilder.add("User-Agent", userAgent)

            return headersBuilder.build()
        }

    }
}

internal fun normalizeRequestUrl(url: String): String {
    val absoluteUrl = when {
        url.startsWith("//") -> "https:$url"
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> url
        else -> "https://$url"
    }
    val parsed = absoluteUrl.toHttpUrlOrNull() ?: return absoluteUrl
    return when (parsed.host) {
        "ds-assets.cdn.devapps.ru" -> parsed.newBuilder()
            .scheme("https").host(HostHelper.host).port(443)
            .encodedPath("/s${parsed.encodedPath}").build().toString()
        "4pda.ru", "www.4pda.ru", "4pda.to", "www.4pda.to" ->
            if (parsed.host == HostHelper.host && parsed.isHttps && parsed.port == 443) absoluteUrl
            else parsed.newBuilder().scheme("https").host(HostHelper.host).port(443).build().toString()
        else -> absoluteUrl
    }
}

internal fun resolveDownloadUrl(client: OkHttpClient, request: Request): String {
    val resolver = client.newBuilder().followRedirects(false).followSslRedirects(false).build()
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
    var current = request
    repeat(6) {
        val remaining = deadline - System.nanoTime()
        if (remaining <= 0) throw java.net.SocketTimeoutException()
        val call = resolver.newCall(current)
        call.timeout().timeout(remaining, TimeUnit.NANOSECONDS)
        call.execute().use { response ->
            if (response.isSuccessful) return response.request.url.toString()
            if (!response.isRedirect) throw HttpException("HTTP ${response.code}")
            val target = response.header("Location")?.let { response.request.url.resolve(it) }
                ?: throw HttpException("HTTP ${response.code}: invalid redirect")
            val source = response.request.url
            if (source.isHttps && !target.isHttps) throw HttpException("Insecure download redirect")
            // The signed file URL belongs to the downloader. Do not open the CDN connection twice.
            if (target.host != source.host || target.port != source.port || target.scheme != source.scheme)
                return target.toString()
            current = current.newBuilder().url(target).build()
        }
    }
    throw HttpException("Too many download redirects")
}


enum class FileForm(val formName: String) {
    FileUpload("FILE_UPLOAD")
}


private class DebugLoggingInterceptor : Interceptor {
    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val started = System.nanoTime()
        val response = chain.proceed(request)
        val duration = (System.nanoTime() - started) / 1e6
        Log.d("OkHttp", "${request.method} ${request.url.encodedPath}: ${response.code} in ${duration}ms")
        return response
    }
}
