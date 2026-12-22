package tw.york.gatekeeper

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** 主畫面：追蹤器風格的儀表板。設定類放在右上角齒輪。 */
class MainActivity : Activity() {

    private lateinit var store: Store
    private lateinit var pillBox: LinearLayout
    private lateinit var radar: RadarView
    private lateinit var leftNum: TextView
    private lateinit var nextLine: TextView
    private lateinit var wlNum: TextView
    private lateinit var wlBar: BarView
    private lateinit var exNum: TextView
    private lateinit var exBar: BarView
    private lateinit var exLabel: TextView
    private lateinit var targetCount: TextView
    private lateinit var targetList: LinearLayout
    private lateinit var logList: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 30_000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        Hud.window(this)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        super.onPause()
    }

    private fun dp(v: Int) = Hud.dp(this, v)

    private fun buildUi() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(20))
            setBackgroundColor(Hud.BG)
            dividerDrawable = Hud.spacer(this@MainActivity, 14)
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        }

        // 標題列
        val top = Hud.row(this, 10)
        top.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(Hud.label(this@MainActivity, "SPIDERGATE // TRACKER"))
            addView(Hud.text(this@MainActivity, "守門員", 28f, bold = true))
        }, Hud.weight())
        pillBox = LinearLayout(this)
        top.addView(pillBox)
        top.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_settings)
            background = Hud.box(this@MainActivity, Hud.PANEL, Hud.LINE, 10)
            contentDescription = "設定"
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        col.addView(top)

        // 雷達＋例外時間剩餘
        val radarCard = Hud.card(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            dividerDrawable = Hud.spacer(this@MainActivity, 14)
        }
        radar = RadarView(this)
        radarCard.addView(radar, LinearLayout.LayoutParams(dp(140), dp(140)))
        radarCard.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(Hud.label(this@MainActivity, "例外時間 · 剩餘"))
            addView(Hud.row(this@MainActivity, 4).apply {
                gravity = Gravity.BOTTOM
                leftNum = Hud.text(this@MainActivity, "0", 46f, bold = true)
                addView(leftNum)
                addView(Hud.text(this@MainActivity, "分鐘", 14f, Hud.MUTED).apply { setPadding(0, 0, 0, dp(8)) })
            })
            nextLine = Hud.text(this@MainActivity, "", 12f, Hud.MUTED)
            addView(nextLine)
        }, Hud.weight())
        col.addView(radarCard)

        // 兩條用量
        val meters = Hud.row(this, 10)
        fun meter(title: String, color: Int): Triple<LinearLayout, TextView, BarView> {
            val c = Hud.card(this, 12, 12, 8)
            val t = Hud.label(this, title)
            val n = Hud.text(this, "", 20f, bold = true)
            val b = BarView(this, color)
            c.addView(t); c.addView(n)
            c.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)))
            return Triple(c, n, b)
        }
        val (wlCard, wlN, wlB) = meter("白名單", Hud.BLUE)
        val (exCard, exN, exB) = meter("例外時間", Hud.RED)
        wlNum = wlN; wlBar = wlB; exNum = exN; exBar = exB
        exLabel = exCard.getChildAt(0) as TextView
        meters.addView(wlCard, Hud.weight())
        meters.addView(exCard, Hud.weight())
        col.addView(meters)

        // 追蹤目標
        val targets = Hud.card(this)
        val head = Hud.row(this)
        head.addView(Hud.label(this, "追蹤目標"), Hud.weight())
        targetCount = Hud.label(this, "")
        head.addView(targetCount)
        targets.addView(head)
        targetList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            dividerDrawable = Hud.spacer(this@MainActivity, 10)
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        }
        targets.addView(targetList)
        col.addView(targets)

        // 今日紀錄
        logList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            dividerDrawable = Hud.spacer(this@MainActivity, 6)
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        }
        col.addView(logList)

        // 推到底部的按鈕
        col.addView(LinearLayout(this), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        col.addView(Hud.primary(this, "報告使用目的") { openGate(GateActivity.MODE_EXCEPTION, "例外時間", "exception") })
        val actions = Hud.row(this)
        actions.addView(Hud.secondary(this, "解鎖 ${Rules.LIMIT_UNLOCK_MINUTES} 分") {
            openGate(GateActivity.MODE_LIMIT, "全面鎖定", "limit")
        }, Hud.weight())
        actions.addView(Hud.secondary(this, "運動模式") { pickListenApp(GateActivity.MODE_EXERCISE) }, Hud.weight())
        actions.addView(Hud.secondary(this, "返校專車") { pickListenApp(GateActivity.MODE_COMMUTE) }, Hud.weight())
        col.addView(actions)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Hud.BG)
            isFillViewport = true
            addView(col)
        })
    }

    private fun refresh() {
        // 狀態膠囊
        pillBox.removeAllViews()
        pillBox.addView(
            if (Hud.a11yOn(this)) Hud.pill(this, "監控中", Hud.BLUE) else Hud.pill(this, "未運作", Hud.RED)
        )

        // 例外時間
        val left = store.exceptionLeft()
        leftNum.text = if (store.exceptionActive()) Store.minutesLeft(store.exceptionUntil).toString() else left.toString()
        nextLine.text = when {
            store.limitUnlocked() -> "全面解鎖中，還剩 ${Store.minutesLeft(store.limitUnlockUntil)} 分鐘"
            store.exceptionActive() -> "使用中，這段結束後額度剩 $left 分鐘"
            else -> store.nextExceptionHour()?.let { h ->
                val add = if (h == Rules.NOON_HOUR) Rules.EXCEPTION_NOON else Rules.EXCEPTION_EVENING
                "下一段 $h:00 開放\n+$add 分鐘"
            } ?: "今天的額度都開放了"
        }

        // 用量
        val wl = store.whitelistMinutesToday()
        wlNum.text = "$wl / ${Rules.WHITELIST_DAILY_MINUTES} 分"
        wlBar.fraction = wl / Rules.WHITELIST_DAILY_MINUTES.toFloat()
        val ex = store.usedMinutesToday()
        val allow = store.exceptionAllowance()
        exNum.text = "$ex / $allow 分"
        exBar.fraction = if (allow == 0) 0f else ex / allow.toFloat()
        exLabel.text = if (store.exceptionActive()) "例外時間 · 使用中" else "例外時間"

        // 追蹤目標
        val installed = packageManager.getInstalledApplications(0).associateBy { it.packageName.lowercase() }
        data class T(val pkg: String, val name: String, val rule: String, val status: String, val color: Int, val onTap: (() -> Unit)?)
        val rows = mutableListOf<T>()
        for (p in store.permitApps().sorted()) {
            val app = installed[p] ?: continue
            val name = packageManager.getApplicationLabel(app).toString()
            val allowed = store.isAllowed(app.packageName)
            rows += T(app.packageName, name, "許可制 · 點這裡講理由申請",
                if (allowed) "放行 ${Store.minutesLeft(store.allowUntil(app.packageName))}分" else "鎖定",
                if (allowed) Hud.BLUE else Hud.AMBER) { openGate(GateActivity.MODE_PERMIT, name, app.packageName) }
        }
        for (p in Defaults.EXCEPTION_APPS.sorted()) {
            val app = installed[p] ?: continue
            val name = packageManager.getApplicationLabel(app).toString()
            rows += T(app.packageName, name, "例外時間 · 報告就放行",
                if (store.exceptionActive()) "使用中" else "待命", Hud.BLUE) {
                openGate(GateActivity.MODE_EXCEPTION, "例外時間", "exception")
            }
        }
        for (p in store.banApps().sorted()) {
            val app = installed[p] ?: continue
            val name = packageManager.getApplicationLabel(app).toString()
            rows += T(app.packageName, name, "絕對禁止", "封鎖", Hud.RED, null)
        }
        targetList.removeAllViews()
        if (rows.isEmpty()) targetList.addView(Hud.text(this, "名單上的 App 這支手機都沒裝。", 13f, Hud.MUTED))
        for (t in rows.take(6)) targetList.addView(targetRow(t.name, t.rule, t.status, t.color, t.onTap))
        targetCount.text = "${rows.size} TARGETS"
        radar.blips = rows.count { it.status == "鎖定" || it.status == "封鎖" }

        // 今日紀錄
        logList.removeAllViews()
        logList.addView(Hud.label(this, "今日紀錄"))
        val log = store.todayLog()
        if (log.isEmpty()) logList.addView(Hud.label(this, "今天還沒有申請紀錄", Hud.TEXT_2))
        for (line in log.take(3)) {
            val r = Hud.row(this, 10)
            r.addView(Hud.label(this, line.take(5), Hud.BLUE))
            r.addView(Hud.label(this, line.drop(5).trim(), Hud.TEXT_2), Hud.weight())
            logList.addView(r)
        }
    }

    private fun targetRow(name: String, rule: String, status: String, color: Int, onTap: (() -> Unit)?): LinearLayout {
        val r = Hud.row(this, 10)
        val code = if (name.first().code < 128) name.take(2).uppercase() else name.take(1)
        r.addView(TextView(this).apply {
            text = code
            typeface = Hud.MONO
            textSize = 12f
            setTextColor(Hud.TEXT)
            gravity = Gravity.CENTER
            background = Hud.box(this@MainActivity, Hud.PANEL_2, Hud.PANEL_2, 8)
        }, LinearLayout.LayoutParams(dp(36), dp(36)))
        r.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(Hud.text(this@MainActivity, name, 14f))
            addView(Hud.text(this@MainActivity, rule, 11f, Hud.MUTED))
        }, Hud.weight())
        r.addView(Hud.chip(this, status, color))
        if (onTap != null) {
            r.isClickable = true
            r.isFocusable = true
            r.minimumHeight = dp(44)
            r.contentDescription = "$name，$status，$rule"
            r.setOnClickListener { onTap() }
        }
        return r
    }

    private fun openGate(mode: String, target: String, key: String) {
        startActivity(
            Intent(this, GateActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(GateActivity.EXTRA_MODE, mode)
                .putExtra(GateActivity.EXTRA_TARGET, target)
                .putExtra(GateActivity.EXTRA_KEY, key)
        )
    }

    /** 運動／專車：選要用哪個 App 聽小說。 */
    private fun pickListenApp(mode: String) {
        val source = store.banApps() + store.permitApps()
        val pkgs = packageManager.getInstalledApplications(0)
            .filter { it.packageName.lowercase() in source }
            .map { it.packageName to packageManager.getApplicationLabel(it).toString() }
            .sortedBy { it.second }
        if (pkgs.isEmpty()) {
            Toast.makeText(this, "名單裡的 App 都沒安裝", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("用哪個 App 聽小說？")
            .setItems(pkgs.map { it.second }.toTypedArray()) { _, which ->
                val (pkg, label) = pkgs[which]
                openGate(mode, label, pkg)
            }
            .show()
    }
}
