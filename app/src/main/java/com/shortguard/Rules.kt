package com.shortguard

/**
 * 앱별 숏폼 감지 규칙.
 *
 * viewIds          : 이 ID를 가진 요소가 화면에 보이면 숏폼 화면으로 판단
 * selectedTabTexts : 이 이름의 탭이 '선택된 상태'이면 숏폼 화면으로 판단
 *
 * ⚠ 아래 값들은 '추정값'입니다. 앱이 업데이트되면 바뀔 수 있으므로
 *   앱의 [탐색 모드]로 실제 화면의 뷰 ID를 확인한 뒤 고쳐 주세요.
 */
data class AppRule(
    val key: String,
    val packageName: String,
    val label: String,
    val viewIds: List<String>,
    val selectedTabTexts: List<String>,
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
        ),
        AppRule(
            key = "kakao",
            packageName = "com.kakao.talk",
            label = "카카오톡 숏폼(지금 탭)",
            viewIds = emptyList(), // 탐색 모드로 숏폼 플레이어 ID를 찾으면 여기에 추가
            selectedTabTexts = listOf("지금"), // 지금 탭 전체가 막힘(오픈채팅 포함)
        ),
        AppRule(
            key = "naver",
            packageName = "com.nhn.android.search",
            label = "네이버 클립",
            viewIds = emptyList(), // 탐색 모드로 클립 플레이어 ID를 찾으면 여기에 추가
            selectedTabTexts = listOf("클립"),
        ),
    )

    fun forPackage(pkg: String): AppRule? = all.firstOrNull { it.packageName == pkg }
}
