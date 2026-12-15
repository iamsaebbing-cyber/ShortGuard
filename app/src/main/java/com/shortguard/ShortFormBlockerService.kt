package com.shortguard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 숏폼 감지 → 자동 '뒤로 가기' 서비스.
 *
 * 동작 순서
 *  1) 대상 앱(4개)에서 화면이 바뀌면 이벤트를 받는다.
 *  2) 현재 화면의 요소들을 Rules의 규칙과 비교한다.
 *  3) 숏폼 화면이면 뒤로 가기를 실행하고 차단 횟수를 기록한다.
 */
class ShortFormBlockerService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())
    private var lastScanAt = 0L     // 화면 검사 간격 조절용
    private var lastActionAt = 0L   // 연속 뒤로 가기 방지용
    private var lastDumpAt = 0L     // 탐색 모드 기록 간격 조절용

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = Prefs(this)
        Log.i(TAG, "숏폼 가드 서비스 시작")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !::prefs.isInitialized) return
        val pkg = event.packageName?.toString() ?: return
        val rule = Rules.forPackage(pkg) ?: return
        val now = SystemClock.uptimeMillis()
        val isNewScreen = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

        // 화면 내용 변경 이벤트는 매우 자주 오므로 0.4초에 한 번만 검사
        if (!isNewScreen && now - lastScanAt < SCAN_INTERVAL_MS) return
        lastScanAt = now

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return

        // 탐색 모드: 차단하지 않고, 화면의 뷰 ID만 기록
        if (prefs.exploreMode) {
            if (isNewScreen || now - lastDumpAt > DUMP_INTERVAL_MS) {
                lastDumpAt = now
                dumpScreen(root, pkg)
            }
            return
        }

        if (!prefs.isEnabled(rule)) return
        if (now - lastActionAt < ACTION_COOLDOWN_MS) return

        val reason = detectShortForm(root, rule) ?: return
        lastActionAt = now
        performGlobalAction(GLOBAL_ACTION_BACK)
        prefs.recordBlock(rule)
        Log.i(TAG, "차단: ${rule.label} / 근거: $reason")

        if (prefs.showBlockPage) {
            // 뒤로 가기가 먼저 처리되도록 잠깐 기다린 뒤 차단 페이지를 띄움
            handler.postDelayed({ showBlockPage(rule) }, 150)
        } else {
            Toast.makeText(this, "${rule.label} 차단됨", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showBlockPage(rule: AppRule) {
        try {
            startActivity(
                Intent(this, BlockedActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(BlockedActivity.EXTRA_LABEL, rule.label)
            )
        } catch (e: Exception) {
            // 차단 페이지를 못 띄우는 기기에서는 짧은 알림으로 대신함
            Toast.makeText(this, "${rule.label} 차단됨", Toast.LENGTH_SHORT).show()
        }
    }

    /** 숏폼 화면이면 판단 근거를 돌려주고, 아니면 null */
    private fun detectShortForm(root: AccessibilityNodeInfo, rule: AppRule): String? {
        // 방법 1) 숏폼 플레이어의 뷰 ID가 화면에 보이는가?
        for (id in rule.viewIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            if (nodes.any { it.isVisibleToUser }) return "viewId=$id"
        }
        // 방법 2) '쇼츠/릴스/지금/클립' 탭이 선택된 상태인가?
        //   → 채팅 속 '숏폼' 같은 단어에 오작동하지 않도록 '선택됨' 여부까지 확인
        for (keyword in rule.selectedTabTexts) {
            val nodes = root.findAccessibilityNodeInfosByText(keyword)
            for (node in nodes) {
                val selected = node.isSelected || node.parent?.isSelected == true
                if (selected && node.isVisibleToUser && hasLabel(node, keyword)) {
                    return "selectedTab=$keyword"
                }
            }
        }
        return null
    }

    /** 요소의 글자나 설명이 정확히 keyword(또는 'keyword, 탭' 같은 형태)인지 */
    private fun hasLabel(node: AccessibilityNodeInfo, keyword: String): Boolean {
        val labels = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
        return labels.any { raw ->
            val t = raw.trim()
            t.equals(keyword, ignoreCase = true) ||
                t.startsWith("$keyword,") || t.startsWith("$keyword ")
        }
    }

    /** 탐색 모드: 현재 화면의 뷰 ID와 선택된 탭 이름을 기록 */
    private fun dumpScreen(root: AccessibilityNodeInfo, pkg: String) {
        val ids = linkedSetOf<String>()
        val selected = linkedSetOf<String>()
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val node = stack.removeLast()
            visited++
            if (node.isVisibleToUser) {
                node.viewIdResourceName?.let { ids.add(it.substringAfter(":id/")) }
                if (node.isSelected) {
                    (node.contentDescription ?: node.text)?.toString()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { selected.add(it.take(30)) }
                }
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let { stack.addLast(it) }
        }
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        val text = buildString {
            appendLine("[$pkg] $time")
            appendLine("선택된 요소: ${selected.joinToString(" | ").ifEmpty { "없음" }}")
            appendLine("뷰 ID ${ids.size}개:")
            ids.take(80).forEach { appendLine(" - $it") }
        }.trimEnd()
        prefs.saveExploreDump(pkg, text)
        Log.d(TAG, text)
    }

    override fun onInterrupt() {}

    companion object {
        private const val TAG = "ShortGuard"
        private const val SCAN_INTERVAL_MS = 400L
        private const val ACTION_COOLDOWN_MS = 1500L
        private const val DUMP_INTERVAL_MS = 1500L
        private const val MAX_NODES = 3000
    }
}
