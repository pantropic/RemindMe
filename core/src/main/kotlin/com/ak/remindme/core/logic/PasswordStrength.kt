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

package com.ak.remindme.core.logic

import kotlin.math.log2

private val COMMON = listOf("password", "passw0rd", "qwerty", "123456", "111111", "letmein", "iloveyou", "admin", "welcome", "abc123")

fun passwordStrength(password: String): Float {
    if (password.isEmpty()) return 0f
    var pool = 0
    if (password.any { it.isLowerCase() }) pool += 26
    if (password.any { it.isUpperCase() }) pool += 26
    if (password.any { it.isDigit() }) pool += 10
    if (password.any { !it.isLetterOrDigit() }) pool += 32
    var length = 0.0
    password.forEachIndexed { i, c ->
        val previous = if (i > 0) password[i - 1] else null
        val predictable = previous != null && (c == previous || c.code == previous.code + 1 || c.code == previous.code - 1)
        length += if (predictable) 0.3 else 1.0
    }
    var bits = length * log2(maxOf(pool, 10).toDouble())
    val lower = password.lowercase()
    if (COMMON.any { it in lower }) bits *= 0.35
    return (bits / 100.0).coerceIn(0.02, 1.0).toFloat()
}

fun passwordStrengthLabel(score: Float): String = when {
    score < 0.35f -> "Weak"
    score < 0.55f -> "Fair"
    score < 0.75f -> "Good"
    score < 0.9f -> "Strong"
    else -> "Excellent"
}
