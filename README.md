<picture><source media="(prefers-color-scheme: light)" srcset="assets/banner-day.svg"><img src="assets/banner.svg" width="100%" alt="Remind Me!: reminders that ring like alarms, locked notes and sync"></picture>

<p align="center">
  <img src="assets/icon.png" width="120" height="120" alt="Remind Me! icon" />
</p>

<h1 align="center">Remind Me!</h1>

<p align="center">
  An Android reminder and notes app: reminders ring like alarms, notes lock with XChaCha20-Poly1305, and both sync between phones, end-to-end encrypted.
</p>

<p align="center">
  <a href="https://github.com/pantropic/RemindMe/releases/latest"><b>Download the latest APK</b></a>
</p>

## Overview

**Remind Me!** (`v2.4.1`, `com.ak.remindme`) is a native **Kotlin + Jetpack Compose** Android app with **Material 3** tonal palettes, Light / Dark grey / AMOLED surfaces, **Jetpack Glance** home-screen widgets, an app-format data file in your **`RemindMe/`** folder, `.zip` backups, and end-to-end encrypted cloud sync.

Copyright (C) 2026 **pantropic**. Fork of [RemindMe by VishnuSanal](https://github.com/VishnuSanal/RemindMe), originally licensed under the GNU General Public License v3.0.

## Features

- **Reminders & Exact Alarms**: Create, edit, delete (with Undo), and strike off reminders early so the alarm stays silent. Supports preset recurrence patterns (Daily, Weekly, Every 2 Weeks, Monthly, Yearly) and custom intervals, fired via `AlarmManager.setExactAndAllowWhileIdle` with a foreground ringing service, full-screen intent support, and reboot/timezone/time/update rescheduling.
- **Quick Add**: **Add note** and **Add reminder** buttons stacked in the bottom corner of both tabs, on the left or right (Settings).
- **Countdowns**: Reminders due within 24 hours show a live timer in the list.
- **Keep in Notifications**: Turn this on for a reminder to pin it in your notifications until it is due, snoozed or moved later. Off by default.
- **Easy Alarm Screen**: One large **Dismiss** button, with snooze choices underneath.
- **Persistent 30-Minute Heads-Up Alerts**: Upcoming alarms within 30 minutes show an ongoing notification and sticky in-app banner with live countdown, **Mark complete**, **Postpone**, and a **Snooze** menu.
- **Customizable Snooze Timers**: Edit up to 4 snooze presets in Settings (defaults: 15 min, 30 min, 1 hour, 3 hours; range 1–1440 min).
- **Full-Screen Notes Workspace**: Keep + Apple Notes style editor with folders (`All notes`, `Pinned`, `Checklists`, `Locked`, `Archive`, `Trash`), persisted List/Grid view toggle (list by default), custom labels, rich formatting, interactive checklists with progress bar and indentation, code blocks, numbered lists, PNG sketch pad (< 2 MB), `/` slash commands, and zero-leak `.md` Markdown export.
- **Password-Locked Notes**: Lock individual notes with a 6-20 character password using **XChaCha20-Poly1305**, scrypt (N=32768) and **ML-KEM-768** key wrapping. Unlocked notes re-lock when the app leaves the screen. You create the password the first time you lock a note, with a strength bar, and can save a recovery key to Downloads in case you forget it. Anyone who has that key file can open your notes, so keep it somewhere private.
- **RemindMe folder**: Reminders, notes and locked notes are saved to `RemindMe/remindme.rmdata` in the phone's home folder, in the app's own format. Every copy of RemindMe can open it, so it can be copied or synced between phones. The format keeps other apps from reading it, but the key ships in this public source code, so it is not protection against someone determined; locked notes stay encrypted with their password.
- **Two-Way Cloud Sync**: Cloud providers hold one authenticated, encrypted file (`remindme-sync.enc.json`). Edits and deletions from every device are merged; concurrent note edits keep a conflict copy. To add a device, type the password you created on the first one. Anyone who gets both the file and the password can read your data. On Google Drive each device writes its own encrypted copy and merges the others.
- **Encrypted On-Device Storage**: Reminders, notes, labels, settings and widget settings are stored with AES-256-GCM, using a key held by the Android Keystore.
- **`.zip` Backup**: Every new archive is encrypted with a password. Unprotected archives made by earlier versions can still be restored, but anyone can read them. The embedded SHA-256 detects damage, not deliberate tampering.
- **5 Customizable Glance Widgets**: **Today's Reminders**, **This Week's Reminders**, **Reminders & Notes**, **Next Alarm Timer** (`Xd Yh` beyond 24 hours; live `RemoteViews` `Chronometer` countdown under 24 hours), and **Pinned Note** — with 8 expressive shapes, 4 designs, 8 colors, 4 theme modes, live preview, and launcher pinning.
- **Cloud Providers**: Nextcloud, Google Drive, Dropbox, OneDrive, custom WebDAV and local folder, plus Proton Drive and MEGA through their synced folder or a local WebDAV bridge, with HTTPS required (`http://` only for loopback bridges). Google Drive has no conditional upload, so simultaneous syncs there are reconciled on the next run.
- **Adaptive Layout & First-Run Choice**: Bottom `NavigationBar` on phones, `NavigationRail` on tablets/foldables, first-run tab/theme/Cloud Sync chooser, and an **About** screen (reachable from Settings) displaying source, upstream attribution, and the bundled verbatim AGPL-3.0 license.

## Project Structure

- `:core` — Pure Kotlin domain models, recurrence, alarm logic, Markdown export, zero-leak sanitizer, `XChaCha20-Poly1305` + `ML-KEM-768` crypto vault, PKZIP engine, encrypted backup archive, and cloud sync core (with JUnit tests and wire-format test vectors).
- `:app` — Jetpack Compose UI, adaptive navigation, alarm service & receivers, Android Keystore storage, the RemindMe folder file, Glance widgets, OkHttp cloud sync client, and AppAuth PKCE OAuth manager.

## Build & Test

Requirements: **JDK 17** and Android SDK (`platforms/android-36`, `minSdk = 26`, `targetSdk = 36`).

```bash
cp local.properties.example local.properties   # set sdk.dir (and optional OAuth client IDs)
./gradlew test assembleDebug lint
```

On Windows PowerShell (set `JAVA_HOME` to JDK 17 if your default Java is newer):

```powershell
.\gradlew.bat test assembleDebug lint
```

At build time, Gradle copies the verbatim [`LICENSE`](LICENSE) file into `res/raw/license_agpl3.txt` so **Settings → About Remind Me!** always displays the exact AGPL-3.0 text.

All runtime dependencies are AGPL-3.0 compatible and listed in [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md).

## Required Permissions

- **`INTERNET`**: Cloud sync (HTTPS; plain HTTP only to `localhost` / `127.0.0.1`).
- **`POST_NOTIFICATIONS`** (Android 13+): Ongoing 30-minute heads-up alerts and ringing alarm notifications.
- **`USE_EXACT_ALARM`** (Android 13+) / **`SCHEDULE_EXACT_ALARM`** (Android 12): Exact alarm firing.
- **`USE_FULL_SCREEN_INTENT`** (Android 14+): Full-screen ringing alarm screen (falls back to a high-priority heads-up notification when denied).
- **`SYSTEM_ALERT_WINDOW`** (optional): Lets a ringing alarm fill the screen while the phone is in use.
- **`MANAGE_EXTERNAL_STORAGE`** (Android 11+) / **`WRITE_EXTERNAL_STORAGE`** (Android 10 and below): Saves the RemindMe folder.
- **`FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK`**: Keeps synthesized alarm audio and vibration alive while ringing.
- **`RECEIVE_BOOT_COMPLETED`**: Reschedules alarms after reboot, timezone change, time change, or app update.
- **`VIBRATE` / `WAKE_LOCK`**: Alarm vibration and screen wakeup.

## Google Drive sign-in

Tap **Sign in with Google** under Cloud Sync. RemindMe only gets its own hidden folder in your Drive. Whoever builds the app registers it once:

1. In Google Cloud Console, enable the **Google Drive API**.
2. Configure the OAuth consent screen with scope `https://www.googleapis.com/auth/drive.appdata` and publish it.
3. Create an **OAuth client ID** of type **Android** with package `com.ak.remindme` and the signing key SHA-1. Nothing goes into the code.

## Dropbox and OneDrive setup

Both accept a pasted access token, or sign-in when a client ID is set in `local.properties`. Redirect URI: `com.ak.remindme:/oauth2redirect`.

1. **Dropbox** (`oauth.dropbox.clientId`)
   - Create a scoped **App folder** or **Full Dropbox** app in the Dropbox App Console.
   - Enable permissions `files.content.read` and `files.content.write`.
   - Add redirect URI `com.ak.remindme:/oauth2redirect`.
   - Paste the App key into `oauth.dropbox.clientId=` in `local.properties`.
2. **Microsoft OneDrive** (`oauth.onedrive.clientId`)
   - Register an app in Microsoft Entra ID (**Mobile and desktop applications**).
   - Add redirect URI `com.ak.remindme:/oauth2redirect`.
   - Add delegated Microsoft Graph permissions `Files.ReadWrite.AppFolder` and `offline_access`.
   - Paste the Application (client) ID into `oauth.onedrive.clientId=` in `local.properties`.

## Releases

The release workflow needs the `ANDROID_KEYSTORE_*` and `ANDROID_KEY_*` secrets and fails without them.

## License

Modified by **pantropic**, December 2026: rewritten as a native Kotlin + Jetpack Compose Android app (`v2.4`) with Material 3 design, a full notes workspace, post-quantum encrypted note lock and vault, `.zip` backups, Glance widgets, and end-to-end encrypted cloud sync.

New code in this fork is licensed under the **GNU Affero General Public License v3.0** (see [LICENSE](LICENSE)). Any code remaining from the original project stays under the GNU General Public License v3.0. The combined work is distributed under the terms of the GNU AGPL v3.0, as permitted by section 13 of the GNU GPL v3.0.

If you use this software over a network, you are entitled to its complete source code at: https://github.com/pantropic/RemindMe

This program is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.

Upstream project: **RemindMe** by **VishnuSanal** — https://github.com/VishnuSanal/RemindMe (GPL-3.0)

Contact: **pantropic** — https://github.com/pantropic
