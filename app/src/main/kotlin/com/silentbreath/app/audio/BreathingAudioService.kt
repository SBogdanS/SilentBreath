package com.silentbreath.app.audio

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.silentbreath.app.MainActivity
import com.silentbreath.app.R
import com.silentbreath.app.SilentBreathApp
import com.silentbreath.app.ui.ActiveSessionState
import com.silentbreath.app.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service keeping synthesized breathing audio, metronome, and session timing active
 * when the screen is off or the app is backgrounded.
 */
class BreathingAudioService : Service() {

    companion object {
        const val CHANNEL_ID = "silent_breath_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.silentbreath.app.action.START"
        const val ACTION_TOGGLE_PAUSE = "com.silentbreath.app.action.TOGGLE_PAUSE"
        const val ACTION_STOP = "com.silentbreath.app.action.STOP"
        private const val WAKELOCK_TAG = "SilentBreath:SessionWakeLock"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastNotificationSec: Int = -1
    private var lastNotificationSessionId: Long = -1L
    private var lastNotificationPaused: Boolean? = null

    private val controller: SessionController by lazy {
        (application as SilentBreathApp).sessionController
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                controller.togglePause()
            }
            ACTION_STOP -> {
                controller.stopSessionSilently()
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val initialState = controller.sessionState.value
                val initialNotification = buildNotification(initialState)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, initialNotification)
                }
                updateWakeLock(initialState)
                startObservingState()
            }
        }
        return START_NOT_STICKY
    }

    private fun startObservingState() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            controller.sessionState.collect { state ->
                updateWakeLock(state)
                if (!state.isRunning) {
                    lastNotificationSec = -1
                    lastNotificationSessionId = -1L
                    lastNotificationPaused = null
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    val displaySec = if (state.isTransitioning) {
                        state.transitionSecondsRemaining
                    } else {
                        state.phaseSecondsRemaining
                    }
                    // Throttle notification updates to once per second or state transitions
                    if (state.sessionId != lastNotificationSessionId ||
                        state.isPaused != lastNotificationPaused ||
                        displaySec != lastNotificationSec
                    ) {
                        lastNotificationSessionId = state.sessionId
                        lastNotificationPaused = state.isPaused
                        lastNotificationSec = displaySec
                        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        manager.notify(NOTIFICATION_ID, buildNotification(state))
                    }
                }
            }
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun updateWakeLock(state: ActiveSessionState) {
        val wl = wakeLock ?: return
        if (state.isRunning && !state.isPaused) {
            if (!wl.isHeld) {
                try {
                    wl.acquire(4 * 60 * 60 * 1000L) // 4h safety cap
                } catch (_: Throwable) {
                }
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        val wl = wakeLock ?: return
        if (wl.isHeld) {
            try {
                wl.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun buildNotification(state: ActiveSessionState): Notification {
        val chain = controller.activeSessionChain.value.ifEmpty { controller.builderChain.value }
        val practice = chain.getOrNull(state.currentPracticeIndex) ?: chain.firstOrNull()
        val practiceTitle = practice?.resolveTitle(this) ?: getString(R.string.app_name)
        val currentPhase = practice?.phases?.getOrNull(state.currentPhaseIndex)
        val phaseLabel = if (state.isTransitioning) {
            getString(R.string.phase_label_transition)
        } else {
            currentPhase?.let { getString(it.type.actionTextResId) } ?: getString(R.string.phase_breathe)
        }

        val contentTitle = getString(R.string.notification_title_session, getString(R.string.app_name), practiceTitle)
        val contentText = when {
            state.isPaused -> getString(R.string.notification_text_paused)
            state.isTransitioning -> getString(
                R.string.notification_text_transition,
                Formatters.formatInt(state.transitionSecondsRemaining)
            )
            else -> getString(
                R.string.notification_text_phase,
                phaseLabel,
                Formatters.formatDurationTenths(state.phaseTenthsRemaining)
            )
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BreathingAudioService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BreathingAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleLabel = if (state.isPaused) getString(R.string.action_resume) else getString(R.string.action_pause)
        val toggleIcon = if (state.isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(toggleIcon, toggleLabel, pauseResumeIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.action_end_session), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        releaseWakeLock()
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
