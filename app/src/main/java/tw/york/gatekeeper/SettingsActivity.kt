package tw.york.gatekeeper

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** 設定（齒輪）：第一次設定、金鑰、白名單、名單。 */
class SettingsActivity : Activity() {

    private lateinit var store: Store
    private lateinit var status: TextView
    private lateinit var lists: TextView
    private lateinit var keyEdit: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun buildUi() {
        Hud.window(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(40))
            setBackgroundColor(Hud.BG)
        }
        val top = Hud.row(this, 10)
        top.addView(Button(this).apply {
            text = "‹"
            textSize = 22f
            setTextColor(Hud.TEXT)
            background = Hud.box(this@SettingsActivity, Hud.PANEL, Hud.LINE, 10)
            stateListAnimator = null
            contentDescription = "返回"
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        top.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(Hud.label(this@SettingsActivity, "SPIDERGATE // CONFIG"))
            addView(Hud.text(this@SettingsActivity, "設定", 24f, bold = true))
        })
        col.addView(top)

        section(col, "狀態")
        status = Hud.text(this, "", 13f, Hud.TEXT_2).apply { typeface = Hud.MONO }
        col.addView(Hud.card(this).apply { addView(status) })

        section(col, "第一次設定")
        col.addView(note("完成第一次設定（無障礙服務已開、金鑰已設定）後，這一區會上鎖，要改得先解數學題。"))
        button(col, "1. 開啟無障礙服務") {
            guarded { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        button(col, "2. 啟用裝置管理員（防止被解除安裝）") { guarded { requestAdmin() } }
        button(col, "3. 允許計步器（運動獎勵用來查證）") { guarded {
            if (Build.VERSION.SDK_INT >= 29) {
                requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 1)
            } else {
                toast("這支手機不用另外授權")
            }
        } }

        section(col, "Claude API 金鑰")
        keyEdit = Hud.input(this, "sk-ant-...").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        col.addView(keyEdit, gapAbove())
        button(col, "儲存金鑰") {
            val k = keyEdit.text.toString().trim()
            if (k.isEmpty()) {
                toast("金鑰是空的")
            } else guarded {
                store.apiKey = k
                keyEdit.setText("")
                toast("已儲存")
                refresh()
            }
        }
        val modelEdit = Hud.input(this, "模型名稱").apply { setText(store.model) }
        col.addView(note("模型名稱（通常不用改）"))
        col.addView(modelEdit, gapAbove())
        button(col, "儲存模型") {
            guarded {
                store.model = modelEdit.text.toString()
                toast("已儲存")
            }
            modelEdit.setText(store.model)
        }

        section(col, "規則說明")
        col.addView(note("例外時間：早上 ${Rules.EXCEPTION_MORNING} 分鐘，${Rules.NOON_HOUR} 點後再加 ${Rules.EXCEPTION_NOON} 分鐘，" +
            "${Rules.EVENING_HOUR} 點後再加 ${Rules.EXCEPTION_EVENING} 分鐘，沒用完的會留到後面。每次要用都先跟守門員報告目的，一定會放行；沒講時間就給 ${Rules.EXCEPTION_DEFAULT_MINUTES} 分鐘。"))

        section(col, "白名單")
        col.addView(note("白名單 App 每天可用 ${Rules.WHITELIST_DAILY_MINUTES} 分鐘，不用報告。加入要先解數學題；黑名單上的 App 不能加。"))
        button(col, "加入白名單 App") { pickWhitelist() }

        section(col, "名單（只能加，不能刪）")
        lists = Hud.text(this, "", 13f, Hud.TEXT_2)
        col.addView(Hud.card(this).apply { addView(lists) })
        val addEdit = Hud.input(this, "App 套件名、網域或關鍵字")
        col.addView(addEdit, gapAbove())
        fun addRow(vararg items: Pair<String, (String) -> Boolean>) {
            val row = Hud.row(this)
            for ((label, action) in items) {
                row.addView(Hud.secondary(this, label) {
                    if (action(addEdit.text.toString())) {
                        addEdit.setText("")
                        toast("已加入")
                        refresh()
                    } else {
                        toast("空白或已經在清單裡")
                    }
                }, Hud.weight())
            }
            col.addView(row, gapAbove())
        }
        col.addView(note("許可制（講理由才開）"))
        addRow("加 App" to { v: String -> store.addPermitApp(v) }, "加網站" to { v: String -> store.addPermitSite(v) })
        col.addView(note("絕對禁止（怎麼說都不開）"))
        addRow(
            "加 App" to { v: String -> store.addBanApp(v) },
            "加網站" to { v: String -> store.addBanSite(v) },
            "加關鍵字" to { v: String -> store.addBanKeyword(v) }
        )

        section(col, "測試")
        button(col, "跟守門員談談") {
            startActivity(
                Intent(this, GateActivity::class.java)
                    .putExtra(GateActivity.EXTRA_TARGET, "測試")
            )
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Hud.BG)
            isFillViewport = true
            addView(col)
        })
    }

    private fun refresh() {
        val allows = store.activeAllowances()
        status.text = buildString {
            appendLine("無障礙服務：${if (a11yOn()) "已開啟" else "未開啟（守門員沒在運作）"}")
            appendLine("裝置管理員：${if (adminOn()) "已啟用" else "未啟用"}")
            appendLine("API 金鑰：${if (store.apiKey.isNotBlank()) "已設定" else "未設定"}")
            appendLine("計步器：${if (stepsOk()) "已允許" else "未允許"}")
            appendLine("今天白名單：${store.whitelistMinutesToday()} / ${Rules.WHITELIST_DAILY_MINUTES} 分鐘")
            appendLine("今天例外時間：${store.usedMinutesToday()} / ${store.exceptionAllowance()} 分鐘（目前開放）")
            if (store.exceptionActive()) appendLine("例外時間使用中，還剩 ${Store.minutesLeft(store.exceptionUntil)} 分鐘")
            store.nextExceptionHour()?.let { appendLine("下一段例外時間：$it 點開放") }
            appendLine("設定鎖：${if (setupLocked()) "已上鎖（要解數學題）" else "未上鎖"}")
            if (store.limitUnlocked()) appendLine("全面鎖定解除中，還剩 ${Store.minutesLeft(store.limitUnlockUntil)} 分鐘")
            appendLine("今天說服成功：${store.unlocksToday() + store.limitUnlocksToday()} 次")
            appendLine("今天運動獎勵：${store.exerciseGrantsToday()} / ${Rules.MAX_EXERCISE_GRANTS_PER_DAY} 次")
            if (store.inCooldown()) appendLine("冷卻中，還要 ${Store.minutesLeft(store.cooldownUntil)} 分鐘")
            if (allows.isEmpty()) {
                append("目前：全部鎖定中")
            } else {
                append("目前放行：")
                allows.forEach { (k, until) -> append("\n・$k 還剩 ${Store.minutesLeft(until)} 分鐘") }
            }
        }
        lists.text = buildString {
            appendLine("【許可制】")
            appendLine("App：")
            store.permitApps().sorted().forEach { appendLine("・$it") }
            appendLine("網站：")
            store.permitSites().sorted().forEach { appendLine("・$it") }
            appendLine()
            appendLine("【自己加的白名單】")
            val extra = store.extraWhitelist().sorted()
            if (extra.isEmpty()) appendLine("（還沒有）") else extra.forEach { appendLine("・${labelOf(it)}") }
            appendLine()
            appendLine("【絕對禁止】")
            appendLine("App：")
            store.banApps().sorted().forEach { appendLine("・$it") }
            appendLine("網站：")
            store.banSites().sorted().forEach { appendLine("・$it") }
            appendLine("關鍵字：")
            store.banKeywords().sorted().forEach { appendLine("・$it") }
        }
    }

    /** 選要用哪個 App 聽小說，再直接進守門員申請。 */
    private fun labelOf(pkg: String): String =
        packageManager.getInstalledApplications(0).firstOrNull { it.packageName.lowercase() == pkg }
            ?.let { packageManager.getApplicationLabel(it).toString() } ?: pkg

    /** 選一個手機上的 App 加進白名單（已在白名單、黑名單上的不列出）。 */
    private fun pickWhitelist() {
        val blocked = store.banApps() + store.permitApps()
        val extra = store.extraWhitelist()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { a ->
                val pkg = a.packageName
                val low = pkg.lowercase()
                val label = packageManager.getApplicationLabel(a).toString()
                pkg != packageName && low !in blocked && low !in extra && pkg !in Defaults.ALWAYS_ALLOWED &&
                    Defaults.ALWAYS_ALLOWED_LABELS.none { label.lowercase().contains(it) }
            }
            .map { it.packageName to packageManager.getApplicationLabel(it).toString() }
            .sortedBy { it.second }
        if (apps.isEmpty()) {
            toast("沒有可以加的 App")
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("要加進白名單的 App")
            .setItems(apps.map { it.second }.toTypedArray()) { _, which ->
                val (pkg, label) = apps[which]
                MathLock.challenge(this, store) {
                    store.addWhitelistApp(pkg)
                    toast("已把「$label」加進白名單")
                    refresh()
                }
            }
            .show()
    }

    private fun pickTarget(mode: String) {
        val source = if (mode == GateActivity.MODE_PERMIT) store.permitApps() else store.banApps() + store.permitApps()
        val pkgs = packageManager.getInstalledApplications(0)
            .filter { it.packageName.lowercase() in source }
            .map { it.packageName to packageManager.getApplicationLabel(it).toString() }
            .sortedBy { it.second }
        if (pkgs.isEmpty()) {
            toast("名單裡的 App 都沒安裝")
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(if (mode == GateActivity.MODE_PERMIT) "要打開哪個 App？" else "用哪個 App 聽小說？")
            .setItems(pkgs.map { it.second }.toTypedArray()) { _, which ->
                val (pkg, label) = pkgs[which]
                startActivity(
                    Intent(this, GateActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(GateActivity.EXTRA_MODE, mode)
                        .putExtra(GateActivity.EXTRA_TARGET, label)
                        .putExtra(GateActivity.EXTRA_KEY, pkg)
                )
            }
            .show()
    }

    /** 第一次設定完成＝無障礙服務開著、金鑰設好了。 */
    private fun setupLocked(): Boolean = store.apiKey.isNotBlank() && a11yOn()

    private fun guarded(action: () -> Unit) {
        if (setupLocked()) MathLock.challenge(this, store) { action(); refresh() } else action()
    }

    private fun stepsOk(): Boolean =
        Build.VERSION.SDK_INT < 29 ||
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun a11yOn(): Boolean = Hud.a11yOn(this)

    private fun adminComponent() = ComponentName(this, AdminReceiver::class.java)

    private fun adminOn(): Boolean =
        getSystemService(DevicePolicyManager::class.java).isAdminActive(adminComponent())

    private fun requestAdmin() {
        if (adminOn()) {
            toast("已經啟用了")
            return
        }
        startActivity(
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent())
                .putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "啟用後，要先到設定取消裝置管理員，才能解除安裝守門員。"
                )
        )
    }

    private fun section(parent: LinearLayout, title: String) {
        parent.addView(Hud.label(this, title, Hud.BLUE, 12f).apply {
            setPadding(0, dp(24), 0, dp(8))
        })
    }

    private fun note(s: String) = Hud.text(this, s, 13f, Hud.MUTED).apply { setPadding(0, dp(4), 0, dp(4)) }

    private fun gapAbove() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(8) }

    private fun button(parent: LinearLayout, label: String, onClick: () -> Unit) {
        parent.addView(Hud.secondary(this, label, onClick), gapAbove())
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
