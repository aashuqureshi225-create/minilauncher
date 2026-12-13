package com.aashu.minilauncher

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotifService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val p = getSharedPreferences("mini", MODE_PRIVATE)
        if (!p.getBoolean("nf_on", false)) return
        val bl = p.getStringSet("bl_apps", emptySet()) ?: return
        if (sbn.packageName in bl && !sbn.isOngoing) cancelNotification(sbn.key)
    }
}
