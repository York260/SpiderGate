package tw.york.gatekeeper

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** 桌面小工具：今天用了幾分鐘、還剩多少。 */
class UsageWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context)
    }

    companion object {
        fun render(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, UsageWidget::class.java))
            if (ids.isEmpty()) return

            val store = Store(context)
            val used = store.usedMinutesToday()
            val limit = Rules.DAILY_LIMIT_MINUTES
            val status = when {
                store.limitUnlocked() -> "解鎖中，還剩 ${Store.minutesLeft(store.limitUnlockUntil)} 分鐘"
                used >= limit -> "已達上限：只剩 LINE、Claude、Spotify"
                else -> "還剩 ${limit - used} 分鐘"
            }

            val v = RemoteViews(context.packageName, R.layout.widget_usage)
            v.setTextViewText(R.id.widget_used, "$used / $limit 分鐘")
            v.setProgressBar(R.id.widget_bar, limit, used.coerceAtMost(limit), false)
            v.setTextViewText(R.id.widget_status, status)
            val pi = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(ids, v)
        }
    }
}
