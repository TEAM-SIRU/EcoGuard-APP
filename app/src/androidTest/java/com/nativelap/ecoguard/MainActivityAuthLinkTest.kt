package com.nativelap.ecoguard

import android.content.Intent
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNull
import org.junit.Test

class MainActivityAuthLinkTest {
    @Test
    fun newIntentConsumesAnUnmatchedOAuthCallback() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = instrumentation.startActivitySync(mainActivityIntent()) as MainActivity

        try {
            instrumentation.runOnMainSync {
                InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(activity, authCallbackIntent())
                assertNull(activity.intent.data)
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }

    private fun mainActivityIntent(): Intent =
        Intent(Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .setClassName("com.nativelap.ecoguard", MainActivity::class.java.name)

    private fun authCallbackIntent(): Intent =
        Intent(Intent.ACTION_VIEW)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .setClassName(
                "com.nativelap.ecoguard",
                MainActivity::class.java.name,
            ).setData(
                Uri.parse("$AUTH_CALLBACK?code=unused&state=unknown-attempt"),
            )

    private companion object {
        const val AUTH_CALLBACK = "ecoguard://auth/callback"
    }
}
