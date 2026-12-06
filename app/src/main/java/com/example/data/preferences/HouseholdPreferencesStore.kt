package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.engine.HouseholdPictureEngine.DEFAULT_INPUTS
import com.example.domain.engine.HouseholdPictureEngine.HouseholdInputs
import com.example.domain.engine.PreferredCurrency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fiduciaryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fiduciary_os_prefs"
)

enum class ThemePolarity(val id: String, val label: String) {
    COBALT("cobalt", "Cobalt BGA"),
    CHROME("chrome", "Machined Chrome"),
    DUSK("dusk", "Dusk Gunmetal");

    companion object {
        fun fromId(id: String?): ThemePolarity =
            entries.firstOrNull { it.id == id } ?: COBALT
    }
}

class HouseholdPreferencesStore(private val context: Context) {

    private object Keys {
        val POLARITY = stringPreferencesKey("polarity")
        val TEACH_ME = booleanPreferencesKey("teach_me")
        val HOUSEHOLD = stringPreferencesKey("household_name")
        val AGE = intPreferencesKey("age")
        val RETIRE_AGE = intPreferencesKey("retire_age")
        val ASSETS = doublePreferencesKey("investable_assets")
        val INCOME = doublePreferencesKey("annual_income")
        val SPENDING = doublePreferencesKey("annual_spending")
        val GUARANTEED = doublePreferencesKey("guaranteed_income")
        val LIFE_COVER = doublePreferencesKey("life_cover")
        val DEBTS = doublePreferencesKey("debts")
        val RISK_TOLERANCE = intPreferencesKey("risk_tolerance")
        val AGENT_PERSONA = stringPreferencesKey("agent_persona")
        val AGENT_AUTO_APPLY = booleanPreferencesKey("agent_auto_apply")
        val CURRENCY = stringPreferencesKey("preferred_currency")
    }

    val polarityFlow: Flow<ThemePolarity> = context.fiduciaryDataStore.data.map { prefs ->
        ThemePolarity.fromId(prefs[Keys.POLARITY])
    }

    val currencyFlow: Flow<PreferredCurrency> = context.fiduciaryDataStore.data.map { prefs ->
        PreferredCurrency.fromCode(prefs[Keys.CURRENCY])
    }

    val teachMeFlow: Flow<Boolean> = context.fiduciaryDataStore.data.map { prefs ->
        prefs[Keys.TEACH_ME] ?: false
    }

    val agentPersonaFlow: Flow<String?> = context.fiduciaryDataStore.data.map { prefs ->
        prefs[Keys.AGENT_PERSONA]
    }

    val agentAutoApplyFlow: Flow<Boolean> = context.fiduciaryDataStore.data.map { prefs ->
        prefs[Keys.AGENT_AUTO_APPLY] ?: true
    }

    val householdInputsFlow: Flow<HouseholdInputs> = context.fiduciaryDataStore.data.map { prefs ->
        HouseholdInputs(
            household = prefs[Keys.HOUSEHOLD] ?: DEFAULT_INPUTS.household,
            age = prefs[Keys.AGE] ?: DEFAULT_INPUTS.age,
            retireAge = prefs[Keys.RETIRE_AGE] ?: DEFAULT_INPUTS.retireAge,
            investableAssets = prefs[Keys.ASSETS] ?: DEFAULT_INPUTS.investableAssets,
            annualIncome = prefs[Keys.INCOME] ?: DEFAULT_INPUTS.annualIncome,
            annualSpending = prefs[Keys.SPENDING] ?: DEFAULT_INPUTS.annualSpending,
            guaranteedIncome = prefs[Keys.GUARANTEED] ?: DEFAULT_INPUTS.guaranteedIncome,
            lifeCover = prefs[Keys.LIFE_COVER] ?: DEFAULT_INPUTS.lifeCover,
            debts = prefs[Keys.DEBTS] ?: DEFAULT_INPUTS.debts,
            riskTolerance = prefs[Keys.RISK_TOLERANCE] ?: DEFAULT_INPUTS.riskTolerance
        )
    }

    suspend fun savePolarity(polarity: ThemePolarity) {
        context.fiduciaryDataStore.edit { it[Keys.POLARITY] = polarity.id }
    }

    suspend fun saveCurrency(currency: PreferredCurrency) {
        context.fiduciaryDataStore.edit { it[Keys.CURRENCY] = currency.code }
    }

    suspend fun saveTeachMe(enabled: Boolean) {
        context.fiduciaryDataStore.edit { it[Keys.TEACH_ME] = enabled }
    }

    suspend fun saveAgentPersona(persona: String) {
        context.fiduciaryDataStore.edit { it[Keys.AGENT_PERSONA] = persona }
    }

    suspend fun saveAgentAutoApply(enabled: Boolean) {
        context.fiduciaryDataStore.edit { it[Keys.AGENT_AUTO_APPLY] = enabled }
    }

    suspend fun saveHouseholdInputs(inputs: HouseholdInputs) {
        context.fiduciaryDataStore.edit { prefs ->
            prefs[Keys.HOUSEHOLD] = inputs.household
            prefs[Keys.AGE] = inputs.age
            prefs[Keys.RETIRE_AGE] = inputs.retireAge
            prefs[Keys.ASSETS] = inputs.investableAssets
            prefs[Keys.INCOME] = inputs.annualIncome
            prefs[Keys.SPENDING] = inputs.annualSpending
            prefs[Keys.GUARANTEED] = inputs.guaranteedIncome
            prefs[Keys.LIFE_COVER] = inputs.lifeCover
            prefs[Keys.DEBTS] = inputs.debts
            prefs[Keys.RISK_TOLERANCE] = inputs.riskTolerance
        }
    }
}
