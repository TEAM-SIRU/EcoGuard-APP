package com.nativelap.ecoguard.feature.menu.viewmodel

import androidx.compose.runtime.Immutable

sealed interface MenuUiState {
    data object Loading : MenuUiState

    data object Failed : MenuUiState

    @Immutable
    data class Content(
        val userName: String,
        val studentNumber: String?,
        val grade: Int?,
        val classNumber: Int?,
        val monthlyApprovalCount: Int? = null,
        val monthlyMinutes: Int? = null,
        val assignedAreaName: String? = null,
        val hasApplication: Boolean? = null,
        val isSupplementalDataLoading: Boolean = false,
        val activityLoadFailed: Boolean = false,
        val assignmentLoadFailed: Boolean = false,
        val applicationLoadFailed: Boolean = false,
        val isWithdrawing: Boolean = false,
        val isWithdrawn: Boolean = false,
        val hasWithdrawalFailed: Boolean = false,
    ) : MenuUiState
}
