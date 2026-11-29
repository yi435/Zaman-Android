package com.studytimer.app.data.os

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.studytimer.app.StudyTimerApplication
import kotlinx.coroutines.launch

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AndroidAlarmScheduler.ACTION_TIMER_COMPLETE) return
        val segmentId = intent.getStringExtra(AndroidAlarmScheduler.EXTRA_SEGMENT_ID) ?: return
        val generation = intent.getLongExtra(AndroidAlarmScheduler.EXTRA_GENERATION, -1L)
        if (generation < 0L) return

        val app = context.applicationContext as? StudyTimerApplication ?: return
        val pendingResult = goAsync()
        app.applicationScope.launch {
            try {
                app.timerRepository.handleAlarm(segmentId = segmentId, generation = generation)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class TimerBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val app = context.applicationContext as? StudyTimerApplication ?: return
        val pendingResult = goAsync()
        app.applicationScope.launch {
            try {
                app.timerRepository.reconcile()
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class ExactAlarmPermissionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) {
            return
        }
        val app = context.applicationContext as? StudyTimerApplication ?: return
        val pendingResult = goAsync()
        app.applicationScope.launch {
            try {
                app.timerRepository.reevaluateAlarmScheduling()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
