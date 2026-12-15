package com.inferno.floating

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class InfernoNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (sbn.notification.isGroupSummary) return
        if ((sbn.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        NotificationHub.add(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        NotificationHub.remove(sbn.key)
    }
}
