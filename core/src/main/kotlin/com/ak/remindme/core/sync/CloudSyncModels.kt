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

package com.ak.remindme.core.sync

import com.ak.remindme.core.model.AppConstants
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class CloudProviderId(val wireId: String) {
    @SerialName("local-folder")
    LOCAL_FOLDER("local-folder"),

    @SerialName("nextcloud")
    NEXTCLOUD("nextcloud"),

    @SerialName("google-drive")
    GOOGLE_DRIVE("google-drive"),

    @SerialName("dropbox")
    DROPBOX("dropbox"),

    @SerialName("onedrive")
    ONEDRIVE("onedrive"),

    @SerialName("proton-drive")
    PROTON_DRIVE("proton-drive"),

    @SerialName("mega")
    MEGA("mega"),

    @SerialName("webdav")
    WEBDAV("webdav"),
}

enum class CloudProviderCategory {
    PRIVACY,
    MAJOR,
    CUSTOM,
}

enum class CloudAuthKind {
    FOLDER,
    WEBDAV,
    OAUTH_TOKEN,
    BRIDGE_OR_FOLDER,
}

data class CloudProviderSpec(
    val id: CloudProviderId,
    val name: String,
    val category: CloudProviderCategory,
    val authKind: CloudAuthKind,
    val shortDesc: String,
    val setupHint: String,
    val defaultUrlPlaceholder: String? = null,
    val defaultPath: String = AppConstants.VAULT_FOLDER_NAME,
    val supportsDirectApi: Boolean = true,
)

object CloudSyncConstants {
    val CLOUD_PROVIDERS: List<CloudProviderSpec> = listOf(
        CloudProviderSpec(
            id = CloudProviderId.NEXTCLOUD,
            name = "Nextcloud",
            category = CloudProviderCategory.PRIVACY,
            authKind = CloudAuthKind.WEBDAV,
            shortDesc = "Direct encrypted WebDAV sync to your own Nextcloud server.",
            setupHint = "Use your Nextcloud WebDAV endpoint (e.g. https://cloud.example.com/remote.php/dav/files/USER) with an app password.",
            defaultUrlPlaceholder = "https://cloud.example.com/remote.php/dav/files/you",
        ),
        CloudProviderSpec(
            id = CloudProviderId.PROTON_DRIVE,
            name = "Proton Drive",
            category = CloudProviderCategory.PRIVACY,
            authKind = CloudAuthKind.BRIDGE_OR_FOLDER,
            shortDesc = "End-to-end private sync via Proton Drive folder or local rclone WebDAV bridge.",
            setupHint = "Proton Drive does not expose a direct public OAuth API yet. Connect your local Proton Drive synced folder below, or point to your local rclone WebDAV bridge (http://127.0.0.1:8080).",
            defaultUrlPlaceholder = "http://127.0.0.1:8080",
        ),
        CloudProviderSpec(
            id = CloudProviderId.MEGA,
            name = "MEGA",
            category = CloudProviderCategory.PRIVACY,
            authKind = CloudAuthKind.BRIDGE_OR_FOLDER,
            shortDesc = "Zero-knowledge sync via MEGA synced folder or MEGAcmd / rclone WebDAV bridge.",
            setupHint = "Run `mega-webdav /Remindme` locally (e.g. http://127.0.0.1:4443) or connect your local MEGA synced folder.",
            defaultUrlPlaceholder = "http://127.0.0.1:4443",
        ),
        CloudProviderSpec(
            id = CloudProviderId.GOOGLE_DRIVE,
            name = "Google Drive",
            category = CloudProviderCategory.MAJOR,
            authKind = CloudAuthKind.OAUTH_TOKEN,
            shortDesc = "Direct Google Drive REST v3 API sync to your private appDataFolder.",
            setupHint = "Sign in with OAuth (when configured) or paste a short-lived Google OAuth 2.0 access token with scope drive.appdata.",
        ),
        CloudProviderSpec(
            id = CloudProviderId.DROPBOX,
            name = "Dropbox",
            category = CloudProviderCategory.MAJOR,
            authKind = CloudAuthKind.OAUTH_TOKEN,
            shortDesc = "Direct Dropbox API v2 sync into /Remindme.",
            setupHint = "Sign in with OAuth (when configured) or paste a Dropbox OAuth access token with files.content.write and files.content.read scopes.",
        ),
        CloudProviderSpec(
            id = CloudProviderId.ONEDRIVE,
            name = "Microsoft OneDrive",
            category = CloudProviderCategory.MAJOR,
            authKind = CloudAuthKind.OAUTH_TOKEN,
            shortDesc = "Direct Microsoft Graph API sync to your OneDrive App Folder.",
            setupHint = "Sign in with OAuth (when configured) or paste a Microsoft Graph OAuth token with Files.ReadWrite.AppFolder scope.",
        ),
        CloudProviderSpec(
            id = CloudProviderId.WEBDAV,
            name = "Custom WebDAV / Self-Hosted",
            category = CloudProviderCategory.CUSTOM,
            authKind = CloudAuthKind.WEBDAV,
            shortDesc = "Works with ownCloud, Koofr, Synology, Hetzner Storage Box, or any WebDAV host.",
            setupHint = "Enter an HTTPS WebDAV URL (or localhost bridge) and credentials.",
            defaultUrlPlaceholder = "https://webdav.example.com/dav",
        ),
        CloudProviderSpec(
            id = CloudProviderId.LOCAL_FOLDER,
            name = "Synced Folder (~/Remindme)",
            category = CloudProviderCategory.CUSTOM,
            authKind = CloudAuthKind.FOLDER,
            shortDesc = "Write encrypted files directly into any cloud-synced folder on this device.",
            setupHint = "Works with iCloud Drive, Proton Drive, MEGA, Google Drive, Dropbox, OneDrive, or Syncthing apps.",
        ),
    )

    fun getSpec(id: CloudProviderId): CloudProviderSpec =
        CLOUD_PROVIDERS.firstOrNull { it.id == id } ?: CLOUD_PROVIDERS.first()
}

@Serializable
data class CloudSyncConfig(
    val enabled: Boolean = false,
    val provider: CloudProviderId = CloudProviderId.NEXTCLOUD,
    val remoteUrl: String = "",
    val username: String = "",
    val remotePath: String = AppConstants.VAULT_FOLDER_NAME,
    val lastSyncedAt: Long? = null,
    val lastSyncMessage: String? = null,
)
