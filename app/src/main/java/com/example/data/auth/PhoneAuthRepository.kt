package com.example.data.auth

import android.content.Context
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.SudanesePhoneValidator
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class PhoneAuthResult(
  val uid: String,
  val bwUserCode: String,
  val phoneNumber: String,
  val recoveryCode: String?,
  val sessionVersion: Long,
)

class PhoneAuthRepository(
  private val db: FirebaseFirestore,
  private val sessionStore: SecureSessionStore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    db =
      FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
      ),
    sessionStore = SecureSessionStore(context),
  )

  suspend fun fetchPublicVehicleTypes(): List<String> {
    return runCatching {
      val snap = db.collection("app_config").document("public").get().await()
      @Suppress("UNCHECKED_CAST")
      val list = snap.get("vehicleTypes") as? List<*>
      val cleaned = list?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
      if (!cleaned.isNullOrEmpty()) cleaned else AppConfig.DEFAULT_VEHICLE_TYPES
    }.getOrDefault(AppConfig.DEFAULT_VEHICLE_TYPES)
  }

  suspend fun registerWithPhone(
    fullName: String,
    rawPhone: String,
    vehicleType: String,
    password: String,
    confirmPassword: String,
  ): Result<PhoneAuthResult> {
    return try {
      val cleanName = fullName.trim()
      require(cleanName.length in 2..60) { "يرجى إدخال الاسم الكامل (من ٢ إلى ٦٠ حرفاً)." }
      val parsedPhone =
        SudanesePhoneValidator.parse(rawPhone)
          ?: throw IllegalArgumentException("يرجى إدخال رقم هاتف سوداني صحيح مثل 0912345678.")
      val cleanVehicle = vehicleType.trim()
      require(cleanVehicle.length in 2..60) { "يرجى اختيار نوع المركبة." }
      require(password.length in 6..128) { "كلمة المرور يجب أن تكون ٦ أحرف على الأقل." }
      require(password == confirmPassword) { "كلمة المرور وتأكيد كلمة المرور غير متطابقتين." }

      val payload =
        JSONObject()
          .put("displayName", cleanName)
          .put("phone", parsedPhone.canonical)
          .put("vehicleType", cleanVehicle)
          .put("password", password)

      val res = callFunction("registerWithPhone", payload, requireAuth = false)
      val customToken = res.optString("customToken")
      require(customToken.isNotBlank()) { "لم يستجب الخادم برمز الجلسة." }

      auth.signInWithCustomToken(customToken).await()
      val uid = res.optString("uid").ifBlank { auth.currentUser?.uid.orEmpty() }
      val bwCode = res.optString("bwUserCode")
      val phoneDisplay = res.optString("phoneNumber", parsedPhone.display)
      val recoveryCode = res.optString("recoveryCode").takeIf { it.isNotBlank() }
      val sessionVer = res.optLong("sessionVersion", 1L).coerceAtLeast(1L)

      sessionStore.saveActiveSession(uid, bwCode, sessionVer)
      Result.success(
        PhoneAuthResult(
          uid = uid,
          bwUserCode = bwCode,
          phoneNumber = phoneDisplay,
          recoveryCode = recoveryCode,
          sessionVersion = sessionVer,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun loginWithPhone(rawPhone: String, password: String): Result<PhoneAuthResult> {
    return try {
      val parsedPhone =
        SudanesePhoneValidator.parse(rawPhone)
          ?: throw IllegalArgumentException("يرجى إدخال رقم هاتف سوداني صحيح.")
      require(password.isNotEmpty()) { "يرجى إدخال كلمة المرور." }

      val payload =
        JSONObject()
          .put("phone", parsedPhone.canonical)
          .put("password", password)

      val res = callFunction("loginWithPhone", payload, requireAuth = false)
      val customToken = res.optString("customToken")
      require(customToken.isNotBlank()) { "تعذر إنشاء جلسة الدخول." }

      auth.signInWithCustomToken(customToken).await()
      val uid = res.optString("uid").ifBlank { auth.currentUser?.uid.orEmpty() }
      val bwCode = res.optString("bwUserCode")
      val phoneDisplay = res.optString("phoneNumber", parsedPhone.display)
      val sessionVer = res.optLong("sessionVersion", 1L).coerceAtLeast(1L)

      sessionStore.saveActiveSession(uid, bwCode, sessionVer)
      Result.success(
        PhoneAuthResult(
          uid = uid,
          bwUserCode = bwCode,
          phoneNumber = phoneDisplay,
          recoveryCode = null,
          sessionVersion = sessionVer,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun resetPasswordWithRecoveryCode(
    rawPhone: String,
    recoveryCode: String,
    newPassword: String,
    confirmNewPassword: String,
  ): Result<PhoneAuthResult> {
    return try {
      val parsedPhone =
        SudanesePhoneValidator.parse(rawPhone)
          ?: throw IllegalArgumentException("يرجى إدخال رقم الهاتف المسجل بشكل صحيح.")
      require(recoveryCode.trim().length >= 6) { "يرجى إدخال رمز الاستعادة." }
      require(newPassword.length in 6..128) { "كلمة المرور الجديدة يجب أن تكون ٦ أحرف على الأقل." }
      require(newPassword == confirmNewPassword) { "كلمة المرور وتأكيدها غير متطابقين." }

      val payload =
        JSONObject()
          .put("phone", parsedPhone.canonical)
          .put("recoveryCode", recoveryCode.trim())
          .put("newPassword", newPassword)

      val res = callFunction("resetPasswordWithRecoveryCode", payload, requireAuth = false)
      val customToken = res.optString("customToken")
      require(customToken.isNotBlank()) { "تمت إعادة التعيين ولكن تعذر تسجيل الدخول التلقائي." }

      auth.signInWithCustomToken(customToken).await()
      val uid = res.optString("uid").ifBlank { auth.currentUser?.uid.orEmpty() }
      val sessionVer = res.optLong("sessionVersion", 1L).coerceAtLeast(1L)
      val nextRecoveryCode = res.optString("newRecoveryCode").takeIf { it.isNotBlank() }

      sessionStore.saveActiveSession(uid, "", sessionVer)
      Result.success(
        PhoneAuthResult(
          uid = uid,
          bwUserCode = "",
          phoneNumber = parsedPhone.display,
          recoveryCode = nextRecoveryCode,
          sessionVersion = sessionVer,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun requestAdminRecovery(rawPhone: String, note: String): Result<String> {
    return try {
      val parsedPhone =
        SudanesePhoneValidator.parse(rawPhone)
          ?: throw IllegalArgumentException("يرجى إدخال رقم الهاتف المسجل.")
      val payload =
        JSONObject()
          .put("phone", parsedPhone.canonical)
          .put("note", note.trim().take(240))
      val res = callFunction("requestAdminRecovery", payload, requireAuth = false)
      val msg =
        res.optString("message").ifBlank {
          "تم تسجيل طلب الاستعادة. تواصل مع الإدارة عبر واتساب 0964499266."
        }
      Result.success(msg)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun changePassword(
    currentPassword: String,
    newPassword: String,
    confirmNewPassword: String,
  ): Result<String?> {
    return try {
      require(newPassword.length in 6..128) { "كلمة المرور الجديدة يجب أن تكون ٦ أحرف على الأقل." }
      require(newPassword == confirmNewPassword) { "كلمة المرور وتأكيدها غير متطابقين." }

      val payload =
        JSONObject()
          .put("currentPassword", currentPassword)
          .put("newPassword", newPassword)
      val res = callFunction("changePassword", payload, requireAuth = true)
      val customToken = res.optString("customToken")
      if (customToken.isNotBlank()) {
        auth.signInWithCustomToken(customToken).await()
      }
      val uid = auth.currentUser?.uid.orEmpty()
      val sessionVer = res.optLong("sessionVersion", 1L).coerceAtLeast(1L)
      if (uid.isNotBlank()) {
        sessionStore.saveActiveSession(uid, "", sessionVer)
      }
      val recoveryCode = res.optString("recoveryCode").takeIf { it.isNotBlank() && it != "null" }
      Result.success(recoveryCode)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun rotateRecoveryCode(currentPassword: String): Result<String> {
    return try {
      val payload = JSONObject().put("currentPassword", currentPassword)
      val res = callFunction("rotateRecoveryCode", payload, requireAuth = true)
      val code = res.optString("recoveryCode")
      require(code.isNotBlank()) { "تعذر إصدار رمز استعادة جديد." }
      Result.success(code)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun completeGoogleProfile(
    fullName: String,
    rawPhone: String,
    vehicleType: String,
    optionalPassword: String,
    confirmPassword: String,
  ): Result<PhoneAuthResult> {
    return try {
      val cleanName = fullName.trim()
      require(cleanName.length in 2..60) { "يرجى إدخال الاسم الكامل." }
      val parsedPhone =
        SudanesePhoneValidator.parse(rawPhone)
          ?: throw IllegalArgumentException("يرجى إدخال رقم هاتف سوداني صحيح.")
      val cleanVehicle = vehicleType.trim()
      require(cleanVehicle.length in 2..60) { "يرجى اختيار نوع المركبة." }
      if (optionalPassword.isNotBlank()) {
        require(optionalPassword.length in 6..128) { "كلمة المرور يجب أن تكون ٦ أحرف على الأقل." }
        require(optionalPassword == confirmPassword) { "كلمتا المرور غير متطابقتين." }
      }

      val payload =
        JSONObject()
          .put("displayName", cleanName)
          .put("phone", parsedPhone.canonical)
          .put("vehicleType", cleanVehicle)
          .put("password", optionalPassword)

      val res = callFunction("completeGoogleProfile", payload, requireAuth = true)
      val uid = auth.currentUser?.uid.orEmpty()
      val bwCode = res.optString("bwUserCode")
      val recoveryCode =
        res.optString("recoveryCode").takeIf { it.isNotBlank() && it != "null" }
      val sessionVer = res.optLong("sessionVersion", 1L).coerceAtLeast(1L)

      if (uid.isNotBlank()) {
        sessionStore.saveActiveSession(uid, bwCode, sessionVer)
      }
      Result.success(
        PhoneAuthResult(
          uid = uid,
          bwUserCode = bwCode,
          phoneNumber = parsedPhone.display,
          recoveryCode = recoveryCode,
          sessionVersion = sessionVer,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun requestAccountDeletion(
    currentPassword: String,
    confirmationText: String,
  ): Result<Unit> {
    return try {
      val payload =
        JSONObject()
          .put("password", currentPassword)
          .put("confirmationText", confirmationText.trim())
      callFunction("requestAccountDeletion", payload, requireAuth = true)
      sessionStore.markExplicitSignOut()
      auth.signOut()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private suspend fun callFunction(
    name: String,
    data: JSONObject,
    requireAuth: Boolean,
  ): JSONObject {
    val user = auth.currentUser
    if (requireAuth && user == null) {
      throw IllegalStateException("يجب تسجيل الدخول أولاً.")
    }
    val idToken = user?.getIdToken(false)?.await()?.token.orEmpty()
    val appCheckToken =
      runCatching { FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token }
        .getOrDefault("")
    val projectId = FirebaseApp.getInstance().options.projectId
    require(!projectId.isNullOrBlank()) { "معرّف مشروع Firebase غير متوفر." }

    val endpoint = "https://us-central1-$projectId.cloudfunctions.net/$name"
    return withContext(Dispatchers.IO) {
      val conn = URL(endpoint).openConnection() as HttpURLConnection
      try {
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = 25_000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        if (idToken.isNotBlank()) {
          conn.setRequestProperty("Authorization", "Bearer $idToken")
        }
        if (appCheckToken.isNotBlank()) {
          conn.setRequestProperty("X-Firebase-AppCheck", appCheckToken)
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
          it.write(JSONObject().put("data", data).toString())
        }
        val status = conn.responseCode
        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
        if (status == HttpURLConnection.HTTP_NOT_FOUND) {
          throw IllegalStateException(
            "خدمة المصادقة على الخادم ($name) غير منشورة بعد عبر Firebase Functions."
          )
        }
        if (status !in 200..299) {
          val msg =
            runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }
              .getOrNull()
              ?.takeIf { it.isNotBlank() } ?: "تعذر إتمام الطلب ($status)"
          throw IllegalStateException(msg)
        }
        val parsed = JSONObject(raw)
        parsed.optJSONObject("result") ?: parsed.optJSONObject("data") ?: JSONObject()
      } catch (e: java.io.IOException) {
        throw IllegalStateException(
          "تعذر الاتصال بالخادم ($name). تحقق من اتصال الإنترنت ومن نشر دوال Firebase."
        )
      } finally {
        conn.disconnect()
      }
    }
  }
}
