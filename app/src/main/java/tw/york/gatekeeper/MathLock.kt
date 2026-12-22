package tw.york.gatekeeper

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.random.Random

/**
 * 設定鎖：完成第一次設定後，要改設定得先解三題數學。
 * 每次都重新出題；任一題答錯就要等幾分鐘才能再試。
 */
object MathLock {

    private val PRIMES = listOf(
        101, 103, 107, 109, 113, 127, 131, 137, 139, 149, 151, 157, 163, 167, 173, 179,
        181, 191, 193, 197, 199, 211, 223, 227, 229, 233, 239, 241, 251, 257, 263, 269
    )

    private class Problem(val text: String, val answer: Long)

    private fun modPow(base: Long, exp: Long, mod: Long): Long {
        var r = 1L
        var b = base % mod
        var e = exp
        while (e > 0) {
            if (e and 1L == 1L) r = r * b % mod
            b = b * b % mod
            e = e shr 1
        }
        return r
    }

    private fun generate(): List<Problem> {
        // 1. 四位數乘四位數
        val a = Random.nextLong(1000, 10000)
        val b = Random.nextLong(1000, 10000)
        val p1 = Problem("1. 計算 $a × $b", a * b)

        // 2. 次方取餘數
        val base = Random.nextLong(3, 60)
        val exp = Random.nextLong(100, 1000)
        val mod = PRIMES.random().toLong()
        val p2 = Problem("2. 計算 $base 的 $exp 次方，除以 $mod 的餘數", modPow(base, exp, mod))

        // 3. 3×3 行列式
        val m = List(3) { List(3) { Random.nextLong(-30, 31) } }
        val det = m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) -
            m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0]) +
            m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0])
        val rows = m.joinToString("\n") { r -> "  | " + r.joinToString("  ") { "%4d".format(it) } + " |" }
        val p3 = Problem("3. 計算這個行列式的值：\n$rows", det)

        return listOf(p1, p2, p3)
    }

    /** 三題全對才執行 onPass。 */
    fun challenge(activity: Activity, store: Store, onPass: () -> Unit) {
        val wait = Store.minutesLeft(store.mathRetryAt)
        if (wait > 0) {
            Toast.makeText(activity, "剛剛答錯了，還要等 $wait 分鐘才能再試", Toast.LENGTH_SHORT).show()
            return
        }
        val problems = generate()
        val pad = (16 * activity.resources.displayMetrics.density).toInt()
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }
        col.addView(TextView(activity).apply {
            text = "設定已上鎖。三題全對才能修改；答錯要等 ${Rules.MATH_RETRY_MINUTES} 分鐘，而且會換新題目。"
        })
        val inputs = problems.map { pr ->
            col.addView(TextView(activity).apply {
                text = pr.text
                typeface = android.graphics.Typeface.MONOSPACE
                setPadding(0, pad, 0, 0)
            })
            EditText(activity).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                hint = "答案"
            }.also { col.addView(it) }
        }
        AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("解題才能改設定")
            .setView(ScrollView(activity).apply { addView(col) })
            .setPositiveButton("送出") { _, _ ->
                val ok = problems.indices.all { i ->
                    inputs[i].text.toString().trim().toLongOrNull() == problems[i].answer
                }
                if (ok) {
                    onPass()
                } else {
                    store.mathFailed()
                    Toast.makeText(activity, "答錯了，${Rules.MATH_RETRY_MINUTES} 分鐘後再試", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("算了", null)
            .show()
    }
}
