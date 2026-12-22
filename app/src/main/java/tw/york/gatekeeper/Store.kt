package tw.york.gatekeeper

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 寫死的規則：AI 改不了這些。 */
object Rules {
    /** 鐵壁模式：使用者自己要求「不要讓我成功」。開著時，程式一律不放行，守門員負責裝傻拖時間。 */
    const val LOCKDOWN = false

    const val MAX_MINUTES = 30
    const val COOLDOWN_MINUTES = 15
    const val MAX_ROUNDS = 6

    // 運動獎勵：邊運動邊聽小說
    const val EXERCISE_MINUTES = 30
    const val MAX_EXERCISE_GRANTS_PER_DAY = 4   // 最多連任到 2 小時

    // 搭返校專車：聽小說 1 小時，一天一次
    const val COMMUTE_MINUTES = 60

    // 全天全面鎖定：白名單以外的 App，每天共有 30 分鐘「例外時間」，用多少扣多少
    // 例外時間分段開放：早上 15 分鐘，12 點後再加 15，18 點後再加 10（沒用完的會累積到晚上）
    const val EXCEPTION_MORNING = 15
    const val EXCEPTION_NOON = 15
    const val EXCEPTION_EVENING = 10
    const val NOON_HOUR = 12
    const val EVENING_HOUR = 18

    // 每次用例外時間都要先跟守門員報告；沒說幾分鐘就給 5 分鐘
    const val EXCEPTION_DEFAULT_MINUTES = 5

    // 設定鎖：數學題答錯後要等多久才能再試
    const val MATH_RETRY_MINUTES = 2
    // 白名單 App 每天 60 分鐘，用完改扣例外時間
    const val WHITELIST_DAILY_MINUTES = 60
    const val LIMIT_UNLOCK_MINUTES = 10
}

object Defaults {
    /** 全面鎖定時還能用的 App（寫死，不能自己加）。 */
    val ALWAYS_ALLOWED = setOf(
        "jp.naver.line.android",            // LINE
        "com.anthropic.claude",             // Claude
        "com.spotify.music",                // Spotify
        "com.google.android.apps.maps",     // Google 地圖
        "com.sec.android.app.camera",       // 三星相機
        "com.samsung.android.messaging",    // 三星訊息
        "com.google.android.apps.messaging",// Google 訊息
        "com.intsig.camscanner",            // 掃描全能王
        "com.nike.plusgps",                 // Nike Run Club
        "com.sec.android.app.popupcalculator", // 三星計算機
        "com.google.android.calculator",
        "com.xiaomi.smarthome",             // 米家
        "com.facebook.orca"                 // Messenger
    )

    /** 套件名稱不確定的，用 App 名稱比對（名稱含有這些字就放行）。 */
    val ALWAYS_ALLOWED_LABELS = listOf(
        "相機", "camera", "地圖", "maps", "youbike", "fitfit",
        "電話", "phone", "訊息", "簡訊", "messages", "郵局",
        "米家", "mi home", "xiaomi home", "free life", "時鐘", "clock",
        "nike", "計算機", "calculator", "asr", "t-ex", "高鐵",
        "全能王", "camscanner", "媒體瀏覽器", "message"
    )


    // ---- 許可制：說得出正當理由＋預估時間，就開指定的那一個 ----
    val PERMIT_APPS = setOf(
        "com.google.android.youtube",
        "com.zhiliaoapp.musically",      // TikTok
        "com.ss.android.ugc.trill",      // TikTok（亞洲）
        "com.ss.android.ugc.aweme",      // 抖音
        "com.facebook.katana",
        "tv.danmaku.bili",               // Bilibili
        "com.bilibili.app.in"            // Bilibili 國際版
    )

    /** 歸「例外時間」管的 App：報告目的就能用，扣例外時間。 */
    val EXCEPTION_APPS = setOf("com.instagram.android", "com.instagram.lite")
    val EXCEPTION_SITES = setOf("instagram.com")
    val PERMIT_SITES = setOf(
        "youtube.com", "youtu.be", "tiktok.com", "douyin.com",
        "facebook.com", "bilibili.com"
    )

