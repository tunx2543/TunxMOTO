package com.example.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class PredictedFault(
    val partName: String,
    val hotspotId: String,
    val probabilityPct: Int,
    val severity: String,
    val reasoningTh: String,
    val checkStepsTh: List<String>,
    val estimatedCostThb: String,
    val searchQuery: String
)

data class AiFaultDiagnosisResult(
    val summaryTh: String,
    val urgencyLevel: String,
    val modelUsed: String,
    val predictions: List<PredictedFault>,
    val immediateSafetyNoteTh: String,
    val generatedAtMs: Long = System.currentTimeMillis()
)

sealed interface AiFaultUiState {
    data object Idle : AiFaultUiState
    data class Loading(val statusTh: String) : AiFaultUiState
    data class Success(val result: AiFaultDiagnosisResult) : AiFaultUiState
    data class Error(val messageTh: String) : AiFaultUiState
}

/**
 * Pinpoint motorcycle fault predictor backed by Firebase AI Logic.
 * Primary: gemini-4-hydrogen (ThinkingLevel.LOW, 25s timeout)
 * Fallback (transient errors only): gemini-3.5-flash-lite (ThinkingLevel.MINIMAL, 35s timeout)
 */
class AiFaultDiagnosisRepository {

    private val primaryModelName = "gemini-4-hydrogen"
    private val fallbackModelName = "gemini-3.5-flash-lite"

