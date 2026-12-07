package com.nativelap.ecoguard.feature.notification

import com.nativelap.ecoguard.feature.notification.module.data.dto.NotificationListResponseDto
import com.nativelap.ecoguard.feature.notification.module.data.dto.NotificationResponseDto
import com.nativelap.ecoguard.feature.notification.module.data.dto.NotificationSettingResponseDto
import com.nativelap.ecoguard.feature.notification.module.data.mapper.toDomain
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationTarget
import com.nativelap.ecoguard.feature.notification.viewmodel.notificationIdFromExtra
import com.nativelap.ecoguard.feature.notification.viewmodel.notificationTargetFromExtras
import com.nativelap.ecoguard.feature.notification.viewmodel.readIntentExtraSafely
import com.nativelap.ecoguard.feature.notification.viewmodel.toNotificationTarget
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationMapperTest {
    @Test
    fun `server notification types map to their existing destinations`() {
        assertEquals(NotificationTarget.Verification(12), toNotificationTarget("VERIFICATION_APPROVED", "12"))
        assertEquals(NotificationTarget.Verification(12), toNotificationTarget("VERIFICATION_MANUAL_REVIEW", "12"))
        assertEquals(NotificationTarget.Verification(12), toNotificationTarget("VERIFICATION_REJECTED", "12"))
        assertEquals(NotificationTarget.Appeal(13), toNotificationTarget("APPEAL_APPROVED", "13"))
        assertEquals(NotificationTarget.Appeal(13), toNotificationTarget("APPEAL_REJECTED", "13"))
        assertEquals(NotificationTarget.AreaAssigned(14), toNotificationTarget("AREA_ASSIGNED", "14"))
        assertEquals(NotificationTarget.AreaUnassigned(14), toNotificationTarget("AREA_UNASSIGNED", "14"))
        assertEquals(NotificationTarget.CleaningReminder(14), toNotificationTarget("CLEANING_REMINDER", "14"))
        assertEquals(NotificationTarget.Notice(15), toNotificationTarget("NOTICE_CREATED", "15"))
        assertEquals(NotificationTarget.NoticeList, toNotificationTarget("NOTICE_CREATED", null))
        assertEquals(NotificationTarget.Recruitment, toNotificationTarget("RECRUITMENT_CREATED", null))
    }

    @Test
    fun `notification targets reject missing invalid ids and unknown types`() {
        assertEquals(NotificationTarget.Unknown, toNotificationTarget("NOTICE_CREATED", "bad"))
        assertEquals(NotificationTarget.Unknown, toNotificationTarget("AREA_ASSIGNED", "0"))
        assertEquals(NotificationTarget.Unknown, toNotificationTarget("VERIFICATION_REJECTED", "bad"))
        assertEquals(NotificationTarget.Unknown, toNotificationTarget("UNRECOGNIZED", "12"))
        assertEquals(NotificationTarget.Unknown, toNotificationTarget("APPLICATION_RESULT", "12"))
        assertEquals(NotificationTarget.Unknown, toNotificationTarget("RECRUITMENT_CREATED", "bad"))
    }

    @Test
    fun `notification intent extras accept only string routes and bounded positive ids`() {
        assertEquals(NotificationTarget.Verification(12), notificationTargetFromExtras("VERIFICATION_APPROVED", "12"))
        assertEquals(null, notificationTargetFromExtras(12, "12"))
        assertEquals(null, notificationTargetFromExtras("VERIFICATION_APPROVED", 12))
        assertEquals(null, notificationTargetFromExtras("VERIFICATION_APPROVED", "9223372036854775808"))
        assertEquals(12L, notificationIdFromExtra("12"))
        assertEquals(12L, notificationIdFromExtra(12L))
        assertEquals(null, notificationIdFromExtra(0L))
        assertEquals(null, notificationIdFromExtra(-1L))
        assertEquals(null, notificationIdFromExtra("9223372036854775808"))
        assertEquals(null, notificationIdFromExtra(12.5))
    }

    @Test
    fun `notification extra reader discards unparcel runtime failures`() {
        assertEquals(null, readIntentExtraSafely(null, "type"))
        assertEquals(null, readIntentExtraSafely { throw RuntimeException("unparcel failed") })
    }

    @Test
    fun `notification inbox maps server fields to domain values`() {
        val inbox =
            NotificationListResponseDto(
                unreadCount = 1,
                notifications =
                    listOf(
                        NotificationResponseDto(
                            id = 42,
                            type = "VERIFICATION_APPROVED",
                            title = "인증 승인",
                            body = "청소 인증이 승인됐어요.",
                            refId = JsonPrimitive(12),
                            createdAt = "2026-11-27T09:30:00+09:00",
                            isRead = false,
                        ),
                    ),
            ).toDomain()

        assertEquals(1, inbox.unreadCount)
        assertEquals(42L, inbox.notifications.single().id)
        assertEquals("VERIFICATION_APPROVED", inbox.notifications.single().type)
        assertEquals("12", inbox.notifications.single().refId)
        assertEquals(false, inbox.notifications.single().isRead)
    }

    @Test
    fun `notification setting maps category label and enabled state`() {
        val setting =
            NotificationSettingResponseDto(
                category = "VERIFICATION",
                label = "인증",
                isEnabled = true,
            ).toDomain()

        assertEquals("VERIFICATION", setting.category)
        assertEquals("인증", setting.label)
        assertEquals(true, setting.isEnabled)
    }
}
