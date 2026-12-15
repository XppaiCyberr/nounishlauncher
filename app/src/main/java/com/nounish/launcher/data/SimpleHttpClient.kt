package com.nounish.launcher.data

import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class SimpleHttpResponse(
    val code: Int,
    val body: String? = null,
    val retryAfterSeconds: Long? = null
)

/**
 * Lightweight zero-dependency HTTP helper shared across all repositories.
 */
object SimpleHttpClient {
    const val USER_AGENT = "NounishLauncher/1.1.1"

    fun get(
        urlStr: String,
        connectTimeoutMs: Int = 6_000,
        readTimeoutMs: Int = 6_000,
        accept: String = "application/json",
        followRedirects: Boolean = true
    ): SimpleHttpResponse? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = followRedirects
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val code = conn.responseCode
            val retryAfter = conn.getHeaderField("Retry-After")?.toLongOrNull()
            val body = if (code in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            } else {
                null
            }
            SimpleHttpResponse(code = code, body = body, retryAfterSeconds = retryAfter)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun getString(
        urlStr: String,
        connectTimeoutMs: Int = 6_000,
        readTimeoutMs: Int = 6_000,
        accept: String = "application/json",
        followRedirects: Boolean = true
    ): String? {
        val resp = get(
            urlStr = urlStr,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs,
            accept = accept,
            followRedirects = followRedirects
        )
        return if (resp != null && resp.code in 200..299) resp.body else null
    }

    fun postJson(
        urlStr: String,
        payloadJson: String,
        connectTimeoutMs: Int = 7_000,
        readTimeoutMs: Int = 7_000
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            conn.outputStream.use { it.write(payloadJson.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun getBytes(
        urlStr: String,
        connectTimeoutMs: Int = 6_000,
        readTimeoutMs: Int = 6_000
    ): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun downloadToFile(
        urlStr: String,
        targetFile: File,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 20_000
    ): Boolean {
        var conn: HttpURLConnection? = null
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                        }
                    }
                }
                if (tmpFile.exists() && tmpFile.length() > 0L) {
                    if (targetFile.exists()) targetFile.delete()
                    tmpFile.renameTo(targetFile)
                } else {
                    tmpFile.delete()
                    false
                }
            } else {
                false
            }
        } catch (_: Exception) {
            tmpFile.delete()
            false
        } finally {
            conn?.disconnect()
        }
    }
}
