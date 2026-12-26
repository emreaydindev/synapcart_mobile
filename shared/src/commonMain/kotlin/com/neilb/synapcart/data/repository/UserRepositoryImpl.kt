package com.neilb.synapcart.data.repository

import com.neilb.synapcart.data.billing.UserPlanRepository
import com.neilb.synapcart.data.model.AccountDeleteRequest
import com.neilb.synapcart.data.model.PasswordChangeRequest
import com.neilb.synapcart.data.model.UserProfile
import com.neilb.synapcart.data.model.UserProfileUpdateRequest
import com.neilb.synapcart.data.remote.SynapCartApi
import com.neilb.synapcart.data.remote.safeApiCall
import com.neilb.synapcart.domain.repository.FavoritesRepository
import com.neilb.synapcart.domain.repository.UserRepository
import com.neilb.synapcart.util.SessionManager

class UserRepositoryImpl(
    private val apiService: SynapCartApi,
    private val sessionManager: SessionManager,
    private val favoritesRepository: FavoritesRepository,
    private val planRepository: UserPlanRepository,
    private val hooks: PlatformHooks = NoPlatformHooks
) : UserRepository {

    override suspend fun getUserProfile(): Result<UserProfile> =
        safeApiCall { apiService.getUserProfile() }.onSuccess { cache(it) }

    override suspend fun updateProfile(fullName: String?, language: String?, currency: String?): Result<UserProfile> =
        safeApiCall {
            apiService.updateProfile(UserProfileUpdateRequest(fullName?.trim(), language, currency))
        }.onSuccess { cache(it) }

    override suspend fun setAiConsent(consent: Boolean): Result<UserProfile> =
        safeApiCall { apiService.updateProfile(UserProfileUpdateRequest(aiConsent = consent)) }.onSuccess { cache(it) }

    override suspend fun resendVerificationEmail(): Result<Unit> = safeApiCall { apiService.resendVerificationEmail() }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> = safeApiCall {
        val token = apiService.changePassword(PasswordChangeRequest(currentPassword, newPassword))
        // Every other token was revoked; keep this device signed in with the new one.
        sessionManager.saveAuthToken(token.accessToken, token.userName)
    }

    override suspend fun deleteAccount(password: String?): Result<Unit> = safeApiCall {
        apiService.deleteAccount(AccountDeleteRequest(password?.takeIf { it.isNotEmpty() }))
        favoritesRepository.clear()
        planRepository.clear()
        sessionManager.clearSession()
        sessionManager.saveOnboardingCompleted(false)
    }

    /** Applies a profile returned by another call (e.g. a store purchase verification). */
    override suspend fun applyProfile(profile: UserProfile) = cache(profile)

    private suspend fun cache(profile: UserProfile) {
        profile.fullName?.takeIf { it.isNotBlank() }?.let { sessionManager.saveUserName(it) }
        sessionManager.savePreferences(profile.language, profile.currency)
        sessionManager.savePlan(profile.plan)
        sessionManager.saveAiConsent(profile.aiConsent)
        sessionManager.saveNeedsEmailVerification(profile.needsEmailVerification)
        planRepository.update(profile)
        // The profile language drives the UI language (also on a new device after login).
        hooks.onProfileLoaded(profile.language)
    }
}
