package com.neilb.synapcart.util

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Path.Companion.toPath

/** File name of the preferences store; Android keeps it at `files/datastore/<name>` as before. */
const val SESSION_DATASTORE_FILE = "synapcart_prefs.preferences_pb"

/**
 * Creates the session DataStore at [path] (absolute). Create exactly one per process:
 * Android passes `filesDir/datastore/synapcart_prefs.preferences_pb`, iOS a file in the
 * app's Application Support directory (see `IosPlatform`).
 */
fun createSessionDataStore(path: String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(produceFile = { path.toPath() })

/** Session and device preferences: JWT, user name, language, currency, plan and onboarding flags. */
class SessionManager(
    private val dataStore: DataStore<Preferences>,
    /** Where the token goes instead of the preferences file (the iOS Keychain); null = the file. */
    private val secureStore: SecureTokenStore? = null
) {

    companion object {
        private val ACCESS_TOKEN_KEY = stringPreferencesKey("access_token")

        /** The token is in [secureStore]. Missing after a reinstall, when the Keychain still has the old token. */
        private val TOKEN_SECURED_KEY = booleanPreferencesKey("token_secured")
        private val USER_NAME_KEY = stringPreferencesKey("user_name")
        private val CURRENCY_KEY = stringPreferencesKey("currency")
        private val LANGUAGE_KEY = stringPreferencesKey("language")
        private val PLAN_KEY = stringPreferencesKey("plan")
        private val AI_CONSENT_KEY = booleanPreferencesKey("ai_consent")
        private val NEEDS_VERIFICATION_KEY = booleanPreferencesKey("needs_email_verification")
        private val ONBOARDING_COMPLETED_KEY = booleanPreferencesKey("onboarding_completed")
        private val NOTIFICATION_PROMPT_KEY = booleanPreferencesKey("notification_prompt_shown")

        const val DEFAULT_CURRENCY = "TRY"
        const val DEFAULT_LANGUAGE = "tr"
    }

    private val tokenLock = Mutex()
    private val secureToken = MutableStateFlow<String?>(null)
    private var secureTokenLoaded = false

    private suspend fun loadSecureToken(store: SecureTokenStore) = tokenLock.withLock {
        if (secureTokenLoaded) return@withLock
        val preferences = dataStore.data.first()
        val inFile = preferences[ACCESS_TOKEN_KEY]
        if (inFile != null) {
            // Saved by an older version, or the Keychain was unavailable: move it now.
            if (store.write(inFile)) {
                dataStore.edit {
                    it.remove(ACCESS_TOKEN_KEY)
                    it[TOKEN_SECURED_KEY] = true
                }
            }
            secureToken.value = inFile
            secureTokenLoaded = true
        } else if (preferences[TOKEN_SECURED_KEY] == true) {
            // Null when the device is still locked after a restart; try again on the next read.
            secureToken.value = store.read()
            secureTokenLoaded = secureToken.value != null
        } else {
            store.delete()
            secureTokenLoaded = true
        }
    }

    suspend fun saveAuthToken(token: String, userName: String?) = tokenLock.withLock {
        val secured = secureStore?.write(token) == true
        secureToken.value = token
        secureTokenLoaded = true
        dataStore.edit { preferences ->
            if (secured) {
                preferences.remove(ACCESS_TOKEN_KEY)
                preferences[TOKEN_SECURED_KEY] = true
            } else {
                preferences[ACCESS_TOKEN_KEY] = token
                preferences.remove(TOKEN_SECURED_KEY)
            }
            if (!userName.isNullOrBlank()) preferences[USER_NAME_KEY] = userName
        }
        Unit
    }

    suspend fun saveOnboardingCompleted(isCompleted: Boolean) {
        dataStore.edit { preferences -> preferences[ONBOARDING_COMPLETED_KEY] = isCompleted }
    }

    val isOnboardingCompleted: Flow<Boolean> = dataStore.data.map { it[ONBOARDING_COMPLETED_KEY] ?: false }

    val authToken: Flow<String?> = secureStore?.let { store ->
        flow {
            loadSecureToken(store)
            emitAll(secureToken)
        }
    } ?: dataStore.data.map { it[ACCESS_TOKEN_KEY] }

    val userName: Flow<String?> = dataStore.data.map { it[USER_NAME_KEY] }

    /** The user's display currency (ISO code); products are searched in this currency. */
    val currency: Flow<String> = dataStore.data.map { it[CURRENCY_KEY] ?: DEFAULT_CURRENCY }

    val language: Flow<String> = dataStore.data.map { it[LANGUAGE_KEY] ?: DEFAULT_LANGUAGE }

    /** True when the cached plan (from `/user/me`) is premium. */
    val isPremium: Flow<Boolean> = dataStore.data.map { it[PLAN_KEY] == "premium" }

    suspend fun savePlan(plan: String?) {
        dataStore.edit { preferences ->
            if (plan.isNullOrBlank()) preferences.remove(PLAN_KEY) else preferences[PLAN_KEY] = plan
        }
    }

    /** The account's AI consent as last reported by the server; null until a profile was loaded. */
    val aiConsent: Flow<Boolean?> = dataStore.data.map { it[AI_CONSENT_KEY] }

    suspend fun saveAiConsent(consent: Boolean?) {
        dataStore.edit { preferences ->
            if (consent == null) preferences.remove(AI_CONSENT_KEY) else preferences[AI_CONSENT_KEY] = consent
        }
    }

    /** The server wants the email verified before the assistant works; null until a profile was loaded. */
    val needsEmailVerification: Flow<Boolean?> = dataStore.data.map { it[NEEDS_VERIFICATION_KEY] }

    suspend fun saveNeedsEmailVerification(needed: Boolean?) {
        dataStore.edit { preferences ->
            if (needed == null) preferences.remove(NEEDS_VERIFICATION_KEY) else preferences[NEEDS_VERIFICATION_KEY] = needed
        }
    }

    /** Device-level: the notification permission prompt was already shown once. */
    val notificationPromptShown: Flow<Boolean> = dataStore.data.map { it[NOTIFICATION_PROMPT_KEY] ?: false }

    suspend fun setNotificationPromptShown() {
        dataStore.edit { preferences -> preferences[NOTIFICATION_PROMPT_KEY] = true }
    }

    suspend fun saveUserName(userName: String) {
        dataStore.edit { preferences -> preferences[USER_NAME_KEY] = userName }
    }

    suspend fun savePreferences(language: String?, currency: String?) {
        dataStore.edit { preferences ->
            if (!language.isNullOrBlank()) preferences[LANGUAGE_KEY] = language
            if (!currency.isNullOrBlank()) preferences[CURRENCY_KEY] = currency
        }
    }

    /**
     * Signs the user out. Device-level settings (onboarding done, language) survive so a
     * returning user isn't sent through onboarding again.
     */
    suspend fun clearSession() = tokenLock.withLock {
        secureStore?.delete()
        secureToken.value = null
        secureTokenLoaded = true
        dataStore.edit { preferences ->
            preferences.remove(ACCESS_TOKEN_KEY)
            preferences.remove(TOKEN_SECURED_KEY)
            preferences.remove(USER_NAME_KEY)
            preferences.remove(CURRENCY_KEY)
            preferences.remove(PLAN_KEY)
            preferences.remove(AI_CONSENT_KEY)
            preferences.remove(NEEDS_VERIFICATION_KEY)
        }
        Unit
    }
}

/**
 * App-wide session signals. [expired] fires when the backend rejects the stored token
 * (401 on an authenticated request); the apps listen and return to the login screen.
 */
class SessionEvents {
    private val _expired = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val expired: SharedFlow<Unit> = _expired.asSharedFlow()

    fun notifyExpired() {
        _expired.tryEmit(Unit)
    }
}
