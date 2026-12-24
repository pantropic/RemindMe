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
import com.ak.remindme.core.crypto.Base64Codec
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.sync.CloudProviderId
import com.ak.remindme.core.sync.CloudSyncConfig
import com.ak.remindme.core.sync.CloudSyncConstants
import com.ak.remindme.core.sync.CloudSyncCore
import com.ak.remindme.core.sync.CloudSyncTransport
import com.ak.remindme.core.sync.RemoteDoc
import com.ak.remindme.core.sync.SYNC_FILE_NAME
import com.ak.remindme.data.VaultStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable
private data class DriveFileItem(val id: String, val name: String = "", val version: String = "")

@Serializable
private data class DriveListResponse(val files: List<DriveFileItem> = emptyList())

object CloudSyncClient {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val OCTET_MEDIA = "application/octet-stream".toMediaType()

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun buildTransport(context: Context, config: CloudSyncConfig, vault: VaultStorage): CloudSyncTransport {
        val path = CloudSyncCore.sanitizeRemotePath(config.remotePath).split('/')
        val name = CloudSyncConstants.getSpec(config.provider).name
        CloudSecretStore.migrateLegacy(context, config)

        fun folder(): CloudSyncTransport = throw IllegalStateException("This option uses the RemindMe folder on this phone.")
        suspend fun secret() = CloudSecretStore.load(context, CloudSecretStore.binding(config))
        suspend fun token() = (OAuthPkceManager.freshAccessToken(context, config.provider) ?: secret().trim())
            .ifEmpty { throw IllegalArgumentException("Sign in or paste your $name access token.") }

        return when (config.provider) {
            CloudProviderId.LOCAL_FOLDER -> folder()
            CloudProviderId.NEXTCLOUD, CloudProviderId.WEBDAV, CloudProviderId.PROTON_DRIVE, CloudProviderId.MEGA -> {
                if (config.remoteUrl.isNotBlank()) {
                    val base = CloudSyncCore.validateRemoteSyncUrl(config.remoteUrl).toHttpUrl()
                    webDav(base, path, config.username.trim(), secret())
                } else if (config.provider == CloudProviderId.PROTON_DRIVE || config.provider == CloudProviderId.MEGA) {
                    folder()
                } else {
                    throw IllegalArgumentException("Enter your $name WebDAV server URL first.")
                }
            }
            CloudProviderId.GOOGLE_DRIVE -> googleDrive(GoogleDriveAuth.token(context), DeviceId.get(context))
            CloudProviderId.DROPBOX -> dropbox(token(), path)
            CloudProviderId.ONEDRIVE -> oneDrive(token(), path)
        }
    }

    private suspend fun <T> call(request: Request, handle: (Response) -> T): T =
        withContext(Dispatchers.IO) { http.newCall(request).execute().use(handle) }

    private fun fail(what: String, response: Response): Nothing =
        throw IllegalStateException(
            if (response.code == 401) "Sign-in was rejected (HTTP 401). Sign in again." else "$what failed (HTTP ${response.code}).",
        )

    private fun Response.text(): String = body?.string() ?: throw IllegalStateException("Empty response from server.")

    private fun HttpUrl.plus(segments: List<String>): HttpUrl =
        newBuilder().apply { segments.forEach { addPathSegment(it) } }.build()

