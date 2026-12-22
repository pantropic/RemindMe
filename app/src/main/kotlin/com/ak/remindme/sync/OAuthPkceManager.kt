/*
 * Remind Me! – set alarms and notes for specific future dates.
 * Copyright (C) 2026 pantropic
 * Fork of RemindMe by VishnuSanal (GPL-3.0).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.ak.remindme.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import net.openid.appauth.AuthState
import com.ak.remindme.BuildConfig
import com.ak.remindme.core.sync.CloudProviderId
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

object OAuthPkceManager {
    private const val REDIRECT_URI = "com.ak.remindme:/oauth2redirect"

    private fun redirectUriFor(provider: CloudProviderId): String =
        if (provider == CloudProviderId.GOOGLE_DRIVE) {
            "com.googleusercontent.apps.${clientIdFor(provider).removeSuffix(".apps.googleusercontent.com")}:/oauth2redirect"
        } else {
            REDIRECT_URI
        }

    private fun stateKey(provider: CloudProviderId) = "oauth|${provider.wireId}"

    fun clientIdFor(provider: CloudProviderId): String = when (provider) {
        CloudProviderId.GOOGLE_DRIVE -> BuildConfig.GOOGLE_OAUTH_CLIENT_ID
        CloudProviderId.DROPBOX -> BuildConfig.DROPBOX_OAUTH_CLIENT_ID
        CloudProviderId.ONEDRIVE -> BuildConfig.ONEDRIVE_OAUTH_CLIENT_ID
        else -> ""
    }.trim()

    fun isOAuthConfigured(provider: CloudProviderId): Boolean = clientIdFor(provider).isNotEmpty()

    private fun serviceConfigFor(provider: CloudProviderId): AuthorizationServiceConfiguration = when (provider) {
        CloudProviderId.GOOGLE_DRIVE -> AuthorizationServiceConfiguration(
            Uri.parse("https://accounts.google.com/o/oauth2/v2/auth"),
            Uri.parse("https://oauth2.googleapis.com/token"),
        )
        CloudProviderId.DROPBOX -> AuthorizationServiceConfiguration(
            Uri.parse("https://www.dropbox.com/oauth2/authorize"),
            Uri.parse("https://api.dropboxapi.com/oauth2/token"),
        )
        CloudProviderId.ONEDRIVE -> AuthorizationServiceConfiguration(
            Uri.parse("https://login.microsoftonline.com/common/oauth2/v2.0/authorize"),
            Uri.parse("https://login.microsoftonline.com/common/oauth2/v2.0/token"),
        )
        else -> throw IllegalArgumentException("OAuth PKCE is not used for ${provider.wireId}.")
    }

    private fun scopesFor(provider: CloudProviderId): List<String> = when (provider) {
        CloudProviderId.GOOGLE_DRIVE -> listOf("https://www.googleapis.com/auth/drive.appdata")
        CloudProviderId.DROPBOX -> listOf("files.content.write", "files.content.read")
        CloudProviderId.ONEDRIVE -> listOf("Files.ReadWrite.AppFolder", "offline_access")
        else -> emptyList()
    }

    fun buildAuthIntent(context: Context, provider: CloudProviderId): Intent {
        val clientId = clientIdFor(provider)
        require(clientId.isNotEmpty()) { "OAuth client ID is not configured in local.properties." }
        val builder = AuthorizationRequest.Builder(
            serviceConfigFor(provider),
            clientId,
            ResponseTypeValues.CODE,
            Uri.parse(redirectUriFor(provider)),
        ).setScopes(scopesFor(provider))
        if (provider == CloudProviderId.DROPBOX) builder.setAdditionalParameters(mapOf("token_access_type" to "offline"))
        return AuthorizationService(context.applicationContext).getAuthorizationRequestIntent(builder.build())
    }

    suspend fun handleAuthResult(context: Context, provider: CloudProviderId, data: Intent?) {
        if (data == null) throw IllegalStateException("OAuth sign-in was cancelled.")
        val response = AuthorizationResponse.fromIntent(data)
            ?: throw AuthorizationException.fromIntent(data) ?: IllegalStateException("OAuth authorization failed.")
        val state = AuthState(response, null)
        val service = AuthorizationService(context.applicationContext)
        try {
            suspendCoroutine { cont ->
                service.performTokenRequest(response.createTokenExchangeRequest()) { token, error ->
                    state.update(token, error)
                    if (token?.accessToken.isNullOrEmpty()) {
                        cont.resumeWithException(error ?: IllegalStateException("Token exchange did not return an access token."))
                    } else {
                        cont.resume(Unit)
                    }
                }
            }
        } finally {
            service.dispose()
        }
        CloudSecretStore.save(context, stateKey(provider), state.jsonSerializeString())
    }

    suspend fun signOut(context: Context, provider: CloudProviderId) {
        CloudSecretStore.save(context, stateKey(provider), "")
    }

    suspend fun freshAccessToken(context: Context, provider: CloudProviderId): String? {
        val json = CloudSecretStore.load(context, stateKey(provider)).ifEmpty { return null }
        val state = AuthState.jsonDeserialize(json)
        val service = AuthorizationService(context.applicationContext)
        return try {
            val token = suspendCoroutine { cont ->
                state.performActionWithFreshTokens(service) { access, _, error ->
                    if (access.isNullOrEmpty()) {
                        cont.resumeWithException(error ?: IllegalStateException("Sign in again to continue syncing."))
                    } else {
                        cont.resume(access)
                    }
                }
            }
            CloudSecretStore.save(context, stateKey(provider), state.jsonSerializeString())
            token
        } finally {
            service.dispose()
        }
    }
}