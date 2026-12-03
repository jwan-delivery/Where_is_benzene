package com.example.data.ads

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Uploads public vehicle/ad images to Cloudinary using a restricted unsigned preset.
 *
 * The preset must be configured in Cloudinary to allow only jpg/png/webp,
 * limit files to 10 MB, use the benzene/vehicles folder, generate unique IDs,
 * and disallow overwriting. Never put the Cloudinary API secret in the app.
 */
internal object CloudinaryImageUploader {
  private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
  private const val CONNECT_TIMEOUT_MS = 15_000
  private const val READ_TIMEOUT_MS = 45_000

  suspend fun upload(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
    val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
    require(cloudName.matches(Regex("^[A-Za-z0-9_-]{2,64}$")) && uploadPreset.matches(Regex("^[A-Za-z0-9_-]{1,128}$"))) {
      "إعداد رفع الصور غير صحيح. راجع Cloudinary cloud name وupload preset."
    }

    val mime = context.contentResolver.getType(uri)?.lowercase()
      ?: throw IllegalArgumentException("تعذر تحديد نوع الصورة.")
    val extension = when (mime) {
      "image/jpeg" -> "jpg"
      "image/png" -> "png"
      "image/webp" -> "webp"
      else -> throw IllegalArgumentException("الصور المدعومة: JPG وPNG وWebP فقط.")
    }

    val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    require(size < 0L || size <= MAX_IMAGE_BYTES) { "حجم الصورة يجب ألا يتجاوز 10 ميجابايت." }

    val boundary = "----BenzeneUpload${UUID.randomUUID().toString().replace("-", "")}"
    val endpoint = URL("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
    val connection = (endpoint.openConnection() as HttpURLConnection).apply {
      requestMethod = "POST"
      doOutput = true
      connectTimeout = CONNECT_TIMEOUT_MS
      readTimeout = READ_TIMEOUT_MS
      setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
      setChunkedStreamingMode(64 * 1024)
    }

    try {
      connection.outputStream.buffered().use { output ->
        fun field(name: String, value: String) {
          output.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
          output.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray(Charsets.UTF_8))
          output.write(value.toByteArray(Charsets.UTF_8))
          output.write("\r\n".toByteArray(Charsets.UTF_8))
        }

        field("upload_preset", uploadPreset)
        output.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
        output.write(
          "Content-Disposition: form-data; name=\"file\"; filename=\"vehicle.$extension\"\r\n".toByteArray(Charsets.UTF_8)
        )
        output.write("Content-Type: $mime\r\n\r\n".toByteArray(Charsets.UTF_8))
        context.contentResolver.openInputStream(uri)?.use { input ->
          copyImageWithinLimit(input, output)
        } ?: throw IllegalArgumentException("تعذر فتح الصورة المختارة.")
        output.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
      }

      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
      if (status !in 200..299) {
        val message = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
        throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "فشل رفع الصورة إلى Cloudinary (HTTP $status).")
      }
      val secureUrl = JSONObject(body).optString("secure_url")
      val parsedUrl = Uri.parse(secureUrl)
      require(parsedUrl.scheme == "https" && parsedUrl.host == "res.cloudinary.com") {
        "Cloudinary لم يرجع رابط صورة آمن ومتوقع."
      }
      secureUrl
    } finally {
      connection.disconnect()
    }
  }

  /** Enforces the upload limit even when a content provider reports an unknown file size. */
  private fun copyImageWithinLimit(input: java.io.InputStream, output: java.io.OutputStream) {
    val buffer = ByteArray(16 * 1024)
    var totalBytes = 0L
    while (true) {
      val count = input.read(buffer)
      if (count < 0) break
      totalBytes += count
      require(totalBytes <= MAX_IMAGE_BYTES) { "حجم الصورة يجب ألا يتجاوز 10 ميجابايت." }
      output.write(buffer, 0, count)
    }
    require(totalBytes > 0L) { "الصورة المختارة فارغة." }
  }
}