    private fun webDav(base: HttpUrl, path: List<String>, username: String, secret: String) = object : CloudSyncTransport {
        private val authHeader = when {
            secret.isEmpty() -> null
            username.isNotEmpty() -> "Basic " + Base64Codec.encode("$username:$secret".toByteArray(StandardCharsets.UTF_8))
            else -> "Bearer $secret"
        }

        private fun request(url: HttpUrl) = Request.Builder().url(url).apply { authHeader?.let { header("Authorization", it) } }

        override suspend fun read(name: String): RemoteDoc? = call(request(base.plus(path + name)).get().build()) { res ->
            when {
                res.code == 404 -> null
                !res.isSuccessful -> fail("WebDAV download", res)
                else -> RemoteDoc(res.text(), res.header("ETag")?.takeUnless { it.startsWith("W/") }.orEmpty())
            }
        }

        override suspend fun write(name: String, content: String, expectedVersion: String?): Boolean {
            for (depth in 1..path.size) {
                val mkcol = request(base.plus(path.take(depth))).method("MKCOL", ByteArray(0).toRequestBody(null)).build()
                call(mkcol) { if (!it.isSuccessful && it.code != 405) fail("Creating the WebDAV folder", it) }
            }
            val put = request(base.plus(path + name)).put(content.toRequestBody(JSON_MEDIA))
            if (expectedVersion == null) put.header("If-None-Match", "*")
            else if (expectedVersion.isNotEmpty()) put.header("If-Match", expectedVersion)
            return call(put.build()) { res ->
                when {
                    res.code == 412 -> false
                    !res.isSuccessful -> fail("WebDAV upload", res)
                    else -> true
                }
            }
        }
    }

    private fun dropbox(token: String, path: List<String>) = object : CloudSyncTransport {
        private fun headerJson(json: String) = buildString {
            json.forEach { if (it.code < 0x7f) append(it) else append("\\u%04x".format(it.code)) }
        }

        private fun filePath(name: String) = "/" + (path + name).joinToString("/")

        override suspend fun read(name: String): RemoteDoc? {
            val req = Request.Builder()
                .url("https://content.dropboxapi.com/2/files/download")
                .post(ByteArray(0).toRequestBody(null))
                .header("Authorization", "Bearer $token")
                .header("Dropbox-API-Arg", headerJson(buildJsonObject { put("path", filePath(name)) }.toString()))
                .build()
            return call(req) { res ->
                if (res.isSuccessful) {
                    val meta = res.header("Dropbox-API-Result") ?: fail("Dropbox download", res)
                    val rev = RemindMeJson.parseToJsonElement(meta).jsonObject["rev"]!!.jsonPrimitive.content
                    RemoteDoc(res.text(), rev)
                } else if (res.code == 409 && res.text().contains("not_found")) {
                    null
                } else {
                    fail("Dropbox download", res)
                }
            }
        }

        override suspend fun write(name: String, content: String, expectedVersion: String?): Boolean {
            val arg = buildJsonObject {
                put("path", filePath(name))
                if (expectedVersion == null) {
                    put("mode", "add")
                } else {
                    put(
                        "mode",
                        buildJsonObject {
                            put(".tag", "update")
                            put("update", expectedVersion)
                        },
                    )
                }
                put("mute", true)
            }.toString()
            val req = Request.Builder()
                .url("https://content.dropboxapi.com/2/files/upload")
                .post(content.toByteArray(StandardCharsets.UTF_8).toRequestBody(OCTET_MEDIA))
                .header("Authorization", "Bearer $token")
                .header("Dropbox-API-Arg", headerJson(arg))
                .build()
            return call(req) { res ->
                when {
                    res.code == 409 && res.text().contains("conflict") -> false
                    !res.isSuccessful -> fail("Dropbox upload", res)
                    else -> true
                }
            }
        }
    }

