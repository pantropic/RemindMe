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

package com.ak.remindme.core.backup

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

data class SafeUnzipLimits(
    val maxEntries: Int,
    val maxTotalBytes: Int,
)

data class ZipParseReport(
    val files: Map<String, ByteArray>,
    val crcMismatches: List<String>,
)

object ZipEngine {
    private const val SIG_LOCAL_FILE = 0x04034B50
    private const val SIG_CENTRAL_DIR = 0x02014B50
    private const val SIG_EOCD = 0x06054B50

    private const val METHOD_STORE = 0
    private const val METHOD_DEFLATE = 8

    private const val FLAG_UTF8 = 0x0800
    private const val FLAG_ENCRYPTED = 0x0001

    private const val CODEC_RAW: Byte = 0x00
    private const val CODEC_ZLIB_DEFLATE: Byte = 0x01

    private val DRIVE_PREFIX_REGEX = Regex("^[a-zA-Z]:")

    fun crc32(bytes: ByteArray): Long {
        val crc = CRC32()
        crc.update(bytes)
        return crc.value and 0xFFFFFFFFL
    }

    fun assertSafeArchivePath(name: String) {
        if (
            name.isEmpty() ||
            name.length > 240 ||
            name.contains('\u0000') ||
            name.startsWith('/') ||
            name.startsWith('\\') ||
            name.contains('\\') ||
            name.contains("..") ||
            DRIVE_PREFIX_REGEX.containsMatchIn(name)
        ) {
            throw IllegalArgumentException("Backup archive contains unsafe file paths.")
        }
    }

    fun compressPayload(input: ByteArray): ByteArray {
        val deflater = Deflater()
        return try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size + 64)
            out.write(CODEC_ZLIB_DEFLATE.toInt())
            val buf = ByteArray(8192)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                if (count > 0) {
                    out.write(buf, 0, count)
                } else if (deflater.needsInput()) {
                    break
                }
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    fun decompressPayload(input: ByteArray, maxBytes: Int): ByteArray {
        if (input.isEmpty()) {
            throw IllegalArgumentException("Compressed payload is empty.")
        }
        val codec = input[0]
        return when (codec) {
            CODEC_RAW -> {
                val bodyLen = input.size - 1
                if (bodyLen > maxBytes) {
                    throw IllegalArgumentException("Backup payload exceeds safety limit.")
                }
                input.copyOfRange(1, input.size)
            }
            CODEC_ZLIB_DEFLATE -> inflateWithLimit(
                data = input,
                offset = 1,
                length = input.size - 1,
                nowrap = false,
                maxBytes = maxBytes,
            )
            else -> throw IllegalArgumentException("Unsupported backup compression format.")
        }
    }

