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

package com.ak.remindme.core

import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.RecoveryKeyFiles
import com.ak.remindme.core.logic.passwordStrength
import com.ak.remindme.core.logic.passwordStrengthLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordAndKeyTest {
    @Test
    fun `strength runs from weak to excellent`() {
        assertEquals("Weak", passwordStrengthLabel(passwordStrength("123456")))
        assertEquals("Weak", passwordStrengthLabel(passwordStrength("aaaaaaaaaaaa")))
        assertEquals("Excellent", passwordStrengthLabel(passwordStrength("T7#kpW9!mZq2@xLd")))
        assertTrue(passwordStrength("horse7Staple") > passwordStrength("horses"))
    }

    @Test
    fun `plain text recovery key opens again`() {
        val kp = CryptoVault.generatePqcKeypair()
        assertEquals(kp.secretKey, RecoveryKeyFiles.open(RecoveryKeyFiles.plainText(kp), CharArray(0)).secretKey)
    }
}
