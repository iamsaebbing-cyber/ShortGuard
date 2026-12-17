package com.shortguard

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * 앱 안의 사용 설명서.
 * 처음 실행할 때 자동으로 열리고, 메인 화면의 [사용 설명서] 버튼으로 다시 볼 수 있다.
 * 접근성·배터리 설정 상태를 ✓/✗로 보여 주고, 해당 설정 화면으로 바로 이동시킨다.
 */
class TutorialActivity : Activity() {

    private lateinit var accessStatus: TextView
    private lateinit var batteryStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(40))
        }

        root.addView(text("사용 설명서", 24f, bold = true))
        root.addView(text(
            "숏폼 가드는 유튜브 쇼츠·인스타그램 릴스·카카오톡 숏폼·네이버 클립 화면이 열리면 " +
                "자동으로 빠져나오고 3초 동안 차단 페이지를 보여 줍니다. " +
                "아래 순서대로 한 번만 설정하면 됩니다.", 14f
        ))

        // ── 1. 접근성 켜기 ──────────────────────────────
        accessStatus = text("", 15f, bold = true)
        root.addView(card(
            "1. 접근성 켜기 (꼭 필요)",
            accessStatus,
            "① 아래 [접근성 설정 열기] → 설치된 앱 → 숏폼 가드 → 켜기\n" +
                "② \"앱의 액세스가 거부됨\" 또는 \"제한된 설정\" 창이 뜨면 [닫기] — 정상입니다\n" +
                "③ [앱 정보 열기] → 오른쪽 위 ⋮ → \"제한된 설정 허용\"\n" +
                "④ 다시 [접근성 설정 열기]에서 숏폼 가드를 켜고 [허용]\n\n" +
                "⋮ 메뉴에 \"제한된 설정 허용\"이 없으면: ②를 먼저 한 번 겪었는지, " +
                "설정 → 보안 및 개인정보 보호 → 자동 차단이 꺼져 있는지 확인하세요.",
            button("접근성 설정 열기") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            button("앱 정보 열기") { openAppInfo() },
        ))

        // ── 2. 꺼지지 않게 하기 ──────────────────────────
        batteryStatus = text("", 15f, bold = true)
        root.addView(card(
            "2. 꺼지지 않게 하기 (삼성 권장)",
            batteryStatus,
            "삼성 휴대폰은 배터리를 아끼려고 숏폼 가드를 재워서 차단이 멈출 수 있습니다.\n" +
                "[앱 정보 열기] → 배터리 → \"제한 없음\"을 고르세요.",
            button("앱 정보 열기") { openAppInfo() },
        ))

        // ── 3. 작동 확인 ─────────────────────────────────
        root.addView(card(
            "3. 작동 확인",
            null,
            "□ 메인 화면 맨 위가 \"● 작동 중\"\n" +
                "□ \"차단할 숏폼\"에서 막고 싶은 앱이 켜져 있음\n" +
                "□ \"탐색 모드\"가 꺼져 있음 (켜져 있으면 차단하지 않음)\n" +
                "□ 유튜브에서 Shorts를 누르면 초록색 차단 페이지가 3초간 뜸",
        ))

        // ── 4. Play 프로텍트 다시 켜기 ────────────────────
        root.addView(card(
            "4. Play 프로텍트 다시 켜기",
            null,
            "설치하려고 Play 프로텍트를 껐다면 지금 다시 켜 주세요.\n" +
                "Play 스토어 → 오른쪽 위 프로필 → Play 프로텍트 → ⚙ → \"Play 프로텍트로 앱 검사\" 켜기\n" +
                "숏폼 가드에 대한 경고가 나오면 삭제 대신 [무시]를 고르세요.",
        ))

        // ── 5. 업데이트 ──────────────────────────────────
        root.addView(card(
            "5. 새 버전으로 업데이트",
            null,
            "① 아래 버튼으로 최신 APK를 받습니다 (다운로드 폴더의 옛 파일은 먼저 지우기)\n" +
                "② 파일을 눌러 [업데이트] — 지우지 않고 덮어 설치합니다\n" +
                "③ 접근성에서 숏폼 가드를 껐다가 다시 켭니다 (새 설정 적용)\n\n" +
                "12월 17일 아침 이전 버전은 서명이 달라, 한 번만 설정 → 애플리케이션에서 삭제 후 설치하세요.",
            button("최신 버전 받기") {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DOWNLOAD_URL)))
            },
        ))

        // ── 6. 알려진 문제 ────────────────────────────────
        root.addView(card(
            "6. 안 될 때 확인할 것",
            null,
            "• 아무 앱도 안 막힘, 차단 기록 0회\n   → 접근성이 꺼짐. 1번을 다시, 2번도 확인\n\n" +
                "• 카카오톡 지금 탭의 [숏폼]이 안 막힘\n   → 감지 규칙을 맞추는 중. 최신 버전으로 업데이트 후, 안 되면 7번으로 신고\n\n" +
                "• 갤럭시 탭에서 안 막힘\n   → 최신 버전으로 업데이트 후 접근성을 껐다 켜기\n\n" +
                "• 차단 페이지 대신 짧은 알림만 뜸\n   → 메인 화면의 \"막았을 때 차단 페이지 띄우기\" 켜기\n\n" +
                "• 잘 막히다가 어느 날 안 막힘\n   → 대상 앱이 업데이트되며 화면 구조가 바뀜. 7번으로 신고\n\n" +
                "• 아이폰\n   → 지원하지 않음 (iOS는 다른 앱 화면을 읽을 수 없음)",
        ))

        // ── 7. 문제 신고 ─────────────────────────────────
        root.addView(card(
            "7. 문제 신고 (탐색 모드)",
            null,
            "① 메인 화면에서 \"탐색 모드\" 켜기 (이때는 차단하지 않음)\n" +
                "② 안 막히는 앱에서 숏폼 버튼을 누르고 2~3초 기다리기\n" +
                "③ 숏폼 가드로 돌아와 맨 아래 결과를 캡처해서 만든 사람에게 보내기\n" +
                "   (\"선택된 요소\", \"마지막으로 누른 요소\" 줄이 나오게)\n" +
                "④ 캡처한 뒤에는 탐색 모드를 꼭 다시 끄기",
        ))

        // ── 8. 개인정보 ──────────────────────────────────
        root.addView(card(
            "8. 개인정보 안내",
            null,
            "• 유튜브·인스타그램·카카오톡·네이버 4개 앱의 화면만 봅니다\n" +
                "• 대화나 글 내용이 아니라 화면 요소 이름과 선택 상태만 확인합니다\n" +
                "• 인터넷으로 보내는 정보가 없고, 날짜별 차단 횟수만 휴대폰 안에 저장합니다\n" +
                "• 앱을 지우면 기록도 함께 사라집니다",
        ))

        root.addView(button("설명서 닫기") { finish() })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        accessStatus.text =
            if (isServiceEnabled(this)) "✓ 접근성 켜짐 — 완료" else "✗ 아직 꺼져 있음 — 아래 순서대로 켜 주세요"
        batteryStatus.text =
            if (isBatteryUnrestricted(this)) "✓ 배터리 제한 없음 — 완료" else "✗ 배터리 절약 대상 — \"제한 없음\"으로 바꿔 주세요"
    }

    private fun openAppInfo() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        )
    }

    // ── 화면 구성 도우미 ─────────────────────────────────
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        setLineSpacing(0f, 1.2f)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
    }

    /** 테두리가 있는 카드: 제목, (상태 줄), 본문, 버튼들 — 흑백 인쇄·캡처에서도 구분되도록 테두리로 나눔 */
    private fun card(
        title: String, status: TextView?, body: String, vararg buttons: Button,
    ) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), 0xFF888888.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(16) }

        addView(text(title, 18f, bold = true))
        status?.let { addView(it) }
        addView(text(body, 14f))
        buttons.forEach { addView(it) }
    }

    companion object {
        const val DOWNLOAD_URL =
            "https://github.com/iamsaebbing-cyber/ShortGuard/releases/download/latest-build/ShortGuard.apk"

        fun isServiceEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val me = ComponentName(context, ShortFormBlockerService::class.java).flattenToString()
            return enabled.split(':').any { it.equals(me, ignoreCase = true) }
        }

        fun isBatteryUnrestricted(context: Context): Boolean {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            return pm.isIgnoringBatteryOptimizations(context.packageName)
        }
    }
}
