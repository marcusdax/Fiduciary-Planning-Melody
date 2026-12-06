package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

class FiduciaryAiRepository {

    companion object {
        private const val TAG = "FiduciaryAiRepo"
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

        fun parseAgentResponse(rawJson: String): ParsedAgentReply {
            val root = JSONObject(rawJson)
            val reply = root.optString("reply", "").trim()
            val teachingPoint = root.optString("teachingPoint", "").trim().takeIf { it.isNotEmpty() }
            val actionsJson = root.optJSONArray("actions")
            val actions = mutableListOf<AgentActionCommand>()
            if (actionsJson != null) {
                for (i in 0 until actionsJson.length()) {
                    val obj = actionsJson.optJSONObject(i) ?: continue
                    val cmdName = obj.optString("command", "")
                    val cmdType = AgentActionType.entries.firstOrNull { it.name == cmdName } ?: continue
                    val summary = obj.optString("summary", cmdType.name)
                    actions.add(
                        AgentActionCommand(
                            command = cmdType,
                            summary = summary,
                            targetScreen = obj.optStringOrNull("targetScreen"),
                            themeId = obj.optStringOrNull("themeId"),
                            teachMeEnabled = obj.optBooleanOrNull("teachMeEnabled"),
                            propertyId = obj.optStringOrNull("propertyId"),
                            strategyId = obj.optStringOrNull("strategyId"),
                            leverId = obj.optStringOrNull("leverId"),
                            calculatorTab = obj.optStringOrNull("calculatorTab"),
                            regimeId = obj.optStringOrNull("regimeId"),
                            householdId = obj.optStringOrNull("householdId"),
                            actionTitle = obj.optStringOrNull("actionTitle"),
                            actionCategory = obj.optStringOrNull("actionCategory"),
                            guardDraft = obj.optStringOrNull("guardDraft"),
                            age = obj.optIntOrNull("age"),
                            retireAge = obj.optIntOrNull("retireAge"),
                            investableAssets = obj.optDoubleOrNull("investableAssets"),
                            annualIncome = obj.optDoubleOrNull("annualIncome"),
                            annualSpending = obj.optDoubleOrNull("annualSpending"),
                            guaranteedIncome = obj.optDoubleOrNull("guaranteedIncome"),
                            lifeCover = obj.optDoubleOrNull("lifeCover"),
                            debts = obj.optDoubleOrNull("debts"),
                            riskTolerance = obj.optIntOrNull("riskTolerance"),
                            price = obj.optDoubleOrNull("price"),
                            rent = obj.optDoubleOrNull("rent"),
                            downPct = obj.optDoubleOrNull("downPct"),
                            rate = obj.optDoubleOrNull("rate"),
                            opexPct = obj.optDoubleOrNull("opexPct"),
                            rehab = obj.optDoubleOrNull("rehab"),
                            horizonAssets = obj.optDoubleOrNull("horizonAssets"),
                            horizonSpending = obj.optDoubleOrNull("horizonSpending"),
                            horizonYears = obj.optIntOrNull("horizonYears"),
                            taxIncome = obj.optDoubleOrNull("taxIncome"),
                            tax401k = obj.optDoubleOrNull("tax401k"),
                            taxHsa = obj.optDoubleOrNull("taxHsa"),
                            taxRothConv = obj.optDoubleOrNull("taxRothConv"),
                            renovationBudgetCap = obj.optDoubleOrNull("renovationBudgetCap"),
                            demographicCohortId = obj.optStringOrNull("demographicCohortId"),
                            smartRaiseCommitPct = obj.optDoubleOrNull("smartRaiseCommitPct")
                        )
                    )
                }
            }
            return ParsedAgentReply(
                reply = if (reply.isNotEmpty()) reply else "Ready to explain this workspace or automate a scenario.",
                teachingPoint = teachingPoint,
                actions = actions
            )
        }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

        private fun JSONObject.optBooleanOrNull(key: String): Boolean? =
            if (has(key) && !isNull(key)) optBoolean(key) else null

        private fun JSONObject.optIntOrNull(key: String): Int? =
            if (has(key) && !isNull(key)) optInt(key) else null

        private fun JSONObject.optDoubleOrNull(key: String): Double? =
            if (has(key) && !isNull(key)) optDouble(key).takeIf { it.isFinite() } else null
    }

