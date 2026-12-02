package com.example.data.admin

import android.util.Log
import com.example.data.model.AiModerationAssessment
import com.example.data.model.FuelReport
import com.example.data.model.ReportFlag
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class GeminiModerationService {
  private val schema =
    Schema.obj(
      properties =
        mapOf(
          "riskLevel" to
            Schema.enumeration(
              values = listOf("LOW", "MEDIUM", "HIGH"),
              description = "Risk level of misinformation or abuse",
            ),
          "detectedCategory" to
            Schema.enumeration(
              values =
                listOf(
                  "MISINFORMATION",
                  "PROFANITY",
                  "HARASSMENT",
                  "THREAT",
                  "SPAM",
                  "ABUSE",
                ),
              description = "Most likely moderation category",
            ),
          "confidencePercent" to
            Schema.integer(description = "Confidence score between 0 and 100"),
          "reasoningAr" to
            Schema.string(
              description =
                "Short concise Arabic explanation for the human admin reviewing this report/flag"
            ),
          "recommendedAction" to
            Schema.enumeration(
              values = listOf("KEEP_VISIBLE", "REQUEST_REVIEW", "HIDE_REPORT"),
              description =
                "Advisory recommendation for the human administrator only. Never auto-ban users.",
            ),
        )
    )

  private val model by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.8-flash",
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = schema
        },
    )
  }

  suspend fun assessFlaggedContent(
    flag: ReportFlag,
    report: FuelReport?,
  ): Result<AiModerationAssessment> {
    val prompt =
      buildString {
        appendLine("أنت مساعد تحليل ومراجعة للإدارة في تطبيق مجتمعي لمعرفة توفر البنزين في السودان (البنزين وين؟).")
        appendLine("مهمتك تقديم تقييم استشاري أولي فقط لمدير التطبيق البشري.")
        appendLine("ملاحظة صارمة: لا يُسمح مطلقاً بحظر المستخدمين تلقائياً دون مراجعة المدير البشري.")
        appendLine()
        appendLine("بيانات البلاغ:")
        appendLine("- التصنيف المختار من المبلّغ: ${flag.categoryEnum.labelAr} (${flag.category})")
        appendLine("- سبب البلاغ: ${flag.reason}")
        appendLine("- اسم المبلّغ: ${flag.reporterName}")
        if (report != null) {
          appendLine("بيانات التقرير المبلغ عنه:")
          appendLine("- الطرمبة: ${report.stationName}")
          appendLine("- حالة الصف: ${report.queueStatusLabel}")
          appendLine("- الناشر: ${report.authorName} (${report.authorBwId})")
          appendLine("- عدد البلاغات على التقرير: ${report.flagsCount}")
          appendLine("- الحالة الحالية للتقرير: ${report.moderationStatus}")
        } else {
          appendLine("- التقرير الأصلي غير محمّل أو مخفي.")
        }
        appendLine()
        appendLine("قدّم تحليلاً مختصراً بالعربية يساعد المدير على اتخاذ القرار.")
      }

    return try {
      val response = withTimeout(60_000L) { model.generateContent(prompt) }
      val rawJson =
        response.text?.takeIf { it.isNotBlank() }
          ?: throw IllegalStateException("لم يُرجع نموذج Gemini أي نتيجة.")
      val json = JSONObject(rawJson)
      val assessment =
        AiModerationAssessment(
          riskLevel = json.optString("riskLevel", "MEDIUM"),
          detectedCategory = json.optString("detectedCategory", flag.category),
          confidencePercent = json.optInt("confidencePercent", 50).coerceIn(0, 100),
          reasoningAr =
            json.optString("reasoningAr").ifBlank { "يحتاج هذا البلاغ إلى مراجعة يدوية من الإدارة." },
          recommendedAction = json.optString("recommendedAction", "REQUEST_REVIEW"),
        )
      Result.success(assessment)
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Gemini moderation timed out", e)
      Result.failure(
        IllegalStateException("انتهت مهلة تحليل Gemini (60 ثانية). يرجى المحاولة مرة أخرى.")
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Gemini moderation assessment failed", e)
      Result.failure(
        IllegalStateException(
          "تعذر تحليل البلاغ عبر Gemini: ${e.localizedMessage ?: "خطأ غير متوقع"}"
        )
      )
    }
  }

  private companion object {
    const val TAG = "GeminiModeration"
  }
}
