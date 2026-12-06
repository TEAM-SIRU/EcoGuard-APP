package com.nativelap.ecoguard.feature.verification.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nativelap.ecoguard.R
import com.nativelap.ecoguard.core.domain.result.AppResult
import com.nativelap.ecoguard.feature.verification.module.domain.model.MyVerification
import com.nativelap.ecoguard.feature.verification.module.domain.model.ReviewResult
import com.nativelap.ecoguard.feature.verification.module.domain.model.VerificationStatus
import com.nativelap.ecoguard.feature.verification.module.domain.usecase.GetMyVerificationsUseCase
import com.nativelap.ecoguard.feature.verification.module.domain.usecase.GetReviewResultUseCase
import com.nativelap.ecoguard.ui.component.StatusChipType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class VerificationDetailViewModel
    @Inject
    constructor(
        private val getMyVerifications: GetMyVerificationsUseCase,
        private val getReviewResult: GetReviewResultUseCase,
    ) : ViewModel() {
        private val mutableUiState = MutableStateFlow<VerificationDetailUiState>(VerificationDetailUiState.Loading)
        val uiState = mutableUiState.asStateFlow()
        private var loadJob: Job? = null
        private var activeVerificationId: Long? = null

        fun load(verificationId: Long) {
            activeVerificationId = verificationId
            loadJob?.cancel()
            mutableUiState.value = VerificationDetailUiState.Loading
            loadJob =
                viewModelScope.launch {
                    val verification =
                        when (val result = getMyVerifications()) {
                            is AppResult.Success -> result.value.firstOrNull { it.verificationId == verificationId }
                            is AppResult.Failure -> null
                        }
                    if (verification == null) {
                        mutableUiState.value = VerificationDetailUiState.Failed
                        return@launch
                    }

                    var completedPollCount = 0
                    while (true) {
                        when (val review = getReviewResult(verificationId)) {
                            is AppResult.Success -> {
                                val detailState = verification.toDetailUiState(review.value)
                                mutableUiState.value = detailState
                                if (detailState !is VerificationDetailUiState.Content) return@launch
                                if (review.value.status?.value != VerificationStatus.PROCESSING) return@launch
                                if (!shouldContinueReviewPolling(completedPollCount)) {
                                    mutableUiState.value = detailState.copy(canRefreshReview = true)
                                    return@launch
                                }
                                completedPollCount += 1
                                delay(REVIEW_POLL_INTERVAL_MILLIS)
                            }

                            is AppResult.Failure -> {
                                mutableUiState.value = VerificationDetailUiState.Failed
                                return@launch
                            }
                        }
                    }
                }
        }

        fun stopPolling(verificationId: Long) {
            if (activeVerificationId != verificationId) return
            loadJob?.cancel()
            loadJob = null
            activeVerificationId = null
        }

        private companion object {
            const val REVIEW_POLL_INTERVAL_MILLIS = 4_000L
        }
    }

internal fun shouldContinueReviewPolling(completedPollCount: Int): Boolean =
    completedPollCount < MAX_PROCESSING_POLL_COUNT

private const val MAX_PROCESSING_POLL_COUNT = 30

internal fun MyVerification.toDetailUiState(review: ReviewResult): VerificationDetailUiState {
    val recordDate = date.toDisplayDate() ?: return VerificationDetailUiState.Failed
    val time =
        submittedAt?.substringAfter('T')?.take(5)?.takeIf(String::isNotBlank) ?: return VerificationDetailUiState.Failed
    val area = areaName?.takeIf(String::isNotBlank) ?: return VerificationDetailUiState.Failed
    val state = review.status?.value ?: return VerificationDetailUiState.Failed
    val (chip, descriptionRes) =
        when (state) {
            VerificationStatus.PROCESSING -> {
                StatusChipType.REVIEWING to
                    R.string.home_ai_reviewing
            }

            VerificationStatus.MANUAL_REVIEW -> {
                StatusChipType.REVIEWING to R.string.verification_status_reviewing
            }

            VerificationStatus.APPROVED -> {
                StatusChipType.APPROVED to R.string.verification_status_approved
            }

            VerificationStatus.REJECTED -> {
                StatusChipType.REJECTED to R.string.common_verification_rejected
            }

            VerificationStatus.UNKNOWN -> {
                return VerificationDetailUiState.Failed
            }
        }
    return VerificationDetailUiState.Content(
        verificationDate = recordDate,
        statusDescriptionRes = descriptionRes,
        rejectionReason = review.failReasons?.firstOrNull()?.takeIf(String::isNotBlank),
        status = chip,
        areaName = area,
        submittedDateTime = "$recordDate $time",
        photoUrl = photoUrl,
    )
}

private fun String?.toDisplayDate(): String? =
    runCatching { LocalDate.parse(this).format(DateTimeFormatter.ofPattern("M월 d일")) }
        .getOrNull()