    private val actionSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "command" to Schema.enumeration(
                    values = AgentActionType.entries.map { it.name },
                    description = "Automation action type to invoke in the app"
                ),
                "summary" to Schema.string("Short plain-language summary of this change"),
                "targetScreen" to Schema.enumeration(
                    values = listOf("GOALS", "PORTAL", "HOUSEHOLD", "INSIGHTS", "PLANNING", "ADVISOR"),
                    description = "Target destination for NAVIGATE"
                ),
                "themeId" to Schema.enumeration(
                    values = listOf("cobalt", "chrome", "dusk"),
                    description = "Theme polarity ID for SET_THEME"
                ),
                "teachMeEnabled" to Schema.boolean("Boolean flag for SET_TEACH_ME"),
                "propertyId" to Schema.enumeration(
                    values = listOf("dallas-elmwood", "austin-cedar", "phoenix-sunridge", "stpete-harbor"),
                    description = "Property deal ID for SELECT_PROPERTY"
                ),
                "strategyId" to Schema.enumeration(
                    values = listOf("hold", "brrrr", "str"),
                    description = "Property strategy for SET_INSIGHTS_STRATEGY"
                ),
                "leverId" to Schema.enumeration(
                    values = listOf("curb", "systems", "kitchen", "adu"),
                    description = "Renovation lever ID for TOGGLE_RENOVATION_LEVER"
                ),
                "calculatorTab" to Schema.enumeration(
                    values = listOf("HORIZON", "ANNUITY", "PROTECTION", "TAX"),
                    description = "Calculator tab for OPEN_PLANNING_CALCULATOR"
                ),
                "regimeId" to Schema.enumeration(
                    values = listOf("baseline", "stagflation", "rate_cut", "tail_shock"),
                    description = "Macro regime ID for RUN_REGIME_STRESS"
                ),
                "householdId" to Schema.enumeration(
                    values = listOf("harlow", "alvarez", "chen", "patel", "vance", "reyes"),
                    description = "CRM household ID for LOAD_CRM_HOUSEHOLD"
                ),
                "actionTitle" to Schema.string("Title for ADD_WORKFLOW_ACTION"),
                "actionCategory" to Schema.enumeration(
                    values = listOf("INCOME", "PROTECTION", "LEGACY", "TAX"),
                    description = "Category for ADD_WORKFLOW_ACTION"
                ),
                "guardDraft" to Schema.string("Text draft to evaluate in Guard for RUN_GUARD_EVAL"),
                "age" to Schema.integer("Household current age (18-95)"),
                "retireAge" to Schema.integer("Target retirement age (40-95)"),
                "investableAssets" to Schema.double("Household investable assets in USD"),
                "annualIncome" to Schema.double("Household annual income in USD"),
                "annualSpending" to Schema.double("Household annual spending in USD"),
                "guaranteedIncome" to Schema.double("Guaranteed annual income in USD"),
                "lifeCover" to Schema.double("Life insurance coverage in USD"),
                "debts" to Schema.double("Total debts in USD"),
                "riskTolerance" to Schema.integer("Risk tolerance score (1-10)"),
                "price" to Schema.double("Property purchase price in USD"),
                "rent" to Schema.double("Property monthly rent in USD"),
                "downPct" to Schema.double("Down payment percentage (0-100)"),
                "rate" to Schema.double("Interest rate percentage"),
                "opexPct" to Schema.double("Operating expense ratio percentage"),
                "rehab" to Schema.double("Base rehab cost in USD"),
                "horizonAssets" to Schema.double("Horizon comparison assets in USD"),
                "horizonSpending" to Schema.double("Horizon comparison annual spending in USD"),
                "horizonYears" to Schema.integer("Horizon comparison years (1-60)"),
                "taxIncome" to Schema.double("Federal tax calculator gross income in USD"),
                "tax401k" to Schema.double("401(k) pre-tax contribution in USD"),
                "taxHsa" to Schema.double("HSA contribution in USD"),
                "taxRothConv" to Schema.double("Roth conversion amount in USD"),
                "renovationBudgetCap" to Schema.double("Budget cap in USD for OPTIMIZE_RENOVATION_BUNDLE"),
                "demographicCohortId" to Schema.enumeration(
                    values = listOf("young_prof", "families", "value_renters", "seniors", "str_guests"),
                    description = "Target occupant cohort for OPTIMIZE_RENOVATION_BUNDLE"
                ),
                "smartRaiseCommitPct" to Schema.double("Percentage of future annual raises to pre-commit (0.0-5.0) for SIMULATE_SMART_ESCALATION")
            ),
            optionalProperties = listOf(
                "targetScreen", "themeId", "teachMeEnabled", "propertyId", "strategyId",
                "leverId", "calculatorTab", "regimeId", "householdId", "actionTitle",
                "actionCategory", "guardDraft", "age", "retireAge", "investableAssets",
                "annualIncome", "annualSpending", "guaranteedIncome", "lifeCover", "debts",
                "riskTolerance", "price", "rent", "downPct", "rate", "opexPct", "rehab",
                "horizonAssets", "horizonSpending", "horizonYears", "taxIncome", "tax401k",
                "taxHsa", "taxRothConv", "renovationBudgetCap", "demographicCohortId",
                "smartRaiseCommitPct"
            )
        )
    }

    private val responseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "reply" to Schema.string("Educational explanation referencing current screen and numbers"),
                "teachingPoint" to Schema.string("Optional concise 1-sentence educational takeaway"),
                "actions" to Schema.array(
                    items = actionSchema,
                    description = "Ordered automation commands to apply to the app"
                )
            ),
            optionalProperties = listOf("teachingPoint")
        )
    }

    private var cachedPersonaText: String? = null
    private var cachedPrimary: GenerativeModel? = null
    private var cachedFallback: GenerativeModel? = null

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@FiduciaryAiRepository.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun getModels(persona: String): Pair<GenerativeModel, GenerativeModel> {
        if (cachedPersonaText == persona && cachedPrimary != null && cachedFallback != null) {
            return cachedPrimary!! to cachedFallback!!
        }
        val sysInstruction = content {
            text(
                """
                $persona

                Important Output Rules:
                - Always respond strictly using the JSON responseSchema.
                - Educate accurately using the live workspace state provided in each prompt.
                - Only include `actions` when the user explicitly asks to change settings, navigate, run a scenario, or automate a feature.
                """.trimIndent()
            )
        }
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = sysInstruction
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sysInstruction
        )
        cachedPersonaText = persona
        cachedPrimary = primary
        cachedFallback = fallback
        return primary to fallback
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

    suspend fun askCopilot(
        persona: String,
        history: List<Content>,
        liveContext: String,
        userPrompt: String,
        onStreamChunk: (Int) -> Unit
    ): Pair<ParsedAgentReply, String> {
        val (primary, fallback) = getModels(persona)
        val composedPrompt = "$liveContext\n\nUser request: $userPrompt"

        suspend fun executeOn(model: GenerativeModel, modelName: String): Pair<ParsedAgentReply, String> {
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(composedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamChunk(buffer.length)
                }
            }
            val raw = buffer.toString()
            if (raw.isBlank()) {
                throw IllegalStateException("Model $modelName returned an empty response.")
            }
            return parseAgentResponse(raw) to modelName
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                executeOn(primary, PRIMARY_MODEL)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            executeOn(fallback, FALLBACK_MODEL)
        }
    }
}
