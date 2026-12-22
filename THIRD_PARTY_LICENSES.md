# Third-Party Licenses

Every dependency bundled by the Remind Me! Android app (`com.ak.remindme`) is compatible with **GNU AGPL-3.0-or-later**.

| Dependency | Version | License | Scope |
| --- | --- | --- | --- |
| Kotlin Standard Library / Gradle Plugin | 2.1.21 | Apache-2.0 | Runtime / Build |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` / `-android` | 1.10.2 | Apache-2.0 | Runtime |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | 1.8.1 | Apache-2.0 | Runtime |
| `androidx.core:core-ktx` | 1.17.0 | Apache-2.0 | Runtime |
| `androidx.activity:activity-compose` | 1.10.1 | Apache-2.0 | Runtime |
| `androidx.lifecycle:lifecycle-runtime-ktx` / `-compose` / `-viewmodel-compose` | 2.9.1 | Apache-2.0 | Runtime |
| `androidx.compose:compose-bom` (UI, Foundation, Animation, Graphics) | 2025.05.01 | Apache-2.0 | Runtime |
| `androidx.compose.material3:material3` / `-window-size-class` | 1.3.2 | Apache-2.0 | Runtime |
| `androidx.datastore:datastore-preferences` | 1.1.7 | Apache-2.0 | Runtime |
| `androidx.work:work-runtime-ktx` | 2.10.1 | Apache-2.0 | Runtime |
| `androidx.glance:glance-appwidget` / `glance-material3` | 1.1.1 | Apache-2.0 | Runtime |
| `androidx.documentfile:documentfile` | 1.1.0 | Apache-2.0 | Runtime |
| `com.squareup.okhttp3:okhttp` | 4.12.0 | Apache-2.0 | Runtime |
| `net.openid:appauth` | 0.11.1 | Apache-2.0 | Runtime |
| `org.bouncycastle:bcprov-jdk18on` | 1.80 | Bouncy Castle License (MIT-style) | Runtime |
| `com.google.crypto.tink:tink` | 1.17.0 | Apache-2.0 | Runtime |
| `junit:junit` | 4.13.2 | EPL-1.0 | Test only (not bundled in APK) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | 1.10.2 | Apache-2.0 | Test only (not bundled in APK) |
| `androidx.test:core` / `androidx.test.ext:junit` | 1.6.1 / 1.2.1 | Apache-2.0 | AndroidTest only (not bundled in APK) |

Note: The full Bouncy Castle License grants rights identical in spirit to the MIT License and is compatible with GPL-3.0 / AGPL-3.0. All other runtime libraries are licensed under Apache-2.0 (explicitly compatible with GPL-3.0 / AGPL-3.0).
