package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "GeminiAiService"

enum class AdvisorModelMode(
    val modelId: String,
    val displayTitle: String,
    val shortBadge: String,
    val highThinking: Boolean = false
) {
    FAST(
        modelId = "gemini-3.1-flash-lite",
        displayTitle = "Fast Lite",
        shortBadge = "เร็วพิเศษ"
    ),
    GENERAL(
        modelId = "gemini-4-hydrogen",
        displayTitle = "4 Hydrogen",
        shortBadge = "ทั่วไป"
    ),
    INTERACTIVE(
        modelId = "gemini-4-neon",
        displayTitle = "4 Neon",
        shortBadge = "ซับซ้อน"
    ),
    HIGH_THINKING(
        modelId = "gemini-4-carbon",
        displayTitle = "4 Carbon High Thinking",
        shortBadge = "คิดเชิงลึก",
        highThinking = true
    )
}

data class AiGenerationMeterResult(
    val text: String,
    val modelId: String,
    val inputTokens: Long,
    val outputTokens: Long,
    val totalTokens: Long,
    val latencyMs: Long
)

data class ChatTurn(
    val role: String, // "user" or "model"
    val text: String
)

class GeminiAiService {

    private val systemPrompt = content {
        text(
            """
            คุณคือผู้เชี่ยวชาญด้าน Gemini API FinOps, การบริหารโควตา Token และการวิเคราะห์ค่าใช้จ่าย AI ประจำแอป Gemini Pulse
            บทบาทของคุณ:
            1. วิเคราะห์สถิติการใช้งาน Token, ปริมาณคำขอ API และค่าใช้จ่ายของแต่ละบัญชีที่ผู้ใช้ส่งมาให้เป็นบริบท
            2. แนะนำวิธีลดค่าใช้จ่าย API อย่างเป็นรูปธรรม เช่น การเลือกโมเดลให้เหมาะกับงาน (เช่น ใช้ gemini-3.1-flash-lite สำหรับงานเร็ว, gemini-4-hydrogen สำหรับงานทั่วไป, gemini-4-neon สำหรับงานซับซ้อน, และ gemini-4-carbon High Thinking สำหรับการวิเคราะห์เชิงลึก) การทำ prompt caching และการจัดสรรโควตาระหว่างหลายบัญชี
            3. ตอบกลับเป็นภาษาไทยที่กระชับ ชัดเจน อ่านง่าย มีตัวเลขและข้อเสนอแนะที่นำไปใช้ได้จริงทันที
            """.trimIndent()
        )
    }

