package com.nativelap.ecoguard.core.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import org.junit.Assert.assertEquals
import org.junit.Test

class RememberActivityViewModelTest {
    @Test
    fun `passes owner creation extras to session view model factory`() {
        val creationExtrasKey = object : CreationExtras.Key<String> {}
        val ownerExtras = MutableCreationExtras().apply { this[creationExtrasKey] = "activity-owner" }
        val factory = CapturingFactory(creationExtrasKey)
        val sessionStore = ViewModelStore()

        try {
            getSessionScopedViewModel(
                sessionStore = sessionStore,
                modelKey = "session-model",
                viewModelClass = TestViewModel::class.java,
                factory = factory,
                defaultCreationExtras = ownerExtras,
            )

            assertEquals("activity-owner", factory.receivedOwnerValue)
        } finally {
            sessionStore.clear()
        }
    }

    private class CapturingFactory(
        private val creationExtrasKey: CreationExtras.Key<String>,
    ) : ViewModelProvider.Factory {
        var receivedOwnerValue: String? = null
            private set

        override fun <ViewModelType : ViewModel> create(
            modelClass: Class<ViewModelType>,
            extras: CreationExtras,
        ): ViewModelType {
            receivedOwnerValue = extras[creationExtrasKey]
            @Suppress("UNCHECKED_CAST")
            return TestViewModel() as ViewModelType
        }
    }

    private class TestViewModel : ViewModel()
}
