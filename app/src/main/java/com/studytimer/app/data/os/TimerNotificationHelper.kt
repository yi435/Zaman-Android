package com.studytimer.app.data.os

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.studytimer.app.MainActivity
import com.studytimer.app.R
import com.studytimer.app.domain.model.AlertChannelResolver
import com.studytimer.app.domain.model.AlertSettings
import com.studytimer.app.domain.model.CompletionSound
import com.studytimer.app.domain.model.NotificationChannelSpec
import com.studytimer.app.domain.model.ActiveTimerState
import com.studytimer.app.domain.model.ClockSample
import com.studytimer.app.domain.model.OngoingNotificationAction
import com.studytimer.app.domain.model.OngoingTimerNotificationResolver
import com.studytimer.app.domain.model.TimerPhase

interface TimerNotifier {
    fun ensureChannels(settings: AlertSettings = AlertSettings())
    fun deleteObsoleteCustomChannels(revision: Long) {}
    fun showCompletionNotification(
        completedPhase: TimerPhase,
        nextPhase: TimerPhase?,
        completionId: String,
        alertSettings: AlertSettings = AlertSettings(),
    )
    fun syncOngoingTimerNotification(state: ActiveTimerState, sample: ClockSample) {}
    fun clearOngoingTimerNotification() {}
}

class TimerNotificationHelper(private val context: Context) : TimerNotifier {

    override fun ensureChannels(settings: AlertSettings) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val (spec, soundUri) = resolveVerifiedChannelAndSound(settings)

        if (spec.sound == CompletionSound.CUSTOM && soundUri != null) {
            CustomSoundStorage.grantSystemReadPermission(context, soundUri)
        }

        // Never delete or recreate an existing channel so user/system overrides stay intact.
        if (manager.getNotificationChannel(spec.channelId) != null) return

