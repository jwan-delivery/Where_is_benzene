package com.example.data.ads

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudinaryUploadPolicyTest {

  @Test
  fun acceptsValidCloudNameAndPresetConfiguration() {
    CloudinaryUploadPolicy.validateConfiguration("wksrx23n", "benzene_vehicles_unsigned")
    assertTrue(
      runCatching {
        CloudinaryUploadPolicy.validateConfiguration("cloud/name", "benzene_vehicles_unsigned")
      }.isFailure
    )
    assertTrue(
      runCatching {
        CloudinaryUploadPolicy.validateConfiguration("wksrx23n", "../public")
      }.isFailure
    )
  }

  @Test
  fun mapsOnlyJpegPngAndWebpMimeTypes() {
    assertEquals("jpg", CloudinaryUploadPolicy.extensionForMime("image/jpeg"))
    assertEquals("jpg", CloudinaryUploadPolicy.extensionForMime(" IMAGE/JPEG "))
    assertEquals("png", CloudinaryUploadPolicy.extensionForMime("image/png"))
    assertEquals("webp", CloudinaryUploadPolicy.extensionForMime("image/webp"))
    assertTrue(runCatching { CloudinaryUploadPolicy.extensionForMime("image/gif") }.isFailure)
    assertTrue(runCatching { CloudinaryUploadPolicy.extensionForMime("video/mp4") }.isFailure)
  }

  @Test
  fun validatesKnownSizeAtTenMiBBoundaryAndAllowsUnknownProviderSize() {
    CloudinaryUploadPolicy.validateKnownSize(CloudinaryUploadPolicy.MAX_IMAGE_BYTES)
    CloudinaryUploadPolicy.validateKnownSize(-1L)
    assertTrue(
      runCatching {
        CloudinaryUploadPolicy.validateKnownSize(CloudinaryUploadPolicy.MAX_IMAGE_BYTES + 1L)
      }.isFailure
    )
  }

  @Test
  fun acceptsOnlyHttpsCloudinaryDeliveryUrls() {
    assertTrue(
      CloudinaryUploadPolicy.isSecureCloudinaryUrl(
        "https://res.cloudinary.com/wksrx23n/image/upload/v1/vehicle.jpg"
      )
    )
    assertFalse(
      CloudinaryUploadPolicy.isSecureCloudinaryUrl(
        "http://res.cloudinary.com/wksrx23n/image/upload/vehicle.jpg"
      )
    )
    assertFalse(
      CloudinaryUploadPolicy.isSecureCloudinaryUrl(
        "https://res.cloudinary.com.attacker.example/vehicle.jpg"
      )
    )
    assertFalse(
      CloudinaryUploadPolicy.isSecureCloudinaryUrl(
        "https://attacker@res.cloudinary.com/vehicle.jpg"
      )
    )
    assertFalse(CloudinaryUploadPolicy.isSecureCloudinaryUrl("not a URL"))
  }

  @Test
  fun copiesAnImageWhoseStreamIsExactlyTenMiB() {
    val bytes = ByteArray(CloudinaryUploadPolicy.MAX_IMAGE_BYTES.toInt()) { 7 }
    val output = ByteArrayOutputStream()
    val copied = CloudinaryUploadPolicy.copyImageWithinLimit(ByteArrayInputStream(bytes), output)
    assertEquals(CloudinaryUploadPolicy.MAX_IMAGE_BYTES, copied)
    assertEquals(bytes.size, output.size())
  }

  @Test
  fun rejectsAnOversizedStreamEvenWhenTheProviderCouldNotReportItsSize() {
    val bytes = ByteArray(CloudinaryUploadPolicy.MAX_IMAGE_BYTES.toInt() + 1) { 3 }
    val output = ByteArrayOutputStream()
    val result = runCatching {
      CloudinaryUploadPolicy.copyImageWithinLimit(ByteArrayInputStream(bytes), output)
    }
    assertTrue(result.isFailure)
    assertEquals(CloudinaryUploadPolicy.MAX_IMAGE_BYTES.toInt(), output.size())
  }

  @Test
  fun rejectsAnEmptyImageStream() {
    val output = ByteArrayOutputStream()
    assertTrue(
      runCatching {
        CloudinaryUploadPolicy.copyImageWithinLimit(ByteArrayInputStream(ByteArray(0)), output)
      }.isFailure
    )
    assertEquals(0, output.size())
  }
}
