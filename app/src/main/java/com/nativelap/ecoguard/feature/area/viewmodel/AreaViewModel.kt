package com.nativelap.ecoguard.feature.area.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nativelap.ecoguard.core.domain.result.AppError
import com.nativelap.ecoguard.core.domain.result.AppResult
import com.nativelap.ecoguard.feature.cleaningarea.module.domain.model.CleaningArea
import com.nativelap.ecoguard.feature.cleaningarea.module.domain.usecase.GetCleaningAreasUseCase
import com.nativelap.ecoguard.feature.cleaningarea.module.domain.usecase.GetMyCleaningAssignmentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AreaViewModel
    @Inject
    constructor(
        private val getMyCleaningAssignment: GetMyCleaningAssignmentUseCase,
        private val getCleaningAreas: GetCleaningAreasUseCase,
    ) : ViewModel() {
        private val mutableUiState = MutableStateFlow(AreaUiState())
        val uiState = mutableUiState.asStateFlow()

        private var assignmentLoadJob: Job? = null
        private var areasLoadJob: Job? = null

        init {
            loadAssignment()
            loadUnmappedAreas()
        }

        fun loadAssignment() {
            assignmentLoadJob?.cancel()
            mutableUiState.value = mutableUiState.value.copy(assignment = AssignmentUiState.Loading)
            assignmentLoadJob =
                viewModelScope.launch {
                    val assignmentState =
                        when (val result = getMyCleaningAssignment()) {
                            is AppResult.Success -> {
                                val assignment = result.value
                                AssignmentUiState.Content(
                                    areaName = assignment.areaName,
                                    areaDescription = assignment.description,
                                    cleaningTime = assignment.cleanTime,
                                    memberNames = assignment.members.map { it.name },
                                )
                            }

                            is AppResult.Failure -> {
                                if (result.error == AppError.Http(NO_ASSIGNMENT_STATUS_CODE)) {
                                    AssignmentUiState.NotAssigned
                                } else {
                                    AssignmentUiState.LoadFailed
                                }
                            }
                        }
                    mutableUiState.value = mutableUiState.value.copy(assignment = assignmentState)
                }
        }

        fun loadUnmappedAreas() {
            areasLoadJob?.cancel()
            mutableUiState.value = mutableUiState.value.copy(unmappedAreas = UnmappedAreasUiState.Loading)
            areasLoadJob =
                viewModelScope.launch {
                    val areasState =
                        when (val result = getCleaningAreas()) {
                            is AppResult.Success -> {
                                UnmappedAreasUiState.Content(
                                    result.value.toUnmappedAreaUiModels(mappedZoneCodes = emptySet()),
                                )
                            }

                            is AppResult.Failure -> {
                                UnmappedAreasUiState.LoadFailed
                            }
                        }
                    mutableUiState.value = mutableUiState.value.copy(unmappedAreas = areasState)
                }
        }

        fun selectFloor(floor: Int) {
            if (floor !in AVAILABLE_FLOORS) return
            mutableUiState.value = mutableUiState.value.copy(selectedFloor = floor)
        }

        private companion object {
            const val NO_ASSIGNMENT_STATUS_CODE = 404
            val AVAILABLE_FLOORS = listOf(1, 2, 3, 4)
        }
    }

internal fun List<CleaningArea>.toUnmappedAreaUiModels(mappedZoneCodes: Set<String>): List<UnmappedAreaUiModel> =
    filterNot { area -> area.zoneCode in mappedZoneCodes }
        .map { area -> UnmappedAreaUiModel(name = area.name, zoneCode = area.zoneCode) }
