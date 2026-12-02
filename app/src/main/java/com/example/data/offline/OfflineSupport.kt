package com.example.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PendingOfflineReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.offlineDataStore by preferencesDataStore(name = "benzene_offline_queue")

class NetworkConnectivityMonitor(context: Context) {
  private val appContext = context.applicationContext
  private val connectivityManager =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private val callback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _isOnline.value = checkCurrentlyOnline()
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        _isOnline.value =
          networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
      }

      override fun onLost(network: Network) {
        _isOnline.value = checkCurrentlyOnline()
      }
    }

  init {
    runCatching {
      val request =
        NetworkRequest.Builder()
          .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
          .build()
      connectivityManager.registerNetworkCallback(request, callback)
    }
  }

  fun unregister() {
    runCatching { connectivityManager.unregisterNetworkCallback(callback) }
  }

  private fun checkCurrentlyOnline(): Boolean {
    val network = connectivityManager.activeNetwork ?: return false
    val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }
}

internal object SimpleJsonCodec {
  fun encodeObject(fields: Map<String, Any?>): String = buildString {
    append('{')
    var first = true
    fields.forEach { (k, v) ->
      if (!first) append(',')
      first = false
      appendQuoted(k)
      append(':')
      appendValue(v)
    }
    append('}')
  }

  fun encodeArrayOfObjects(items: List<Map<String, Any?>>): String = buildString {
    append('[')
    items.forEachIndexed { idx, obj ->
      if (idx > 0) append(',')
      append(encodeObject(obj))
    }
    append(']')
  }

  fun parseObject(raw: String): Map<String, Any?> {
    val p = Parser(raw)
    p.skipWs()
    return p.readObject()
  }

  fun parseArrayOfObjects(raw: String): List<Map<String, Any?>> {
    val p = Parser(raw)
    p.skipWs()
    p.expect('[')
    p.skipWs()
    val result = mutableListOf<Map<String, Any?>>()
    if (p.peek() == ']') {
      p.next()
      return result
    }
    while (true) {
      p.skipWs()
      result.add(p.readObject())
      p.skipWs()
      when (p.peek()) {
        ',' -> p.next()
        ']' -> {
          p.next()
          return result
        }
        else -> error("Expected ',' or ']'")
      }
    }
  }

  private fun StringBuilder.appendQuoted(text: String) {
    append('"')
    for (ch in text) {
      when (ch) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        '\b' -> append("\\b")
        '\u000C' -> append("\\f")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> append(ch)
      }
    }
    append('"')
  }

  private fun StringBuilder.appendValue(v: Any?) {
    when (v) {
      null -> append("null")
      is Boolean -> append(v.toString())
      is Number -> append(v.toString())
      else -> appendQuoted(v.toString())
    }
  }

  private class Parser(private val s: String) {
    private var i = 0

    fun skipWs() {
      while (i < s.length && s[i].isWhitespace()) i++
    }

    fun peek(): Char? = if (i < s.length) s[i] else null

    fun next(): Char = s[i++]

    fun expect(c: Char) {
      if (i >= s.length || s[i] != c) error("Expected '$c' at $i")
      i++
    }

    fun readObject(): Map<String, Any?> {
      expect('{')
      skipWs()
      val map = LinkedHashMap<String, Any?>()
      if (peek() == '}') {
        next()
        return map
      }
      while (true) {
        skipWs()
        val key = readString()
        skipWs()
        expect(':')
        skipWs()
        val value = readValue()
        map[key] = value
        skipWs()
        when (peek()) {
          ',' -> next()
          '}' -> {
            next()
            return map
          }
          else -> error("Expected ',' or '}' at $i")
        }
      }
    }

    private fun readValue(): Any? {
      skipWs()
      return when (peek()) {
        '"' -> readString()
        't' -> {
          expectLiteral("true")
          true
        }
        'f' -> {
          expectLiteral("false")
          false
        }
        'n' -> {
          expectLiteral("null")
          null
        }
        else -> readNumber()
      }
    }

    private fun readString(): String {
      expect('"')
      val sb = StringBuilder()
      while (i < s.length) {
        val ch = next()
        when (ch) {
          '"' -> return sb.toString()
          '\\' -> {
            val esc = next()
            when (esc) {
              '"', '\\', '/' -> sb.append(esc)
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                val hex = s.substring(i, i + 4)
                i += 4
                sb.append(hex.toInt(16).toChar())
              }
              else -> sb.append(esc)
            }
          }
          else -> sb.append(ch)
        }
      }
      error("Unterminated string")
    }

    private fun expectLiteral(lit: String) {
      if (!s.startsWith(lit, i)) error("Expected $lit at $i")
      i += lit.length
    }

    private fun readNumber(): Number {
      val start = i
      if (peek() == '-') i++
      while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' || s[i] == '+' || s[i] == '-')) {
        i++
      }
      val raw = s.substring(start, i)
      return raw.toLongOrNull() ?: raw.toDouble()
    }
  }
}