    private val responseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summaryTh" to Schema.string("สรุปการวินิจฉัยเบื้องต้นภาษาไทยกระชับ 2-3 ประโยค"),
                "urgencyLevel" to Schema.enumeration(
                    values = listOf("LOW", "MEDIUM", "HIGH", "CRITICAL"),
                    description = "ระดับความเร่งด่วนในการนำรถเข้าตรวจเช็ค"
                ),
                "immediateSafetyNoteTh" to Schema.string("คำแนะนำความปลอดภัยเร่งด่วนสำหรับผู้ขี่ภาษาไทย"),
                "predictions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "partName" to Schema.string("ชื่อชิ้นส่วนหรือระบบที่คาดว่าเสียเป็นภาษาไทย"),
                            "hotspotId" to Schema.enumeration(
                                values = XrayHotspots.ALL_IDS,
                                description = "รหัสตำแหน่งบนภาพ X-Ray รถมอเตอร์ไซค์"
                            ),
                            "probabilityPct" to Schema.integer("โอกาสความเป็นไปได้เป็นเปอร์เซ็นต์ 5-99"),
                            "severity" to Schema.enumeration(
                                values = listOf("LOW", "MEDIUM", "HIGH", "CRITICAL"),
                                description = "ความรุนแรงของจุดเสียนี้"
                            ),
                            "reasoningTh" to Schema.string("เหตุผลเชิงลึกทางช่างเชื่อมโยงอาการและข้อมูล OBD/เซ็นเซอร์"),
                            "checkStepsTh" to Schema.array(
                                items = Schema.string("ขั้นตอนตรวจสอบหน้างานสั้นๆ ที่ทำได้จริง"),
                                description = "3-4 ขั้นตอนเช็คอาการจริง"
                            ),
                            "estimatedCostThb" to Schema.string("ช่วงราคาอะไหล่และค่าแรงโดยประมาณในไทย เช่น 350–900 บาท"),
                            "searchQuery" to Schema.string("คำค้นหา Google ภาษาไทยหรืออังกฤษสำหรับดูข้อมูลเชิงลึกและวิธีซ่อม")
                        )
                    ),
                    description = "รายการจุดเสียที่คาดการณ์ 3-5 จุด เรียงจากความน่าจะเป็นสูงสุดลงต่ำสุด"
                )
            )
        )
    }

    private fun buildModel(modelName: String, thinkingLevel: ThinkingLevel) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = responseSchema
                responseModalities = listOf(ResponseModality.TEXT)
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
            systemInstruction = content {
                text(
                    """
                    คุณคือช่างวิเคราะห์ระบบหัวฉีดและเครื่องยนต์รถมอเตอร์ไซค์ระดับมาสเตอร์ในประเทศไทย (เชี่ยวชาญ Honda PCX 150/160, Click, Wave 110i/125i, Forza, ADV และ Yamaha Aerox/NMAX)
                    หน้าที่ของคุณคือวิเคราะห์อาการเสียร่วมกับข้อมูลจริงจาก OBD2 / K-Line / TPS Sweep / Battery Test / Freeze Frame (หากมี)
                    กฎสำคัญ:
                    1. ระบุเฉพาะ hotspotId จากรายการที่กำหนดใน schema เท่านั้น
                    2. หากข้อมูลเซ็นเซอร์เป็น "ไม่มีข้อมูล" ให้วิเคราะห์อย่างซื่อสัตย์จากอาการที่ผู้ใช้เล่าและระบุในขั้นตอนตรวจสอบว่าควรเช็คค่าใดเพิ่ม ห้ามแต่งค่าเซ็นเซอร์ปลอม
                    3. แนะนำราคาอะไหล่/ค่าแรงเป็นหน่วยบาทที่สมจริงสำหรับร้านซ่อมและศูนย์บริการในประเทศไทย
                    4. ส่งออกเป็น JSON ตาม schema ที่กำหนดเท่านั้น
                    """.trimIndent()
                )
            }
        )

    private val primaryModel by lazy { buildModel(primaryModelName, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { buildModel(fallbackModelName, ThinkingLevel.MINIMAL) }

    suspend fun diagnose(
        diagnosticContextPrompt: String,
        onStatus: (String) -> Unit
    ): Result<AiFaultDiagnosisResult> {
        val promptContent = content { text(diagnosticContextPrompt) }
        onStatus("กำลังวิเคราะห์อาการเชิงลึกด้วย AI ($primaryModelName)...")
        val primaryAttempt = runCatching {
            withTimeout(25_000L) {
                streamJson(primaryModel, promptContent)
            }
        }
        primaryAttempt.getOrNull()?.let { jsonText ->
            return parseDiagnosisJson(jsonText, primaryModelName)
        }
        val firstErr = primaryAttempt.exceptionOrNull()!!
        if (firstErr is CancellationException && firstErr !is TimeoutCancellationException) {
            throw firstErr
        }
        if (!isTransientFailure(firstErr)) {
            return Result.failure(IllegalStateException(toFriendlyThaiError(firstErr)))
        }

        onStatus("โมเดลหลักตอบช้า/ไม่ว่าง กำลังสลับใช้โมเดลสำรอง ($fallbackModelName)...")
        val fallbackAttempt = runCatching {
            withTimeout(35_000L) {
                streamJson(fallbackModel, promptContent)
            }
        }
        fallbackAttempt.getOrNull()?.let { jsonText ->
            return parseDiagnosisJson(jsonText, fallbackModelName)
        }
        val secondErr = fallbackAttempt.exceptionOrNull()!!
        if (secondErr is CancellationException && secondErr !is TimeoutCancellationException) {
            throw secondErr
        }
        return Result.failure(IllegalStateException(toFriendlyThaiError(secondErr)))
    }

    private suspend fun streamJson(
        model: com.google.firebase.ai.GenerativeModel,
        prompt: com.google.firebase.ai.type.Content
    ): String {
        val builder = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            chunk.text?.let { builder.append(it) }
        }
        val output = builder.toString().trim()
        if (output.isBlank()) {
            error("โมเดล AI ไม่ได้ส่งคำตอบกลับมา")
        }
        return output
    }

    private fun isTransientFailure(error: Throwable): Boolean {
        if (error is TimeoutCancellationException) return true
        val msg = (error.message ?: "").lowercase()
        val nonTransient = listOf(
            "app check", "appcheck", "403", "permission", "unauthorized",
            "api key", "invalid_argument", "400", "safety", "blocked"
        )
        if (nonTransient.any { it in msg }) return false
        val transient = listOf(
            "429", "503", "504", "timeout", "timed out", "overloaded",
            "unavailable", "quota", "rate limit", "resource exhausted", "deadline"
        )
        return transient.any { it in msg }
    }

    private fun toFriendlyThaiError(error: Throwable): String {
        val msg = error.message.orEmpty()
        return when {
            error is TimeoutCancellationException ->
                "เชื่อมต่อ AI นานเกินกำหนด กรุณาตรวจสอบอินเทอร์เน็ตแล้วลองใหม่"
            msg.contains("app check", ignoreCase = true) || msg.contains("403") ->
                "ระบบยืนยันตัวตน App Check ไม่ผ่าน ($msg)"
            msg.contains("429") || msg.contains("quota", ignoreCase = true) ->
                "ใช้งานเกินโควต้าชั่วคราว กรุณารอสักครู่แล้วกดวิเคราะห์อีกครั้ง"
            else -> "วิเคราะห์ด้วย AI ไม่สำเร็จ: ${msg.ifBlank { error.javaClass.simpleName }}"
        }
    }

    private fun parseDiagnosisJson(raw: String, modelUsed: String): Result<AiFaultDiagnosisResult> =
        runCatching {
            val cleaned = raw
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val root = JSONObject(cleaned)
            val predArray = root.optJSONArray("predictions") ?: JSONArray()
            val predictions = mutableListOf<PredictedFault>()
            for (i in 0 until predArray.length()) {
                val obj = predArray.optJSONObject(i) ?: continue
                val rawSpot = obj.optString("hotspotId", "engine_topend")
                val validSpot = if (rawSpot in XrayHotspots.ALL_IDS) rawSpot else "engine_topend"
                val stepsArr = obj.optJSONArray("checkStepsTh") ?: JSONArray()
                val steps = buildList {
                    for (j in 0 until stepsArr.length()) {
                        stepsArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
                predictions.add(
                    PredictedFault(
                        partName = obj.optString("partName", "ไม่ระบุชิ้นส่วน"),
                        hotspotId = validSpot,
                        probabilityPct = obj.optInt("probabilityPct", 50).coerceIn(1, 99),
                        severity = obj.optString("severity", "MEDIUM"),
                        reasoningTh = obj.optString("reasoningTh", ""),
                        checkStepsTh = steps,
                        estimatedCostThb = obj.optString("estimatedCostThb", "ไม่ระบุ"),
                        searchQuery = obj.optString("searchQuery", obj.optString("partName", ""))
                    )
                )
            }
            AiFaultDiagnosisResult(
                summaryTh = root.optString("summaryTh", ""),
                urgencyLevel = root.optString("urgencyLevel", "MEDIUM"),
                modelUsed = modelUsed,
                predictions = predictions.sortedByDescending { it.probabilityPct },
                immediateSafetyNoteTh = root.optString("immediateSafetyNoteTh", "")
            )
        }
}
