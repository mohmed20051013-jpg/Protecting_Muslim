package com.sakina.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder

/**
 * Keeps the recitation alive when the screen goes away.
 *
 * A foreground service with a media session: the sound keeps playing with the
 * screen off, in another app, or on the lock screen, and the notification, the lock
 * screen and a Bluetooth headset all control the same thing. Nothing here decides
 * what plays; it reads [QuranPlayback] and asks it to play, pause, advance or stop.
 */
class QuranPlayerService : Service() {

    private var session: MediaSession? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        session = MediaSession(this, "SakinaQuran").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { QuranPlayback.toggle(); publish() }
                override fun onPause() { QuranPlayback.toggle(); publish() }
                override fun onStop() { QuranPlayback.stop() }
                override fun onSkipToNext() { publish() }
            })
            isActive = true
        }
        startForeground(NOTIFICATION_ID, build())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> { QuranPlayback.toggle(); publish() }
            ACTION_STOP -> { QuranPlayback.stop(); stopSelf() }
            ACTION_NEXT -> publish()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { session?.isActive = false; session?.release() }
        session = null
        instance = null
        super.onDestroy()
    }

    private fun publish() {
        val state = QuranPlayback.state
        val playing = state.playing
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP
                )
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, 0L, 1f)
                .build()
        )
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, build())
    }

    private fun build(): Notification {
        val state = QuranPlayback.state
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.quran_bg_channel), NotificationManager.IMPORTANCE_LOW).apply {
                    description = getString(R.string.quran_bg_channel_note)
                    setShowBadge(false)
                }
            )
        }
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggle = PendingIntent.getService(
            this, 2, Intent(this, QuranPlayerService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 3, Intent(this, QuranPlayerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (state.surahName.isBlank()) getString(R.string.quran_listen) else state.surahName
        val text = buildString {
            append(stringResourceName(state.reciter))
            if (state.total > 0 && state.ayah >= 0) {
                append(" · ")
                append(getString(R.string.quran_bg_ayah, plainDigits(state.ayah + 1), plainDigits(state.total)))
            }
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL)
        else @Suppress("DEPRECATION") Notification.Builder(this)
        builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(if (state.playing) R.string.quran_pause else R.string.quran_play),
                    toggle
                ).build()
            )
            .addAction(
                Notification.Action.Builder(null, getString(R.string.quran_bg_stop), stop).build()
            )
        if (state.total > 0 && state.ayah >= 0) {
            builder.setProgress(state.total, state.ayah + 1, false)
        }
        session?.let { s ->
            val style = Notification.MediaStyle().setMediaSession(s.sessionToken).setShowActionsInCompactView(0, 1)
            builder.style = style
        }
        return builder.build()
    }

    private fun stringResourceName(reciter: Reciter): String = getString(reciter.label)

    companion object {
        private const val CHANNEL = "sakina_quran"
        private const val NOTIFICATION_ID = 7400
        private const val ACTION_TOGGLE = "com.sakina.app.QURAN_TOGGLE"
        private const val ACTION_STOP = "com.sakina.app.QURAN_STOP"
        private const val ACTION_NEXT = "com.sakina.app.QURAN_NEXT"

        private var instance: QuranPlayerService? = null

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, QuranPlayerService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
                else context.startService(intent)
            }
        }

        fun notifyNow() { runCatching { instance?.publish() } }

        fun requestStop() { runCatching { instance?.stopSelf() } }
    }
}
