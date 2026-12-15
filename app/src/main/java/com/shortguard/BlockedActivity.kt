package com.shortguard

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 숏폼을 막았을 때 3초 동안 보여 주는 전체 화면 차단 페이지.
 * 3초가 지나거나 [확인]을 누르면 닫히고, 원래 앱(숏폼이 아닌 화면)으로 돌아간다.
 */
class BlockedActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var remaining = SHOW_SECONDS
    private lateinit var countdownText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "숏폼"
        val todayCount = Prefs(this).todayTotal()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF0F6E56.toInt())
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        root.addView(text("✋", 64f))
        root.addView(text("$label 차단", 16f, alpha = 0.85f))
        root.addView(text(MESSAGES.random(), 26f, bold = true, top = 16))
        root.addView(text("오늘 막은 숏폼  ${todayCount}회", 18f, top = 28))
        countdownText = text("", 14f, alpha = 0.8f, top = 28)
        root.addView(countdownText)
        root.addView(Button(this).apply {
            text = "확인"
            setOnClickListener { finish() }
        })
        setContentView(root)
        handler.post(tick)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (remaining <= 0) {
                finish()
                return
            }
            countdownText.text = "${remaining}초 후 돌아갑니다"
            remaining--
            handler.postDelayed(this, 1000)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(
        s: String, size: Float, bold: Boolean = false, alpha: Float = 1f, top: Int = 6,
    ) = TextView(this).apply {
        text = s
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(0xFFFFFFFF.toInt())
        this.alpha = alpha
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(top), 0, dp(6))
    }

    companion object {
        const val EXTRA_LABEL = "label"
        private const val SHOW_SECONDS = 3

        // 차단할 때마다 무작위로 하나씩 보여 주는 문구
        private val MESSAGES = listOf(
            "숏폼 대신\n지금 할 일을 해 볼까요?",
            "딱 하나만 보려던 거,\n맞죠?",
            "지금 이 1분이\n오늘을 바꿀 수 있어요",
            "영상 대신\n물 한 잔 어때요?",
            "오늘의 나는\n숏폼보다 강하다",
        )
    }
}
