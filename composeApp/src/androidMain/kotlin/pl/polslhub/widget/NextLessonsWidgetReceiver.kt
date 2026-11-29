package pl.polslhub.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Provider for the "Najbliższe zajęcia" widget. The class name is kept from the old Glance receiver
 * so widgets already placed on the home screen keep working after the update.
 */
class NextLessonsWidgetReceiver : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NextLessonsWidget.ACTION_REFRESH) {
            async { NextLessonsWidget.updateAll(context.applicationContext) }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        async { NextLessonsWidget.update(context.applicationContext, appWidgetManager, appWidgetIds) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        // Resizing changes how many lessons fit.
        async { NextLessonsWidget.update(context.applicationContext, appWidgetManager, intArrayOf(appWidgetId)) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { NextLessonsWidgetSettings.delete(context, it) }
    }

    override fun onDisabled(context: Context) {
        NextLessonsWidget.cancelTick(context)
    }

    /** The DB read must not run on the main thread; goAsync keeps the receiver alive meanwhile. */
    private fun async(block: () -> Unit) {
        val pending = goAsync()
        Thread {
            try {
                runCatching(block)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
