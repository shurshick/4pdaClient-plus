package ru.slartus.http.prefs

import org.json.JSONException
import org.json.JSONObject

import java.io.IOException
import java.util.concurrent.Executors

class AppJsonSharedPrefs(internal var filePath: String) : IPreferences {
    private val sync = Any()
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "cookie-store-writer").apply { isDaemon = true }
    }
    private var dirty = false
    private var scheduled = false
    override fun getAll(): MutableMap<String, *>? {
        val map = HashMap<String, String?>()
        synchronized(sync) {
            mJSONObject?.let {
                for (key in it.keys()) {
                    map[key] = getContentByKey(key)
                }
            }
        }
        return map

    }

    private var mJSONObject: JSONObject? = null

    init {
        reload()
    }

    fun reload() = synchronized(sync) {
        try {
            if (!MBFileUtils.fileExists(filePath)) {
                MBFileUtils.createFile(filePath, "{}")
            }
            mJSONObject = JSONObject(MBFileUtils.readFile(filePath))
        } catch (ex: Exception) {
            mJSONObject = JSONObject()
            ex.printStackTrace()
        }
    }

    override fun contains(key: String) = synchronized(sync) { mJSONObject?.has(key) ?: false }

    override fun getInt(key: String, defValue: Int) = tryParseInt(getContentByKey(key), defValue)

    private fun tryParseInt(strVal: String?, defValue: Int): Int {
        if (strVal == null) return defValue
        return try {
            Integer.parseInt(strVal)
        } catch (e: Exception) {
            defValue
        }

    }

    override fun getString(key: String, defValue: String): String {
        val value = getContentByKey(key)
        return value ?: defValue
    }

    override fun getBoolean(key: String, defValue: Boolean): Boolean {
        val value = getContentByKey(key)
        return if (value == null) defValue else value == "t"
    }

    override fun putInt(key: String, value: Int) {
        putContentByKey(key, value.toString() + "")
    }

    override fun put(key: String, value: Int) {
        putInt(key, value)
    }

    override fun putString(key: String, value: String) {
        putContentByKey(key, value)
    }

    override fun put(key: String, value: String) {
        putString(key, value)
    }

    override fun putBoolean(key: String, value: Boolean) {
        putContentByKey(key, if (value) "t" else "f")
    }

    override fun put(key: String, value: Boolean) {
        putBoolean(key, value)
    }

    fun apply() {
        synchronized(sync) {
            dirty = true
            if (scheduled) return
            scheduled = true
        }
        writer.execute {
            while (true) {
                val content = synchronized(sync) {
                    if (!dirty) {
                        scheduled = false
                        return@execute
                    }
                    dirty = false
                    mJSONObject?.toString() ?: "{}"
                }
                try {
                    MBFileUtils.writeToFile(content, filePath)
                } catch (ex: IOException) {
                    ex.printStackTrace()
                }
            }
        }
    }

    fun flush() {
        writer.submit {}.get()
    }

    private fun getContentByKey(key: String): String? {

        if (!contains(key)) return null
        synchronized(sync) {
            return try {
                mJSONObject?.get(key) as String?
            } catch (e: JSONException) {
                e.printStackTrace()
                null
            }
        }
    }

    private fun putContentByKey(key: String, content: String) {
        synchronized(sync) {
            try {
                mJSONObject?.put(key, content)
            } catch (e: JSONException) {
                e.printStackTrace()
            }
        }
    }

    fun remove(key: String) {
        synchronized(sync) {
            try {
                mJSONObject?.remove(key)
            } catch (e: JSONException) {
                e.printStackTrace()
            }
        }
    }

    fun clear(): AppJsonSharedPrefs {
        synchronized(sync) {
            try {
                mJSONObject = JSONObject("{}")
            } catch (e: JSONException) {
                e.printStackTrace()
            }
        }
        return this
    }
}
