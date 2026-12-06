package com.nativelap.ecoguard.feature.verification.viewmodel

import com.nativelap.ecoguard.R
import com.nativelap.ecoguard.feature.verification.module.domain.model.MyVerification
import com.nativelap.ecoguard.feature.verification.module.domain.model.ReviewResult
import com.nativelap.ecoguard.feature.verification.module.domain.model.VerificationStatus
import com.nativelap.ecoguard.feature.verification.module.domain.model.VerificationStatusValue
import com.nativelap.ecoguard.ui.component.StatusChipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerificationDetailMapperTest {
    @Test
    fun `processing review maps to pending content`() {
        val state = verification().toDetailUiState(review(VerificationStatus.PROCESSING))

        assertTrue(state is VerificationDetailUiState.Content)
        val content = state as VerificationDetailUiState.Content
        assertEquals(R.string.home_ai_reviewing, content.statusDescriptionRes)
        assertEquals(StatusChipType.REVIEWING, content.status)
    }

    @Test
    fun `manual review maps to generic review content`() {
        val state = verification().toDetailUiState(review(VerificationStatus.MANUAL_REVIEW))

        assertTrue(state is VerificationDetailUiState.Content)
        val content = state as VerificationDetailUiState.Content
        assertEquals(R.string.verification_status_reviewing, content.statusDescriptionRes)
        assertEquals(StatusChipType.REVIEWING, content.status)
    }

    @Test
    fun `rejected review maps server reason and rejected status`() {
        val state = verification().toDetailUiState(review(VerificationStatus.REJECTED, listOf("사진이 흐려요")))

        assertTrue(state is VerificationDetailUiState.Content)
        val content = state as VerificationDetailUiState.Content
        assertEquals(StatusChipType.REJECTED, content.status)
        assertEquals("사진이 흐려요", content.rejectionReason)
    }

    @Test
    fun `processing polling stops after thirty completed requests`() {
        assertEquals(true, shouldContinueReviewPolling(29))
        assertEquals(false, shouldContinueReviewPolling(30))

        val state = verification().toDetailUiState(review(VerificationStatus.PROCESSING))
        assertTrue(state is VerificationDetailUiState.Content)
        assertEquals(StatusChipType.REVIEWING, (state as VerificationDetailUiState.Content).status)
    }

    private fun verification() =
        MyVerification(
            verificationId = 42L,
            photoUrl = null,
            date = "2026-11-27",
            submittedAt = "2026-11-27T08:30:00",
            areaName = "본관 복도",
            reviewStatus = null,
            failReasons = null,
        )

    private fun review(
        status: VerificationStatus,
        failReasons: List<String>? = null,
    ) = ReviewResult(
        status = VerificationStatusValue(status, status.name),
        failReasons = failReasons,
    )
}
