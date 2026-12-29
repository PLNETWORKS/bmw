package com.example.ui

import android.app.Application
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AlertaCierresApplication
import com.example.alarm.CriticalPermissionsStatus
import com.example.alarm.PermissionStatusHelper
import com.example.auth.authStateFlow
import com.example.auth.signOutFromGoogle
import com.example.data.firebase.AccessResolutionResult
import com.example.data.firebase.AuthorizedUserRecord
import com.example.data.firebase.CachedSessionInfo
import com.example.data.firebase.EmailValidation
import com.example.data.model.OperatorConfig
import com.example.data.model.WhatsAppMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AuthGateUiState {
    data object SignedOut : AuthGateUiState
    data class Verifying(val email: String?) : AuthGateUiState
    data class Authorized(
        val uid: String,
        val record: AuthorizedUserRecord,
        val isOfflineCached: Boolean = false
    ) : AuthGateUiState
    data class Denied(
        val email: String,
        val reason: String
    ) : AuthGateUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthGateViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AlertaCierresApplication
    private val container = app.container
    private val preferences = container.preferencesRepository
    private val accessRepo = container.firestoreAccessRepository

    private val _permissionsStatus = MutableStateFlow(PermissionStatusHelper.checkAll(application))
    val permissionsStatus: StateFlow<CriticalPermissionsStatus> = _permissionsStatus.asStateFlow()

    private val _accessibilityEnabled = MutableStateFlow(
        PermissionStatusHelper.isAccessibilityServiceEnabled(application)
    )
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _writeSettingsGranted = MutableStateFlow(
        PermissionStatusHelper.canWriteSettings(application)
    )
    val writeSettingsGranted: StateFlow<Boolean> = _writeSettingsGranted.asStateFlow()

    private val _needsInitialPermissionWizard = MutableStateFlow<Boolean?>(null)
    val needsInitialPermissionWizard: StateFlow<Boolean?> = _needsInitialPermissionWizard.asStateFlow()

    private val _retryCounter = MutableStateFlow(0)

    val operatorConfig: StateFlow<OperatorConfig> = preferences.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OperatorConfig()
    )

    val authGateState: StateFlow<AuthGateUiState> = combine(
        Firebase.auth.authStateFlow(),
        _retryCounter
    ) { user, _ -> user }
        .flatMapLatest { user: FirebaseUser? ->
            if (user == null) {
                flowOf<AuthGateUiState>(AuthGateUiState.SignedOut)
            } else {
                resolveAndObserveUser(user)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = Firebase.auth.currentUser?.let { AuthGateUiState.Verifying(it.email) }
                ?: AuthGateUiState.SignedOut
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val savedConfig = preferences.getConfigOnce()
            refreshPermissions()
            val perms = _permissionsStatus.value
            val needsAccessibility =
                savedConfig.whatsappMode == WhatsAppMode.ACCESSIBILITY && !_accessibilityEnabled.value
            val needsWriteSettings = !_writeSettingsGranted.value
            _needsInitialPermissionWizard.value =
                !perms.allGranted || needsAccessibility || needsWriteSettings
        }
    }

    private fun resolveAndObserveUser(user: FirebaseUser) = flow<AuthGateUiState> {
        val email = EmailValidation.normalize(user.email ?: "")
        emit(AuthGateUiState.Verifying(email))

        val initialResult = accessRepo.resolveOrBootstrapCurrentUser()
        when (initialResult) {
            is AccessResolutionResult.Authorized -> {
                val rec = initialResult.user
                preferences.saveCachedSession(
                    CachedSessionInfo(
                        uid = user.uid,
                        email = rec.normalizedEmail(),
                        fullName = rec.fullName,
                        role = rec.roleEnum(),
                        active = rec.active
                    )
                )
                emit(AuthGateUiState.Authorized(uid = user.uid, record = rec, isOfflineCached = false))

                // Observe real-time role/active changes; keep last valid state if connectivity drops
                emitAll(
                    accessRepo.observeCurrentUserAccess(email)
                        .map { liveRecord ->
                            if (liveRecord != null && liveRecord.active) {
                                preferences.saveCachedSession(
                                    CachedSessionInfo(
                                        uid = user.uid,
                                        email = liveRecord.normalizedEmail(),
                                        fullName = liveRecord.fullName,
                                        role = liveRecord.roleEnum(),
                                        active = liveRecord.active
                                    )
                                )
                                AuthGateUiState.Authorized(
                                    uid = user.uid,
                                    record = liveRecord,
                                    isOfflineCached = false
                                )
                            } else {
                                preferences.clearCachedSession()
                                AuthGateUiState.Denied(
                                    email = email,
                                    reason = if (liveRecord == null) {
                                        "Tu acceso fue revocado por el Superusuario."
                                    } else {
                                        "Tu cuenta fue desactivada. Contacta al Superusuario."
                                    }
                                )
                            }
                        }
                        .catch { error ->
                            if (error is CancellationException) throw error
                            emit(
                                AuthGateUiState.Authorized(
                                    uid = user.uid,
                                    record = rec,
                                    isOfflineCached = true
                                )
                            )
                        }
                )
            }

            is AccessResolutionResult.Denied -> {
                preferences.clearCachedSession()
                emit(AuthGateUiState.Denied(initialResult.email, initialResult.reason))
            }

            is AccessResolutionResult.Error -> {
                val cached = preferences.getCachedSessionOnce()
                if (initialResult.isOffline &&
                    cached.active &&
                    cached.uid == user.uid &&
                    cached.email == email
                ) {
                    val offlineRecord = AuthorizedUserRecord(
                        emailId = cached.email,
                        email = cached.email,
                        fullName = cached.fullName.ifBlank { user.displayName ?: cached.email },
                        role = cached.role.name,
                        active = true
                    )
                    emit(
                        AuthGateUiState.Authorized(
                            uid = user.uid,
                            record = offlineRecord,
                            isOfflineCached = true
                        )
                    )
                } else {
                    emit(AuthGateUiState.Denied(email, initialResult.message))
                }
            }
        }
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        _permissionsStatus.value = PermissionStatusHelper.checkAll(ctx)
        _accessibilityEnabled.value = PermissionStatusHelper.isAccessibilityServiceEnabled(ctx)
        _writeSettingsGranted.value = PermissionStatusHelper.canWriteSettings(ctx)
    }

    fun completeInitialPermissions() {
        _needsInitialPermissionWizard.value = false
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setOnboardingCompleted(true)
            container.lotteryRepository.ensureSeeded()
            container.alarmScheduler.scheduleNextAlarm()
        }
    }

    fun retryAccessVerification() {
        _retryCounter.value = _retryCounter.value + 1
    }

    fun signOut(context: Context) {
        val credentialManager = CredentialManager.create(context.applicationContext)
        signOutFromGoogle(
            credentialManager = credentialManager,
            scope = viewModelScope,
            beforeFirebaseSignOut = {
                preferences.clearCachedSession()
            }
        )
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthGateViewModel(application) as T
        }
    }
}
