package com.example.ai

import android.util.Log
import com.example.domain.engine.Formatters
import com.example.domain.model.FinancialGoal
import com.example.domain.model.GoalInvestmentTip
import com.example.domain.model.PersonalizedGoalsPlan
import com.example.domain.model.TipPriority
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
import java.time.LocalDate

class GoalsAiRepository {

    companion object {
        private const val TAG = "GoalsAiRepository"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        fun parsePlan(rawJson: String, modelUsed: String): PersonalizedGoalsPlan {
            val root = JSONObject(rawJson)
            val summary = root.optString("portfolioSummary", "").trim()
            val allocation = root.optString("allocationNote", "").trim()
            val tipsArray = root.optJSONArray("tips")
            val tips = mutableListOf<GoalInvestmentTip>()
            if (tipsArray != null) {
                for (i in 0 until tipsArray.length()) {
                    val obj = tipsArray.optJSONObject(i) ?: continue
                    val priorityRaw = obj.optString("priority", "MEDIUM").uppercase()
                    val priority = TipPriority.entries.firstOrNull { it.name == priorityRaw } ?: TipPriority.MEDIUM
                    val goalName = obj.optString("goalName", "Goal").trim()
                    val headline = obj.optString("headline", "").trim()
                    val rec = obj.optString("recommendation", "").trim()
                    val vehicle = obj.optString("suggestedVehicle", "Diversified Portfolio").trim()
                    if (headline.isNotEmpty() && rec.isNotEmpty()) {
                        tips.add(
                            GoalInvestmentTip(
                                goalName = goalName,
                                priority = priority,
                                headline = headline,
                                recommendation = rec,
                                suggestedVehicle = vehicle
                            )
                        )
                    }
                }
            }
            return PersonalizedGoalsPlan(
                portfolioSummary = summary.ifEmpty { "Personalized investment plan generated for your active goals." },
                allocationNote = allocation.ifEmpty { "Match time horizon to liquidity and risk tolerance." },
                tips = tips,
                modelUsed = modelUsed
            )
        }

        fun formatGeminiUserError(error: Throwable, fallbackMessage: String): String {
            val raw = error.localizedMessage ?: error.message.orEmpty()
            val lower = raw.lowercase()
            return when {
                "prepayment" in lower || "credits are depleted" in lower ->
                    "Gemini API prepayment credits are depleted for this project. Manage billing or add credits in Google AI Studio (https://ai.studio/projects), then tap Retry."
                "app check" in lower || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(lower) ->
                    "Gemini API authorization failed ($raw). Verify Firebase AI Logic and App Check configuration."
                else -> raw.ifBlank { fallbackMessage }
            }
        }
    }

    private val tipSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "goalName" to Schema.string("Exact name of the financial goal this tip addresses"),
                "priority" to Schema.enumeration(
                    values = listOf("HIGH", "MEDIUM", "ON_TRACK"),
                    description = "Urgency or pacing status for this goal"
                ),
                "headline" to Schema.string("Concise 5-9 word actionable investment planning headline"),
                "recommendation" to Schema.string("2-3 sentence educational tip referencing target amount, progress, and horizon"),
                "suggestedVehicle" to Schema.string("Illustrative investment/savings vehicle category matched to horizon")
            )
        )
    }

    private val responseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "portfolioSummary" to Schema.string("2-3 sentence educational synthesis across all listed goals"),
                "allocationNote" to Schema.string("1-2 sentence guidance balancing short-term liquidity vs. long-term growth"),
                "tips" to Schema.array(
                    items = tipSchema,
                    description = "Personalized investment planning tips tailored to each defined financial goal"
                )
            )
        )
    }

    private val sysInstruction by lazy {
        content {
            text(
                """
                You are a calm, fiduciary-style educational investment planner.
                Analyze the user's defined financial goals, current progress, target dates, and monthly contributions.
                Rules:
                - Tailor every tip directly to the user's exact goal names, dollar progress, remaining gap, and months to target date.
                - Match time horizons responsibly: short horizons (< 3 years, e.g., near-term House Down Payment or Emergency Fund) favor principal preservation and high-liquidity instruments (HYSAs, T-bills, money market); medium horizons (3-7 years) favor balanced/conservative mixes; long horizons (7+ years, e.g., Retirement) favor diversified equity/bond compounding and tax-advantaged accounts (401(k), Roth IRA, HSA).
                - Keep guidance strictly educational and illustrative (never guarantee returns or recommend specific ticker symbols).
                - Respond strictly using the JSON responseSchema.
                """.trimIndent()
            )
        }
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@GoalsAiRepository.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = sysInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sysInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if (
                "app check" in message ||
                "prepayment" in message ||
                "credits are depleted" in message ||
                "billing" in message ||
                NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
            ) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun buildPrompt(
        goals: List<FinancialGoal>,
        focusGoalId: String?,
        userContextNote: String
    ): String {
        val today = LocalDate.now()
        val focusGoal = goals.firstOrNull { it.id == focusGoalId }
        val goalsText = goals.joinToString("\n") { g ->
            val months = g.monthsRemaining(today)
            val pace = g.requiredMonthlyPace(today)
            "- ${g.name} [${g.category.label}]: Current ${Formatters.money(g.currentAmount)} / Target ${Formatters.money(g.targetAmount)} " +
                "(${Formatters.pct(g.progressPercent, 1)} funded, Remaining ${Formatters.money(g.remainingAmount)}), " +
                "Target Date ${g.targetDate} (~$months months left), Planned Monthly Contribution ${Formatters.money(g.monthlyContribution)}/mo, " +
                "Required Linear Pace ${Formatters.money(pace)}/mo" +
                if (g.notes.isNotBlank()) ", Notes: ${g.notes}" else ""
        }

        val focusInstruction = if (focusGoal != null) {
            "Focus primarily on '${focusGoal.name}', while keeping the rest of the household goals in context."
        } else {
            "Provide one tailored investment planning tip for each defined goal above, prioritized by urgency and horizon."
        }

        val extraNote = if (userContextNote.isNotBlank()) "\nUser planning question/context: $userContextNote" else ""

        return """
            Today's date: $today
            Defined Financial Goals (${goals.size}):
            $goalsText

            $focusInstruction$extraNote
        """.trimIndent()
    }

    suspend fun generateInvestmentTips(
        goals: List<FinancialGoal>,
        focusGoalId: String? = null,
        userContextNote: String = "",
        onFirstChunk: () -> Unit,
        onStreamProgress: (Int) -> Unit
    ): PersonalizedGoalsPlan {
        val prompt = buildPrompt(goals, focusGoalId, userContextNote)

        suspend fun executeOn(model: GenerativeModel, modelName: String): PersonalizedGoalsPlan {
            val buffer = StringBuilder()
            var emittedTextYet = false
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!emittedTextYet) {
                        emittedTextYet = true
                        onFirstChunk()
                    }
                    buffer.append(delta)
                    onStreamProgress(buffer.length)
                }
            }
            val raw = buffer.toString()
            if (raw.isBlank()) {
                throw IllegalStateException("Model $modelName returned an empty response.")
            }
            return parsePlan(raw, modelName)
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                executeOn(primaryModel, PRIMARY_MODEL)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            executeOn(fallbackModel, FALLBACK_MODEL)
        }
    }
}
