package com.nativelap.ecoguard.feature.notification.module.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

interface FcmRegistrationTokenProvider {
    suspend fun getCurrentToken(): String?
}

@Singleton
class FirebaseRegistrationTokenProvider
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : FcmRegistrationTokenProvider {
        override suspend fun getCurrentToken(): String? {
            val hasDefaultFirebaseApp =
                runCatching {
                    FirebaseApp.getApps(context).firstOrNull { app -> app.name == FirebaseApp.DEFAULT_APP_NAME }
                }.getOrNull() != null
            if (!hasDefaultFirebaseApp) return null

            return try {
                suspendCancellableCoroutine { continuation ->
                    FirebaseMessaging
                        .getInstance()
                        .token
                        .addOnSuccessListener { token ->
                            if (continuation.isActive) continuation.resume(token)
                        }.addOnFailureListener {
                            if (continuation.isActive) continuation.resume(null)
                        }.addOnCanceledListener {
                            if (continuation.isActive) continuation.resume(null)
                        }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                null
            }
        }
    }
