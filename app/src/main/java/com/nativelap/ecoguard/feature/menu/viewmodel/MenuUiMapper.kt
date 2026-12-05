package com.nativelap.ecoguard.feature.menu.viewmodel

import com.nativelap.ecoguard.core.domain.result.AppError
import com.nativelap.ecoguard.core.domain.result.AppResult
import com.nativelap.ecoguard.feature.activity.module.domain.model.MyActivity
import com.nativelap.ecoguard.feature.cleaningarea.module.domain.model.MyCleaningAssignment
import com.nativelap.ecoguard.feature.recruitment.module.domain.model.MyApplicationStatus
import com.nativelap.ecoguard.feature.user.module.domain.model.UserProfile

internal fun AppResult<UserProfile>.toMenuUiState(): MenuUiState =
    when (this) {
        is AppResult.Success -> {
            val profile = value
            profile.name
                ?.takeIf(String::isNotBlank)
                ?.let { name ->
                    MenuUiState.Content(
                        userName = name,
                        studentNumber = profile.studentNumber,
                        grade = profile.grade,
                        classNumber = profile.classNo,
                    )
                } ?: MenuUiState.Failed
        }

        is AppResult.Failure -> {
            MenuUiState.Failed
        }
    }

internal fun MenuUiState.Content.withSupplementalData(
    activity: AppResult<MyActivity>,
    assignment: AppResult<MyCleaningAssignment>,
    application: AppResult<MyApplicationStatus>,
): MenuUiState.Content {
    val hasApplication =
        when (application) {
            is AppResult.Success -> true
            is AppResult.Failure -> if (application.error == AppError.Http(404)) false else null
        }
    return copy(
        monthlyApprovalCount = (activity as? AppResult.Success)?.value?.summary?.approvedCount,
        monthlyMinutes = (activity as? AppResult.Success)?.value?.monthlyMinutes,
        assignedAreaName = (assignment as? AppResult.Success)?.value?.areaName,
        hasApplication = hasApplication,
        isSupplementalDataLoading = false,
        activityLoadFailed = activity is AppResult.Failure,
        assignmentLoadFailed = assignment is AppResult.Failure,
        applicationLoadFailed = application is AppResult.Failure && hasApplication == null,
    )
}