        val importance = if (spec.highPriority) {
            NotificationManager.IMPORTANCE_HIGH
        } else {
            NotificationManager.IMPORTANCE_DEFAULT
        }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(spec.channelId, spec.name, importance).apply {
            description = spec.description
            enableVibration(spec.vibrationEnabled)
            if (spec.vibrationEnabled) {
                vibrationPattern = longArrayOf(0L, 250L, 120L, 250L)
            }
            if (soundUri == null) {
                setSound(null, null)
            } else {
                setSound(soundUri, audioAttributes)
            }
        }
        manager.createNotificationChannel(channel)
    }

    override fun deleteObsoleteCustomChannels(revision: Long) {
        if (revision <= 0L) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // Delete ONLY obsolete custom sound channels; built-in channels are never deleted.
        runCatching { manager.deleteNotificationChannel(AlertChannelResolver.customChannelId(revision, true)) }
        runCatching { manager.deleteNotificationChannel(AlertChannelResolver.customChannelId(revision, false)) }
    }

    override fun showCompletionNotification(
        completedPhase: TimerPhase,
        nextPhase: TimerPhase?,
        completionId: String,
        alertSettings: AlertSettings,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannels(alertSettings)
        val (spec, soundUri) = resolveVerifiedChannelAndSound(alertSettings)
        if (spec.sound == CompletionSound.CUSTOM && soundUri != null) {
            // Re-affirm SystemUI read permission on each notification across reboots/process restarts.
            CustomSoundStorage.grantSystemReadPermission(context, soundUri)
        }

        val title = when (completedPhase) {
            TimerPhase.FOCUS -> "Focus session complete"
            TimerPhase.SHORT_BREAK -> "Short break complete"
            TimerPhase.LONG_BREAK -> "Long break complete"
            TimerPhase.CUSTOM_COUNTDOWN -> "Countdown complete"
            TimerPhase.STOPWATCH -> "Session complete"
        }
        val body = when {
            completedPhase == TimerPhase.FOCUS && nextPhase == TimerPhase.LONG_BREAK ->
                "Ready to save your session and take a long break."
            completedPhase == TimerPhase.FOCUS && nextPhase == TimerPhase.SHORT_BREAK ->
                "Ready to save your session and take a short break."
            completedPhase == TimerPhase.CUSTOM_COUNTDOWN && nextPhase == TimerPhase.SHORT_BREAK ->
                "Countdown complete — short break started."
            completedPhase == TimerPhase.CUSTOM_COUNTDOWN ->
                "Open Zaman to save or discard your session."
            nextPhase == TimerPhase.STOPWATCH ->
                "Break complete — Focus ready."
            else -> "Ready for your next focus session."
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            2001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, spec.channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(
                if (spec.highPriority) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        if (spec.sound == CompletionSound.SILENT && !spec.vibrationEnabled) {
            builder.setSilent(true)
        }

        try {
            NotificationManagerCompat.from(context).notify(completionId.hashCode(), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently: never block timer completion or draft persistence.
        }
    }

    private fun resolveVerifiedChannelAndSound(settings: AlertSettings): Pair<NotificationChannelSpec, Uri?> {
        val candidate = AlertChannelResolver.resolve(settings)
        if (candidate.sound == CompletionSound.CUSTOM) {
            val customUri = CustomSoundStorage.contentUriFor(context, candidate.customSoundFileName)
            if (customUri != null) {
                return candidate to customUri
            }
            // If imported file is missing at runtime, fall back gracefully so visual notifications still post.
            val fallbackSpec = AlertChannelResolver.resolve(
                settings.copy(completionSound = CompletionSound.SYSTEM_DEFAULT)
            )
            return fallbackSpec to RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
        return candidate to resolveBuiltInSoundUri(candidate.sound)
    }

    private fun resolveBuiltInSoundUri(sound: CompletionSound): Uri? = when (sound) {
        CompletionSound.SYSTEM_DEFAULT ->
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        CompletionSound.GENTLE_CHIME, CompletionSound.SOFT_BELL ->
            AlertChannelResolver.bundledSoundUriString(context.packageName, sound)?.let(Uri::parse)
        CompletionSound.CUSTOM, CompletionSound.SILENT -> null
    }

    private fun ensureOngoingChannel() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(AlertChannelResolver.ONGOING_TIMER_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            AlertChannelResolver.ONGOING_TIMER_CHANNEL_ID,
            "Active Timer",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Quiet ongoing status and quick Pause/Resume/Finish controls for an active timer."
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun clearOngoingTimerNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ONGOING_NOTIFICATION_TAG, ONGOING_NOTIFICATION_ID)
        }
    }

    override fun syncOngoingTimerNotification(state: ActiveTimerState, sample: ClockSample) {
        val spec = OngoingTimerNotificationResolver.resolve(state, sample)
        if (spec == null) {
            clearOngoingTimerNotification()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                clearOngoingTimerNotification()
                return
            }
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            clearOngoingTimerNotification()
            return
        }

        ensureOngoingChannel()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            2003,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, AlertChannelResolver.ONGOING_TIMER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(spec.title)
            .setContentText(spec.statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentIntent)

        if (spec.useChronometer) {
            builder
                .setUsesChronometer(true)
                .setChronometerCountDown(spec.chronometerCountDown)
                .setWhen(spec.chronometerBaseWallMs)
                .setShowWhen(true)
        } else {
            builder
                .setUsesChronometer(false)
                .setShowWhen(false)
        }

        spec.actions.forEach { action ->
            val (label, reqCode) = when (action) {
                OngoingNotificationAction.PAUSE -> "Pause" to 2101
                OngoingNotificationAction.RESUME -> "Resume" to 2102
                OngoingNotificationAction.FINISH -> "Finish" to 2103
            }
            val actionIntent = Intent(context, TimerNotificationActionReceiver::class.java).apply {
                this.action = TimerNotificationActionReceiver.ACTION_TIMER_NOTIFICATION_ACTION
                data = Uri.parse(
                    OngoingTimerNotificationResolver.actionDataUriString(action, spec.target)
                )
                putExtra(TimerNotificationActionReceiver.EXTRA_ACTION, action.name)
                putExtra(TimerNotificationActionReceiver.EXTRA_MODE, spec.target.mode.name)
                putExtra(TimerNotificationActionReceiver.EXTRA_PHASE, spec.target.phase.name)
                putExtra(TimerNotificationActionReceiver.EXTRA_GENERATION, spec.target.generation)
                putExtra(TimerNotificationActionReceiver.EXTRA_SEGMENT_ID, spec.target.segmentId)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                reqCode,
                actionIntent,
                PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, label, pending)
        }

        try {
            NotificationManagerCompat.from(context).notify(ONGOING_NOTIFICATION_TAG, ONGOING_NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently: never interrupt active timer persistence or alarms.
        }
    }

    companion object {
        const val ONGOING_NOTIFICATION_TAG = "zaman_ongoing_timer"
        const val ONGOING_NOTIFICATION_ID = 2002
    }
}
