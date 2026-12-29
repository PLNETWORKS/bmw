package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.firebase.AppUserRole
import com.example.data.firebase.CachedSessionInfo
import com.example.data.model.LocalApiAuthType
import com.example.data.model.OperatorConfig
import com.example.data.model.SoundScheduleMode
import com.example.data.model.SoundSchedulePolicyEvaluator
import com.example.data.model.ThemeMode
import com.example.data.model.WhatsAppMode
import com.example.data.model.WhatsAppPackagePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.operatorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "alerta_cierres_operator_prefs"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val OPERATOR_PHONE = stringPreferencesKey("operator_phone")
        val SUPERVISOR_PHONE = stringPreferencesKey("supervisor_phone")
        val WHATSAPP_MODE = stringPreferencesKey("whatsapp_mode")
        val WHATSAPP_PACKAGE = stringPreferencesKey("whatsapp_package")
        val LOCAL_API_URL = stringPreferencesKey("webhook_url")
        val LOCAL_API_SESSION = stringPreferencesKey("local_api_session")
        val LOCAL_API_KEY = stringPreferencesKey("webhook_auth_token")
        val LOCAL_API_AUTH_TYPE = stringPreferencesKey("local_api_auth_type")
        val ESCALATION_DELAY_SECONDS = intPreferencesKey("escalation_delay_seconds")
        val ACCESSIBILITY_RETURN_DELAY_MS = longPreferencesKey("accessibility_return_delay_ms")
        val ENGINE_ENABLED = booleanPreferencesKey("engine_enabled")
        val FORCE_MAX_VOLUME = booleanPreferencesKey("force_max_volume")
        val VIBRATE_ON_ALERT = booleanPreferencesKey("vibrate_on_alert")
        val TORCH_PULSE_ON_ALERT = booleanPreferencesKey("torch_pulse_on_alert")
        val SOUND_SCHEDULE_MODE = stringPreferencesKey("sound_schedule_mode")
        val SOUND_AFTER_MINUTE = intPreferencesKey("sound_after_minute")
        val SOUND_RANGE_START_MINUTE = intPreferencesKey("sound_range_start_minute")
        val SOUND_RANGE_END_MINUTE = intPreferencesKey("sound_range_end_minute")
        val TIMELINE_STEP_MINUTES = intPreferencesKey("timeline_step_minutes")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")

        // Cached RBAC session for offline resilience
        val SESSION_UID = stringPreferencesKey("rbac_session_uid")
        val SESSION_EMAIL = stringPreferencesKey("rbac_session_email")
        val SESSION_FULL_NAME = stringPreferencesKey("rbac_session_full_name")
        val SESSION_ROLE = stringPreferencesKey("rbac_session_role")
        val SESSION_ACTIVE = booleanPreferencesKey("rbac_session_active")
    }

    val configFlow: Flow<OperatorConfig> = context.operatorDataStore.data.map { prefs ->
        val mode = WhatsAppMode.fromStoredName(prefs[Keys.WHATSAPP_MODE])
        val pkgName = prefs[Keys.WHATSAPP_PACKAGE] ?: WhatsAppPackagePreference.AUTO_DETECT.name
        val pkgPref = runCatching { WhatsAppPackagePreference.valueOf(pkgName) }
            .getOrDefault(WhatsAppPackagePreference.AUTO_DETECT)
        val authTypeName = prefs[Keys.LOCAL_API_AUTH_TYPE] ?: LocalApiAuthType.X_API_KEY.name
        val authType = runCatching { LocalApiAuthType.valueOf(authTypeName) }
            .getOrDefault(LocalApiAuthType.X_API_KEY)
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.LIGHT)
        val soundModeName = prefs[Keys.SOUND_SCHEDULE_MODE] ?: SoundScheduleMode.ALWAYS_SOUND.name
        val soundMode = runCatching { SoundScheduleMode.valueOf(soundModeName) }
            .getOrDefault(SoundScheduleMode.ALWAYS_SOUND)
        val step = if ((prefs[Keys.TIMELINE_STEP_MINUTES] ?: 15) == 5) 5 else 15

        OperatorConfig(
            operatorPhone = prefs[Keys.OPERATOR_PHONE] ?: "",
            supervisorPhone = prefs[Keys.SUPERVISOR_PHONE] ?: "",
            whatsappMode = mode,
            whatsappPackagePreference = pkgPref,
            localApiUrl = prefs[Keys.LOCAL_API_URL] ?: "",
            localApiSession = prefs[Keys.LOCAL_API_SESSION] ?: "default",
            localApiKey = prefs[Keys.LOCAL_API_KEY] ?: "",
            localApiAuthType = authType,
            escalationDelaySeconds = (prefs[Keys.ESCALATION_DELAY_SECONDS] ?: 90).coerceIn(30, 300),
            accessibilityReturnDelayMs = (prefs[Keys.ACCESSIBILITY_RETURN_DELAY_MS] ?: 1200L).coerceIn(400L, 5000L),
            engineEnabled = prefs[Keys.ENGINE_ENABLED] ?: true,
            forceMaxVolume = prefs[Keys.FORCE_MAX_VOLUME] ?: true,
            vibrateOnAlert = prefs[Keys.VIBRATE_ON_ALERT] ?: true,
            torchPulseOnAlert = prefs[Keys.TORCH_PULSE_ON_ALERT] ?: true,
            soundScheduleMode = soundMode,
            soundAfterMinuteOfDay = (prefs[Keys.SOUND_AFTER_MINUTE] ?: (18 * 60))
                .coerceIn(SoundSchedulePolicyEvaluator.MIN_MINUTE_OF_DAY, SoundSchedulePolicyEvaluator.MAX_MINUTE_OF_DAY),
            soundRangeStartMinuteOfDay = (prefs[Keys.SOUND_RANGE_START_MINUTE] ?: (12 * 60))
                .coerceIn(SoundSchedulePolicyEvaluator.MIN_MINUTE_OF_DAY, SoundSchedulePolicyEvaluator.MAX_MINUTE_OF_DAY),
            soundRangeEndMinuteOfDay = (prefs[Keys.SOUND_RANGE_END_MINUTE] ?: (22 * 60))
                .coerceIn(SoundSchedulePolicyEvaluator.MIN_MINUTE_OF_DAY, SoundSchedulePolicyEvaluator.MAX_MINUTE_OF_DAY),
            timelineStepMinutes = step,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = theme
        )
    }

    val cachedSessionFlow: Flow<CachedSessionInfo> = context.operatorDataStore.data.map { prefs ->
        CachedSessionInfo(
            uid = prefs[Keys.SESSION_UID] ?: "",
            email = prefs[Keys.SESSION_EMAIL] ?: "",
            fullName = prefs[Keys.SESSION_FULL_NAME] ?: "",
            role = AppUserRole.fromRaw(prefs[Keys.SESSION_ROLE]),
            active = prefs[Keys.SESSION_ACTIVE] ?: false
        )
    }

    suspend fun getCachedSessionOnce(): CachedSessionInfo = cachedSessionFlow.first()

    suspend fun saveCachedSession(session: CachedSessionInfo) {
        context.operatorDataStore.edit { prefs ->
            prefs[Keys.SESSION_UID] = session.uid
            prefs[Keys.SESSION_EMAIL] = session.email.trim().lowercase()
            prefs[Keys.SESSION_FULL_NAME] = session.fullName.trim()
            prefs[Keys.SESSION_ROLE] = session.role.name
            prefs[Keys.SESSION_ACTIVE] = session.active
        }
    }

    suspend fun clearCachedSession() {
        context.operatorDataStore.edit { prefs ->
            prefs.remove(Keys.SESSION_UID)
            prefs.remove(Keys.SESSION_EMAIL)
            prefs.remove(Keys.SESSION_FULL_NAME)
            prefs.remove(Keys.SESSION_ROLE)
            prefs.remove(Keys.SESSION_ACTIVE)
        }
    }

    suspend fun getConfigOnce(): OperatorConfig = configFlow.first()

    suspend fun saveConfig(config: OperatorConfig) {
        context.operatorDataStore.edit { prefs ->
            prefs[Keys.OPERATOR_PHONE] = config.operatorPhone.trim()
            prefs[Keys.SUPERVISOR_PHONE] = config.supervisorPhone.trim()
            prefs[Keys.WHATSAPP_MODE] = config.whatsappMode.name
            prefs[Keys.WHATSAPP_PACKAGE] = config.whatsappPackagePreference.name
            prefs[Keys.LOCAL_API_URL] = config.localApiUrl.trim()
            prefs[Keys.LOCAL_API_SESSION] = config.localApiSession.trim().ifEmpty { "default" }
            prefs[Keys.LOCAL_API_KEY] = config.localApiKey.trim()
            prefs[Keys.LOCAL_API_AUTH_TYPE] = config.localApiAuthType.name
            prefs[Keys.ESCALATION_DELAY_SECONDS] = config.escalationDelaySeconds.coerceIn(30, 300)
            prefs[Keys.ACCESSIBILITY_RETURN_DELAY_MS] = config.accessibilityReturnDelayMs.coerceIn(400L, 5000L)
            prefs[Keys.ENGINE_ENABLED] = config.engineEnabled
            prefs[Keys.FORCE_MAX_VOLUME] = config.forceMaxVolume
            prefs[Keys.VIBRATE_ON_ALERT] = config.vibrateOnAlert
            prefs[Keys.TORCH_PULSE_ON_ALERT] = config.torchPulseOnAlert
            prefs[Keys.SOUND_SCHEDULE_MODE] = config.soundScheduleMode.name
            prefs[Keys.SOUND_AFTER_MINUTE] = config.soundAfterMinuteOfDay.coerceIn(
                SoundSchedulePolicyEvaluator.MIN_MINUTE_OF_DAY,
                SoundSchedulePolicyEvaluator.MAX_MINUTE_OF_DAY
            )
            prefs[Keys.SOUND_RANGE_START_MINUTE] = config.soundRangeStartMinuteOfDay.coerceIn(
                SoundSchedulePolicyEvaluator.MIN_MINUTE_OF_DAY,
                SoundSchedulePolicyEvaluator.MAX_MINUTE_OF_DAY
            )
            prefs[Keys.SOUND_RANGE_END_MINUTE] = config.soundRangeEndMinuteOfDay.coerceIn(
                SoundSchedulePolicyEvaluator.MIN_MINUTE_OF_DAY,
                SoundSchedulePolicyEvaluator.MAX_MINUTE_OF_DAY
            )
            prefs[Keys.TIMELINE_STEP_MINUTES] = if (config.timelineStepMinutes == 5) 5 else 15
            prefs[Keys.ONBOARDING_COMPLETED] = config.onboardingCompleted
            prefs[Keys.THEME_MODE] = config.themeMode.name
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.operatorDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setEngineEnabled(enabled: Boolean) {
        context.operatorDataStore.edit { prefs ->
            prefs[Keys.ENGINE_ENABLED] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.operatorDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }
}