    private fun inflateWithLimit(
        data: ByteArray,
        offset: Int,
        length: Int,
        nowrap: Boolean,
        maxBytes: Int,
    ): ByteArray {
        val inflater = Inflater(nowrap)
        return try {
            inflater.setInput(data, offset, length)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count > 0) {
                    total += count
                    if (total > maxBytes) {
                        throw IllegalArgumentException("Backup archive exceeds the decompressed safety limit.")
                    }
                    out.write(buf, 0, count)
                } else if (inflater.needsDictionary() || inflater.needsInput()) {
                    break
                }
            }
            out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    private fun encodeDosDateTime(createdAtMillis: Long): Pair<Int, Int> {
        val dt = Instant.ofEpochMilli(createdAtMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
        val year = dt.year.coerceIn(1980, 2107)
        val dosTime = (dt.hour shl 11) or (dt.minute shl 5) or (dt.second / 2)
        val dosDate = ((year - 1980) shl 9) or (dt.monthValue shl 5) or dt.dayOfMonth
        return dosTime to dosDate
    }

    fun buildZipArchive(
        entries: Map<String, ByteArray>,
        createdAtMillis: Long = System.currentTimeMillis(),
    ): ByteArray {
        val (dosTime, dosDate) = encodeDosDateTime(createdAtMillis)
        val localOut = ByteArrayOutputStream()
        val centralOut = ByteArrayOutputStream()
        var offset = 0L
        var count = 0

        for ((name, data) in entries) {
            assertSafeArchivePath(name)
            val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
            val checksum = crc32(data)
            val size = data.size

            val localHeader = ByteBuffer.allocate(30 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            localHeader.putInt(SIG_LOCAL_FILE)
            localHeader.putShort(20)
            localHeader.putShort(FLAG_UTF8.toShort())
            localHeader.putShort(METHOD_STORE.toShort())
            localHeader.putShort(dosTime.toShort())
            localHeader.putShort(dosDate.toShort())
            localHeader.putInt(checksum.toInt())
            localHeader.putInt(size)
            localHeader.putInt(size)
            localHeader.putShort(nameBytes.size.toShort())
            localHeader.putShort(0)
            localHeader.put(nameBytes)
            localOut.write(localHeader.array())
            localOut.write(data)

            val cdHeader = ByteBuffer.allocate(46 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            cdHeader.putInt(SIG_CENTRAL_DIR)
            cdHeader.putShort(20)
            cdHeader.putShort(20)
            cdHeader.putShort(FLAG_UTF8.toShort())
            cdHeader.putShort(METHOD_STORE.toShort())
            cdHeader.putShort(dosTime.toShort())
            cdHeader.putShort(dosDate.toShort())
            cdHeader.putInt(checksum.toInt())
            cdHeader.putInt(size)
            cdHeader.putInt(size)
            cdHeader.putShort(nameBytes.size.toShort())
            cdHeader.putShort(0)
            cdHeader.putShort(0)
            cdHeader.putShort(0)
            cdHeader.putShort(0)
            cdHeader.putInt(0)
            cdHeader.putInt(offset.toInt())
            cdHeader.put(nameBytes)
            centralOut.write(cdHeader.array())

            offset += (30 + nameBytes.size + size).toLong()
            count++
        }

        val centralBytes = centralOut.toByteArray()
        val eocd = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
        eocd.putInt(SIG_EOCD)
        eocd.putShort(0)
        eocd.putShort(0)
        eocd.putShort(count.toShort())
        eocd.putShort(count.toShort())
        eocd.putInt(centralBytes.size)
        eocd.putInt(offset.toInt())
        eocd.putShort(0)

        return ByteArrayOutputStream(localOut.size() + centralBytes.size + 22).apply {
            write(localOut.toByteArray())
            write(centralBytes)
            write(eocd.array())
        }.toByteArray()
    }

    private fun findEocdOffset(buf: ByteBuffer, totalLength: Int): Int {
        val minOffset = maxOf(0, totalLength - 22 - 65535)
        for (i in (totalLength - 22) downTo minOffset) {
            if (buf.getInt(i) == SIG_EOCD) {
                return i
            }
        }
        return -1
    }

    fun parseZipArchiveWithReport(
        zipBytes: ByteArray,
        limits: SafeUnzipLimits,
        ignoreCrcMismatch: Boolean = false,
    ): ZipParseReport {
        val len = zipBytes.size
        if (len < 22) {
            throw IllegalArgumentException("Unable to read backup archive. File is too small to be a valid .zip.")
        }

        val buf = ByteBuffer.wrap(zipBytes).order(ByteOrder.LITTLE_ENDIAN)
        val eocdOffset = findEocdOffset(buf, len)
        if (eocdOffset == -1) {
            throw IllegalArgumentException("Unable to read backup archive. Missing ZIP directory header.")
        }

        val diskNo = buf.getShort(eocdOffset + 4).toInt() and 0xFFFF
        val cdDiskNo = buf.getShort(eocdOffset + 6).toInt() and 0xFFFF
        if (diskNo != 0 || cdDiskNo != 0) {
            throw IllegalArgumentException("Multi-disk ZIP archives are not supported.")
        }

        val entryCount = buf.getShort(eocdOffset + 10).toInt() and 0xFFFF
        val cdSize = buf.getInt(eocdOffset + 12).toLong() and 0xFFFFFFFFL
        val cdOffset = buf.getInt(eocdOffset + 16).toLong() and 0xFFFFFFFFL

        if (entryCount == 0 || entryCount > limits.maxEntries) {
            throw IllegalArgumentException("Backup archive structure is invalid or exceeds entry limits.")
        }
        if (cdOffset + cdSize > eocdOffset.toLong()) {
            throw IllegalArgumentException("Corrupted backup archive directory.")
        }

        val files = LinkedHashMap<String, ByteArray>()
        val crcMismatches = mutableListOf<String>()
        var cursor = cdOffset.toInt()
        var totalExtracted = 0L

        for (i in 0 until entryCount) {
            if (cursor + 46 > len || buf.getInt(cursor) != SIG_CENTRAL_DIR) {
                throw IllegalArgumentException("Corrupted backup archive entry header.")
            }

            val flags = buf.getShort(cursor + 8).toInt() and 0xFFFF
            val method = buf.getShort(cursor + 10).toInt() and 0xFFFF
            val expectedCrc = buf.getInt(cursor + 16).toLong() and 0xFFFFFFFFL
            val compSize = buf.getInt(cursor + 20).toLong() and 0xFFFFFFFFL
            val uncompSize = buf.getInt(cursor + 24).toLong() and 0xFFFFFFFFL
            val nameLen = buf.getShort(cursor + 28).toInt() and 0xFFFF
            val extraLen = buf.getShort(cursor + 30).toInt() and 0xFFFF
            val commentLen = buf.getShort(cursor + 32).toInt() and 0xFFFF
            val localOffset = buf.getInt(cursor + 42).toLong() and 0xFFFFFFFFL

            if ((flags and FLAG_ENCRYPTED) != 0) {
                throw IllegalArgumentException("Use a Remind Me! backup archive (unsupported PKZIP cipher flag).")
            }

            val nameEnd = cursor + 46 + nameLen
            if (nameEnd + extraLen + commentLen > len) {
                throw IllegalArgumentException("Truncated backup archive metadata.")
            }

            val name = String(zipBytes, cursor + 46, nameLen, StandardCharsets.UTF_8)
            assertSafeArchivePath(name)
            if (files.containsKey(name)) {
                throw IllegalArgumentException("Backup archive contains duplicate entries.")
            }

            cursor = nameEnd + extraLen + commentLen
            if (name.endsWith('/')) continue

            if (localOffset + 30L > len.toLong() || buf.getInt(localOffset.toInt()) != SIG_LOCAL_FILE) {
                throw IllegalArgumentException("Corrupted local file header in backup archive.")
            }

            val localNameLen = buf.getShort(localOffset.toInt() + 26).toInt() and 0xFFFF
            val localExtraLen = buf.getShort(localOffset.toInt() + 28).toInt() and 0xFFFF
            val dataStart = localOffset + 30L + localNameLen.toLong() + localExtraLen.toLong()
            val dataEnd = dataStart + compSize

            if (dataEnd > len.toLong()) {
                throw IllegalArgumentException("Truncated file data inside backup archive.")
            }

            val extracted: ByteArray = when (method) {
                METHOD_STORE -> {
                    if (compSize != uncompSize) {
                        throw IllegalArgumentException("Backup archive entry size mismatch.")
                    }
                    totalExtracted += compSize
                    if (totalExtracted > limits.maxTotalBytes.toLong()) {
                        throw IllegalArgumentException("Backup archive exceeds the decompressed safety limit.")
                    }
                    zipBytes.copyOfRange(dataStart.toInt(), dataEnd.toInt())
                }
                METHOD_DEFLATE -> {
                    val remaining = limits.maxTotalBytes.toLong() - totalExtracted
                    if (remaining <= 0L) {
                        throw IllegalArgumentException("Backup archive exceeds the decompressed safety limit.")
                    }
                    val inflated = inflateWithLimit(
                        data = zipBytes,
                        offset = dataStart.toInt(),
                        length = compSize.toInt(),
                        nowrap = true,
                        maxBytes = remaining.toInt(),
                    )
                    totalExtracted += inflated.size.toLong()
                    inflated
                }
                else -> throw IllegalArgumentException("Unsupported compression method inside backup archive.")
            }

            if (crc32(extracted) != expectedCrc) {
                if (ignoreCrcMismatch) {
                    crcMismatches += name
                } else {
                    throw IllegalArgumentException("Backup archive integrity check failed (CRC mismatch).")
                }
            }

            files[name] = extracted
        }

        return ZipParseReport(files = files, crcMismatches = crcMismatches)
    }

    fun parseZipArchive(zipBytes: ByteArray, limits: SafeUnzipLimits): Map<String, ByteArray> =
        parseZipArchiveWithReport(zipBytes, limits, ignoreCrcMismatch = false).files
}
