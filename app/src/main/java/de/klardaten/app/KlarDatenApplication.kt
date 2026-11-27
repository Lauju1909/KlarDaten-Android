package de.klardaten.app

import android.app.Application
import de.klardaten.app.notifications.NotificationHelper
import de.klardaten.app.notifications.UsageAlertWorker

class KlarDatenApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        UsageAlertWorker.schedule(this)
    }
}
