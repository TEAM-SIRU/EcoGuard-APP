package com.nativelap.ecoguard.feature.notification.viewmodel

sealed interface NotificationTarget {
    data object Recruitment : NotificationTarget

    data object ApplicationResult : NotificationTarget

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
        "RECRUITMENT" -> NotificationTarget.Recruitment
        "APPLICATION_RESULT" -> NotificationTarget.ApplicationResult
        "NOTICE" -> referenceId?.let(NotificationTarget::Notice) ?: NotificationTarget.Unknown
        "VERIFICATION" -> referenceId?.let(NotificationTarget::Verification) ?: NotificationTarget.Unknown
        "APPEAL" -> referenceId?.let(NotificationTarget::Appeal) ?: NotificationTarget.Unknown
        else -> NotificationTarget.Unknown
    }
}
