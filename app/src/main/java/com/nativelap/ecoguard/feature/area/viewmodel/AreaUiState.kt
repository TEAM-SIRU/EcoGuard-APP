package com.nativelap.ecoguard.feature.area.viewmodel

import androidx.compose.runtime.Immutable

@Immutable
data class AreaUiState(
    val assignment: AssignmentUiState = AssignmentUiState.Loading,
    val unmappedAreas: UnmappedAreasUiState = UnmappedAreasUiState.Loading,
    val selectedFloor: Int = 1,
)

@Immutable
sealed interface AssignmentUiState {
    data object Loading : AssignmentUiState

    data object LoadFailed : AssignmentUiState

    data object NotAssigned : AssignmentUiState

    data class Content(
        val areaName: String,
        val areaDescription: String?,
        val cleaningTime: String?,
        val memberNames: List<String>,
    ) : AssignmentUiState
}

@Immutable
sealed interface UnmappedAreasUiState {
    data object Loading : UnmappedAreasUiState

    data object LoadFailed : UnmappedAreasUiState

    data class Content(
        val areas: List<UnmappedAreaUiModel>,
    ) : UnmappedAreasUiState
}

@Immutable
data class UnmappedAreaUiModel(
    val name: String,
    val zoneCode: String,
)
