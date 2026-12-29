package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.SpeciesIdentificationResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SpeciesAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class SpeciesAiRepository {
    private val speciesSchema = Schema.obj(
        properties = mapOf(
            "commonNameEn" to Schema.string(description = "English common name"),
            "commonNameGu" to Schema.string(description = "Gujarati common name"),
            "scientificName" to Schema.string(description = "Scientific binomial name"),
            "category" to Schema.string(description = "Flora, Mammal, Bird, Reptile, Amphibian, or Insect"),
            "conservationStatus" to Schema.string(description = "IUCN status e.g. Least Concern, Endangered, Vulnerable"),
            "habitat" to Schema.string(description = "Typical Gujarat forest habitat"),
            "fieldNotesGu" to Schema.string(description = "Short helpful field identification notes in Gujarati")
        )
    )

    private fun modelConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = speciesSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = modelConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = modelConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun identifySpecies(
        queryText: String,
        bitmap: Bitmap? = null
    ): Result<SpeciesIdentificationResult> {
        return try {
            val prompt = content {
                text(
                    "You are an expert Gujarat Forest Department botanist and wildlife biologist for the Van Setu Biodiversity (PBR) Register. " +
                        "Identify the species described or photographed below accurately with bilingual Gujarati + English output. " +
                        "User observation: ${queryText.ifBlank { "Analyze the attached field photo." }}"
                )
                if (bitmap != null) {
                    image(bitmap)
                }
            }
            val rawJson = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty response."))
            }
            val json = JSONObject(rawJson)
            Result.success(
                SpeciesIdentificationResult(
                    commonNameEn = json.optString("commonNameEn", "Unknown"),
                    commonNameGu = json.optString("commonNameGu", "અજ્ઞાત"),
                    scientificName = json.optString("scientificName", ""),
                    category = json.optString("category", "Wildlife"),
                    conservationStatus = json.optString("conservationStatus", "Data Deficient"),
                    habitat = json.optString("habitat", "Dry deciduous forest"),
                    fieldNotesGu = json.optString("fieldNotesGu", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Species identification timed out", e)
            Result.failure(Exception("AI species identification timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Species identification failed", e)
            Result.failure(e)
        }
    }
}
