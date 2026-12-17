package com.shortguard

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/** 설정 화면: 사용 동의 안내, 앱별 on/off, 차단 기록, 탐색 모드 */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var statusText: TextView
    private lateinit var statsText: TextView
    private lateinit var exploreText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(32))
        }

        root.addView(text("숏폼 가드", 24f, bold = true))
        root.addView(Button(this).apply {
            text = "사용 설명서 보기 (설치·설정·문제 해결)"
            setOnClickListener { startActivity(Intent(this@MainActivity, TutorialActivity::class.java)) }
        })
        root.addView(text(DISCLOSURE, 14f))

        statusText = text("", 15f, bold = true)
        root.addView(statusText)
        root.addView(Button(this).apply {
            text = "동의하고 접근성 설정 열기"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })

        root.addView(section("차단할 숏폼"))
        Rules.all.forEach { rule ->
            root.addView(Switch(this).apply {
                text = rule.label
                textSize = 16f
                isChecked = prefs.isEnabled(rule)
                setOnCheckedChangeListener { _, checked -> prefs.setEnabled(rule, checked) }
            })
        }

        root.addView(Switch(this).apply {
            text = "막았을 때 차단 페이지 띄우기 (끄면 짧은 알림만)"
            textSize = 14f
            isChecked = prefs.showBlockPage
            setOnCheckedChangeListener { _, checked -> prefs.showBlockPage = checked }
        })

        root.addView(section("차단 기록 (최근 14일)"))
        statsText = text("", 14f).apply { typeface = Typeface.MONOSPACE }
        root.addView(statsText)
        root.addView(Button(this).apply {
            text = "기록 초기화"
            setOnClickListener { prefs.clearStats(); refresh() }
        })

        root.addView(section("탐색 모드 (감지 규칙 찾기)"))
        root.addView(text("켜 두면 차단하지 않고, 대상 앱의 마지막 화면에 있던 뷰 ID를 아래에 보여 줍니다.", 13f))
        root.addView(Switch(this).apply {
            text = "탐색 모드"
            textSize = 16f
            isChecked = prefs.exploreMode
            setOnCheckedChangeListener { _, checked -> prefs.exploreMode = checked; refresh() }
        })
        exploreText = text("", 11f).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        root.addView(exploreText)

        setContentView(ScrollView(this).apply { addView(root) })

        // 처음 실행할 때는 사용 설명서를 자동으로 띄움
        if (!prefs.tutorialSeen) {
            prefs.tutorialSeen = true
            startActivity(Intent(this, TutorialActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        statusText.text = when {
            !isServiceEnabled() -> "상태: ○ 꺼짐 — 아래 버튼을 눌러 '숏폼 가드'를 켜 주세요."
            prefs.exploreMode -> "상태: ◐ 탐색 모드 (차단 안 함)"
            else -> "상태: ● 작동 중"
        }
        statsText.text = prefs.statsReport()
        exploreText.text = prefs.allExploreDumps().ifEmpty {
            "아직 기록 없음 — 탐색 모드를 켜고 대상 앱의 숏폼 화면에 들어갔다가 이 앱으로 돌아오세요."
        }
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(this, ShortFormBlockerService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }

    // ── 화면 구성 도우미 ─────────────────────────────────────
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun section(title: String) = text(title, 18f, bold = true).apply {
        setPadding(0, dp(24), 0, dp(4))
    }

    companion object {
        // 구글 플레이 정책상 필요한 '눈에 띄는 고지' 문구
        private const val DISCLOSURE =
            "이 앱은 접근성 서비스 권한을 사용합니다.\n" +
            "• 유튜브·인스타그램·카카오톡·네이버 앱의 화면 요소 이름(뷰 ID, 탭 이름)만 확인해 숏폼 화면인지 판단합니다.\n" +
            "• 숏폼 화면이면 자동으로 '뒤로 가기'를 실행합니다.\n" +
            "• 화면 내용은 저장하거나 외부로 보내지 않으며, 날짜별 차단 횟수만 이 기기에 저장합니다.\n" +
            "아래 버튼을 누르면 이 내용에 동의하고 설정 화면으로 이동합니다."
    }
}
