package com.nativelap.ecoguard.feature.area.viewmodel

import com.nativelap.ecoguard.feature.cleaningarea.module.domain.model.CleaningArea
import org.junit.Assert.assertEquals
import org.junit.Test

class AreaViewModelMapperTest {
    @Test
    fun `areas without a known map placement remain in the separate unplaced list`() {
        val unmappedAreas =
            listOf(
                cleaningArea("main_stair_a", "본관 중앙 계단 A"),
                cleaningArea("connector_f3", "3층 연결 통로"),
            ).toUnmappedAreaUiModels(mappedZoneCodes = emptySet())

        assertEquals(
            listOf(
                UnmappedAreaUiModel(name = "본관 중앙 계단 A", zoneCode = "main_stair_a"),
                UnmappedAreaUiModel(name = "3층 연결 통로", zoneCode = "connector_f3"),
            ),
            unmappedAreas,
        )
    }

    @Test
    fun `areas with established map placements are omitted from the unplaced list`() {
        val unmappedAreas =
            listOf(
                cleaningArea("mapped_zone", "표시 구역"),
                cleaningArea("unknown_zone", "위치 미확인 구역"),
            ).toUnmappedAreaUiModels(mappedZoneCodes = setOf("mapped_zone"))

        assertEquals(listOf(UnmappedAreaUiModel("위치 미확인 구역", "unknown_zone")), unmappedAreas)
    }

    private fun cleaningArea(
        zoneCode: String,
        name: String,
    ) = CleaningArea(
        areaId = 1L,
        zoneCode = zoneCode,
        name = name,
        description = null,
        cleanTime = null,
        semester = null,
        assignedStudents = emptyList(),
        active = true,
    )
}
