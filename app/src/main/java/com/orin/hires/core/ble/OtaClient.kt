package com.orin.hires.core.ble

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface OtaResult {
    data class Success(val message: String) : OtaResult
    data class Failure(val message: String) : OtaResult
}

object OtaClient {
    suspend fun uploadFirmware(
        context: Context,
        endpointUrl: String,
        firmwareUri: Uri,
        onProgress: (Float) -> Unit
    ): OtaResult = withContext(Dispatchers.IO) {
        val normalizedUrl = endpointUrl.trim().ifBlank { "http://192.168.4.1/update" }
        var conn: HttpURLConnection? = null
        try {
            val bytes = context.contentResolver.openInputStream(firmwareUri)?.use { it.readBytes() }
                ?: return@withContext OtaResult.Failure("Không đọc được tệp firmware (.bin).")
            if (bytes.size < 1024) {
                return@withContext OtaResult.Failure("Tệp firmware quá nhỏ hoặc không hợp lệ.")
            }

            val boundary = "----OrinOtaBoundary${System.currentTimeMillis()}"
            val header = buildString {
                append("--$boundary\r\n")
                append("Content-Disposition: form-data; name=\"update\"; filename=\"firmware.bin\"\r\n")
                append("Content-Type: application/octet-stream\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)
            val footer = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)

            val url = URL(normalizedUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                connectTimeout = 8000
                readTimeout = 45000
                useCaches = false
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                setFixedLengthStreamingMode(header.size + bytes.size + footer.size)
            }

            DataOutputStream(BufferedOutputStream(conn.outputStream)).use { out ->
                out.write(header)
                val chunkSize = 4096
                var sent = 0
                while (sent < bytes.size) {
                    val toWrite = minOf(chunkSize, bytes.size - sent)
                    out.write(bytes, sent, toWrite)
                    sent += toWrite
                    onProgress((sent.toFloat() / bytes.size.toFloat()).coerceIn(0f, 1f))
                }
                out.write(footer)
                out.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                OtaResult.Success(body.ifBlank { "Nạp thành công. S3 đang khởi động lại..." })
            } else {
                OtaResult.Failure("HTTP $code: ${body.ifBlank { "Mạch từ chối tệp firmware." }}")
            }
        } catch (e: Exception) {
            OtaResult.Failure("Lỗi truyền OTA: ${e.localizedMessage ?: "Không thể kết nối AP của loa."}")
        } finally {
            conn?.disconnect()
        }
    }
}
