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
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

object GoogleDriveAuth {
    private const val LINKED_KEY = "google|linked"
    private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    suspend fun authorize(context: Context): AuthorizationResult = suspendCoroutine { cont ->
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()
        Identity.getAuthorizationClient(context.applicationContext).authorize(request)
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(IllegalStateException(describe(it))) }
    }

    suspend fun finish(context: Context, data: Intent?) {
        try {
            Identity.getAuthorizationClient(context.applicationContext).getAuthorizationResultFromIntent(data)
        } catch (e: ApiException) {
            throw IllegalStateException(describe(e))
        }
        link(context)
    }

    suspend fun link(context: Context) = CloudSecretStore.save(context, LINKED_KEY, "yes")

    suspend fun unlink(context: Context) = CloudSecretStore.save(context, LINKED_KEY, "")

    suspend fun token(context: Context): String {
        check(CloudSecretStore.load(context, LINKED_KEY).isNotEmpty()) { "Sign in with Google first." }
        val result = authorize(context)
        return result.accessToken?.takeUnless { result.hasResolution() }
            ?: throw IllegalStateException("Sign in with Google again.")
    }

    private fun describe(error: Exception): String = when ((error as? ApiException)?.statusCode) {
        CommonStatusCodes.DEVELOPER_ERROR -> "This build is not registered with Google yet."
        CommonStatusCodes.CANCELED -> "Google sign-in was cancelled."
        CommonStatusCodes.NETWORK_ERROR -> "No network connection."
        else -> "Google sign-in failed: ${error.message}"
    }
}
