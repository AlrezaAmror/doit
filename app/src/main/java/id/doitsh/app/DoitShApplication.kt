package id.doitsh.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import id.doitsh.app.feature.notification.NotificationPermissionHelper

@HiltAndroidApp
class DoitShApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Mulai rebind seawal mungkin agar listener sudah siap sebelum HomeScreen tampil
        NotificationPermissionHelper.requestRebindIfPermitted(this)
    }
}
