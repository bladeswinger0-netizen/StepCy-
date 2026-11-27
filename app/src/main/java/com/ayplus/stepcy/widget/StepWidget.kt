package com.ayplus.stepcy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.ayplus.stepcy.MainActivity
import com.ayplus.stepcy.R
import com.ayplus.stepcy.StepCyApp
import com.ayplus.stepcy.core.time.DatePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Home screen widget with today's total. A dash means no data yet, not zero. */
class StepWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val container = (context.applicationContext as StepCyApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val day = container.repository.observeDay(DatePolicy.today(container.clock)).first()
                render(context, day?.steps, container.preferences.current().dailyGoal)
            } catch (e: Exception) {
                Log.w("StepWidget", "Could not update", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun render(context: Context, steps: Long?, goal: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_steps)
            views.setTextViewText(R.id.widget_steps, if (steps == null) "—" else "%,d".format(steps))
            views.setTextViewText(R.id.widget_goal, "of %,d steps today".format(goal))
            views.setProgressBar(R.id.widget_progress, goal, (steps ?: 0L).coerceAtMost(goal.toLong()).toInt(), false)
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context, 2, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            AppWidgetManager.getInstance(context)
                .updateAppWidget(ComponentName(context, StepWidget::class.java), views)
        }
    }
}
