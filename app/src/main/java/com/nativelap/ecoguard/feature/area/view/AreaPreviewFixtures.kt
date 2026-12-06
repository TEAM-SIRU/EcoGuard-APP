package com.nativelap.ecoguard.feature.area.view

import com.nativelap.ecoguard.feature.area.viewmodel.AreaUiState
import com.nativelap.ecoguard.feature.area.viewmodel.AssignmentUiState
import com.nativelap.ecoguard.feature.area.viewmodel.UnmappedAreasUiState

// Preview 전용 샘플 값. 실제 화면 값은 서버 연동 후 ViewModel이 채운다.
internal object AreaPreviewFixtures {
    val areaContent =
        AreaUiState(
            assignment =
                AssignmentUiState.Content(
                    areaName = "2-1반 앞부터 중앙 계단 앞까지",
                    areaDescription = "바닥을 쓸고 창틀 먼지를 닦아요",
                    cleaningTime = "08:00 ~ 08:10",
                    memberNames = listOf("김서연", "이도윤", "최민준"),
                ),
            unmappedAreas = UnmappedAreasUiState.Content(emptyList()),
            selectedFloor = 2,
        )
}
