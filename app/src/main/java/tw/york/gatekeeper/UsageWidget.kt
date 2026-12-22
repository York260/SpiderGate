package tw.york.gatekeeper

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** 桌面小工具：今天的例外時間用了幾分鐘、還剩多少。 */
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
            val wl = store.whitelistMinutesToday()
            val wlMax = Rules.WHITELIST_DAILY_MINUTES
            val ex = store.usedMinutesToday()
            val exMax = store.exceptionAllowance()
            val fullDay = Rules.EXCEPTION_MORNING + Rules.EXCEPTION_NOON + Rules.EXCEPTION_EVENING
            val status = when {
                store.limitUnlocked() -> "解鎖中，還剩 ${Store.minutesLeft(store.limitUnlockUntil)} 分鐘"
                store.exceptionActive() -> "例外時間中，還剩 ${Store.minutesLeft(store.exceptionUntil)} 分鐘"
                ex >= exMax -> store.nextExceptionHour()?.let { "目前用完，$it 點再開放" } ?: "全部用完：要說服守門員才能用"
                wl >= wlMax -> "白名單用完，正在扣例外時間"
                else -> "白名單還剩 ${wlMax - wl} 分・例外還剩 ${exMax - ex} 分"
            }

            val v = RemoteViews(context.packageName, R.layout.widget_usage)
            v.setTextViewText(R.id.widget_used, "白名單 $wl/$wlMax　例外 $ex/$exMax")
            v.setProgressBar(R.id.widget_bar, wlMax + fullDay, (wl.coerceAtMost(wlMax) + ex.coerceAtMost(exMax)), false)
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
