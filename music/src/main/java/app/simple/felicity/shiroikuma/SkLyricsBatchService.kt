package app.simple.felicity.shiroikuma

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.simple.felicity.R
import app.simple.felicity.activities.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fork (白い熊 音楽): what keeps the library's lyrics run alive and in sight when the app is
 * put away — a foreground service whose notification shows how far the run is and has "Stop".
 * It starts with the run and ends with it, leaving one line that says how the run came out.
 * The run itself is [SkLyricsBatch]; this only watches its state.
 */
class SkLyricsBatchService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watching = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        channel(this)
        ServiceCompat.startForeground(this, RUNNING_ID, build(SkLyricsBatch.state.value),
                                      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (intent?.action == ACTION_STOP) SkLyricsBatch.stop()
        if (!watching) {
            watching = true
            scope.launch {
                SkLyricsBatch.state.collect { state ->
                    val manager = getSystemService(NotificationManager::class.java)
                    if (state.running) {
                        manager.notify(RUNNING_ID, build(state))
                        delay(UPDATE_MS) // the state moves faster than a notification should
                    } else {
                        ServiceCompat.stopForeground(this@SkLyricsBatchService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        if (state.finished) manager.notify(RESULT_ID, result(state))
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun open(): PendingIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun build(state: SkLyricsBatch.State): Notification {
        val scanning = state.phase == SkLyricsBatch.Phase.SCANNING
        val stop = PendingIntent.getService(
                this, 1, Intent(this, SkLyricsBatchService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_lyrics)
            .setContentTitle(getString(R.string.sk_lyrics_batch_title))
            .setContentText(if (scanning) getString(R.string.sk_lyrics_batch_scanning)
                            else getString(R.string.sk_lyrics_batch_running, state.done, state.total, state.found))
            .setSubText(state.title.takeIf { it.isNotEmpty() })
            .setProgress(if (scanning) state.library else state.total, if (scanning) state.scanned else state.done,
                         (if (scanning) state.library else state.total) == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open())
            .addAction(R.drawable.ic_cross, getString(R.string.sk_lyrics_batch_stop), stop)
            .build()
    }

    private fun result(state: SkLyricsBatch.State): Notification = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_lyrics)
        .setContentTitle(getString(R.string.sk_lyrics_batch_title))
        .setContentText(getString(R.string.sk_lyrics_batch_done, state.done, state.total, state.found, state.failed))
        .setAutoCancel(true)
        .setContentIntent(open())
        .build()

    companion object {
        private const val CHANNEL = "sk_lyrics_batch"
        private const val RUNNING_ID = 7301
        private const val RESULT_ID = 7302
        private const val UPDATE_MS = 500L
        private const val ACTION_STOP = "shiroikuma.ongaku.action.LYRICS_BATCH_STOP"

        private fun channel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL, context.getString(R.string.sk_lyrics_batch_channel),
                                        NotificationManager.IMPORTANCE_LOW))
        }

        /** Called when a run starts, with the app in front; a refusal leaves the run without its notification. */
        fun start(context: Context) {
            runCatching {
                context.getSystemService(NotificationManager::class.java).cancel(RESULT_ID)
                ContextCompat.startForegroundService(context, Intent(context, SkLyricsBatchService::class.java))
            }
        }
    }
}
