package com.nativelap.ecoguard.feature.notification.service

import com.google.firebase.messaging.FirebaseMessagingService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class EcoGuardFirebaseMessagingService : FirebaseMessagingService() {
    @Inject
    lateinit var tokenRegistrationCoordinator: NotificationTokenRegistrationCoordinator

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        tokenRegistrationCoordinator.onTokenChanged(token)
    }
}
