package com.shortguard

import android.content.Context
import java.time.LocalDate

/** 설정값과 차단 기록을 기기 안(SharedPreferences)에만 저장합니다. */
class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("shortguard", Context.MODE_PRIVATE)

    fun isEnabled(rule: AppRule): Boolean = sp.getBoolean("enabled_${rule.key}", true)

    fun setEnabled(rule: AppRule, value: Boolean) {
        sp.edit().putBoolean("enabled_${rule.key}", value).apply()
    }

    var exploreMode: Boolean
        get() = sp.getBoolean("explore", false)
        set(value) { sp.edit().putBoolean("explore", value).apply() }

    /** 사용 설명서를 한 번이라도 봤는지 (처음 실행 때 자동으로 띄우기용) */
    var tutorialSeen: Boolean
        get() = sp.getBoolean("tutorial_seen", false)
        set(value) { sp.edit().putBoolean("tutorial_seen", value).apply() }

    /** 켜면 전체 화면 차단 페이지, 끄면 하단 짧은 알림만 */
    var showBlockPage: Boolean
        get() = sp.getBoolean("block_page", true)
        set(value) { sp.edit().putBoolean("block_page", value).apply() }

    fun todayTotal(): Int {
        val day = LocalDate.now()
        return Rules.all.sumOf { sp.getInt("count_${day}_${it.key}", 0) }
    }

    // ── 차단 기록 (날짜별·앱별 횟수) ─────────────────────────
    fun recordBlock(rule: AppRule) {
        val key = "count_${LocalDate.now()}_${rule.key}"
        sp.edit().putInt(key, sp.getInt(key, 0) + 1).apply()
    }

    /** 최근 [days]일의 일별 차단 횟수 (실험 기록용) */
    fun statsReport(days: Int = 14): String {
        val today = LocalDate.now()
        return (0 until days).joinToString("\n") { i ->
            val day = today.minusDays(i.toLong())
            val perApp = Rules.all.map { it to sp.getInt("count_${day}_${it.key}", 0) }
            val total = perApp.sumOf { it.second }
            val detail = perApp.filter { it.second > 0 }
                .joinToString(", ") { "${it.first.label} ${it.second}" }
            if (total == 0) "$day  0회" else "$day  ${total}회  ($detail)"
        }
    }

    fun clearStats() {
        val editor = sp.edit()
        sp.all.keys.filter { it.startsWith("count_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    // ── 탐색 모드 결과 (앱별 마지막 화면의 뷰 ID 목록) ──────────
    fun saveExploreDump(pkg: String, text: String) {
        sp.edit().putString("dump_$pkg", text).apply()
    }

    fun allExploreDumps(): String =
        Rules.all.mapNotNull { sp.getString("dump_${it.packageName}", null) }
            .joinToString("\n\n")
}
