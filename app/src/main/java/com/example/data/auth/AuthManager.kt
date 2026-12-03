package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

private fun googleWebClientId(context: Context): String? {
  val resourceId =
    context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
  if (resourceId == 0) return null
  return runCatching { context.getString(resourceId).takeIf { it.isNotBlank() } }.getOrNull()
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onUnauthenticated: () -> Unit,
  scope: CoroutineScope,
  sessionStore: SecureSessionStore? = null,
) {
  scope.launch {
    val currentUser = Firebase.auth.currentUser
    if (currentUser != null) {
      if (sessionStore != null) {
        val existing = sessionStore.currentSession()
        if (existing == null || existing.uid != currentUser.uid) {
          sessionStore.saveActiveSession(currentUser.uid, existing?.bwUserCode.orEmpty(), 1L)
        }
      }
      onAuthSuccess()
      return@launch
    }
    if (sessionStore != null && sessionStore.isExplicitSignOut()) {
      onUnauthenticated()
      return@launch
    }
    val clientId = googleWebClientId(context)
    if (clientId.isNullOrBlank()) {
      onUnauthenticated()
      return@launch
    }
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    try {
      val cred = credentialManager.getCredential(context, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val result =
          Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        result.user?.uid?.let { uid ->
          sessionStore?.saveActiveSession(uid, "", 1L)
        }
        onAuthSuccess()
      } else {
        onUnauthenticated()
      }
    } catch (_: Exception) {
      onUnauthenticated()
    }
  }
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {},
  sessionStore: SecureSessionStore? = null,
) {
  val clientId = googleWebClientId(context)
  if (clientId.isNullOrBlank()) {
    onAuthError("إعدادات تسجيل الدخول بحساب Google غير مكتملة في Firebase.")
    return
  }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
  scope.launch {
    try {
      val activityContext = context as? Activity ?: context
      val cred = credentialManager.getCredential(activityContext, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val res =
          Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        res.user?.uid?.let { uid ->
          sessionStore?.saveActiveSession(uid, "", 1L)
        }
        onAuthSuccess()
      } else {
        onAuthError("نوع بيانات الاعتماد غير متوقع.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: Exception) {
      Log.e(TAG, "Google Sign-In failed", e)
      onAuthError(e.localizedMessage ?: "تعذر تسجيل الدخول بحساب Google. حاول مرة أخرى.")
    }
  }
}

fun linkGoogleAccount(
  context: Context,
  credentialManager: CredentialManager,
  onSuccess: () -> Unit,
  onError: (String) -> Unit,
  scope: CoroutineScope,
  onCancelled: () -> Unit = {},
) {
  val currentUser = Firebase.auth.currentUser
  if (currentUser == null) {
    onError("يجب تسجيل الدخول أولاً قبل ربط حساب Google.")
    return
  }
  val clientId = googleWebClientId(context)
  if (clientId.isNullOrBlank()) {
    onError("إعدادات ربط حساب Google غير مكتملة في Firebase.")
    return
  }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
  scope.launch {
    try {
      val activityContext = context as? Activity ?: context
      val cred = credentialManager.getCredential(activityContext, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        currentUser.linkWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onSuccess()
      } else {
        onError("نوع بيانات الاعتماد غير متوقع.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "Google account linking cancelled: ${e.message}", e)
      onCancelled()
    } catch (e: Exception) {
      Log.e(TAG, "Google account linking failed", e)
      onError(e.localizedMessage ?: "تعذر ربط حساب Google. قد يكون مرتبطاً بحساب آخر.")
    }
  }
}

fun signOut(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  sessionStore: SecureSessionStore? = null,
  onSignOutComplete: () -> Unit = {},
) {
  scope.launch {
    withContext(NonCancellable) {
      try {
        sessionStore?.markExplicitSignOut()
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w(TAG, "Failed to clear credential state: ${e.message}")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}
