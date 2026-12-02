package com.example.data.notifications

import android.content.Context
import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.FollowedStation
import com.example.data.model.Station
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NotificationRepository(
  private val db: FirebaseFirestore,
  private val context: Context,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  init {
    NotificationChannels.ensureCreated(context.applicationContext)
  }

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")
  }

  suspend fun syncFcmToken(): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.success(Unit)
    val path = "users/$uid/fcm_tokens"
    return try {
      val token = Firebase.messaging.token.await()
      if (token.isNotBlank()) {
        val docId = NotificationChannels.hashToken(token)
        db.collection("users")
          .document(uid)
          .collection("fcm_tokens")
          .document(docId)
          .set(
            mapOf(
              "token" to token,
              "platform" to "android",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "FCM token sync deferred or unavailable", e)
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeFollowedStations(userId: String): Flow<List<FollowedStation>> = flow {
    val uid = requireUserId()
    val path = "users/$userId/followed_stations"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("followed_stations")
        .snapshots()
        .map { snap ->
          snap
            .toObjects(FollowedStation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.stationName }
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  fun observeNotifications(userId: String, limitCount: Long = 40L): Flow<List<AppNotification>> =
    flow {
      val uid = requireUserId()
      val path = "notifications"
      emitAll(
        db.collection(path)
          .whereEqualTo("userId", userId)
          .limit(limitCount)
          .snapshots()
          .map { snap ->
            snap
              .toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
          }
          .catch { err ->
            logStreamErrorIfActive(err, uid, OperationType.LIST, path)
            throw err
          }
      )
    }

  suspend fun toggleFollowStation(station: Station, follow: Boolean): Result<Unit> {
    val uid = requireUserId()
    val path = "users/$uid/followed_stations/${station.id}"
    return try {
      val ref =
        db.collection("users")
          .document(uid)
          .collection("followed_stations")
          .document(station.id)
      val activityRef = db.collection("users").document(uid).collection("activity").document()
      val batch = db.batch()
      if (follow) {
        batch.set(
          ref,
          mapOf(
            "stationId" to station.id,
            "stationName" to station.name.take(80),
            "cityId" to station.cityId,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.set(
          activityRef,
          mapOf(
            "userId" to uid,
            "actionType" to "FOLLOW_STATION",
            "title" to "متابعة طرمبة للإشعارات",
            "detail" to station.name.take(80),
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        batch.delete(ref)
      }
      batch.commit().await()

      runCatching {
        val topic = "station_${station.id}"
        if (follow) Firebase.messaging.subscribeToTopic(topic).await()
        else Firebase.messaging.unsubscribeFromTopic(topic).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun markNotificationRead(notificationId: String): Result<Unit> {
    val path = "notifications/$notificationId"
    return try {
      requireUserId()
      db.collection("notifications").document(notificationId).update("read", true).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  private fun logStreamErrorIfActive(
    error: Throwable,
    uid: String,
    operationType: OperationType,
    path: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }

  private companion object {
    const val TAG = "NotificationRepo"
  }
}