    // ---- 絕對禁止：小說、各種劇，怎麼說都不開 ----
    val BAN_APPS = setOf(
        "com.dragon.read",               // 番茄小說
        "com.qidian.qdreader",           // 起點讀書
        "com.newleaf.app.android.victor", // ReelShort
        "com.storymatrix.drama",         // DramaBox
        "com.phoenix.read"               // 紅果短劇
    )
    val BAN_SITES = setOf("reelshort.com", "dramabox")
    val BAN_KEYWORDS = setOf(
        "短劇", "短剧", "ai劇", "ai剧", "追劇", "追剧", "微短劇", "微短剧",
        "小說", "小说", "網文", "网文", "drama", "novel"
    )
}

class Store(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("gatekeeper", Context.MODE_PRIVATE)

    var apiKey: String
        get() = p.getString("apiKey", "") ?: ""
        set(v) { p.edit().putString("apiKey", v.trim()).apply() }

    var model: String
        get() = p.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(v) { p.edit().putString("model", v.trim().ifEmpty { DEFAULT_MODEL }).apply() }

    // ---- 名單：只能加，不能刪 ----
    // IG 改歸例外時間：不再走許可制（舊版存下來的名單裡有也排除）
    fun permitApps() = getSet("permitApps", Defaults.PERMIT_APPS) - Defaults.EXCEPTION_APPS
    fun permitSites() = getSet("permitSites", Defaults.PERMIT_SITES) - Defaults.EXCEPTION_SITES
    fun banApps() = getSet("banApps", Defaults.BAN_APPS)
    fun banSites() = getSet("banSites", Defaults.BAN_SITES)
    fun banKeywords() = getSet("banKeywords", Defaults.BAN_KEYWORDS)

    fun addPermitApp(v: String) = addTo("permitApps", Defaults.PERMIT_APPS, v)
    fun addPermitSite(v: String) = addTo("permitSites", Defaults.PERMIT_SITES, v)
    fun addBanApp(v: String) = addTo("banApps", Defaults.BAN_APPS, v)
    fun addBanSite(v: String) = addTo("banSites", Defaults.BAN_SITES, v)
    fun addBanKeyword(v: String) = addTo("banKeywords", Defaults.BAN_KEYWORDS, v)

    /** 自己加的白名單 App（套件名稱，小寫）。 */
    fun extraWhitelist() = getSet("extraWhitelist", emptySet())
    fun addWhitelistApp(pkg: String) = addTo("extraWhitelist", emptySet(), pkg)

    private fun getSet(key: String, def: Set<String>): Set<String> =
        HashSet(def).apply { addAll(p.getStringSet(key, emptySet()) ?: emptySet()) }

    private fun addTo(key: String, def: Set<String>, v: String): Boolean {
        val s = v.trim().lowercase()
        if (s.isEmpty()) return false
        val set = HashSet(getSet(key, def))
        val added = set.add(s)
        p.edit().putStringSet(key, set).apply()
        return added
    }

    /** 網址或畫面文字有沒有碰到絕對禁止；有就回傳命中的字。 */
    fun matchBan(text: String): String? {
        val t = text.lowercase()
        banSites().firstOrNull { t.contains(it) }?.let { return it }
        banKeywords().firstOrNull { t.contains(it) }?.let { return it }
        return null
    }

    /** 網址屬於哪個許可制網站；不屬於回傳 null。 */
    fun matchPermitSite(url: String): String? {
        val u = url.lowercase()
        return permitSites().firstOrNull { u.contains(it) }
    }

    // ---- 放行（針對單一對象）與冷卻 ----
    fun allowUntil(key: String): Long = p.getLong("allow_$key", 0L)
    fun isAllowed(key: String) = System.currentTimeMillis() < allowUntil(key)
    fun revoke(key: String) { p.edit().remove("allow_$key").apply() }

    /** 目前有放行中的對象（給設定畫面顯示）。 */
    fun activeAllowances(): Map<String, Long> {
        val now = System.currentTimeMillis()
        return p.all.filterKeys { it.startsWith("allow_") }
            .mapNotNull { (k, v) -> (v as? Long)?.takeIf { it > now }?.let { k.removePrefix("allow_") to it } }
            .toMap()
    }

    val cooldownUntil: Long get() = p.getLong("cooldownUntil", 0L)
    fun inCooldown() = System.currentTimeMillis() < cooldownUntil

    fun unlocksToday(): Int =
        if (p.getString("day", "") == today()) p.getInt("unlocks", 0) else 0

    /** 程式最後把關：超過次數就不放行。 */
    fun grant(key: String, minutes: Int): Boolean {
        val m = minutes.coerceIn(1, Rules.MAX_MINUTES)
        p.edit()
            .putString("day", today())
            .putInt("unlocks", unlocksToday() + 1)
            .putLong("allow_$key", System.currentTimeMillis() + m * 60_000L)
            .apply()
        return true
    }

    fun deny() {
        p.edit().putLong("cooldownUntil", System.currentTimeMillis() + Rules.COOLDOWN_MINUTES * 60_000L).apply()
    }

    // 運動／專車申請有自己的冷卻，不會被一般許可制的拒絕卡住
    val rewardCooldownUntil: Long get() = p.getLong("rewardCooldownUntil", 0L)
    fun inRewardCooldown() = System.currentTimeMillis() < rewardCooldownUntil
    fun denyReward() {
        p.edit().putLong("rewardCooldownUntil", System.currentTimeMillis() + Rules.COOLDOWN_MINUTES * 60_000L).apply()
    }

    /** 聽小說獎勵進行中、而且就是這個對象：放行期間不掃禁止關鍵字。 */
    fun rewardCovers(key: String): Boolean =
        System.currentTimeMillis() < rewardUntil && p.getString("rewardKey", "") == key

    // ---- 運動獎勵 ----
    val exUntil: Long get() = p.getLong("exUntil", 0L)
    val exStepsStart: Long get() = p.getLong("exStepsStart", -1L)
    /** 任何「聽小說」獎勵（運動／專車）的結束時間，時間到要暫停播放。 */
    val rewardUntil: Long get() = p.getLong("rewardUntil", 0L)
    val rewardPaused: Boolean get() = p.getBoolean("rewardPaused", true)

    fun exerciseGrantsToday(): Int =
        if (p.getString("exDay", "") == today()) p.getInt("exCount", 0) else 0

    /** 上一次運動放行是不是剛結束（30 分鐘內）＝這次算「連任」。 */
    fun isRenewal(): Boolean {
        val now = System.currentTimeMillis()
        return exUntil in (now - 30 * 60_000L)..now
    }

    fun grantExercise(key: String, steps: Long): Boolean {
        if (exerciseGrantsToday() >= Rules.MAX_EXERCISE_GRANTS_PER_DAY) return false
        val until = System.currentTimeMillis() + Rules.EXERCISE_MINUTES * 60_000L
        p.edit()
            .putString("exDay", today())
            .putInt("exCount", exerciseGrantsToday() + 1)
            .putLong("allow_$key", until)
            .putLong("exUntil", until)
            .putLong("exStepsStart", steps)
            .putString("rewardKey", key)
            .putLong("rewardUntil", until)
            .putBoolean("rewardPaused", false)
            .apply()
        return true
    }

    fun commuteUsedToday(): Boolean = p.getString("commuteDay", "") == today()

    fun grantCommute(key: String): Boolean {
        if (commuteUsedToday()) return false
        val until = System.currentTimeMillis() + Rules.COMMUTE_MINUTES * 60_000L
        p.edit()
            .putString("commuteDay", today())
            .putLong("allow_$key", until)
            .putString("rewardKey", key)
            .putLong("rewardUntil", until)
            .putBoolean("rewardPaused", false)
            .apply()
        return true
    }

    fun markRewardPaused() { p.edit().putBoolean("rewardPaused", true).apply() }

    // ---- 每日使用時間 ----
    fun usedMsToday(): Long =
        if (p.getString("usedDay", "") == today()) p.getLong("usedMs", 0L) else 0L

    fun addUsage(ms: Long) {
        val base = usedMsToday()
        p.edit().putString("usedDay", today()).putLong("usedMs", base + ms).apply()
    }

    fun whitelistMsToday(): Long =
        if (p.getString("wlDay", "") == today()) p.getLong("wlMs", 0L) else 0L

    fun addWhitelistUsage(ms: Long) {
        val base = whitelistMsToday()
        p.edit().putString("wlDay", today()).putLong("wlMs", base + ms).apply()
    }

    fun whitelistMinutesToday(): Int = (whitelistMsToday() / 60_000).toInt()
    fun whitelistOver() = whitelistMinutesToday() >= Rules.WHITELIST_DAILY_MINUTES

    fun usedMinutesToday(): Int = (usedMsToday() / 60_000).toInt()
    /** 到目前為止，今天總共開放了幾分鐘例外時間。 */
    fun exceptionAllowance(): Int {
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        var m = Rules.EXCEPTION_MORNING
        if (h >= Rules.NOON_HOUR) m += Rules.EXCEPTION_NOON
        if (h >= Rules.EVENING_HOUR) m += Rules.EXCEPTION_EVENING
        return m
    }

    fun exceptionLeft(): Int = (exceptionAllowance() - usedMinutesToday()).coerceAtLeast(0)

    /** 下一段例外時間幾點開放；今天都開完了回傳 null。 */
    fun nextExceptionHour(): Int? {
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return when {
            h < Rules.NOON_HOUR -> Rules.NOON_HOUR
            h < Rules.EVENING_HOUR -> Rules.EVENING_HOUR
            else -> null
        }
    }

    fun overLimit() = usedMinutesToday() >= exceptionAllowance()

    // ---- 例外時間：報告後開一段 ----
    val exceptionUntil: Long get() = p.getLong("exceptionUntil", 0L)
    fun exceptionActive() = System.currentTimeMillis() < exceptionUntil

    /** 開一段例外時間，先從額度扣掉；回傳實際給了幾分鐘（0＝額度用完）。 */
    fun grantException(minutes: Int): Int {
        val m = minutes.coerceAtMost(exceptionLeft())
        if (m <= 0) return 0
        val base = usedMsToday()
        p.edit()
            .putString("usedDay", today())
            .putLong("usedMs", base + m * 60_000L)
            .putLong("exceptionUntil", System.currentTimeMillis() + m * 60_000L)
            .apply()
        return m
    }

    // ---- 今日紀錄（主畫面顯示）----
    fun addLog(entry: String) {
        val time = SimpleDateFormat("HH:mm", Locale.TAIWAN).format(Date())
        val lines = todayLog().toMutableList()
        lines.add(0, "$time  ${entry.replace('\n', ' ').take(40)}")
        p.edit().putString("logDay", today()).putString("log", lines.take(20).joinToString("\n")).apply()
    }

    /** 今天的紀錄，新的在前。 */
    fun todayLog(): List<String> =
        if (p.getString("logDay", "") == today()) (p.getString("log", "") ?: "").split("\n").filter { it.isNotBlank() }
        else emptyList()

    // ---- 設定鎖（數學題）----
    val mathRetryAt: Long get() = p.getLong("mathRetryAt", 0L)
    fun mathFailed() {
        p.edit().putLong("mathRetryAt", System.currentTimeMillis() + Rules.MATH_RETRY_MINUTES * 60_000L).apply()
    }

    val limitUnlockUntil: Long get() = p.getLong("limitUnlockUntil", 0L)
    fun limitUnlocked() = System.currentTimeMillis() < limitUnlockUntil

    fun limitUnlocksToday(): Int =
        if (p.getString("luDay", "") == today()) p.getInt("luCount", 0) else 0

    fun grantLimitUnlock(): Boolean {
        p.edit()
            .putString("luDay", today())
            .putInt("luCount", limitUnlocksToday() + 1)
            .putLong("limitUnlockUntil", System.currentTimeMillis() + Rules.LIMIT_UNLOCK_MINUTES * 60_000L)
            .apply()
        return true
    }

    private fun today() = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    companion object {
        const val DEFAULT_MODEL = "claude-haiku-5-5"

        fun minutesLeft(until: Long): Long {
            val ms = until - System.currentTimeMillis()
            return if (ms <= 0) 0 else (ms + 59_999) / 60_000
        }
    }
}