    private val fastModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AdvisorModelMode.FAST.modelId,
            systemInstruction = systemPrompt
        )
    }

    private val generalModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AdvisorModelMode.GENERAL.modelId,
            systemInstruction = systemPrompt
        )
    }

    private val interactiveModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AdvisorModelMode.INTERACTIVE.modelId,
            systemInstruction = systemPrompt
        )
    }

    // High Thinking Mode strictly uses gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens
    private val highThinkingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AdvisorModelMode.HIGH_THINKING.modelId,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private fun modelFor(mode: AdvisorModelMode): GenerativeModel = when (mode) {
        AdvisorModelMode.FAST -> fastModel
        AdvisorModelMode.GENERAL -> generalModel
        AdvisorModelMode.INTERACTIVE -> interactiveModel
        AdvisorModelMode.HIGH_THINKING -> highThinkingModel
    }

    suspend fun streamAdvisorReply(
        mode: AdvisorModelMode,
        history: List<ChatTurn>,
        liveContextSummary: String,
        userMessage: String,
        onChunk: (String) -> Unit
    ): Result<AiGenerationMeterResult> {
        val startedAt = System.currentTimeMillis()
        val accumulated = StringBuilder()
        var promptTokens = 0L
        var candidateTokens = 0L
        var totalTokens = 0L

        return try {
            val chatHistory: List<Content> = history.takeLast(14).map { turn ->
                content(role = turn.role) { text(turn.text) }
            }
            val chat = modelFor(mode).startChat(history = chatHistory)
            val promptWithContext = buildString {
                if (liveContextSummary.isNotBlank()) {
                    appendLine("[ข้อมูลการใช้งานปัจจุบันแบบเรียลไทม์จากทุกบัญชีของผู้ใช้]")
                    appendLine(liveContextSummary)
                    appendLine()
                }
                append("คำถามผู้ใช้: ")
                append(userMessage)
            }

            withTimeout(60_000L) {
                chat.sendMessageStream(promptWithContext).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        onChunk(accumulated.toString())
                    }
                    chunk.usageMetadata?.let { meta ->
                        val pCount = meta.promptTokenCount
                        if (pCount > 0) promptTokens = pCount.toLong()
                        val cCount = meta.candidatesTokenCount ?: 0
                        if (cCount > 0) candidateTokens = cCount.toLong()
                        val tCount = meta.totalTokenCount
                        if (tCount > 0) totalTokens = tCount.toLong()
                    }
                }
            }

            val finalText = accumulated.toString().trim()
            if (finalText.isBlank()) {
                return Result.failure(IllegalStateException("โมเดลไม่ส่งข้อความตอบกลับ กรุณาลองใหม่"))
            }

            val latency = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            if (promptTokens == 0L) {
                val historyText = history.takeLast(14).joinToString("\n") { it.text }
                promptTokens = estimateTokens(historyText + "\n" + promptWithContext).coerceAtLeast(16L)
            }
            if (candidateTokens == 0L) {
                candidateTokens = estimateTokens(finalText).coerceAtLeast(16L)
            }
            totalTokens = if (totalTokens == 0L) {
                promptTokens + candidateTokens
            } else {
                totalTokens.coerceAtLeast(promptTokens + candidateTokens)
            }

            Result.success(
                AiGenerationMeterResult(
                    text = finalText,
                    modelId = mode.modelId,
                    inputTokens = promptTokens,
                    outputTokens = candidateTokens,
                    totalTokens = totalTokens,
                    latencyMs = latency
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Streaming response timed out for ${mode.modelId}", e)
            Result.failure(
                IllegalStateException("การเชื่อมต่อ Gemini ใช้เวลานานเกิน 60 วินาที กรุณาลองใหม่อีกครั้ง")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Gemini streaming failed for ${mode.modelId}", e)
            Result.failure(e)
        }
    }

    suspend fun runMeteredApiProbe(
        mode: AdvisorModelMode,
        prompt: String
    ): Result<AiGenerationMeterResult> {
        val startedAt = System.currentTimeMillis()
        return try {
            val response = withTimeout(60_000L) {
                modelFor(mode).generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) {
                return Result.failure(IllegalStateException("โมเดลตอบกลับค่าว่าง"))
            }
            val latency = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val meta = response.usageMetadata
            val inputTokens = (meta?.promptTokenCount?.toLong() ?: 0L)
                .takeIf { it > 0L } ?: estimateTokens(prompt).coerceAtLeast(12L)
            val outputTokens = (meta?.candidatesTokenCount?.toLong() ?: 0L)
                .takeIf { it > 0L } ?: estimateTokens(text).coerceAtLeast(12L)
            val totalTokens = ((meta?.totalTokenCount?.toLong() ?: 0L)
                .takeIf { it > 0L } ?: (inputTokens + outputTokens))
                .coerceAtLeast(inputTokens + outputTokens)

            Result.success(
                AiGenerationMeterResult(
                    text = text,
                    modelId = mode.modelId,
                    inputTokens = inputTokens,
                    outputTokens = outputTokens,
                    totalTokens = totalTokens,
                    latencyMs = latency
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "API probe timed out for ${mode.modelId}", e)
            Result.failure(
                IllegalStateException("การทดสอบ Gemini API หมดเวลา (60 วินาที) กรุณาลองใหม่")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "API probe failed for ${mode.modelId}", e)
            Result.failure(e)
        }
    }

    /**
     * Fallback token estimator when usageMetadata is absent.
     * Thai / non-ASCII scripts average ~1.5 chars per token, while ASCII averages ~4 chars per token.
     */
    private fun estimateTokens(text: String): Long {
        if (text.isBlank()) return 0L
        var asciiChars = 0L
        var nonAsciiChars = 0L
        for (ch in text) {
            if (ch.code < 128) asciiChars++ else nonAsciiChars++
        }
        return (asciiChars / 4L) + ((nonAsciiChars * 2L) / 3L)
    }
}
