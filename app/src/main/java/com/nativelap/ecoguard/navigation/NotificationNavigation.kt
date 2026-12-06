package com.nativelap.ecoguard.navigation

import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationTarget
import com.nativelap.ecoguard.ui.component.EcoBottomTab

internal fun openNotificationTarget(
    target: NotificationTarget,
    navigator: EcoGuardMainNavigator,
): Boolean =
    when (target) {
        NotificationTarget.Recruitment -> {
            navigator.push(EcoGuardDestination.Recruitment)
            true
        }

        is NotificationTarget.AreaAssigned -> {
            navigator.navigateToTab(EcoBottomTab.AREA)
            true
        }

        is NotificationTarget.AreaUnassigned -> {
            navigator.returnToHome()
            true
        }

        is NotificationTarget.CleaningReminder -> {
            navigator.returnToHome()
            true
        }

        NotificationTarget.NoticeList -> {
            navigator.push(EcoGuardDestination.Notices)
            true
        }

        is NotificationTarget.Notice -> {
            navigator.push(EcoGuardDestination.NoticeDetail(target.noticeId))
            true
        }

        is NotificationTarget.Verification -> {
            navigator.push(EcoGuardDestination.VerificationDetail(target.recordId))
            true
        }

        is NotificationTarget.Appeal -> {
            navigator.push(EcoGuardDestination.AppealResult(target.appealId))
            true
        }

        NotificationTarget.Unknown -> {
            false
        }
    }
