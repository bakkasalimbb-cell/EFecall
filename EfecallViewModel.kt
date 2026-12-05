package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EfecallRepository
import com.example.data.SettingsRepository
import com.example.data.model.AppSettings
import com.example.data.model.CallDirection
import com.example.data.model.CallLog
import com.example.data.model.CallSignal
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ContactEntry
import com.example.data.model.CountryConfig
import com.example.data.model.DefaultSeeds
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.example.data.model.VoiceServer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class OtpSessionState(
    val selectedCountry: CountryConfig = DefaultSeeds.defaultCountries.first(),
    val phoneNumber: String = "",
    val generatedOtp: String = "",
    val resendSecondsRemaining: Int = 0,
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

data class ActiveCallSession(
    val peerName: String,
    val peerPhone: String,
    val callType: CallType,
    val server: VoiceServer,
    val chatId: String? = null,
    val signalId: String? = null,
    val durationSec: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isVideoEnabled: Boolean = true
)

class EfecallViewModel(
    private val repository: EfecallRepository,
    private val settingsRepository: SettingsRepository,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String,
    initialPhotoUrl: String
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private fun <T> Flow<T>.toUiStateFlow(tag: String, fallbackLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream failure [$tag]", rootError)
                emit(UiState.Error(rootError.message ?: fallbackLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiStateFlow("userProfile", "Failed to load profile")

    val contactsState: StateFlow<UiState<List<ContactEntry>>> =
        repository.observeContacts(currentUserId)
            .toUiStateFlow("contacts", "Failed to load contacts")

    val callsState: StateFlow<UiState<List<CallLog>>> =
        repository.observeCalls(currentUserId)
            .toUiStateFlow("calls", "Failed to load call history")

    val incomingCalls: StateFlow<List<CallSignal>> =
        repository.observeIncomingCalls(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChats(currentUserId)
            .toUiStateFlow("chats", "Failed to load chats")

    val enabledCountries: StateFlow<List<CountryConfig>> =
        repository.observeEnabledCountries(currentUserId)
            .map { list -> list.ifEmpty { DefaultSeeds.defaultCountries } }
            .catch { emit(DefaultSeeds.defaultCountries) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultSeeds.defaultCountries)

    val activeServers: StateFlow<List<VoiceServer>> =
        repository.observeActiveServers(currentUserId)
            .map { list -> list.ifEmpty { DefaultSeeds.defaultServers } }
            .catch { emit(DefaultSeeds.defaultServers) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultSeeds.defaultServers)

    // Admin streams (only active when isAdmin is true)
    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        if (isAdmin) {
            repository.observeAllUsersAdmin(currentUserId)
                .toUiStateFlow("adminUsers", "Failed to load users")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val adminCountriesState: StateFlow<UiState<List<CountryConfig>>> =
        if (isAdmin) {
            repository.observeAllCountriesAdmin(currentUserId)
                .map { it.ifEmpty { DefaultSeeds.defaultCountries } }
                .toUiStateFlow("adminCountries", "Failed to load countries")
        } else {
            MutableStateFlow(UiState.Success(DefaultSeeds.defaultCountries))
        }

    val adminServersState: StateFlow<UiState<List<VoiceServer>>> =
        if (isAdmin) {
            repository.observeAllServersAdmin(currentUserId)
                .map { it.ifEmpty { DefaultSeeds.defaultServers } }
                .toUiStateFlow("adminServers", "Failed to load servers")
        } else {
            MutableStateFlow(UiState.Success(DefaultSeeds.defaultServers))
        }

    val appSettings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeChatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _selectedChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load messages"))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _otpSession = MutableStateFlow(OtpSessionState())
    val otpSession: StateFlow<OtpSessionState> = _otpSession.asStateFlow()

    private val _activeCall = MutableStateFlow<ActiveCallSession?>(null)
    val activeCall: StateFlow<ActiveCallSession?> = _activeCall.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var otpTimerJob: Job? = null
    private var callTimerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfileInitialized(
                displayName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl
            )
            if (isAdmin) {
                repository.seedAdminDefaultsIfEmpty()
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    // --- PHONE & OTP FLOW ---

    fun selectCountry(country: CountryConfig) {
        _otpSession.value = _otpSession.value.copy(selectedCountry = country, errorMessage = null)
    }

    fun updatePhoneInput(phone: String) {
        val digitsOnly = phone.filter { it.isDigit() }.take(15)
        _otpSession.value = _otpSession.value.copy(phoneNumber = digitsOnly, errorMessage = null)
    }

    fun requestOtp(): Boolean {
        val phone = _otpSession.value.phoneNumber.trim()
        if (phone.length < 6) {
            _otpSession.value = _otpSession.value.copy(errorMessage = "Please enter a valid mobile number (at least 6 digits)")
            return false
        }
        val code = (100000 + Random.nextInt(900000)).toString()
        _otpSession.value = _otpSession.value.copy(
            generatedOtp = code,
            resendSecondsRemaining = 45,
            errorMessage = null
        )
        startOtpCountdown()
        return true
    }

    private fun startOtpCountdown() {
        otpTimerJob?.cancel()
        otpTimerJob = viewModelScope.launch {
            while (_otpSession.value.resendSecondsRemaining > 0) {
                delay(1000L)
                _otpSession.value = _otpSession.value.copy(
                    resendSecondsRemaining = (_otpSession.value.resendSecondsRemaining - 1).coerceAtLeast(0)
                )
            }
        }
    }

    fun verifyOtpAndSave(enteredOtp: String, onSuccess: () -> Unit) {
        val session = _otpSession.value
        if (enteredOtp.trim() != session.generatedOtp) {
            _otpSession.value = session.copy(errorMessage = "Invalid OTP code. Please check and try again.")
            return
        }
        viewModelScope.launch {
            _otpSession.value = session.copy(isSending = true, errorMessage = null)
            val result = repository.saveVerifiedPhone(
                countryName = session.selectedCountry.name,
                countryCode = session.selectedCountry.dialCode,
                phoneNumber = session.phoneNumber
            )
            _otpSession.value = _otpSession.value.copy(isSending = false)
            result.onSuccess {
                otpTimerJob?.cancel()
                _statusBanner.value = "Mobile number verified (${session.selectedCountry.dialCode} ${session.phoneNumber})"
                onSuccess()
            }.onFailure { err ->
                _otpSession.value = _otpSession.value.copy(
                    errorMessage = err.localizedMessage ?: "Could not save verified number"
                )
            }
        }
    }

    // --- CHATS & MESSAGING ---

    fun openChatWithPeer(peerName: String, peerPhone: String, onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            repository.createOrGetChat(peerName, peerPhone)
                .onSuccess { chatId ->
                    _selectedChatId.value = chatId
                    onChatReady(chatId)
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to open chat"
                }
        }
    }

    fun selectChat(chatId: String) {
        _selectedChatId.value = chatId
    }

    fun sendChatMessage(
        chatId: String,
        messageType: MessageType,
        text: String,
        mediaName: String? = null,
        mediaMeta: String? = null,
        durationSec: Long = 0L
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                chatId = chatId,
                messageType = messageType,
                text = text,
                mediaName = mediaName,
                mediaMeta = mediaMeta,
                durationSec = durationSec
            ).onFailure {
                _statusBanner.value = it.localizedMessage ?: "Message failed to send"
            }
        }
    }

    // --- FREE CALLING & SERVERS ---

    fun getActiveSelectedServer(): VoiceServer {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val servers = activeServers.value
        return servers.firstOrNull { it.id == profile?.selectedServerId }
            ?: servers.firstOrNull { it.freeServer }
            ?: DefaultSeeds.defaultServers.first()
    }

    fun selectFreeServer(server: VoiceServer) {
        viewModelScope.launch {
            repository.updateSelectedServer(server.id)
                .onSuccess {
                    _statusBanner.value = "Connected to ${server.name} (${if (server.freeServer) "FREE" else "Standard"})"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not switch server"
                }
        }
    }

    fun startCall(peerName: String, peerPhone: String, callType: CallType, chatId: String? = null) {
        val server = getActiveSelectedServer()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val callerName = profile?.displayName?.ifBlank { "EFecall User" } ?: "EFecall User"
        val callerPhone = if (profile != null && profile.phoneNumber.isNotBlank()) {
            "${profile.countryCode} ${profile.phoneNumber}"
        } else {
            "+968"
        }

        _activeCall.value = ActiveCallSession(
            peerName = peerName,
            peerPhone = peerPhone,
            callType = callType,
            server = server,
            chatId = chatId,
            durationSec = 0L,
            isMuted = false,
            isSpeakerOn = callType == CallType.VIDEO,
            isVideoEnabled = callType == CallType.VIDEO
        )
        viewModelScope.launch {
            repository.dispatchRealTimeCallSignal(
                callerName = callerName,
                callerPhone = callerPhone,
                targetPhone = peerPhone,
                callType = callType,
                serverName = server.name,
                freeCall = server.freeServer
            ).onSuccess { sigId ->
                if (!sigId.isNullOrBlank()) {
                    _activeCall.value = _activeCall.value?.copy(signalId = sigId)
                }
            }
        }
        startCallTimer()
    }

    fun answerIncomingCall(signal: CallSignal) {
        val server = activeServers.value.firstOrNull { it.name == signal.serverName }
            ?: getActiveSelectedServer()
        val type = signal.resolvedCallType()
        _activeCall.value = ActiveCallSession(
            peerName = signal.callerName,
            peerPhone = signal.callerPhone,
            callType = type,
            server = server,
            signalId = signal.id,
            durationSec = 0L,
            isMuted = false,
            isSpeakerOn = type == CallType.VIDEO,
            isVideoEnabled = type == CallType.VIDEO
        )
        viewModelScope.launch {
            repository.updateCallSignalStatus(signal.id, "ACCEPTED")
        }
        startCallTimer()
    }

    fun declineIncomingCall(signal: CallSignal) {
        viewModelScope.launch {
            repository.updateCallSignalStatus(signal.id, "DECLINED")
            repository.logCall(
                peerName = signal.callerName,
                peerPhone = signal.callerPhone,
                callType = signal.resolvedCallType(),
                direction = CallDirection.MISSED,
                durationSec = 0L,
                serverName = signal.serverName,
                freeCall = signal.freeCall
            )
        }
    }

    fun triggerSelfIncomingCallTest(callType: CallType = CallType.VOICE) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val myPhone = if (profile != null && profile.phoneNumber.isNotBlank()) {
            "${profile.countryCode} ${profile.phoneNumber}"
        } else {
            "+968 90000000"
        }
        val server = getActiveSelectedServer()
        viewModelScope.launch {
            repository.dispatchRealTimeCallSignal(
                callerName = "EFecall Global Caller",
                callerPhone = "+968 91234567",
                targetPhone = myPhone,
                callType = callType,
                serverName = server.name,
                freeCall = server.freeServer
            )
        }
    }

    private fun startCallTimer() {
        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _activeCall.value = _activeCall.value?.let { it.copy(durationSec = it.durationSec + 1L) } ?: break
            }
        }
    }

    fun toggleCallMute() {
        _activeCall.value = _activeCall.value?.let { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleCallSpeaker() {
        _activeCall.value = _activeCall.value?.let { it.copy(isSpeakerOn = !it.isSpeakerOn) }
    }

    fun toggleCallVideo() {
        _activeCall.value = _activeCall.value?.let { it.copy(isVideoEnabled = !it.isVideoEnabled) }
    }

    fun endActiveCall() {
        val session = _activeCall.value ?: return
        callTimerJob?.cancel()
        _activeCall.value = null
        viewModelScope.launch {
            session.signalId?.let { sigId ->
                repository.updateCallSignalStatus(sigId, "ENDED")
            }
            repository.logCall(
                peerName = session.peerName,
                peerPhone = session.peerPhone,
                callType = session.callType,
                direction = CallDirection.OUTGOING,
                durationSec = session.durationSec,
                serverName = session.server.name,
                freeCall = session.server.freeServer
            )
            session.chatId?.let { chatId ->
                val mins = session.durationSec / 60
                val secs = session.durationSec % 60
                val formatted = String.format("%d:%02d", mins, secs)
                val label = if (session.callType == CallType.VIDEO) "Free Video Call" else "Free Voice Call"
                repository.sendMessage(
                    chatId = chatId,
                    messageType = MessageType.CALL,
                    text = "$label ended ($formatted) via ${session.server.name}",
                    durationSec = session.durationSec
                )
            }
        }
    }

    // --- CONTACTS ---

    fun addContact(name: String, countryCode: String, phoneNumber: String) {
        viewModelScope.launch {
            repository.addContact(name, countryCode, phoneNumber)
                .onSuccess { _statusBanner.value = "Contact saved" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not add contact" }
        }
    }

    fun toggleContactFavorite(contact: ContactEntry) {
        viewModelScope.launch {
            repository.toggleContactFavorite(contact.id, !contact.favorite)
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId)
        }
    }

    // --- PROFILE & SETTINGS ---

    fun updateProfile(displayName: String, about: String, photoUrl: String?) {
        viewModelScope.launch {
            repository.updateProfileDetails(displayName, about, photoUrl)
                .onSuccess { _statusBanner.value = "Profile updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update profile" }
        }
    }

    fun setHdAudio(enabled: Boolean) = viewModelScope.launch { settingsRepository.setHdAudio(enabled) }
    fun setLowDataMode(enabled: Boolean) = viewModelScope.launch { settingsRepository.setLowDataMode(enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setNotificationsEnabled(enabled) }
    fun setDarkMode(dark: Boolean?) = viewModelScope.launch { settingsRepository.setDarkMode(dark) }

    // --- ADMIN PANEL ACTIONS ---

    fun toggleUserBlocked(user: UserProfile) {
        viewModelScope.launch {
            repository.setUserBlocked(user.userId, !user.blocked)
                .onSuccess {
                    _statusBanner.value = if (!user.blocked) "${user.displayName} blocked" else "${user.displayName} unblocked"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Admin action failed"
                }
        }
    }

    fun addCountry(name: String, dialCode: String, flagEmoji: String) {
        viewModelScope.launch {
            repository.addCountry(name, dialCode, flagEmoji)
                .onSuccess { _statusBanner.value = "Country added" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to add country" }
        }
    }

    fun toggleCountryEnabled(country: CountryConfig) {
        viewModelScope.launch {
            repository.toggleCountryEnabled(country.id, !country.enabled)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update country" }
        }
    }

    fun deleteCountry(countryId: String) {
        viewModelScope.launch {
            repository.deleteCountry(countryId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete country" }
        }
    }

    fun addServer(name: String, region: String, host: String, port: Long, freeServer: Boolean, latencyMs: Long) {
        viewModelScope.launch {
            repository.addServer(name, region, host, port, freeServer, latencyMs)
                .onSuccess {
                    _statusBanner.value = if (freeServer) "Free server added for free calling" else "Server added"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to add server" }
        }
    }

    fun toggleServerActive(server: VoiceServer) {
        viewModelScope.launch {
            repository.toggleServerActive(server.id, !server.active)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update server" }
        }
    }

    fun deleteServer(serverId: String) {
        viewModelScope.launch {
            repository.deleteServer(serverId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete server" }
        }
    }

    override fun onCleared() {
        super.onCleared()
        otpTimerJob?.cancel()
        callTimerJob?.cancel()
    }

    private companion object {
        const val TAG = "EfecallVM"
    }
}
