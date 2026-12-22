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

package com.ak.remindme.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ak.remindme.core.crypto.Base64Codec
import com.ak.remindme.core.crypto.CryptoVault
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class LocalDataUnavailableException : IllegalStateException(
    "Your data is encrypted and the Android Keystore can't unlock it right now. Restart the device and try again.",
)

object LocalCipher {
    private const val PREFIX = "enc1:"
    private const val IV_LEN = 12
    private val wrappedKey = stringPreferencesKey("com_ak_remindme_data_key_v1")

    @Volatile
    private var cached: Pair<String, SecretKey>? = null

    fun isSealed(stored: String) = stored.startsWith(PREFIX)

    private fun key(prefs: Preferences): SecretKey {
        val wrapped = prefs[wrappedKey] ?: throw LocalDataUnavailableException()
        cached?.let { if (it.first == wrapped) return it.second }
        val raw = KeystoreCrypto.decrypt(wrapped) ?: throw LocalDataUnavailableException()
        return SecretKeySpec(Base64Codec.decode(raw), "AES").also { cached = wrapped to it }
    }

    fun seal(prefs: MutablePreferences, text: String): String {
        if (prefs[wrappedKey] == null) {
            prefs[wrappedKey] = KeystoreCrypto.encrypt(Base64Codec.encode(CryptoVault.randomBytes(32)))
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(prefs))
        return PREFIX + Base64Codec.encode(cipher.iv + cipher.doFinal(text.toByteArray(Charsets.UTF_8)))
    }

    fun open(prefs: Preferences, stored: String): String {
        if (!isSealed(stored)) return stored
        val packed = Base64Codec.decode(stored.removePrefix(PREFIX))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(prefs), GCMParameterSpec(128, packed, 0, IV_LEN))
        return String(cipher.doFinal(packed, IV_LEN, packed.size - IV_LEN), Charsets.UTF_8)
    }

    fun read(prefs: Preferences, key: Preferences.Key<String>): String? = prefs[key]?.let { open(prefs, it) }

    fun write(prefs: MutablePreferences, key: Preferences.Key<String>, text: String) {
        val stored = prefs[key]
        if (stored != null && isSealed(stored) && open(prefs, stored) == text) return
        prefs[key] = seal(prefs, text)
    }
}