package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

sealed interface GmailAuthOutcome {
    data class Authorized(val accessToken: String, val grantedScopes: List<String>) : GmailAuthOutcome
    data class NeedsConsent(val intentSenderRequest: IntentSenderRequest) : GmailAuthOutcome
    data class Failed(val message: String) : GmailAuthOutcome
}

/**
 * Official Google Play Services AuthorizationClient wrapper for Gmail OAuth 2.0.
 * Separates authentication (CredentialManager) from Gmail API authorization (gmail.modify).
 * Supports silent token refresh when consent has already been granted.
 */
object GmailOAuthManager {

    const val SCOPE_GMAIL_MODIFY = "https://www.googleapis.com/auth/gmail.modify"
    const val SCOPE_USER_EMAIL = "https://www.googleapis.com/auth/userinfo.email"

    private val requiredScopes = listOf(
        Scope(SCOPE_GMAIL_MODIFY),
        Scope(SCOPE_USER_EMAIL),
    )

    fun buildRequest(accountEmail: String? = null): AuthorizationRequest {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(requiredScopes)
        return builder.build()
    }

    /**
     * Calls Google Play Services AuthorizationClient.authorize().
     * Returns NeedsConsent when the user must approve Google's OAuth consent UI,
     * or Authorized with a fresh short-lived access token when already consented (silent refresh).
     */
    suspend fun requestOrRefreshAuthorization(
        context: Context,
        accountEmail: String? = null,
    ): GmailAuthOutcome = try {
        val client = Identity.getAuthorizationClient(context)
        val result = client.authorize(buildRequest(accountEmail)).await()
        mapResult(result)
    } catch (e: Exception) {
        GmailAuthOutcome.Failed(
            e.localizedMessage ?: "Google OAuth authorization unavailable on this device.",
        )
    }

    /**
     * Extracts the AuthorizationResult returned by the ActivityResultLauncher after consent.
     */
    fun parseConsentResult(activity: Activity, resultData: Intent?): GmailAuthOutcome = try {
        if (resultData == null) {
            GmailAuthOutcome.Failed("Google authorization was cancelled.")
        } else {
            val result = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(resultData)
            mapResult(result)
        }
    } catch (e: Exception) {
        GmailAuthOutcome.Failed(e.localizedMessage ?: "Could not complete Google Gmail authorization.")
    }

    private fun mapResult(result: AuthorizationResult): GmailAuthOutcome {
        if (result.hasResolution()) {
            val pi = result.pendingIntent ?: return GmailAuthOutcome.Failed("Missing Google consent prompt.")
            return GmailAuthOutcome.NeedsConsent(
                IntentSenderRequest.Builder(pi.intentSender).build(),
            )
        }
        val token = result.accessToken
        if (token.isNullOrBlank()) {
            return GmailAuthOutcome.Failed("Google did not return a Gmail access token.")
        }
        return GmailAuthOutcome.Authorized(
            accessToken = token,
            grantedScopes = result.grantedScopes.toList(),
        )
    }
}
