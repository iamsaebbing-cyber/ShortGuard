package com.shortguard

/**
 * 앱별 숏폼 감지 규칙.
 *
 * viewIds          : 이 ID를 가진 요소가 화면에 보이면 숏폼 화면으로 판단
 * selectedTabTexts : 이 이름의 탭/버튼이 '선택된 상태'이면 숏폼 화면으로 판단
 * clickTexts       : 이 이름의 버튼을 '누르는 순간' 숏폼 진입으로 판단
 * escapeTabText    : 차단할 때 뒤로 가기 대신 이 이름의 탭을 대신 눌러 줌 (없으면 뒤로 가기)
 *
 * ⚠ 뷰 ID는 '추정값'입니다. 앱이 업데이트되면 바뀔 수 있으므로
 *   앱의 [탐색 모드]로 실제 화면의 뷰 ID를 확인한 뒤 고쳐 주세요.
 */
data class AppRule(
    val key: String,
    val packageName: String,
    val label: String,
    val viewIds: List<String> = emptyList(),
    val selectedTabTexts: List<String> = emptyList(),
    val clickTexts: List<String> = emptyList(),
    val escapeTabText: String? = null,
)

object Rules {
    val all = listOf(
        AppRule(
            key = "youtube",
            packageName = "com.google.android.youtube",
            label = "유튜브 쇼츠",
            viewIds = listOf(
                "com.google.android.youtube:id/reel_recycler",
                "com.google.android.youtube:id/reel_player_page_container",
                "com.google.android.youtube:id/reel_watch_player",
            ),
            selectedTabTexts = listOf("Shorts"),
            clickTexts = listOf("Shorts"), // 태블릿 옆 메뉴의 Shorts 버튼도 누르는 순간 감지
        ),
        AppRule(
            key = "instagram",
            packageName = "com.instagram.android",
            label = "인스타그램 릴스",
            viewIds = listOf(
                "com.instagram.android:id/clips_viewer_view_pager",
                "com.instagram.android:id/clips_viewer_container",
            ),
            selectedTabTexts = listOf("릴스", "Reels"),
            clickTexts = listOf("릴스", "Reels"),
        ),
        AppRule(
            // 카카오톡 '지금' 탭 안의 [오픈채팅] [숏폼] 버튼 중 [숏폼]만 막음
            key = "kakao",
            packageName = "com.kakao.talk",
            label = "카카오톡 숏폼",
            selectedTabTexts = listOf("숏폼"),
            clickTexts = listOf("숏폼"),
            escapeTabText = "오픈채팅",
        ),
        AppRule(
            key = "naver",
            packageName = "com.nhn.android.search",
            label = "네이버 클립",
            selectedTabTexts = listOf("클립"),
            clickTexts = listOf("클립"),
        ),
    )

    fun forPackage(pkg: String): AppRule? = all.firstOrNull { it.packageName == pkg }
}