object OfflineQueueCodec {
  fun encode(items: List<PendingOfflineReport>): String {
    val objects =
      items.map { item ->
        linkedMapOf<String, Any?>(
          "localId" to item.localId,
          "stationId" to item.stationId,
          "stationName" to item.stationName,
          "cityId" to item.cityId,
          "queueStatusLabel" to item.queueStatusLabel,
          "fuelAvailable" to item.fuelAvailable,
          "createdAtMs" to item.createdAtMs,
        )
      }
    return SimpleJsonCodec.encodeArrayOfObjects(objects)
  }

  fun decode(raw: String?): List<PendingOfflineReport> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      SimpleJsonCodec.parseArrayOfObjects(raw).mapNotNull { obj ->
        val localId = (obj["localId"] as? String).orEmpty()
        val stationId = (obj["stationId"] as? String).orEmpty()
        val queueStatusLabel = (obj["queueStatusLabel"] as? String).orEmpty()
        if (localId.isBlank() || stationId.isBlank() || queueStatusLabel.isBlank()) {
          null
        } else {
          PendingOfflineReport(
            localId = localId,
            stationId = stationId,
            stationName = (obj["stationName"] as? String).orEmpty(),
            cityId = (obj["cityId"] as? String).orEmpty(),
            queueStatusLabel = queueStatusLabel,
            createdAtMs = (obj["createdAtMs"] as? Number)?.toLong() ?: 0L,
            fuelAvailable = (obj["fuelAvailable"] as? Boolean) ?: true,
          )
        }
      }
    }.getOrDefault(emptyList())
  }
}

class OfflineReportQueue(context: Context) {
  private val appContext = context.applicationContext

  val pendingReports: Flow<List<PendingOfflineReport>> =
    appContext.offlineDataStore.data.map { prefs ->
      OfflineQueueCodec.decode(prefs[KEY_PENDING_REPORTS])
    }

  suspend fun enqueue(report: PendingOfflineReport) {
    appContext.offlineDataStore.edit { prefs ->
      val current = OfflineQueueCodec.decode(prefs[KEY_PENDING_REPORTS])
      if (current.none { it.localId == report.localId }) {
        val updated = (current + report).takeLast(20)
        prefs[KEY_PENDING_REPORTS] = OfflineQueueCodec.encode(updated)
      }
    }
  }

  suspend fun remove(localId: String) {
    appContext.offlineDataStore.edit { prefs ->
      val current = OfflineQueueCodec.decode(prefs[KEY_PENDING_REPORTS])
      val updated = current.filterNot { it.localId == localId }
      prefs[KEY_PENDING_REPORTS] = OfflineQueueCodec.encode(updated)
    }
  }

  suspend fun clearAll() {
    appContext.offlineDataStore.edit { prefs ->
      prefs.remove(KEY_PENDING_REPORTS)
    }
  }

  private companion object {
    val KEY_PENDING_REPORTS = stringPreferencesKey("pending_reports_json")
  }
}
