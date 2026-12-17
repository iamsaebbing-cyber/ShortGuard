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
 * 숏폼 감지 → 차단 서비스.
 *
 * 동작 순서
 *  1) 대상 앱(4개)에서 화면이 바뀌거나 버튼이 눌리면 이벤트를 받는다.
 *  2) 현재 화면(또는 누른 버튼)을 Rules의 규칙과 비교한다.
 *  3) 숏폼이면 '뒤로 가기' 또는 '다른 탭 누르기'로 빠져나오고, 차단 페이지를 띄운다.
 */
class ShortFormBlockerService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())
    private var lastScanAt = 0L     // 화면 검사 간격 조절용
    private var lastActionAt = 0L   // 연속 차단 방지용
    private var lastDumpAt = 0L     // 탐색 모드 기록 간격 조절용
    private var lastClicked = ""    // 탐색 모드: 마지막으로 누른 요소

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

        // ── 버튼을 누른 순간 ──────────────────────────────
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val labels = clickedLabels(event)
            if (prefs.exploreMode) {
                lastClicked = labels.joinToString(" | ").take(60)
                return
            }
            if (!prefs.isEnabled(rule) || now - lastActionAt < ACTION_COOLDOWN_MS) return
            val hit = rule.clickTexts.firstOrNull { kw -> labels.any { matches(it, kw) } }
            if (hit != null) block(rule, "click=$hit", viaClick = true)
            return
        }

        // ── 화면이 바뀐 경우 ──────────────────────────────
        val isNewScreen = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        // 화면 내용 변경 이벤트는 매우 자주 오므로 0.4초에 한 번만 검사
        if (!isNewScreen && now - lastScanAt < SCAN_INTERVAL_MS) return
        lastScanAt = now

        val root = rootFor(pkg) ?: return

        // 탐색 모드: 차단하지 않고, 화면의 뷰 ID만 기록
        if (prefs.exploreMode) {
            if (isNewScreen || now - lastDumpAt > DUMP_INTERVAL_MS) {
                lastDumpAt = now
                dumpScreen(root, pkg)
            }
            return
        }

        if (!prefs.isEnabled(rule) || now - lastActionAt < ACTION_COOLDOWN_MS) return
        val reason = detectShortForm(root, rule) ?: return
        block(rule, reason, viaClick = false)
    }

    /** 숏폼에서 빠져나오고 차단 페이지를 띄움 */
    private fun block(rule: AppRule, reason: String, viaClick: Boolean) {
        lastActionAt = SystemClock.uptimeMillis()
        prefs.recordBlock(rule)
        Log.i(TAG, "차단: ${rule.label} / 근거: $reason")

        // 버튼을 누른 직후에는 화면이 바뀔 시간을 조금 준 뒤 되돌림
        val delay = if (viaClick) 350L else 0L
        handler.postDelayed({
            val escaped = rule.escapeTabText?.let { clickByLabel(it, rule.packageName) } ?: false
            if (!escaped) performGlobalAction(GLOBAL_ACTION_BACK)

            if (prefs.showBlockPage) {
                handler.postDelayed({ showBlockPage(rule) }, 200)
            } else {
                Toast.makeText(this, "${rule.label} 차단됨", Toast.LENGTH_SHORT).show()
            }
        }, delay)
    }

    /** 화면에서 label 글자를 가진 버튼을 찾아 대신 눌러 줌 (예: 카카오톡 [오픈채팅]) */
    private fun clickByLabel(label: String, pkg: String): Boolean {
        val root = rootFor(pkg) ?: return false
        for (node in root.findAccessibilityNodeInfosByText(label)) {
            if (!hasLabel(node, label)) continue
            var target: AccessibilityNodeInfo? = node
            var depth = 0
            while (target != null && !target.isClickable && depth < 3) {
                target = target.parent
                depth++
            }
            if (target != null && target.isClickable &&
                target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ) return true
        }
        return false
    }

    /**
     * 대상 앱의 화면(창)을 찾음.
     * 태블릿은 작업표시줄·분할 화면·팝업 창 때문에 '활성 창'이 대상 앱이 아닐 수 있어서,
     * 활성 창이 아니면 화면에 떠 있는 모든 창을 뒤져 대상 앱의 창을 찾는다.
     */
    private fun rootFor(pkg: String): AccessibilityNodeInfo? {
        rootInActiveWindow?.let { if (it.packageName?.toString() == pkg) return it }
        return try {
            windows.firstNotNullOfOrNull { w ->
                w.root?.takeIf { it.packageName?.toString() == pkg }
            }
        } catch (e: Exception) {
            null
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
        // 방법 2) '쇼츠/릴스/숏폼/클립' 탭이 선택된 상태인가?
        //   → 채팅 속 단어에 오작동하지 않도록 '선택됨' 여부까지 확인
        for (keyword in rule.selectedTabTexts) {
            for (node in root.findAccessibilityNodeInfosByText(keyword)) {
                if (node.isVisibleToUser && hasLabel(node, keyword) && isSelectedNear(node)) {
                    return "selectedTab=$keyword"
                }
            }
        }
        return null
    }

    /** 자기 자신이나 위로 두 단계 안의 부모가 '선택됨/체크됨' 상태인지 */
    private fun isSelectedNear(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        repeat(3) {
            val n = cur ?: return false
            if (n.isSelected || n.isChecked) return true
            cur = n.parent
        }
        return false
    }

    /** 누른 요소의 글자·설명 (안쪽 글자까지 두 단계 확인) */
    private fun clickedLabels(event: AccessibilityEvent): List<String> {
        val out = mutableListOf<String>()
        event.text.forEach { it?.toString()?.let(out::add) }
        event.contentDescription?.toString()?.let(out::add)
        val src = event.source
        if (src != null) {
            fun collect(n: AccessibilityNodeInfo, depth: Int) {
                n.text?.toString()?.let(out::add)
                n.contentDescription?.toString()?.let(out::add)
                if (depth < 2) for (i in 0 until n.childCount) n.getChild(i)?.let { collect(it, depth + 1) }
            }
            collect(src, 0)
        }
        return out.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** 글자가 정확히 keyword(또는 'keyword, 탭' 같은 형태)인지 */
    private fun matches(raw: String, keyword: String): Boolean {
        val t = raw.trim()
        return t.equals(keyword, ignoreCase = true) ||
            t.startsWith("$keyword,") || t.startsWith("$keyword ")
    }

    private fun hasLabel(node: AccessibilityNodeInfo, keyword: String): Boolean =
        listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
            .any { matches(it, keyword) }

    /** 탐색 모드: 현재 화면의 뷰 ID와 선택된 요소, 마지막으로 누른 요소를 기록 */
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
                if (node.isSelected || node.isChecked) {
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
            appendLine("마지막으로 누른 요소: ${lastClicked.ifEmpty { "없음" }}")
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
