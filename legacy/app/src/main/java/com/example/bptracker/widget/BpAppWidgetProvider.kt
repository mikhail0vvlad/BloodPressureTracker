package com.example.bptracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.bptracker.MainActivity
import com.example.bptracker.R
import com.example.bptracker.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class BpAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_bp_tracker)

            // PendingIntent to launch MainActivity (Data Entry Screen)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("ACTION_QUICK_ADD", true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_add, pendingIntent)

            // Read last record asynchronously from Room DB
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = AppDatabase.getDatabase(context).pressureDao()
                    val records = dao.getAllRecords().firstOrNull()
                    val lastRecord = records?.firstOrNull()

                    if (lastRecord != null) {
                        views.setTextViewText(R.id.widget_last_val, "${lastRecord.systolic}/${lastRecord.diastolic} мм рт.ст.")
                        views.setTextViewText(R.id.widget_last_status, lastRecord.category.titleRu)
                        views.setTextViewText(R.id.widget_last_time, "${lastRecord.date} (${lastRecord.timeOfDay.labelRu})")
                    } else {
                        views.setTextViewText(R.id.widget_last_val, "Нет замеров")
                        views.setTextViewText(R.id.widget_last_status, "Норма")
                        views.setTextViewText(R.id.widget_last_time, "Сегодня")
                    }

                    appWidgetManager.updateAppWidget(appWidgetId, views)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val ids = appWidgetManager.getAppWidgetIds(
                ComponentName(context, BpAppWidgetProvider::class.java)
            )
            for (id in ids) {
                updateAppWidget(context, appWidgetManager, id)
            }
        }
    }
}
