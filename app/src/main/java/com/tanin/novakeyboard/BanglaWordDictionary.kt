package com.tanin.novakeyboard

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

/**
 * Offline Bengali word suggestions backed by the public-domain 454,650-word
 * Bangla word list. The compressed asset is expanded once into app-private
 * storage. Prefix lookup uses binary search so the full list is never held
 * in memory and no dictionary work runs on the keyboard UI thread.
 */
object BanglaWordDictionary {
    @Volatile private var preparedFile: File? = null
    private val lock = Any()

    private fun dictionaryFile(context: Context): File {
        preparedFile?.let { if (it.isFile && it.length() > 100_000L) return it }
        synchronized(lock) {
            preparedFile?.let { if (it.isFile && it.length() > 100_000L) return it }
            val target = File(context.applicationContext.filesDir, "bn_words.txt")
            if (!target.isFile || target.length() < 100_000L) {
                val temporary = File(target.parentFile, "bn_words.txt.tmp")
                context.applicationContext.assets.open("bn_words.txt.gz").use { input ->
                    GZIPInputStream(input).buffered().use { gzip ->
                        temporary.outputStream().buffered().use { output -> gzip.copyTo(output) }
                    }
                }
                if (target.exists()) target.delete()
                check(temporary.renameTo(target)) { "Could not prepare Bengali dictionary" }
            }
            preparedFile = target
            return target
        }
    }

    fun warmUp(context: Context) {
        runCatching { dictionaryFile(context) }
    }

    fun suggest(context: Context, prefix: String, limit: Int = 4): List<String> {
        val query = prefix.trim()
        if (query.length < 2 || limit <= 0) return emptyList()
        val file = runCatching { dictionaryFile(context) }.getOrNull() ?: return emptyList()
        if (!file.isFile || file.length() == 0L) return emptyList()

        return RandomAccessFile(file, "r").use { raf ->
            var low = 0L
            var high = raf.length()
            while (low < high) {
                val middle = low + (high - low) / 2
                val found = lineAtOrAfter(raf, middle)
                if (found == null) {
                    high = middle
                } else {
                    val (lineStart, word) = found
                    if (word < query) {
                        val next = raf.filePointer
                        if (next <= low) break
                        low = minOf(next, high)
                    } else {
                        high = if (lineStart < high) lineStart else middle
                    }
                }
            }

            val result = ArrayList<String>(limit)
            val first = lineAtOrAfter(raf, low) ?: return@use result
            var word = first.second
            while (result.size < limit && word.startsWith(query)) {
                if (word.isNotBlank()) result.add(word)
                word = readUtf8Line(raf) ?: break
            }
            result
        }
    }

    /** Returns the first complete line whose start is at or after offset. */
    private fun lineAtOrAfter(raf: RandomAccessFile, offset: Long): Pair<Long, String>? {
        if (offset <= 0L) {
            raf.seek(0L)
        } else {
            raf.seek(offset - 1L)
            if (raf.read() != 10) {
                while (true) {
                    val value = raf.read()
                    if (value == -1 || value == 10) break
                }
            }
        }
        val start = raf.filePointer
        val line = readUtf8Line(raf) ?: return null
        return start to line
    }

    private fun readUtf8Line(raf: RandomAccessFile): String? {
        val bytes = ByteArrayOutputStream(48)
        var readAny = false
        while (true) {
            val value = raf.read()
            if (value == -1 || value == 10) break
            if (value != 13) {
                bytes.write(value)
                readAny = true
            }
        }
        if (!readAny && raf.filePointer >= raf.length()) return null
        return String(bytes.toByteArray(), StandardCharsets.UTF_8)
    }
}
