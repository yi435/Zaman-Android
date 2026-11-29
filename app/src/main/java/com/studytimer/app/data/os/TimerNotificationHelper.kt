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
}
