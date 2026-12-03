package com.example.data.ads

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Pure upload policy checks are kept separate so size, MIME, configuration and URL rules
 * can be tested on the JVM without Robolectric or network access.
 */
internal object CloudinaryUploadPolicy {
  const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L

  fun validateConfiguration(cloudName: String, uploadPreset: String) {
    require(cloudName.matches(Regex("^[A-Za-z0-9_-]{2,64}$")) &&
      uploadPreset.matches(Regex("^[A-Za-z0-9_-]{1,128}$"))
    ) {
      "إعداد رفع الصور غير صحيح. راجع Cloudinary cloud name وupload preset."
    }
  }

  fun extensionForMime(mime: String): String =
    when (mime.trim().lowercase()) {
      "image/jpeg" -> "jpg"
      "image/png" -> "png"
      "image/webp" -> "webp"
      else -> throw IllegalArgumentException("الصور المدعومة: JPG وPNG وWebP فقط.")
    }

  fun validateKnownSize(size: Long) {
    require(size < 0L || size <= MAX_IMAGE_BYTES) {
      "حجم الصورة يجب ألا يتجاوز 10 ميجابايت."
    }
  }

  fun isSecureCloudinaryUrl(value: String): Boolean =
    runCatching {
      val uri = URI(value)
      uri.scheme.equals("https", ignoreCase = true) &&
        uri.host.equals("res.cloudinary.com", ignoreCase = true) &&
        uri.userInfo == null
    }.getOrDefault(false)

  /** Enforces the size limit even when a content provider reports an unknown file size. */
  fun copyImageWithinLimit(input: InputStream, output: OutputStream): Long {
    val buffer = ByteArray(16 * 1024)
    var totalBytes = 0L
    while (true) {
      val count = input.read(buffer)
      if (count < 0) break
      totalBytes += count
      require(totalBytes <= MAX_IMAGE_BYTES) {
        "حجم الصورة يجب ألا يتجاوز 10 ميجابايت."
      }
      output.write(buffer, 0, count)
    }
    require(totalBytes > 0L) { "الصورة المختارة فارغة." }
    return totalBytes
  }
}

/**
 * Uploads public vehicle/ad images to Cloudinary through a restricted unsigned preset.
 * The preset itself is public configuration, not an authentication boundary. Never put the
 * Cloudinary API secret in the app. Do not enable the preset until an abuse-control plan is ready.
 */
internal object CloudinaryImageUploader {
  private const val CONNECT_TIMEOUT_MS = 15_000
  private const val READ_TIMEOUT_MS = 45_000

  suspend fun upload(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
    val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
    CloudinaryUploadPolicy.validateConfiguration(cloudName, uploadPreset)

    val mime = context.contentResolver.getType(uri)?.lowercase()
      ?: throw IllegalArgumentException("تعذر تحديد نوع الصورة.")
    val extension = CloudinaryUploadPolicy.extensionForMime(mime)

    val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    CloudinaryUploadPolicy.validateKnownSize(size)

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
          CloudinaryUploadPolicy.copyImageWithinLimit(input, output)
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
      require(CloudinaryUploadPolicy.isSecureCloudinaryUrl(secureUrl)) {
        "Cloudinary لم يرجع رابط صورة آمن ومتوقع."
      }
      secureUrl
    } finally {
      connection.disconnect()
    }
  }
}
