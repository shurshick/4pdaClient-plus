package org.softeg.slartus.forpdanotifyservice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import java.util.*

object BackgroundServiceUtils {
    @JvmStatic
    fun requestBackgroundPermission(context: Context) {
        val intent = Intent()
        when (android.os.Build.MANUFACTURER.lowercase(Locale.ROOT)) {
            "xiaomi" ->
                intent.component =
                        ComponentName("com.miui.securitycenter",
                                "com.miui.permcenter.autostart.AutoStartManagementActivity")
            "oppo" ->
                intent.component =
                        ComponentName("com.coloros.safecenter",
                                "com.coloros.safecenter.permission.startup.StartupAppListActivity")
            "vivo" ->
                intent.component =
                        ComponentName("com.vivo.permissionmanager",
                                "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")
        }

        if (intent.component == null) return
        try {
            context.startActivity(intent)
        } catch (ex: ActivityNotFoundException) {
            timber.log.Timber.d("Vendor startup settings unavailable")
        } catch (ex: SecurityException) {
            timber.log.Timber.d("Vendor startup settings require permission")
        }
    }
}