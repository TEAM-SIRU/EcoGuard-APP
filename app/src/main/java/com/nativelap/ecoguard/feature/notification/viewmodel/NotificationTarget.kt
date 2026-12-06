package com.nativelap.ecoguard.feature.notification.viewmodel

sealed interface NotificationTarget {
    data object Recruitment : NotificationTarget

    data class AreaAssigned(
        val areaId: Long,
    ) : NotificationTarget

    data class AreaUnassigned(
        val areaId: Long,
    ) : NotificationTarget

    data class CleaningReminder(
        val areaId: Long,
    ) : NotificationTarget

    data object NoticeList : NotificationTarget

    data class Notice(
        val noticeId: Long,
    ) : NotificationTarget

    data class Verification(
        val recordId: Long,
    ) : NotificationTarget

    data class Appeal(
        val appealId: Long,
    ) : NotificationTarget

    data object Unknown : NotificationTarget
}

fun toNotificationTarget(
    type: String,
    refId: String?,
): NotificationTarget {
    val referenceId = refId?.toLongOrNull()?.takeIf { it > 0L }
    return when (type) {
        "RECRUITMENT_CREATED" -> {
            if (refId == null || referenceId != null) {
                NotificationTarget.Recruitment
            } else {
                NotificationTarget.Unknown
            }
        }

        "NOTICE_CREATED" -> {
            referenceId?.let(NotificationTarget::Notice)
                ?: if (refId == null) NotificationTarget.NoticeList else NotificationTarget.Unknown
        }

        "VERIFICATION_APPROVED",
        "VERIFICATION_MANUAL_REVIEW",
        "VERIFICATION_REJECTED",
        -> {
            referenceId?.let(NotificationTarget::Verification) ?: NotificationTarget.Unknown
        }

        "APPEAL_APPROVED",
        "APPEAL_REJECTED",
        -> {
            referenceId?.let(NotificationTarget::Appeal) ?: NotificationTarget.Unknown
        }

        "AREA_ASSIGNED" -> {
            referenceId?.let(NotificationTarget::AreaAssigned) ?: NotificationTarget.Unknown
        }

        "AREA_UNASSIGNED" -> {
            referenceId?.let(NotificationTarget::AreaUnassigned) ?: NotificationTarget.Unknown
        }

        "CLEANING_REMINDER" -> {
            referenceId?.let(NotificationTarget::CleaningReminder) ?: NotificationTarget.Unknown
        }

        else -> {
            NotificationTarget.Unknown
        }
    }
}
