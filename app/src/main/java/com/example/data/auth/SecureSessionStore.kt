package com.example.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.offline.SimpleJsonCodec
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "benzene_secure_session")

data class StoredSessionMetadata(
  val uid: String = "",
  val bwUserCode: String = "",
  val sessionVersion: Long = 1L,
  val explicitSignOut: Boolean = false,
  val savedAtMs: Long = 0L,
)

object SecureSessionCodec {
  fun encode(session: StoredSessionMetadata): String {
    return SimpleJsonCodec.encodeObject(
      linkedMapOf<String, Any?>(
        "uid" to session.uid,
        "bwUserCode" to session.bwUserCode,
        "sessionVersion" to session.sessionVersion,
        "explicitSignOut" to session.explicitSignOut,
        "savedAtMs" to session.savedAtMs,
      )
    )
  }

  fun decode(raw: String?): StoredSessionMetadata? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
      val obj = SimpleJsonCodec.parseObject(raw)
      val uid = (obj["uid"] as? String).orEmpty()
      if (uid.isBlank()) return null
      StoredSessionMetadata(
        uid = uid,
        bwUserCode = (obj["bwUserCode"] as? String).orEmpty(),
        sessionVersion = ((obj["sessionVersion"] as? Number)?.toLong() ?: 1L).coerceAtLeast(1L),
        explicitSignOut = (obj["explicitSignOut"] as? Boolean) ?: false,
        savedAtMs = (obj["savedAtMs"] as? Number)?.toLong() ?: 0L,
      )
    }.getOrNull()
  }

  fun shouldInvalidateSession(
    stored: StoredSessionMetadata?,
    currentUid: String,
    remoteSessionVersion: Long,
    isBanned: Boolean,
  ): Boolean {
    if (isBanned) return true
    if (stored != null && stored.uid == currentUid && stored.sessionVersion > 0L) {
      return remoteSessionVersion > stored.sessionVersion
    }
    return false
  }
}

class SecureSessionStore(context: Context) {
  private val appContext = context.applicationContext

  val explicitSignOutFlow: Flow<Boolean> =
    appContext.sessionDataStore.data.map { prefs -> prefs[KEY_EXPLICIT_SIGNOUT] ?: false }

  val sessionFlow: Flow<StoredSessionMetadata?> =
    appContext.sessionDataStore.data.map { prefs ->
      val encrypted = prefs[KEY_SESSION_ENC] ?: return@map null
      decryptJson(encrypted)?.let { SecureSessionCodec.decode(it) }
    }

  suspend fun saveActiveSession(uid: String, bwUserCode: String, sessionVersion: Long) {
    val payload =
      SecureSessionCodec.encode(
        StoredSessionMetadata(
          uid = uid,
          bwUserCode = bwUserCode,
          sessionVersion = sessionVersion.coerceAtLeast(1L),
          explicitSignOut = false,
          savedAtMs = System.currentTimeMillis(),
        )
      )
    val encrypted = encryptJson(payload)
    appContext.sessionDataStore.edit { prefs ->
      prefs[KEY_SESSION_ENC] = encrypted
      prefs[KEY_EXPLICIT_SIGNOUT] = false
    }
  }

  suspend fun currentSession(): StoredSessionMetadata? {
    val prefs = appContext.sessionDataStore.data.first()
    val encrypted = prefs[KEY_SESSION_ENC] ?: return null
    return decryptJson(encrypted)?.let { SecureSessionCodec.decode(it) }
  }

  suspend fun isExplicitSignOut(): Boolean {
    return appContext.sessionDataStore.data.first()[KEY_EXPLICIT_SIGNOUT] ?: false
  }

  suspend fun markExplicitSignOut() {
    appContext.sessionDataStore.edit { prefs ->
      prefs.remove(KEY_SESSION_ENC)
      prefs[KEY_EXPLICIT_SIGNOUT] = true
    }
  }

  suspend fun clearSessionOnly() {
    appContext.sessionDataStore.edit { prefs ->
      prefs.remove(KEY_SESSION_ENC)
    }
  }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val generator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    generator.init(spec)
    return generator.generateKey()
  }

  private fun encryptJson(plainText: String): String {
    return runCatching {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
      val iv = cipher.iv
      val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
      val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
      val bodyB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
      "$VERSION_PREFIX$ivB64:$bodyB64"
    }.getOrElse {
      "PLAIN:${Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)}"
    }
  }

  private fun decryptJson(encoded: String): String? {
    if (encoded.startsWith("PLAIN:")) {
      return runCatching {
        String(Base64.decode(encoded.removePrefix("PLAIN:"), Base64.NO_WRAP), Charsets.UTF_8)
      }.getOrNull()
    }
    if (!encoded.startsWith(VERSION_PREFIX)) return null
    return runCatching {
      val parts = encoded.removePrefix(VERSION_PREFIX).split(":", limit = 2)
      if (parts.size != 2) return null
      val iv = Base64.decode(parts[0], Base64.NO_WRAP)
      val body = Base64.decode(parts[1], Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
      String(cipher.doFinal(body), Charsets.UTF_8)
    }.getOrNull()
  }

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val KEY_ALIAS = "benzene_session_aes_gcm_key"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val VERSION_PREFIX = "v1:"
    val KEY_SESSION_ENC = stringPreferencesKey("encrypted_session_v1")
    val KEY_EXPLICIT_SIGNOUT = booleanPreferencesKey("explicit_sign_out")
  }
}
