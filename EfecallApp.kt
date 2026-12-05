package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.EfecallRepository
import com.example.data.SettingsRepository
import com.example.data.model.AppSettings
import com.example.data.model.CallSignal
import com.example.data.model.CallType
import com.example.data.model.ChatThread
import com.example.notifications.CallNotificationHelper
import com.example.notifications.CallSignalBus
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AvatarInitials
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.ContactsTabScreen
import com.example.ui.screens.FreeServerPickerDialog
import com.example.ui.screens.OtpVerificationScreen
import com.example.ui.screens.PhoneVerificationScreen
import com.example.ui.screens.ProfileTabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeSignInScreen
import com.example.ui.theme.EfecallTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private enum class HomeTab(val labelRes: Int) {
    CHATS(R.string.nav_chats),
    CALLS(R.string.nav_calls),
    CONTACTS(R.string.nav_contacts),
    PROFILE(R.string.nav_profile)
}

private sealed interface AuthenticatedRoute {
    data object Home : AuthenticatedRoute
    data class ChatDetail(val thread: ChatThread) : AuthenticatedRoute
    data object Settings : AuthenticatedRoute
    data object AdminPanel : AuthenticatedRoute
}

private enum class PhoneStep { PHONE_INPUT, OTP_VERIFY }

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun EfecallApp(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val settingsRepo = remember(context) { SettingsRepository(context) }
    val settings by settingsRepo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var attemptedAutoSignIn by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!attemptedAutoSignIn && auth.currentUser == null) {
            attemptedAutoSignIn = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val darkTheme = settings.darkMode ?: androidx.compose.foundation.isSystemInDarkTheme()

    EfecallTheme(darkTheme = darkTheme) {
        val user = currentUser
        if (user == null) {
            WelcomeSignInScreen(
                onAuthSuccess = {}
            )
        } else {
            key(user.uid) {
                val vm: EfecallViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            EfecallViewModel(
                                repository = EfecallRepository(db, auth),
                                settingsRepository = SettingsRepository(app),
                                currentUserId = user.uid,
                                initialDisplayName = user.displayName.orEmpty(),
                                initialEmail = user.email.orEmpty(),
                                initialPhotoUrl = user.photoUrl?.toString().orEmpty()
                            )
                        }
                    }
                )
                AuthenticatedEfecallShell(
                    viewModel = vm,
                    onLogout = {
                        signOut(credentialManager, scope)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedEfecallShell(
    viewModel: EfecallViewModel,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val countries by viewModel.enabledCountries.collectAsStateWithLifecycle()
    val servers by viewModel.activeServers.collectAsStateWithLifecycle()
    val incomingCalls by viewModel.incomingCalls.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val otpSession by viewModel.otpSession.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val adminCountriesState by viewModel.adminCountriesState.collectAsStateWithLifecycle()
    val adminServersState by viewModel.adminServersState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(HomeTab.CHATS) }
    var currentRoute by remember { mutableStateOf<AuthenticatedRoute>(AuthenticatedRoute.Home) }
    var editingPhone by remember { mutableStateOf(false) }
    var phoneStep by remember { mutableStateOf(PhoneStep.PHONE_INPUT) }
    var showServerDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Request POST_NOTIFICATIONS runtime permission on Android 13+ for top heads-up call notifications
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBanner()
        }
    }

    // Real-Time Top Heads-Up Notification & Ringtone for incoming calls from anywhere
    val latestIncoming = incomingCalls.firstOrNull()
    var activeRingtone by remember { mutableStateOf<Ringtone?>(null) }

    LaunchedEffect(latestIncoming?.id) {
        if (latestIncoming != null) {
            CallNotificationHelper.showIncomingCallNotification(
                context = context,
                signalId = latestIncoming.id,
                callerName = latestIncoming.callerName,
                callerPhone = latestIncoming.callerPhone,
                callType = latestIncoming.callType,
                serverName = latestIncoming.serverName
            )
            try {
                activeRingtone?.stop()
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val ring = RingtoneManager.getRingtone(context, uri)
                ring?.play()
                activeRingtone = ring
            } catch (_: Exception) {
            }
        } else {
            try {
                activeRingtone?.stop()
                activeRingtone = null
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeRingtone?.stop()
            } catch (_: Exception) {
            }
        }
    }

    // Handle Answer/Decline from System Heads-Up Notification
    LaunchedEffect(Unit) {
        CallSignalBus.actions.collect { action ->
            CallNotificationHelper.cancelCallNotification(context, action.signalId)
            val matched = incomingCalls.firstOrNull { it.id == action.signalId } ?: CallSignal(
                id = action.signalId,
                callerName = action.callerName,
                callerPhone = action.callerPhone,
                callType = action.callType,
                serverName = action.serverName
            )
            when (action.action) {
                CallNotificationHelper.ACTION_ANSWER -> viewModel.answerIncomingCall(matched)
                CallNotificationHelper.ACTION_DECLINE -> viewModel.declineIncomingCall(matched)
            }
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val activeServer = remember(profile?.selectedServerId, servers) {
        servers.firstOrNull { it.id == profile?.selectedServerId }
            ?: servers.firstOrNull { it.freeServer }
            ?: servers.first()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            profileState is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            profile?.blocked == true -> {
                // Account Blocked Gate (Admin Block/Unblock enforcement)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Account Suspended", style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Your EFecall access has been temporarily blocked by an administrator.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(onClick = onLogout) {
                        Text("Logout")
                    }
                }
            }
            profile != null && (!profile.phoneVerified || editingPhone) -> {
                if (phoneStep == PhoneStep.PHONE_INPUT) {
                    PhoneVerificationScreen(
                        otpSession = otpSession,
                        countries = countries,
                        onSelectCountry = viewModel::selectCountry,
                        onPhoneChange = viewModel::updatePhoneInput,
                        onContinueClick = {
                            if (viewModel.requestOtp()) {
                                phoneStep = PhoneStep.OTP_VERIFY
                            }
                        }
                    )
                } else {
                    OtpVerificationScreen(
                        otpSession = otpSession,
                        onVerifyOtp = { code ->
                            viewModel.verifyOtpAndSave(code) {
                                editingPhone = false
                                phoneStep = PhoneStep.PHONE_INPUT
                            }
                        },
                        onResendOtp = { viewModel.requestOtp() },
                        onEditPhone = { phoneStep = PhoneStep.PHONE_INPUT }
                    )
                }
            }
            else -> {
                // Main App Routes
                when (val route = currentRoute) {
                    is AuthenticatedRoute.ChatDetail -> {
                        val messagesState by viewModel.activeChatMessagesState.collectAsStateWithLifecycle()
                        ChatDetailScreen(
                            thread = route.thread,
                            currentUserId = viewModel.currentUserId,
                            messagesState = messagesState,
                            activeServer = activeServer,
                            onBack = { currentRoute = AuthenticatedRoute.Home },
                            onSendMessage = { type, text, mediaName, mediaMeta, dur ->
                                viewModel.sendChatMessage(
                                    chatId = route.thread.id,
                                    messageType = type,
                                    text = text,
                                    mediaName = mediaName,
                                    mediaMeta = mediaMeta,
                                    durationSec = dur
                                )
                            },
                            onStartCall = { type ->
                                viewModel.startCall(
                                    peerName = route.thread.peerName,
                                    peerPhone = route.thread.peerPhone,
                                    callType = type,
                                    chatId = route.thread.id
                                )
                            }
                        )
                    }
                    is AuthenticatedRoute.Settings -> {
                        SettingsScreen(
                            settings = appSettings,
                            onHdAudioChange = viewModel::setHdAudio,
                            onLowDataChange = viewModel::setLowDataMode,
                            onNotificationsChange = viewModel::setNotificationsEnabled,
                            onDarkModeChange = viewModel::setDarkMode,
                            onBack = { currentRoute = AuthenticatedRoute.Home }
                        )
                    }
                    is AuthenticatedRoute.AdminPanel -> {
                        AdminPanelScreen(
                            isAdmin = viewModel.isAdmin,
                            usersState = adminUsersState,
                            countriesState = adminCountriesState,
                            serversState = adminServersState,
                            onToggleUserBlocked = viewModel::toggleUserBlocked,
                            onAddCountry = viewModel::addCountry,
                            onToggleCountryEnabled = viewModel::toggleCountryEnabled,
                            onDeleteCountry = viewModel::deleteCountry,
                            onAddServer = viewModel::addServer,
                            onToggleServerActive = viewModel::toggleServerActive,
                            onDeleteServer = viewModel::deleteServer,
                            onBack = { currentRoute = AuthenticatedRoute.Home }
                        )
                    }
                    is AuthenticatedRoute.Home -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useRail = maxWidth >= 600.dp
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                contentWindowInsets = WindowInsets.navigationBars,
                                topBar = {
                                    TopAppBar(
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        title = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Image(
                                                    painter = painterResource(id = R.drawable.img_efecall_icon),
                                                    contentDescription = "EFecall Logo",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "EFecall",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        actions = {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.padding(end = 12.dp)
                                            ) {
                                                Text(
                                                    text = "FREE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    )
                                },
                                bottomBar = {
                                    if (!useRail) {
                                        NavigationBar(
                                            windowInsets = WindowInsets.navigationBars,
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ) {
                                            HomeTab.entries.forEach { tab ->
                                                val selected = currentTab == tab
                                                val icon = when (tab) {
                                                    HomeTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
                                                    HomeTab.CALLS -> if (selected) Icons.Filled.Call else Icons.Outlined.Call
                                                    HomeTab.CONTACTS -> if (selected) Icons.Filled.Contacts else Icons.Outlined.Contacts
                                                    HomeTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                                                }
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { currentTab = tab },
                                                    icon = { Icon(icon, contentDescription = stringResource(tab.labelRes)) },
                                                    label = { Text(stringResource(tab.labelRes)) },
                                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                                )
                                            }
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    if (useRail) {
                                        NavigationRail {
                                            HomeTab.entries.forEach { tab ->
                                                val selected = currentTab == tab
                                                val icon = when (tab) {
                                                    HomeTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
                                                    HomeTab.CALLS -> if (selected) Icons.Filled.Call else Icons.Outlined.Call
                                                    HomeTab.CONTACTS -> if (selected) Icons.Filled.Contacts else Icons.Outlined.Contacts
                                                    HomeTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                                                }
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = { currentTab = tab },
                                                    icon = { Icon(icon, contentDescription = stringResource(tab.labelRes)) },
                                                    label = { Text(stringResource(tab.labelRes)) }
                                                )
                                            }
                                        }
                                    }

                                    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
                                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                        when (currentTab) {
                                            HomeTab.CHATS -> ChatsTabScreen(
                                                chatsState = chatsState,
                                                contacts = contacts,
                                                countries = countries,
                                                activeServer = activeServer,
                                                onSwitchServerClick = { showServerDialog = true },
                                                onOpenChat = { thread ->
                                                    viewModel.selectChat(thread.id)
                                                    currentRoute = AuthenticatedRoute.ChatDetail(thread)
                                                },
                                                onStartNewChat = { name, phone ->
                                                    viewModel.openChatWithPeer(name, phone) { chatId ->
                                                        currentRoute = AuthenticatedRoute.ChatDetail(
                                                            ChatThread(id = chatId, peerName = name, peerPhone = phone)
                                                        )
                                                    }
                                                }
                                            )
                                            HomeTab.CALLS -> CallsTabScreen(
                                                callsState = callsState,
                                                contacts = contacts,
                                                countries = countries,
                                                activeServer = activeServer,
                                                onSwitchServerClick = { showServerDialog = true },
                                                onPlaceCall = { name, phone, type ->
                                                    viewModel.startCall(name, phone, type)
                                                },
                                                onTestIncomingRing = {
                                                    viewModel.triggerSelfIncomingCallTest(CallType.VOICE)
                                                }
                                            )
                                            HomeTab.CONTACTS -> ContactsTabScreen(
                                                contactsState = contactsState,
                                                countries = countries,
                                                onAddContact = viewModel::addContact,
                                                onToggleFavorite = viewModel::toggleContactFavorite,
                                                onDeleteContact = viewModel::deleteContact,
                                                onChatContact = { contact ->
                                                    val full = "${contact.countryCode} ${contact.phoneNumber}"
                                                    viewModel.openChatWithPeer(contact.name, full) { chatId ->
                                                        currentRoute = AuthenticatedRoute.ChatDetail(
                                                            ChatThread(id = chatId, peerName = contact.name, peerPhone = full)
                                                        )
                                                    }
                                                },
                                                onVoiceCallContact = { contact ->
                                                    viewModel.startCall(
                                                        contact.name,
                                                        "${contact.countryCode} ${contact.phoneNumber}",
                                                        CallType.VOICE
                                                    )
                                                },
                                                onVideoCallContact = { contact ->
                                                    viewModel.startCall(
                                                        contact.name,
                                                        "${contact.countryCode} ${contact.phoneNumber}",
                                                        CallType.VIDEO
                                                    )
                                                }
                                            )
                                            HomeTab.PROFILE -> ProfileTabScreen(
                                                profileState = profileState,
                                                activeServer = activeServer,
                                                isAdmin = viewModel.isAdmin,
                                                onSwitchServerClick = { showServerDialog = true },
                                                onUpdateProfile = viewModel::updateProfile,
                                                onEditPhoneClick = {
                                                    editingPhone = true
                                                    phoneStep = PhoneStep.PHONE_INPUT
                                                },
                                                onOpenSettings = { currentRoute = AuthenticatedRoute.Settings },
                                                onOpenAdminPanel = { currentRoute = AuthenticatedRoute.AdminPanel },
                                                onLogout = onLogout
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Full-Screen Call Overlay
        val ongoingCall = activeCall
        if (ongoingCall != null) {
            ActiveCallScreen(
                session = ongoingCall,
                onToggleMute = viewModel::toggleCallMute,
                onToggleSpeaker = viewModel::toggleCallSpeaker,
                onToggleVideo = viewModel::toggleCallVideo,
                onEndCall = viewModel::endActiveCall
            )
        }

        // Real-Time In-App Top Incoming Call Notification Banner (works across ANY screen!)
        AnimatedVisibility(
            visible = latestIncoming != null && activeCall == null,
            enter = slideInVertically(initialOffsetY = { -it }),
            exit = slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            latestIncoming?.let { signal ->
                IncomingCallTopBanner(
                    signal = signal,
                    onAccept = {
                        CallNotificationHelper.cancelCallNotification(context, signal.id)
                        viewModel.answerIncomingCall(signal)
                    },
                    onDecline = {
                        CallNotificationHelper.cancelCallNotification(context, signal.id)
                        viewModel.declineIncomingCall(signal)
                    }
                )
            }
        }
    }

    if (showServerDialog) {
        FreeServerPickerDialog(
            servers = servers,
            selectedServerId = activeServer.id,
            onSelect = { srv ->
                viewModel.selectFreeServer(srv)
                showServerDialog = false
            },
            onDismiss = { showServerDialog = false }
        )
    }
}

@Composable
private fun IncomingCallTopBanner(
    signal: CallSignal,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        color = Color(0xFF072B20),
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_call_top_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInitials(name = signal.callerName, sizeDp = 46)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (signal.resolvedCallType() == CallType.VIDEO) "Incoming Free Video Call" else "Incoming Free Voice Call",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF4DF2D8)
                )
                Text(
                    text = signal.callerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${signal.callerPhone} • ${signal.serverName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = Color(0xFFE53935),
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            ) {
                Button(
                    onClick = onDecline,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    modifier = Modifier.fillMaxSize().testTag("decline_incoming_call_btn")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = Color(0xFF00C853),
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            ) {
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    modifier = Modifier.fillMaxSize().testTag("accept_incoming_call_btn")
                ) {
                    Icon(
                        imageVector = if (signal.resolvedCallType() == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                        contentDescription = "Answer",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
