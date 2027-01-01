package com.pocketshul.gabbai.glance

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.pocketshul.gabbai.ShulApp
import kotlinx.coroutines.launch

private fun BroadcastReceiver.refresh(context: Context) {
    val app = context.applicationContext as? ShulApp ?: return
    val pending = goAsync()
    app.scope.launch {
        try {
            Glances.refresh(app)
        } catch (e: Exception) {
            Log.e("Shul", "Could not refresh the widgets", e)
        } finally {
            pending?.finish()
        }
    }
}

/** Alarms, and the system events that stop or shift them: restart, update, and changes of clock, zone or language. */
class GlanceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == null || intent.action in SYSTEM) refresh(context)
    }

    private companion object {
        val SYSTEM = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED)
    }
}

abstract class ShulWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
}

class NextPrayerWidget : ShulWidget()
class CandlesWidget : ShulWidget()
class ShabbatWidget : ShulWidget()
