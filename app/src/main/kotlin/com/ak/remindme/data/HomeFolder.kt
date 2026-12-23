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

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import com.ak.remindme.core.sync.APP_FILE_NAME
import com.ak.remindme.core.sync.APP_FOLDER_NAME
import java.io.File

object HomeFolder {
    fun hasAccess(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("DEPRECATION")
    fun file(): File = File(File(Environment.getExternalStorageDirectory(), APP_FOLDER_NAME), APP_FILE_NAME)

    fun write(bytes: ByteArray) {
        val target = file()
        val dir = requireNotNull(target.parentFile)
        check(dir.isDirectory || dir.mkdirs()) { "Couldn't create the RemindMe folder." }
        val temp = File(dir, "$APP_FILE_NAME.tmp")
        temp.writeBytes(bytes)
        check(temp.renameTo(target)) { "Couldn't save the RemindMe file." }
    }
}
