package com.dynamicnotch.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.dynamicnotch.app.data.IslandPrefs
import com.dynamicnotch.app.util.PermissionUtils

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            IslandPrefs.init(context)
            val cfg = IslandPrefs.config.value
            if (cfg.enabled && cfg.startOnBoot && PermissionUtils.hasOverlayPermission(context)) {
                val svc = Intent(context, IslandOverlayService::class.java)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(svc)
                    } else {
                        context.startService(svc)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }
}