    private fun oneDrive(token: String, path: List<String>) = object : CloudSyncTransport {
        private val root = "https://graph.microsoft.com/v1.0/me/drive/special".toHttpUrl()

        private fun item(name: String, suffix: String): HttpUrl {
            val builder = root.newBuilder().addPathSegment("approot:")
            (path + name).forEachIndexed { i, segment ->
                builder.addPathSegment(if (i == path.size && suffix.isNotEmpty()) "$segment:" else segment)
            }
            if (suffix.isNotEmpty()) builder.addPathSegment(suffix)
            return builder.build()
        }

        private fun request(url: HttpUrl) = Request.Builder().url(url).header("Authorization", "Bearer $token")

        override suspend fun read(name: String): RemoteDoc? {
            val etag = call(request(item(name, "")).get().build()) { res ->
                when {
                    res.code == 404 -> null
                    !res.isSuccessful -> fail("OneDrive lookup", res)
                    else -> RemindMeJson.parseToJsonElement(res.text()).jsonObject["eTag"]?.jsonPrimitive?.content.orEmpty()
                }
            } ?: return null
            return call(request(item(name, "content")).get().build()) { res ->
                if (!res.isSuccessful) fail("OneDrive download", res)
                RemoteDoc(res.text(), etag)
            }
        }

        override suspend fun write(name: String, content: String, expectedVersion: String?): Boolean {
            val url = item(name, "content").newBuilder()
            if (expectedVersion == null) url.addQueryParameter("@microsoft.graph.conflictBehavior", "fail")
            val put = request(url.build()).put(content.toRequestBody(JSON_MEDIA))
            if (!expectedVersion.isNullOrEmpty()) put.header("If-Match", expectedVersion)
            return call(put.build()) { res ->
                when {
                    res.code == 409 || res.code == 412 -> false
                    !res.isSuccessful -> fail("OneDrive upload", res)
                    else -> true
                }
            }
        }
    }

    private fun googleDrive(token: String, deviceId: String) = object : CloudSyncTransport {
        private fun request(url: HttpUrl) = Request.Builder().url(url).header("Authorization", "Bearer $token")

        override val writesOwnCopy = true

        private fun ownName(name: String) =
            if (name == SYNC_FILE_NAME) "remindme-sync-$deviceId.enc.json" else name

        private fun isSyncCopy(fileName: String) =
            fileName == SYNC_FILE_NAME || (fileName.startsWith("remindme-sync-") && fileName.endsWith(".enc.json"))

        private suspend fun list(query: String): List<DriveFileItem> {
            val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addQueryParameter("spaces", "appDataFolder")
                .addQueryParameter("q", "$query and trashed = false")
                .addQueryParameter("orderBy", "createdTime")
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("fields", "files(id,name,version)")
                .build()
            return call(request(url).get().build()) { res ->
                if (!res.isSuccessful) fail("Google Drive lookup", res)
                RemindMeJson.decodeFromString(DriveListResponse.serializer(), res.text()).files
            }
        }

        private suspend fun download(file: DriveFileItem): RemoteDoc {
            val url = "https://www.googleapis.com/drive/v3/files/${file.id}?alt=media".toHttpUrl()
            return call(request(url).get().build()) { res ->
                if (!res.isSuccessful) fail("Google Drive download", res)
                RemoteDoc(res.text(), "${file.id}:${file.version}")
            }
        }

        override suspend fun read(name: String): RemoteDoc? =
            list("name = '${ownName(name)}'").firstOrNull()?.let { download(it) }

        override suspend fun readAll(name: String): List<RemoteDoc> =
            if (name != SYNC_FILE_NAME) {
                listOfNotNull(read(name))
            } else {
                list("name contains 'remindme-sync'").filter { isSyncCopy(it.name) }.map { download(it) }
            }

        override suspend fun write(name: String, content: String, expectedVersion: String?): Boolean {
            val target = ownName(name)
            val existing = list("name = '$target'").firstOrNull()
            val metadata = buildJsonObject {
                put("name", target)
                if (existing == null) put("parents", JsonArray(listOf(JsonPrimitive("appDataFolder"))))
            }.toString()
            val boundary = "rm-" + UUID.randomUUID()
            val body = (
                "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n" +
                    "--$boundary\r\nContent-Type: application/json\r\n\r\n$content\r\n--$boundary--"
                ).toRequestBody("multipart/related; boundary=$boundary".toMediaType())
            val url = "https://www.googleapis.com/upload/drive/v3/files".toHttpUrl().newBuilder()
                .apply { existing?.let { addPathSegment(it.id) } }
                .addQueryParameter("uploadType", "multipart")
                .build()
            val req = request(url).apply { if (existing == null) post(body) else patch(body) }.build()
            return call(req) { res ->
                if (!res.isSuccessful) fail("Google Drive upload", res)
                true
            }
        }
    }
}