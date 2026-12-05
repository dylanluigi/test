package com.dylan.thermostat.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dylan.thermostat.data.EnergyHistory
import com.dylan.thermostat.data.MqttOneShot
import com.dylan.thermostat.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Fetches the thermostat's retained values from the broker and redraws the widget. */
class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val s = withContext(Dispatchers.IO) { MqttOneShot.fetch(SettingsStore(applicationContext).load()) }
        if (s != null) {
            val snap = WidgetStore.Snapshot.from(s)
            if (snap.hasData) WidgetStore.save(applicationContext, snap)
            EnergyHistory(applicationContext).record(s.yesterday)
        }
        ThermoWidget().updateAll(applicationContext)
        return Result.success()
    }
}

object WidgetUpdater {
    private const val PERIODIC = "thermo-widget-periodic"
    private const val NOW = "thermo-widget-now"
    private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Refresh about every 30 minutes. */
    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES).setConstraints(net).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun refreshNow(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<RefreshWorker>().setConstraints(net).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, req)
    }

    fun cancel(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork(PERIODIC)

    suspend fun redraw(ctx: Context) = ThermoWidget().updateAll(ctx)
}
