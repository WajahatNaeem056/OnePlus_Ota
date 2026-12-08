package com.oneplus13rgroup.oneplusupdater.background

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.oneplus13rgroup.oneplusupdater.ServiceLocator
import com.oneplus13rgroup.oneplusupdater.data.CheckResult
import com.oneplus13rgroup.oneplusupdater.data.OtaPackage
import com.oneplus13rgroup.oneplusupdater.device.DeviceReader
import com.oneplus13rgroup.oneplusupdater.ui.MainActivity
import com.oneplus13rgroup.oneplusupdater.ui.UpdateState
import com.oneplus13rgroup.oneplusupdater.ui.updateState
import java.util.concurrent.TimeUnit

/** Turns the periodic background check on or off. WorkManager keeps the schedule across app restarts and reboots. */
object UpdateScheduler {
    /** minutes to label. 0 = off. Android's minimum for periodic work is 15 minutes. */
    val options = listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 60 to "1 h", 180 to "3 h", 360 to "6 h", 720 to "12 h", 1440 to "24 h")
    /** What the "Check every" menu offers, in minutes. Shorter than 1 hour only drains battery for no gain. */
    val choices = listOf(60, 180, 360, 720, 1440)
    private const val NAME = "ota_background_check"
    private const val NOW = "ota_check_now"
    /** Background check is ON by default (6 hours). Android may still run it a little late to save battery. */
    const val DEFAULT_MINUTES = 360

    /** One check right away (not waiting for the first interval). Already-notified versions are never repeated. */
    fun checkNow(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx.applicationContext).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, req)
    }

    fun apply(ctx: Context, minutes: Int) {
        val wm = WorkManager.getInstance(ctx.applicationContext)
        if (minutes <= 0) { wm.cancelUniqueWork(NAME); return }
        val req = PeriodicWorkRequestBuilder<UpdateCheckWorker>(minutes.toLong(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

/** Looks up the newest full OTA for this phone and posts one notification per new version. */
class UpdateCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val enabled = applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("bg_enabled", true)
        if (!enabled) return Result.success() // switched off in Settings: do nothing
        val dev = DeviceReader.read()
        if (!dev.otaSupport.supported) return Result.success()
        val pkg = (ServiceLocator.chain.check(dev, fullOnly = true) as? CheckResult.Found)?.pkg
            ?: return Result.success() // offline or nothing found: the next run tries again
        if (updateState(dev, pkg) != UpdateState.Available) return Result.success()
        val prefs = applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (prefs.getString("bg_notified", null) == pkg.version) return Result.success() // already told the person
        if (postNotification(pkg)) prefs.edit().putString("bg_notified", pkg.version).apply()
        return Result.success()
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(pkg: OtaPackage): Boolean {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return false
        ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "New OTA update", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("New OTA update available")
            .setContentText(pkg.version)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID, n)
        return true
    }

    private companion object {
        const val CHANNEL = "ota_new_update"
        const val NOTIF_ID = 4101
    }
}
