package com.nativelap.ecoguard.feature.notification.viewmodel

import android.os.Bundle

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

internal fun notificationTargetFromExtras(
    typeValue: Any?,
    refIdValue: Any?,
): NotificationTarget? {
    val type = typeValue as? String ?: return null
    val refId =
        when (refIdValue) {
            null -> null
            is String -> refIdValue
            else -> return null
        }
    return toNotificationTarget(type, refId).takeUnless { target -> target == NotificationTarget.Unknown }
}

internal fun notificationIdFromExtra(value: Any?): Long? {
    val id =
        when (value) {
            is String -> value.toLongOrNull()
            is Long -> value
            is Int -> value.toLong()
            else -> null
        }
    return id?.takeIf { notificationId -> notificationId > 0L }
}

@Suppress("DEPRECATION")
internal fun readIntentExtraSafely(
    extras: Bundle?,
    key: String,
): Any? = readIntentExtraSafely { extras?.get(key) }

internal fun readIntentExtraSafely(readValue: () -> Any?): Any? =
    try {
        readValue()
    } catch (_: RuntimeException) {
        null
    }
