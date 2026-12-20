package tw.york.gatekeeper

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * 兩層把關：
 * 1. 絕對禁止：小說、劇類 App／網站／關鍵字，直接踢出去，不談。
 * 2. 許可制：其他黑名單對象要先說服守門員；放行只開「那一個」，時間到自動鎖回。
 *    放行期間也會掃畫面，一出現禁止內容（例如在 YouTube 點開短劇）照樣踢出去。
 */
class GatekeeperService : AccessibilityService() {

    private lateinit var store: Store
    private val handler = Handler(Looper.getMainLooper())
    private var lastContentCheck = 0L
    private var lastGateLaunch = 0L

    private var lastTickAt = 0L
    private var lastWidgetMinute = -1
    private var lastLimitToast = 0L
    private var essentials: Set<String> = emptySet()
    private var whitelist: Set<String> = emptySet()
    private var essentialsAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            countUsage()
            stopAudioIfExerciseEnded()
            checkCurrentWindow()
            handler.postDelayed(this, 5_000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = Store(this)
        handler.removeCallbacks(tick)
        lastTickAt = SystemClock.elapsedRealtime()
        handler.postDelayed(tick, 5_000)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !::store.isInitialized) return
        val pkg = event.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val now = System.currentTimeMillis()
            if (now - lastContentCheck < 1000) return
            lastContentCheck = now
        }
        evaluate(pkg)
    }

    /** 聽小說獎勵（運動／專車）時間到：搶音訊焦點，讓小說 App 暫停播放。 */
    private fun stopAudioIfExerciseEnded() {
        if (!::store.isInitialized) return
        if (store.rewardPaused || System.currentTimeMillis() < store.rewardUntil) return
        val am = getSystemService(AudioManager::class.java) ?: return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .build()
        am.requestAudioFocus(req)
        store.markRewardPaused()
    }

    private fun checkCurrentWindow() {
        if (!::store.isInitialized) return
        val pkg = rootInActiveWindow?.packageName?.toString() ?: return
        evaluate(pkg)
    }

    // ---------- 每日使用上限 ----------

    /** 螢幕亮著、而且已解鎖的時間才算使用時間。睡眠期間的大空檔不算。 */
    private fun countUsage() {
        val now = SystemClock.elapsedRealtime()
        val delta = now - lastTickAt
        lastTickAt = now
        val pm = getSystemService(PowerManager::class.java)
        val km = getSystemService(KeyguardManager::class.java)
        if (pm != null && km != null && pm.isInteractive && !km.isKeyguardLocked && delta in 1..20_000) {
            val fg = rootInActiveWindow?.packageName?.toString()
            val reliefBrowser = fg != null && store.reliefActive() && BROWSERS.containsKey(fg)
            if (fg != null && !reliefBrowser && !isEssential(fg) && !store.isAllowed(fg) && !store.limitUnlocked()) {
                // 白名單先扣自己的 60 分鐘，用完再扣例外時間；其他 App 直接扣例外時間
                if (isWhitelisted(fg) && !store.whitelistOver()) store.addWhitelistUsage(delta)
                else store.addUsage(delta)
            }
        }
        val key = store.whitelistMinutesToday() * 1000 + store.usedMinutesToday()
        if (key != lastWidgetMinute) {
            lastWidgetMinute = key
            UsageWidget.render(this)
        }
    }

    private fun refreshLists() {
        val now = System.currentTimeMillis()
        if (now - essentialsAt > 5 * 60_000L || essentials.isEmpty()) {
            essentials = buildEssentials()
            whitelist = buildWhitelist()
            essentialsAt = now
        }
    }

    /** 永遠能用、不計時：守門員自己、桌面、鍵盤、系統畫面、權限視窗、電話、鬧鐘。 */
    private fun isEssential(pkg: String): Boolean {
        if (pkg == packageName || pkg.startsWith("com.android.systemui")) return true
        refreshLists()
        return pkg in essentials
    }

    /** 白名單：每天 60 分鐘不扣例外時間。 */
    private fun isWhitelisted(pkg: String): Boolean {
        if (pkg in Defaults.ALWAYS_ALLOWED) return pkg.lowercase() !in blockedApps()
        refreshLists()
        return pkg in whitelist
    }

    private fun blockedApps() = store.banApps() + store.permitApps()

    private fun buildEssentials(): Set<String> {
        val set = HashSet(SYSTEM_ESSENTIALS)
        try {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.queryIntentActivities(home, 0).forEach { set.add(it.activityInfo.packageName) }
        } catch (e: Exception) { }
        try {
            getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.forEach { set.add(it.packageName) }
        } catch (e: Exception) { }
        try {
            getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { set.add(it) }
        } catch (e: Exception) { }
        return set
    }

    /** 用 App 名稱比對白名單；黑名單上的 App 不管名稱是什麼都不算。 */
    private fun buildWhitelist(): Set<String> {
        val set = HashSet<String>()
        val blocked = blockedApps()
        try {
            for (app in packageManager.getInstalledApplications(0)) {
                if (app.packageName.lowercase() in blocked) continue
                val label = packageManager.getApplicationLabel(app).toString().lowercase()
                if (Defaults.ALWAYS_ALLOWED_LABELS.any { label.contains(it) }) set.add(app.packageName)
            }
        } catch (e: Exception) { }
        return set
    }

    /** 回傳 true 表示已經因為時間用完被踢出去。 */
    private fun enforceDailyLimit(eventPkg: String): Boolean {
        if (store.limitUnlocked()) return false
        val fg = rootInActiveWindow?.packageName?.toString() ?: eventPkg
        if (isEssential(fg) || store.isAllowed(fg)) return false
        if (store.reliefActive() && BROWSERS.containsKey(fg)) return false   // 抒發時間：瀏覽器放行
        if (isWhitelisted(fg) && !store.whitelistOver()) return false
        if (!store.overLimit()) return false   // 還有例外時間
        performGlobalAction(GLOBAL_ACTION_HOME)
        val now = System.currentTimeMillis()
        if (now - lastLimitToast > 30_000) {
            lastLimitToast = now
            Toast.makeText(this, "今天的白名單 ${Rules.WHITELIST_DAILY_MINUTES} 分鐘和例外時間 ${Rules.DAILY_LIMIT_MINUTES} 分鐘都用完了，要說服守門員才能用", Toast.LENGTH_SHORT).show()
        }
        return true
    }

    private fun evaluate(pkg: String) {
        if (enforceDailyLimit(pkg)) return
        if (pkg == packageName) return

        // 1. 絕對禁止的 App
        if (pkg.lowercase() in store.banApps()) {
            if (store.isAllowed(pkg)) return   // 運動獎勵放行中
            kick(GateActivity.MODE_BAN, appLabel(pkg), pkg)
            return
        }

        // 2. 瀏覽器：看網址
        if (BROWSERS.containsKey(pkg)) {
            val url = readUrl(pkg) ?: return
            store.matchBan(url)?.let { hit ->
                if (store.isAllowed(hit)) return
                kick(GateActivity.MODE_BAN, "含有「$hit」的網頁", hit)
                return
            }
            val site = store.matchPermitSite(url) ?: return
            if (store.isAllowed(site)) {
                scanScreenForBan(site)
            } else {
                kick(GateActivity.MODE_PERMIT, site, site)
            }
            return
        }

        // 3. 許可制 App
        if (pkg.lowercase() in store.permitApps()) {
            if (store.isAllowed(pkg)) {
                scanScreenForBan(pkg)
            } else {
                kick(GateActivity.MODE_PERMIT, appLabel(pkg), pkg)
            }
        }
    }

    /** 放行中也要掃畫面：看到禁止內容就收回放行、踢出去。 */
    private fun scanScreenForBan(key: String) {
        if (store.rewardCovers(key)) return   // 運動／專車聽小說中
        val root = rootInActiveWindow ?: return
        val sb = StringBuilder()
        collectText(root, sb, intArrayOf(0))
        val hit = store.matchBan(sb.toString()) ?: return
        if (store.isAllowed(hit)) return
        store.revoke(key)
        kick(GateActivity.MODE_BAN, "畫面上的「$hit」內容", hit)
    }

    private fun collectText(node: AccessibilityNodeInfo, sb: StringBuilder, count: IntArray) {
        if (count[0] > 500) return
        count[0]++
        node.text?.let { sb.append(it).append('\n') }
        node.contentDescription?.let { sb.append(it).append('\n') }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectText(child, sb, count)
        }
    }

    private fun readUrl(pkg: String): String? {
        val root: AccessibilityNodeInfo = rootInActiveWindow ?: return null
        for (id in BROWSERS[pkg].orEmpty()) {
            for (node in root.findAccessibilityNodeInfosByViewId(id)) {
                val t = node.text?.toString()
                if (!t.isNullOrBlank()) return t
            }
        }
        return null
    }

    private fun appLabel(pkg: String): String = try {
        val info = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(info).toString()
    } catch (e: Exception) {
        pkg
    }

    /** 攔下來就直接回桌面。要申請，自己打開守門員 App。 */
    @Suppress("UNUSED_PARAMETER")
    private fun kick(mode: String, label: String, key: String) {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    companion object {
        /** 系統必要畫面：權限視窗、電話、鬧鐘。 */
        val SYSTEM_ESSENTIALS = setOf(
            "android",
            "com.google.android.permissioncontroller", "com.android.permissioncontroller",
            "com.android.phone", "com.android.server.telecom",
            "com.samsung.android.incallui", "com.samsung.android.dialer", "com.google.android.dialer",
            "com.sec.android.app.clockpackage", "com.google.android.deskclock"
        )

        /** 各瀏覽器網址列的元件 ID。不在這裡的瀏覽器，交給 AppBlock 的「封鎖不支援的瀏覽器」。 */
        val BROWSERS: Map<String, List<String>> = mapOf(
            "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
            "org.mozilla.firefox" to listOf(
                "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
                "org.mozilla.firefox:id/url_bar_title"
            ),
            "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
            "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text"),
            "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
            "com.opera.browser" to listOf("com.opera.browser:id/url_field")
        )
    }
}
